package com.maxility.cards.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Size
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.scan.CardScanner
import com.maxility.cards.scan.ScanResult
import com.maxility.cards.scan.SideScan
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private sealed interface ScanState {
    data object Ready : ScanState
    /** Front photo taken (and already being read); waiting for the back, or a skip. */
    data class AwaitingBack(val front: Deferred<Result<SideScan>>, val frontPath: Deferred<Result<String>>) : ScanState
    data object Reading : ScanState
    data class Done(val cardId: Long, val card: CardEntity, val result: ScanResult) : ScanState
    data class Failed(val message: String) : ScanState
}

@Composable
fun ScanScreen(repo: CardRepository, onOpenList: () -> Unit, onSaved: (Long) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    LaunchedEffect(Unit) { if (!hasCamera) permissionLauncher.launch(Manifest.permission.CAMERA) }

    val scanner = remember { CardScanner() }
    LaunchedEffect(Unit) { scanner.warmUp() }

    var state by remember { mutableStateOf<ScanState>(ScanState.Ready) }
    var torch by remember { mutableStateOf(false) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            // ~3 MP is plenty for card text and much faster to process than full resolution.
            .setResolutionSelector(
                ResolutionSelector.Builder().setResolutionStrategy(
                    ResolutionStrategy(Size(2048, 1536), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                ).build()
            )
            .build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    LaunchedEffect(torch, camera) { camera?.cameraControl?.enableTorch(torch) }

    val cardsDir = remember { File(context.filesDir, "cards") }

    /** Reads front (+ back) together, saves the card, then shows the memo pop-up. */
    suspend fun finish(s: ScanState.AwaitingBack, back: SideScan?, backPath: String) {
        val front = s.front.await().getOrThrow()
        val result = scanner.combine(listOfNotNull(front, back))
        val p = result.card
        val card = CardEntity(
            name = p.name, title = p.title, company = p.company, phones = p.phones,
            emails = p.emails, websites = p.websites, address = p.address, services = p.services,
            qrCodes = result.qrCodes, rawText = result.rawText,
            imagePath = s.frontPath.await().getOrThrow(), backImagePath = backPath,
        )
        // Saved right away, so nothing is lost even if the memo is skipped.
        val id = repo.insert(card)
        state = ScanState.Done(id, card.copy(id = id), result)
    }

    fun capture() {
        val current = state
        if (current !is ScanState.Ready && current !is ScanState.AwaitingBack) return
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        scope.launch {
            try {
                val (bitmap, rotation) = imageCapture.takeInMemory(context)
                if (current is ScanState.AwaitingBack) {
                    // Back side: read it, then combine with the (already read) front.
                    state = ScanState.Reading
                    val backPath = async { CardScanner.saveImage(cardsDir, bitmap, rotation, suffix = "_back") }
                    val back = scanner.read(bitmap, rotation)
                    finish(current, back, backPath.await())
                } else {
                    // Front side: start reading straight away while the card is flipped.
                    state = ScanState.AwaitingBack(
                        front = async { runCatching { scanner.read(bitmap, rotation) } },
                        frontPath = async { runCatching { CardScanner.saveImage(cardsDir, bitmap, rotation) } },
                    )
                }
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: "Couldn't capture the card")
            }
        }
    }

    fun skipBack() {
        val current = state as? ScanState.AwaitingBack ?: return
        state = ScanState.Reading
        scope.launch {
            try {
                finish(current, back = null, backPath = "")
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: "Couldn't read the card")
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCamera) {
            val lifecycleOwner = LocalLifecycleOwner.current
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).also { previewView ->
                        previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                            provider.unbindAll()
                            camera = provider.bindToLifecycle(
                                lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture,
                            )
                        }, ContextCompat.getMainExecutor(ctx))
                    }
                },
            )
            DisposableEffect(Unit) {
                onDispose { runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() } }
            }
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Camera access is needed to scan cards.", color = Color.White)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            }
        }

        ScanControls(
            torch = torch,
            onToggleTorch = { torch = !torch },
            onOpenList = onOpenList,
            onShutter = ::capture,
            shutterEnabled = hasCamera && (state is ScanState.Ready || state is ScanState.AwaitingBack),
        )

        when (val s = state) {
            is ScanState.AwaitingBack -> BackSidePrompt(onSkip = ::skipBack)
            ScanState.Reading -> ReadingOverlay()
            is ScanState.Done -> MemoDialog(
                card = s.card,
                readMillis = s.result.millis,
                onSave = { memo, audio ->
                    scope.launch {
                        repo.update(s.card.copy(memoText = memo, audioPath = audio.orEmpty()))
                        state = ScanState.Ready
                        onSaved(s.cardId)
                    }
                },
                onRetake = {
                    scope.launch { repo.delete(s.card); state = ScanState.Ready }
                },
            )
            is ScanState.Failed -> {
                LaunchedEffect(s) { kotlinx.coroutines.delay(2500); state = ScanState.Ready }
                Text(
                    s.message, color = Color.White,
                    modifier = Modifier.align(Alignment.Center).background(Color(0xCCB00020), RoundedCornerShape(8.dp)).padding(16.dp),
                )
            }
            ScanState.Ready -> {}
        }
    }
}

/** Shown after the front photo: take the back with the shutter, or ✕ to skip. */
@Composable
private fun BackSidePrompt(onSkip: () -> Unit) {
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 72.dp, start = 16.dp, end = 16.dp)) {
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Color(0xE6000000), RoundedCornerShape(16.dp))
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF4CD964))
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Front captured", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(
                    "Has a back? Flip the card and take another photo. No back? Tap ✕.",
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onSkip) {
                Icon(Icons.Filled.Close, contentDescription = "No back side, continue", tint = Color.White)
            }
        }
    }
}

/** Everything drawn on top of the camera preview: card frame, flash, list button, shutter. */
@Composable
internal fun ScanControls(
    torch: Boolean,
    onToggleTorch: () -> Unit,
    onOpenList: () -> Unit,
    onShutter: () -> Unit,
    shutterEnabled: Boolean,
) {
    Box(Modifier.fillMaxSize()) {
        // Card-shaped guide (business cards are ~1.75:1).
        Box(
            Modifier.align(Alignment.Center).fillMaxWidth(0.88f).aspectRatio(1.75f)
                .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
        )

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(onClick = onToggleTorch, colors = darkButton()) {
                Icon(if (torch) Icons.Filled.FlashOn else Icons.Filled.FlashOff, contentDescription = "Flash")
            }
            Text("Fit the card in the frame", color = Color.White, style = MaterialTheme.typography.titleSmall)
            FilledIconButton(onClick = onOpenList, colors = darkButton()) {
                Icon(Icons.Filled.ViewList, contentDescription = "Saved cards")
            }
        }

        // Shutter
        Box(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 36.dp)
                .size(82.dp).border(4.dp, Color.White, CircleShape).padding(8.dp)
        ) {
            Button(
                onClick = onShutter,
                modifier = Modifier.fillMaxSize(),
                shape = CircleShape,
                enabled = shutterEnabled,
            ) {}
        }
    }
}

@Composable
private fun darkButton() = IconButtonDefaults.filledIconButtonColors(
    containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White,
)

@Composable
internal fun ReadingOverlay() {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.background(Color(0xE6000000), RoundedCornerShape(16.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF4CD964))
                Spacer(Modifier.size(8.dp))
                Text("Photo taken: you can hand the card back", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(color = Color.White)
        }
    }
}

/** Takes a photo straight into memory (no disk round-trip) for the fastest possible OCR. */
private suspend fun ImageCapture.takeInMemory(context: android.content.Context): Pair<Bitmap, Int> =
    suspendCancellableCoroutine { cont ->
        takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val rotation = image.imageInfo.rotationDegrees
                val bitmap = image.toBitmap()
                image.close()
                cont.resume(bitmap to rotation)
            }

            override fun onError(exception: ImageCaptureException) {
                cont.resumeWithException(exception)
            }
        })
    }

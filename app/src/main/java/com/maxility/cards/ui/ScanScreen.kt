package com.maxility.cards.ui

import com.maxility.cards.R
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import com.maxility.cards.billing.Monetization
import com.maxility.cards.data.AppSettings
import com.maxility.cards.data.SkipSide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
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
import com.maxility.cards.data.Duplicates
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
    data class AwaitingBack(
        val front: Deferred<Result<SideScan>>,
        val frontPath: Deferred<Result<String>>,
        val preview: ImageBitmap,
    ) : ScanState
    data object Reading : ScanState
    /**
     * Card saved; memo pop-up next. [duplicate]: an existing card for the same person (asks first).
     * [isNew] is false when the scan was merged into an existing card (doesn't use a free card).
     */
    data class Done(
        val cardId: Long,
        val card: CardEntity,
        val result: ScanResult,
        val duplicate: CardEntity? = null,
        val isNew: Boolean = true,
    ) : ScanState
    data class Failed(val message: String) : ScanState
}

@Composable
fun ScanScreen(
    repo: CardRepository,
    settings: AppSettings,
    monetization: Monetization,
    onOpenList: () -> Unit,
    onSaved: (Long) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    LaunchedEffect(Unit) { if (!hasCamera) permissionLauncher.launch(Manifest.permission.CAMERA) }

    val scanner = remember { CardScanner { settings.cardScripts } }
    LaunchedEffect(Unit) { scanner.warmUp() }

    var state by remember { mutableStateOf<ScanState>(ScanState.Ready) }
    var torch by remember { mutableStateOf(false) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            // ~8 MP: only the card area is kept (cropped to the frame), so the saved card is sharp
            // and text reading works on the card alone.
            .setResolutionSelector(
                ResolutionSelector.Builder().setResolutionStrategy(
                    ResolutionStrategy(Size(3264, 2448), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                ).build()
            )
            .build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    LaunchedEffect(torch, camera) { camera?.cameraControl?.enableTorch(torch) }

    val cardsDir = remember { File(context.filesDir, "cards") }
    val projects by remember { repo.observeProjects() }.collectAsState(initial = emptyList())
    // Tags for the after-scan pop-up: the user's most used first, then Hot / Warm / Cold.
    val savedCards by remember { repo.observeAll() }.collectAsState(initial = emptyList())
    val defaultTags = listOf(stringResource(R.string.tag_hot), stringResource(R.string.tag_warm), stringResource(R.string.tag_cold))
    val tagOptions = remember(savedCards, defaultTags) { tagSuggestions(savedCards, defaultTags) }
    val customFields by remember { repo.observeCustomFields() }.collectAsState(initial = emptyList())
    val activeProject = projects.firstOrNull { it.project.id == settings.activeProjectId }?.project
    var pickingProject by remember { mutableStateOf(false) }
    var paywall by remember { mutableStateOf<PaywallReason?>(null) }
    /** Card to open once the upgrade offer is closed. */
    var openAfterPaywall by remember { mutableStateOf<Long?>(null) }
    val configuration = LocalConfiguration.current
    val screenAspect = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.coerceAtLeast(1)

    /** Reads front (+ back) together, saves the card, then shows the memo pop-up. */
    suspend fun finish(s: ScanState.AwaitingBack, back: SideScan?, backPath: String) {
        val front = s.front.await().getOrThrow()
        val result = scanner.combine(listOfNotNull(front, back), customFields.map { it.name })
        val p = result.card
        val customValues = customFields.mapNotNull { f -> p.custom[f.name]?.let { f.id to it } }.toMap()
        val card = CardEntity(
            name = p.name, title = p.title, company = p.company, phones = p.phones,
            emails = p.emails, websites = p.websites, address = p.address, services = p.services,
            qrCodes = result.qrCodes, rawText = result.rawText,
            imagePath = s.frontPath.await().getOrThrow(), backImagePath = backPath,
            projectId = activeProject?.id,
            social = p.social, otherInfo = p.otherInfo, customValues = customValues,
        )
        // Saved right away, so nothing is lost even if the memo is skipped.
        val id = repo.insert(card)
        val saved = card.copy(id = id)
        val duplicate = Duplicates.findMatch(saved, repo.getAll())
        state = ScanState.Done(id, saved, result, duplicate)
    }

    fun capture() {
        val current = state
        if (current !is ScanState.Ready && current !is ScanState.AwaitingBack) return
        // Free plan used up (after one grace card): offer the Event Pass instead of scanning.
        if (current is ScanState.Ready && !monetization.canStartScan()) { paywall = PaywallReason.Limit; return }
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        scope.launch {
            try {
                val (full, rotation) = imageCapture.takeInMemory(context)
                // Keep only the card inside the frame (upright, full resolution).
                val bitmap = withContext(Dispatchers.Default) { CardScanner.cropToFrame(full, rotation, screenAspect) }
                if (current is ScanState.AwaitingBack) {
                    // Back side: read it, then combine with the (already read) front.
                    state = ScanState.Reading
                    val backPath = async { CardScanner.saveImage(cardsDir, bitmap, 0, suffix = "_back") }
                    val back = scanner.read(bitmap, 0)
                    finish(current, back, backPath.await())
                } else {
                    // Front side: start reading straight away while the card is flipped.
                    val front = async { runCatching { scanner.read(bitmap, 0) } }
                    val frontPath = async { runCatching { CardScanner.saveImage(cardsDir, bitmap, 0) } }
                    val preview = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmap).asImageBitmap() }
                    state = ScanState.AwaitingBack(front, frontPath, preview)
                }
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: context.getString(R.string.capture_failed))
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
                state = ScanState.Failed(e.message ?: context.getString(R.string.read_failed))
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
                Text(stringResource(R.string.camera_needed), color = Color.White)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.allow_camera)) }
            }
        }

        ScanControls(
            torch = torch,
            onToggleTorch = { torch = !torch },
            onOpenList = onOpenList,
            projectName = activeProject?.name,
            onPickProject = { pickingProject = true },
            onShutter = ::capture,
            shutterEnabled = hasCamera && (state is ScanState.Ready || state is ScanState.AwaitingBack),
        )

        when (val s = state) {
            is ScanState.AwaitingBack -> BackSidePrompt(s.preview, settings.skipSide, onSkip = ::skipBack)
            ScanState.Reading -> ReadingOverlay()
            is ScanState.Done -> if (s.duplicate != null) DuplicateDialog(
                existing = s.duplicate,
                projectName = projects.firstOrNull { it.project.id == s.duplicate.projectId }?.project?.name,
                onMerge = {
                    scope.launch {
                        val merged = Duplicates.merge(s.duplicate, s.card)
                        repo.update(merged)
                        // Remove the new copy, but keep its photo if the merged card now uses it.
                        repo.delete(s.card, keepFiles = setOf(merged.imagePath, merged.backImagePath))
                        state = ScanState.Done(merged.id, merged, s.result, duplicate = null, isNew = false)
                    }
                },
                onKeepBoth = { state = s.copy(duplicate = null) },
                onOpenExisting = {
                    scope.launch {
                        repo.delete(s.card)
                        state = ScanState.Ready
                        onSaved(s.duplicate.id)
                    }
                },
            ) else MemoDialog(
                card = s.card,
                readMillis = s.result.millis,
                initialMemo = s.card.memoText,
                tagOptions = tagOptions,
                onSave = { r ->
                    val audio = r.audioPath
                    scope.launch {
                        // A new recording replaces the old one; otherwise keep what the card had.
                        if (audio != null && s.card.audioPath.isNotEmpty() && s.card.audioPath != audio) File(s.card.audioPath).delete()
                        repo.update(s.card.copy(memoText = r.memo, audioPath = audio ?: s.card.audioPath, tags = r.tags, stage = r.stage))
                        if (s.isNew) monetization.recordScan()
                        state = ScanState.Ready
                        if (monetization.shouldOfferUpgrade()) {
                            // The card is saved; offer the upgrade, then open it.
                            openAfterPaywall = s.cardId
                            paywall = PaywallReason.Limit
                        } else onSaved(s.cardId)
                    }
                },
                onRetake = {
                    // Retake removes only a brand-new card; a merged card is kept as it was.
                    scope.launch { if (s.isNew) repo.delete(s.card); state = ScanState.Ready }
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

        // Free cards left this month (store edition only).
        if (state is ScanState.Ready) {
            Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp)) {
                CardCounter(monetization) { paywall = PaywallReason.Counter }
            }
        }
    }

    paywall?.let { reason ->
        PaywallDialog(monetization, reason) {
            paywall = null
            openAfterPaywall?.let { openAfterPaywall = null; onSaved(it) }
        }
    }

    if (pickingProject) {
        ProjectPickerDialog(
            title = stringResource(R.string.save_new_cards_into),
            projects = projects,
            current = activeProject?.id,
            onDismiss = { pickingProject = false },
            onPick = { settings.updateActiveProject(it); pickingProject = false },
            onCreate = { name ->
                pickingProject = false
                scope.launch { settings.updateActiveProject(repo.createProject(name)) }
                if (!monetization.unlimited) paywall = PaywallReason.NewProject
            },
        )
    }
}

/**
 * Shown after the front photo: the photo just taken at the top, and a big "No back" button next to
 * the shutter (on the side chosen in Settings) so it can all be done with one thumb.
 */
@Composable
private fun BackSidePrompt(preview: ImageBitmap, side: SkipSide, onSkip: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp)
                .background(Color(0xCC000000), RoundedCornerShape(16.dp)).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                preview, contentDescription = stringResource(R.string.front_of_card),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth(0.62f).aspectRatio(1.75f).clip(RoundedCornerShape(10.dp))
                    .border(2.dp, Color(0xFF4CD964), RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF4CD964), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.front_saved), color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            Text(
                stringResource(R.string.flip_card),
                color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall,
            )
        }

        // Big skip button, level with the shutter.
        Column(
            Modifier.align(if (side == SkipSide.Left) Alignment.BottomStart else Alignment.BottomEnd)
                .navigationBarsPadding().padding(bottom = 14.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FilledIconButton(
                onClick = onSkip,
                modifier = Modifier.size(84.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color(0xFFD32F2F)),
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.no_back_continue), modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.no_back), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

/** Everything drawn on top of the camera preview: card frame, flash, list button, shutter. */
@Composable
internal fun ScanControls(
    torch: Boolean,
    onToggleTorch: () -> Unit,
    onOpenList: () -> Unit,
    projectName: String?,
    onPickProject: () -> Unit,
    onShutter: () -> Unit,
    shutterEnabled: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Card-shaped guide (business cards are ~1.75:1). Everything outside it is darkened, so it's
        // clear what will be saved (only the card area is kept).
        val frameHeight = maxWidth * 0.88f / 1.75f
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.55f))
            val fw = size.width * 0.88f
            val fh = fw / 1.75f
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset((size.width - fw) / 2f, (size.height - fh) / 2f),
                size = androidx.compose.ui.geometry.Size(fw, fh),
                cornerRadius = CornerRadius(10.dp.toPx()),
                blendMode = BlendMode.Clear,
            )
        }
        Box(
            Modifier.align(Alignment.Center).fillMaxWidth(0.88f).aspectRatio(1.75f)
                .border(2.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
        )
        Text(
            stringResource(R.string.fit_card), color = Color.White, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.align(Alignment.Center).offset(y = frameHeight / 2 + 16.dp),
        )

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(onClick = onToggleTorch, colors = darkButton()) {
                Icon(if (torch) Icons.Filled.FlashOn else Icons.Filled.FlashOff, contentDescription = stringResource(R.string.flash))
            }
            // Which project (event folder) new cards go into. Tap to change.
            AssistChip(
                onClick = onPickProject,
                label = {
                    Text(
                        projectName ?: stringResource(R.string.no_project), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 170.dp),
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Folder, null, Modifier.size(18.dp)) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(18.dp)) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = Color.Black.copy(alpha = 0.55f), labelColor = Color.White,
                    leadingIconContentColor = Color.White, trailingIconContentColor = Color.White,
                ),
                border = null,
            )
            FilledIconButton(onClick = onOpenList, colors = darkButton()) {
                Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.nav_home))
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
                Text(stringResource(R.string.photo_taken), color = Color.White, fontWeight = FontWeight.SemiBold)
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

/** "This card has already been scanned" — merge, keep both, or open the existing card. */
@Composable
private fun DuplicateDialog(
    existing: CardEntity,
    projectName: String?,
    onMerge: () -> Unit,
    onKeepBoth: () -> Unit,
    onOpenExisting: () -> Unit,
) {
    val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(existing.createdAt))
    val who = listOf(existing.name, existing.company).filter { it.isNotBlank() }.joinToString(" · ")
        .ifEmpty { stringResource(R.string.unnamed_card) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = false),
        icon = { Icon(Icons.Filled.ContentCopy, null) },
        title = { Text(stringResource(R.string.duplicate_title)) },
        text = {
            Column {
                Text(who, fontWeight = FontWeight.Bold)
                Text(
                    if (projectName != null) stringResource(R.string.duplicate_saved_in, date, projectName)
                    else stringResource(R.string.duplicate_saved_on, date),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onMerge, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.duplicate_merge)) }
                Text(
                    stringResource(R.string.duplicate_merge_help),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
                androidx.compose.material3.OutlinedButton(onClick = onKeepBoth, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.duplicate_keep_both))
                }
                androidx.compose.material3.TextButton(onClick = onOpenExisting, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.duplicate_open_existing))
                }
            }
        },
        confirmButton = {},
    )
}

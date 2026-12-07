package com.maxility.cards.ui

import com.maxility.cards.MaxilityApp

import com.maxility.cards.R
import com.maxility.cards.scan.IconDetector
import com.maxility.cards.util.GallerySaver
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
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import android.app.Activity
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Flip
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.maxility.cards.scan.NfcContent
import com.maxility.cards.scan.NfcReader
import com.maxility.cards.scan.ParsedCard
import com.maxility.cards.scan.VCard
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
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
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.withTimeoutOrNull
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.AutoAwesome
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

/** How a contact is captured: photo of a card, a QR code, or an NFC tap. */
enum class CaptureMode { Card, Batch, Qr, Nfc }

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

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun ScanScreen(
    repo: CardRepository,
    settings: AppSettings,
    monetization: Monetization,
    onOpenList: () -> Unit,
    onSaved: (Long) -> Unit,
    /** Opens the plans screen (batch scanning is a paid feature in the Google Play version). */
    onPlans: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    LaunchedEffect(Unit) { if (!hasCamera) permissionLauncher.launch(Manifest.permission.CAMERA) }

    // Latin letters on every card; the Chinese reader only joins when a card has Chinese writing (owner 7 Dec).
    /** The Claude key in the Google Play edition (Gitex test), when added and set to read every card. */
    fun ownClaude() = if (com.maxility.cards.ownkey.OwnAi.claudeOnly) com.maxility.cards.ownkey.OwnAi.load(context)?.takeIf { it.auto } else null
    // Google Play edition with a Claude key (Gitex test, owner 7 Dec): Claude reads each side from the phone;
    // without a key (or if Claude fails) the server path is tried, which gives up at once outside Google Play.
    val scanner = remember {
        CardScanner(icons = IconDetector.load(context), region = { settings.phoneRegion }, ai = { bmp ->
            ownClaude()?.let { c ->
                withTimeoutOrNull(25_000) { runCatching { com.maxility.cards.ownkey.OwnAi.readPhoto(c, bmp) }.getOrNull() }
            } ?: MaxilityApp.instance.cardAi.read(bmp)
        }, nano = MaxilityApp.instance.nano)
    }
    LaunchedEffect(Unit) { scanner.warmUp() }

    var state by remember { mutableStateOf<ScanState>(ScanState.Ready) }
    var torch by remember { mutableStateOf(false) }
    val imageCapture = remember {
        ImageCapture.Builder()
            // Best quality over speed: a sharper photo reads better (owner 4 Dec).
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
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
    // Sharp / still / glare, from the preview and the phone's movement: the photo waits for a good moment.
    val quality = remember { ShotQuality(context) }
    /** Shutter pressed, waiting (briefly) for the phone to be still and the picture sharp. */
    var holding by remember { mutableStateOf(false) }
    var shooting by remember { mutableStateOf(false) }
    /** The photo being read, shown under the sweep line. */
    var readingPhoto by remember { mutableStateOf<ImageBitmap?>(null) }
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
    var reviewOpen by remember { mutableStateOf(false) }
    /** Card to open once the upgrade offer is closed. */
    var openAfterPaywall by remember { mutableStateOf<Long?>(null) }
    val configuration = LocalConfiguration.current
    val screenAspect = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.coerceAtLeast(1)

    /**
     * The photo of the card (cropped to the frame), plus up to two more taken straight after it, within 1.2 s, so
     * the reader can keep what the photos agree on (CardScanner.read / FrameVote).
     */
    suspend fun shootCard(): Pair<Bitmap, List<Bitmap>> {
        val (full, rotation) = imageCapture.takeInMemory(context)
        val bitmap = withContext(Dispatchers.Default) { CardScanner.cropToFrame(full, rotation, screenAspect) }
        val extras = mutableListOf<Bitmap>()
        withTimeoutOrNull(1200) {
            repeat(2) {
                val (f, r) = imageCapture.takeInMemory(context)
                extras += withContext(Dispatchers.Default) { CardScanner.cropToFrame(f, r, screenAspect) }
            }
        }
        return bitmap to extras.toList()
    }

    /** Saves a scanned contact (card photo, QR, NFC or imported photo), then shows the memo pop-up. */
    suspend fun saveScan(result: ScanResult, frontPath: String, backPath: String) {
        val p = result.card
        val customValues = customFields.mapNotNull { f -> p.custom[f.name]?.let { f.id to it } }.toMap()
        val card = CardEntity(
            name = p.name, title = p.title, company = p.company, phones = p.phones,
            emails = p.emails, websites = p.websites, address = p.address, services = p.services,
            qrCodes = result.qrCodes, rawText = result.rawText,
            imagePath = frontPath, backImagePath = backPath,
            projectId = activeProject?.id,
            social = p.social, customValues = customValues, locations = p.locations, companyGroup = p.group,
        )
        // Saved right away, so nothing is lost even if the memo is skipped.
        val id = repo.insert(card)
        // Who read it (no card contents): shows how often AI is used in the Gitex test (owner-ai-key-07).
        com.maxility.cards.util.Analytics.event("scan_saved", mapOf("reader" to result.reader,
            "key" to if (com.maxility.cards.ownkey.OwnAi.claudeOnly && ownClaude() != null) "claude" else "none"))
        if (settings.saveToGallery) GallerySaver.save(context, frontPath, backPath)
        (context.applicationContext as com.maxility.cards.MaxilityApp).cloudSync.syncNow()
        val saved = card.copy(id = id)
        val duplicate = Duplicates.findMatch(saved, repo.getAll())
        state = ScanState.Done(id, saved, result, duplicate)
    }

    /** Reads front (+ back) together, saves the card, then shows the memo pop-up. */
    suspend fun finish(s: ScanState.AwaitingBack, back: SideScan?, backPath: String) {
        val front = s.front.await().getOrThrow()
        val result = scanner.combine(listOfNotNull(front, back), customFields.map { it.name })
        saveScan(result, s.frontPath.await().getOrThrow(), backPath)
    }

    var mode by remember { mutableStateOf(CaptureMode.Card) }
    /** Google's document scanner couldn't start on this phone: use the app's camera for this visit. */
    var googleUnavailable by remember { mutableStateOf(false) }
    // Batch mode: cards shot one after another, read in the background, reviewed together.
    val batch = remember { mutableStateListOf<BatchItem>() }
    var reviewing by remember { mutableStateOf(false) }
    var batchUpsell by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf<(() -> Unit)?>(null) }
    /** Front of the batch card being shot, waiting for its back (or "No back"). */
    var batchFront by remember { mutableStateOf<ScanState.AwaitingBack?>(null) }

    /** Remembers the batch's photo files, so nothing is lost if the app closes. */
    fun saveDrafts() = scope.launch {
        BatchDrafts.save(context, batch.map { it.frontPath.await() to (it.backPath?.await().orEmpty()) })
    }

    fun addBatchCard(front: ScanState.AwaitingBack, back: kotlinx.coroutines.Deferred<SideScan?>?, backPath: kotlinx.coroutines.Deferred<String>?) {
        val result = scope.async {
            runCatching { scanner.combine(listOfNotNull(front.front.await().getOrThrow(), back?.await()), customFields.map { it.name }) }
        }
        val frontPath = scope.async { front.frontPath.await().getOrThrow() }
        batch += BatchItem(System.nanoTime(), front.preview, frontPath, result, backPath)
        saveDrafts()
    }

    // Each batch card works like a normal scan: front, then back or "No back", then the next card.
    fun captureBatch() {
        if (shooting) return
        shooting = true
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        scope.launch {
            try {
                focusCenter(camera)
                holding = true
                quality.awaitReady()
                holding = false
                val (bitmap, extras) = shootCard()
                shooting = false
                val pending = batchFront
                if (pending == null) {
                    val front = async { runCatching { scanner.read(bitmap, 0, extras) } }
                    val frontPath = async { runCatching { CardScanner.saveImage(cardsDir, bitmap, 0) } }
                    val preview = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmap).asImageBitmap() }
                    batchFront = ScanState.AwaitingBack(front, frontPath, preview)
                } else {
                    batchFront = null
                    val back = async { runCatching { scanner.read(bitmap, 0, extras) }.getOrNull() }
                    val backPath = async { CardScanner.saveImage(cardsDir, bitmap, 0, suffix = "_back") }
                    addBatchCard(pending, back, backPath)
                }
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: context.getString(R.string.capture_failed))
            } finally {
                holding = false; shooting = false
            }
        }
    }

    fun skipBatchBack() { batchFront?.let { batchFront = null; addBatchCard(it, null, null) } }

    fun discardBatch() {
        val items = batch.toList(); val pending = batchFront
        batch.clear(); batchFront = null; BatchDrafts.clear(context)
        scope.launch {
            items.forEach { runCatching { File(it.frontPath.await()).delete(); it.backPath?.await()?.takeIf { p -> p.isNotEmpty() }?.let { p -> File(p).delete() } } }
            pending?.let { runCatching { it.frontPath.await().getOrNull()?.let { p -> File(p).delete() } } }
        }
    }

    // An unfinished batch from last time comes back to the review screen.
    LaunchedEffect(Unit) {
        val drafts = BatchDrafts.load(context)
        if (drafts.isEmpty() || batch.isNotEmpty()) return@LaunchedEffect
        for ((front, back) in drafts) {
            val fb = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(front) } ?: continue
            val preview = withContext(Dispatchers.Default) { CardScanner.thumbnail(fb).asImageBitmap() }
            val result = scope.async {
                runCatching {
                    val sides = listOfNotNull(scanner.read(fb, 0), back.takeIf { it.isNotEmpty() }?.let { p ->
                        withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(p) }?.let { scanner.read(it, 0) }
                    })
                    scanner.combine(sides, customFields.map { it.name })
                }
            }
            batch += BatchItem(System.nanoTime(), preview, scope.async { front }, result, scope.async { back })
        }
        if (batch.isNotEmpty()) { mode = CaptureMode.Batch; reviewing = true }
    }
    // Back with scanned batch cards asks before anything is thrown away.
    androidx.activity.compose.BackHandler(enabled = batch.isNotEmpty() || batchFront != null) {
        confirmDiscard = { discardBatch(); onOpenList() }
    }

    suspend fun saveBatch(chosen: List<Pair<BatchDraft, BatchItem>>, tags: List<String>, stage: String) {
        var saved = 0
        for ((d, item) in chosen) {
            if (!monetization.canStartScan()) break
            val path = item.frontPath.await()
            val backPath = item.backPath?.await().orEmpty()
            val card = d.toCard(path)?.copy(backImagePath = backPath, projectId = activeProject?.id, tags = tags, stage = stage) ?: continue
            repo.insert(card)
            if (settings.saveToGallery) GallerySaver.save(context, path, backPath)
            monetization.recordScan()
            saved++
        }
        // Photos of the cards that weren't kept are deleted.
        val keptIds = chosen.map { it.second.id }.toSet()
        batch.filter { it.id !in keptIds }.forEach {
            runCatching { File(it.frontPath.await()).delete(); it.backPath?.await()?.takeIf { p -> p.isNotEmpty() }?.let { p -> File(p).delete() } }
        }
        batch.clear()
        BatchDrafts.clear(context)
        (context.applicationContext as com.maxility.cards.MaxilityApp).cloudSync.syncNow()
        android.widget.Toast.makeText(context, context.getString(R.string.batch_saved, saved), android.widget.Toast.LENGTH_LONG).show()
    }
    val nfcAdapter = remember { NfcAdapter.getDefaultAdapter(context) }
    var nfcOff by remember { mutableStateOf(false) }
    val qrBusy = remember { AtomicBoolean(false) }
    LaunchedEffect(state) { if (state is ScanState.Ready) qrBusy.set(false) }

    /** A QR code / NFC record became a contact: saved like a scanned card (no photo). */
    fun saveContact(parsed: ParsedCard, links: List<String>, raw: String) {
        if (!monetization.canStartScan()) { paywall = PaywallReason.Limit; return }
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        scope.launch {
            runCatching { saveScan(ScanResult(parsed, links, raw, 0), "", "") }
                .onFailure { state = ScanState.Failed(it.message ?: context.getString(R.string.read_failed)) }
        }
    }

    // QR mode: codes are read continuously from the camera; the first one is saved.
    val qrScanner = remember { BarcodeScanning.getClient() }
    val analysis = remember {
        ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { analysisExecutor.shutdown() } }
    DisposableEffect(mode) {
        if (mode == CaptureMode.Qr) analysis.setAnalyzer(analysisExecutor) { proxy ->
            val img = proxy.image
            if (img == null || qrBusy.get() || state !is ScanState.Ready) { proxy.close(); return@setAnalyzer }
            qrScanner.process(InputImage.fromMediaImage(img, proxy.imageInfo.rotationDegrees))
                .addOnSuccessListener { codes ->
                    val code = codes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@addOnSuccessListener
                    if (!qrBusy.compareAndSet(false, true)) return@addOnSuccessListener
                    val result = scanner.combine(listOf(SideScan(emptyList(), listOf(code), code.rawValue.orEmpty(), 0)), customFields.map { it.name })
                    saveContact(result.card, result.qrCodes, result.rawText)
                }
                .addOnCompleteListener { proxy.close() }
        }
        // Card / batch: every preview frame is measured for sharpness and glare.
        if (mode == CaptureMode.Card || mode == CaptureMode.Batch) analysis.setAnalyzer(analysisExecutor) { proxy ->
            runCatching { quality.analyze(proxy) }
            proxy.close()
        }
        onDispose { analysis.clearAnalyzer() }
    }
    DisposableEffect(mode, hasCamera) {
        if (hasCamera && (mode == CaptureMode.Card || mode == CaptureMode.Batch)) quality.start()
        onDispose { quality.stop() }
    }

    // NFC mode: tap an NFC business card, tag or phone.
    DisposableEffect(mode) {
        val activity = context as? Activity
        if (mode == CaptureMode.Nfc && nfcAdapter != null && activity != null) {
            nfcOff = !nfcAdapter.isEnabled
            nfcAdapter.enableReaderMode(activity, { tag ->
                val content = NfcReader.read(tag) ?: return@enableReaderMode
                activity.runOnUiThread {
                    if (state !is ScanState.Ready) return@runOnUiThread
                    when (content) {
                        is NfcContent.Contact -> saveContact(VCard.parse(content.vcard), emptyList(), content.vcard)
                        is NfcContent.Link -> saveContact(ParsedCard(), listOf(content.url), content.url)
                        is NfcContent.Text -> saveContact(ParsedCard(), emptyList(), content.text)
                    }
                }
            }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, null)
        }
        onDispose { if (activity != null) runCatching { nfcAdapter?.disableReaderMode(activity) } }
    }

    // Import an existing card photo from the gallery (read like a front side, no back).
    val importPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!monetization.canStartScan()) { paywall = PaywallReason.Limit; return@rememberLauncherForActivityResult }
        readingPhoto = null
        state = ScanState.Reading
        scope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decodePhoto(context, uri) } ?: error(context.getString(R.string.read_failed))
                readingPhoto = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmap).asImageBitmap() }
                val path = CardScanner.saveImage(cardsDir, bitmap, 0)
                val side = scanner.read(bitmap, 0)
                saveScan(scanner.combine(listOf(side), customFields.map { it.name }), path, "")
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: context.getString(R.string.read_failed))
            }
        }
    }

    // Google's document scanner (always used for a single card since 7 Dec, no setting): it finds the card's edges, straightens it and takes the
    // photo itself. Page 1 is the front, page 2 (optional) the back. If it can't start (no Google Play services,
    // module not downloaded yet), the app's own camera is used.
    val googleScan = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val pages = com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult.fromActivityResultIntent(res.data)?.pages.orEmpty()
        if (res.resultCode != Activity.RESULT_OK || pages.isEmpty()) return@rememberLauncherForActivityResult
        readingPhoto = null
        state = ScanState.Reading
        scope.launch {
            try {
                val bitmaps = pages.take(2).mapNotNull { withContext(Dispatchers.IO) { decodePhoto(context, it.imageUri) } }
                if (bitmaps.isEmpty()) error(context.getString(R.string.read_failed))
                // The sweep line runs over the photo while it is read.
                readingPhoto = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmaps[0]).asImageBitmap() }
                readingPhoto = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmaps[0]).asImageBitmap() }
                val frontPath = CardScanner.saveImage(cardsDir, bitmaps[0], 0)
                val backPath = bitmaps.getOrNull(1)?.let { CardScanner.saveImage(cardsDir, it, 0, suffix = "_back") }.orEmpty()
                val sides = bitmaps.map { scanner.read(it, 0) }
                saveScan(scanner.combine(sides, customFields.map { it.name }), frontPath, backPath)
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: context.getString(R.string.read_failed))
            }
        }
    }

    /** Opens Google's document scanner; false when it can't start (then the app's camera is used). */
    fun startGoogleScanner(onUnavailable: () -> Unit) {
        val activity = context as? Activity ?: return onUnavailable()
        val options = com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(false)
            .setPageLimit(2)
            .setResultFormats(com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_BASE_WITH_FILTER)
            .build()
        runCatching {
            com.google.mlkit.vision.documentscanner.GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
                .addOnSuccessListener { sender -> googleScan.launch(androidx.activity.result.IntentSenderRequest.Builder(sender).build()) }
                .addOnFailureListener { onUnavailable() }
        }.onFailure { onUnavailable() }
    }

    fun capture() {
        val current = state
        if (current is ScanState.Ready && !googleUnavailable) {
            if (!monetization.canStartScan()) { paywall = PaywallReason.Limit; return }
            startGoogleScanner { googleUnavailable = true; capture() }
            return
        }
        if (current !is ScanState.Ready && current !is ScanState.AwaitingBack) return
        // Free plan used up (after one grace card): offer the Event Pass instead of scanning.
        if (current is ScanState.Ready && !monetization.canStartScan()) { paywall = PaywallReason.Limit; return }
        if (shooting) return
        shooting = true
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        scope.launch {
            try {
                focusCenter(camera)
                // Up to 1.5 s for the phone to be still and the picture sharp ("Hold still"), then shoot anyway.
                holding = true
                quality.awaitReady()
                holding = false
                // Keep only the card inside the frame (upright, full resolution); up to two more photos to compare.
                val (bitmap, extras) = shootCard()
                if (current is ScanState.AwaitingBack) {
                    // Back side: read it, then combine with the (already read) front.
                    readingPhoto = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmap).asImageBitmap() }
                    state = ScanState.Reading
                    val backPath = async { CardScanner.saveImage(cardsDir, bitmap, 0, suffix = "_back") }
                    val back = scanner.read(bitmap, 0, extras)
                    finish(current, back, backPath.await())
                } else {
                    // Front side: start reading straight away while the card is flipped.
                    val front = async { runCatching { scanner.read(bitmap, 0, extras) } }
                    val frontPath = async { runCatching { CardScanner.saveImage(cardsDir, bitmap, 0) } }
                    val preview = withContext(Dispatchers.Default) { CardScanner.thumbnail(bitmap).asImageBitmap() }
                    state = ScanState.AwaitingBack(front, frontPath, preview)
                }
            } catch (e: Exception) {
                state = ScanState.Failed(e.message ?: context.getString(R.string.capture_failed))
            } finally {
                holding = false; shooting = false
            }
        }
    }

    fun skipBack() {
        val current = state as? ScanState.AwaitingBack ?: return
        readingPhoto = current.preview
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
            var previewView by remember { mutableStateOf<PreviewView?>(null) }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> PreviewView(ctx).also { it.scaleType = PreviewView.ScaleType.FILL_CENTER; previewView = it } },
            )
            // Card / NFC: preview + photo capture. QR: preview + live code reading.
            LaunchedEffect(previewView, mode) {
                val pv = previewView ?: return@LaunchedEffect
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                    provider.unbindAll()
                    // NFC needs no camera: keep it off (saves battery, no preview behind the NFC screen).
                    if (mode == CaptureMode.Nfc) { camera = null; return@addListener }
                    camera = runCatching {
                        if (mode == CaptureMode.Qr) provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                        else runCatching {
                            // Preview + photo + frame check; phones that can't run all three skip the check.
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture, analysis)
                        }.getOrElse {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                        }
                    }.getOrNull()
                }, ContextCompat.getMainExecutor(context))
            }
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
            onOpenList = { if (batch.isNotEmpty() || batchFront != null) confirmDiscard = { discardBatch(); onOpenList() } else onOpenList() },
            projectName = activeProject?.name,
            onPickProject = { pickingProject = true },
            onShutter = { if (mode == CaptureMode.Batch) captureBatch() else capture() },
            shutterEnabled = hasCamera && !shooting && (state is ScanState.Ready || state is ScanState.AwaitingBack),
            frameReady = quality.ready,
            hint = when {
                holding -> stringResource(R.string.scan_hold_still)
                quality.glare -> stringResource(R.string.scan_glare)
                else -> null
            },
            mode = mode,
            onMode = { m ->
                if (state !is ScanState.Ready) return@ScanControls
                // Batch scanning is a paid feature in the Google Play version (always on in the personal edition).
                if (m == CaptureMode.Batch && !monetization.unlimited) batchUpsell = true else mode = m
            },
            showNfc = nfcAdapter != null,
            nfcOff = nfcOff,
            onImport = { importPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )

        if (mode == CaptureMode.Batch && batch.isNotEmpty() && batchFront == null) {
            Button(
                onClick = { reviewing = true },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 52.dp),
            ) { Text(stringResource(R.string.batch_counter, batch.size)) }
        }
        batchFront?.let { f -> if (mode == CaptureMode.Batch) BackSidePrompt(f.preview, settings.skipSide, onSkip = ::skipBatchBack) }
        confirmDiscard?.let { discard ->
            AlertDialog(
                onDismissRequest = { confirmDiscard = null },
                title = { Text(stringResource(R.string.batch_discard_title, batch.size + (if (batchFront != null) 1 else 0))) },
                text = { Text(stringResource(R.string.batch_discard_text)) },
                confirmButton = { TextButton(onClick = { confirmDiscard = null }) { Text(stringResource(R.string.batch_keep)) } },
                dismissButton = { TextButton(onClick = { confirmDiscard = null; discard() }) { Text(stringResource(R.string.batch_discard), color = MaterialTheme.colorScheme.error) } },
            )
        }
        if (reviewing) BatchReviewScreen(
            items = batch.toList(), existing = savedCards, tagOptions = tagOptions,
            onRetake = { item -> batch.remove(item); saveDrafts(); scope.launch { runCatching { File(item.frontPath.await()).delete() } }; reviewing = false },
            onSave = { chosen, tags, stage -> scope.launch { saveBatch(chosen, tags, stage); reviewing = false } },
            onClose = { reviewing = false },
        )
        if (batchUpsell) AlertDialog(
            onDismissRequest = { batchUpsell = false },
            title = { Text(stringResource(R.string.mode_batch) + " · PRO") },
            text = { Text(stringResource(R.string.batch_pro)) },
            confirmButton = { TextButton(onClick = { batchUpsell = false; onPlans() }) { Text(stringResource(R.string.see_plans)) } },
            dismissButton = { TextButton(onClick = { batchUpsell = false }) { Text(stringResource(R.string.cancel)) } },
        )

        when (val s = state) {
            is ScanState.AwaitingBack -> BackSidePrompt(s.preview, settings.skipSide, onSkip = ::skipBack)
            ScanState.Reading -> ReadingOverlay(readingPhoto)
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
                notice = littleReadNotice(s.result.littleRead, s.result.unreadable),
                doubtful = s.result.card.doubtful,
                // Google Play edition: the button only once a Claude key is added, and no automatic second reading
                // (Claude already read the card while it was scanned).
                extraAction = if (com.maxility.cards.ownkey.OwnAi.available && s.card.imagePath.isNotEmpty() &&
                    (!com.maxility.cards.ownkey.OwnAi.claudeOnly || com.maxility.cards.ownkey.OwnAi.load(context) != null)) ({
                    var reading by remember(s.cardId) {
                        mutableStateOf(!com.maxility.cards.ownkey.OwnAi.claudeOnly && com.maxility.cards.ownkey.OwnAi.load(context)?.auto == true &&
                            com.maxility.cards.ownkey.OwnAi.looksPoor(s.card, s.result.card.doubtful))
                    }
                    OutlinedButton(onClick = { reading = true }) {
                        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.own_ai_read))
                    }
                    if (reading) com.maxility.cards.ownkey.ReadWithAiDialog(s.card, settings.phoneRegion, onApply = { updated ->
                        scope.launch { repo.update(updated); state = s.copy(card = updated) }
                    }, onClose = { reading = false })
                }) else null,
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
                onReview = { reviewOpen = true },
                onRetake = {
                    // Retake removes only a brand-new card; a merged card is kept as it was.
                    scope.launch { if (s.isNew) repo.delete(s.card); state = ScanState.Ready }
                },
            )
            .also {
                if (reviewOpen && s.duplicate == null) ScanReviewDialog(
                    card = s.card, lines = s.result.frontLines, doubtful = s.result.card.doubtful,
                    onDismiss = { reviewOpen = false },
                ) { updated ->
                    reviewOpen = false
                    scope.launch {
                        repo.update(updated)
                        state = s.copy(card = updated, result = s.result.copy(card = s.result.card.copy(doubtful = emptySet())))
                    }
                }
            }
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
                modifier = Modifier.fillMaxWidth(0.5f).aspectRatio(1.75f).clip(RoundedCornerShape(10.dp))
                    .border(2.dp, Color(0xFF4CD964), RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF4CD964), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.front_saved), color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            // Clear instruction: shoot the back now, or tap "No back".
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Flip, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.scan_back_now), color = Color.White,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
            }
            Text(
                stringResource(R.string.scan_back_or_skip), color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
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
    mode: CaptureMode = CaptureMode.Card,
    onMode: (CaptureMode) -> Unit = {},
    showNfc: Boolean = false,
    nfcOff: Boolean = false,
    onImport: () -> Unit = {},
    /** Sharp and still: the card outline turns the app colour. */
    frameReady: Boolean = false,
    /** "Hold still…" / "Tilt the card a little" under the frame. */
    hint: String? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Card-shaped guide (business cards are ~1.75:1). Everything outside it is darkened, so it's
        // clear what will be saved (only the card area is kept).
        val frameHeight = maxWidth * 0.88f / 1.75f
        if (mode == CaptureMode.Nfc) {
            Box(Modifier.fillMaxSize().background(Color(0xFF121212)))
            NfcWaiting(nfcOff, Modifier.align(Alignment.Center).offset(y = (-60).dp))
        } else Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.55f))
            val fw = size.width * (if (mode == CaptureMode.Qr) 0.62f else 0.88f)
            val fh = if (mode == CaptureMode.Qr) fw else fw / 1.75f
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset((size.width - fw) / 2f, (size.height - fh) / 2f),
                size = androidx.compose.ui.geometry.Size(fw, fh),
                cornerRadius = CornerRadius(10.dp.toPx()),
                blendMode = BlendMode.Clear,
            )
        }
        if (mode != CaptureMode.Nfc) Box(
            Modifier.align(Alignment.Center).fillMaxWidth(if (mode == CaptureMode.Qr) 0.62f else 0.88f)
                .aspectRatio(if (mode == CaptureMode.Qr) 1f else 1.75f)
                .border(
                    if (frameReady && mode != CaptureMode.Qr) 3.dp else 2.dp,
                    if (frameReady && mode != CaptureMode.Qr) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.9f),
                    RoundedCornerShape(10.dp),
                )
        )
        // Mode switch just below the frame: Card · QR code · NFC (NFC only on phones that have it).
        val modes = CaptureMode.entries.filter { it != CaptureMode.Nfc || showNfc }
        val frameH = when (mode) { CaptureMode.Qr -> maxWidth * 0.62f; CaptureMode.Nfc -> 240.dp; else -> frameHeight }
        Column(
            Modifier.align(Alignment.Center).offset(y = frameH / 2 + 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(4.dp),
            ) {
                modes.forEach { m ->
                    val sel = m == mode
                    Text(
                        stringResource(when (m) { CaptureMode.Card -> R.string.mode_card; CaptureMode.Batch -> R.string.mode_batch; CaptureMode.Qr -> R.string.mode_qr; CaptureMode.Nfc -> R.string.mode_nfc }),
                        color = if (sel) Color.Black else Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) Color.White else Color.Transparent)
                            .clickable { onMode(m) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (mode == CaptureMode.Qr) {
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.qr_hint),
                    color = Color.White, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
        if (mode == CaptureMode.Card || mode == CaptureMode.Batch) Text(
            hint ?: stringResource(R.string.fit_card), color = if (hint != null) Color(0xFFFFD54F) else Color.White,
            style = if (hint != null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (hint != null) FontWeight.SemiBold else null,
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

        // Gallery import, left of the shutter.
        if (mode == CaptureMode.Card) FilledIconButton(
            onClick = onImport, colors = darkButton(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 53.dp).offset(x = (-96).dp).size(48.dp),
        ) { Icon(Icons.Filled.PhotoLibrary, stringResource(R.string.import_photo)) }

        // Shutter
        if (mode == CaptureMode.Card || mode == CaptureMode.Batch) Box(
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

/**
 * While the card is read: the photo in the frame with a line sweeping over it (only while reading really
 * happens). With the phone's "Remove animations" on, the line stays still.
 */
@Composable
internal fun ReadingOverlay(photo: ImageBitmap? = null) {
    val still = reduceMotion()
    val sweep = if (still) 0.5f else {
        val t = rememberInfiniteTransition(label = "sweep")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "sweep").value
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth(0.88f).aspectRatio(1.75f).clip(RoundedCornerShape(10.dp))
                    .border(3.dp, accent, RoundedCornerShape(10.dp)),
            ) {
                if (photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Canvas(Modifier.fillMaxSize()) {
                    val y = size.height * sweep
                    drawRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.Transparent, accent.copy(alpha = 0.35f)), startY = y - 60.dp.toPx(), endY = y,
                        ),
                        topLeft = Offset(0f, (y - 60.dp.toPx()).coerceAtLeast(0f)),
                        size = androidx.compose.ui.geometry.Size(size.width, minOf(60.dp.toPx(), y)),
                    )
                    drawLine(accent, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF4CD964))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.photo_taken), color = Color.White, fontWeight = FontWeight.SemiBold)
            }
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

/** Loads a picked photo upright, at most ~3200 px on the long side. */
private fun decodePhoto(context: android.content.Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > 3200) { val f = 3200f / long; decoder.setTargetSize((info.size.width * f).toInt(), (info.size.height * f).toInt()) }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3200) sample *= 2
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }
}.getOrNull()

/** NFC mode: no camera. A large NFC symbol with rings pulsing out from it while waiting for a tap. */
@Composable
private fun NfcWaiting(nfcOff: Boolean, modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "nfc")
    val t by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "ring")
    Column(modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            if (!nfcOff) Canvas(Modifier.fillMaxSize()) {
                for (i in 0..1) {
                    val p = (t + i * 0.5f) % 1f
                    drawCircle(Color.White.copy(alpha = (1f - p) * 0.5f), radius = size.minDimension / 2f * (0.45f + 0.55f * p), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                }
            }
            Box(Modifier.size(96.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Nfc, null, tint = if (nfcOff) Color(0xFFFFB4AB) else Color.White, modifier = Modifier.size(56.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(if (nfcOff) R.string.nfc_off else R.string.nfc_hint), color = Color.White,
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
        )
        if (!nfcOff) Text(
            stringResource(R.string.nfc_waiting), color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * After a scan: "retake?" when very little was read, or "part of this card couldn't be read" when a good part of it
 * is writing the phone can't read offline (it names no language: the old notice named languages that weren't on
 * the card, owner 4 Dec).
 */
private fun littleReadNotice(littleRead: Boolean, unreadable: Boolean = false): (@Composable () -> Unit)? {
    if (!littleRead && !unreadable) return null
    return {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
            Text(
                stringResource(if (littleRead) R.string.scan_little_read else R.string.scan_part_unreadable),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp),
            )
        }
    }
}

/** Focuses on the middle of the frame (where the card is) before the photo; gives up after 1.2 s. */
private suspend fun focusCenter(camera: Camera?) {
    val control = camera?.cameraControl ?: return
    runCatching {
        val point = androidx.camera.core.SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f)
        val action = androidx.camera.core.FocusMeteringAction.Builder(point, androidx.camera.core.FocusMeteringAction.FLAG_AF)
            .setAutoCancelDuration(3, java.util.concurrent.TimeUnit.SECONDS).build()
        val future = control.startFocusAndMetering(action)
        kotlinx.coroutines.withTimeoutOrNull(1200) {
            kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
                future.addListener({ if (cont.isActive) cont.resumeWith(Result.success(Unit)) }, Runnable::run)
            }
        }
    }
}

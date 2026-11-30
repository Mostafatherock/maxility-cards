package com.maxility.cards.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.data.MyCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The banner image (3:1) behind the name on My card, with its opacity. Cached per file. */
private val bannerCache = mutableMapOf<String, Pair<ImageBitmap, Color>?>()

private fun loadBanner(path: String): Pair<ImageBitmap, Color>? = bannerCache.getOrPut(path) {
    runCatching {
        val bmp = BitmapFactory.decodeFile(path) ?: return@runCatching null
        val px = Bitmap.createScaledBitmap(bmp, 1, 1, true).getPixel(0, 0)
        bmp.asImageBitmap() to Color(px)
    }.getOrNull()
}

fun MyCard.hasBanner(): Boolean = bannerPath.isNotEmpty() && File(bannerPath).exists()

/** The colour the header looks like overall (image blended over the card colour), for picking the text colour. */
fun MyCard.headerTone(): Color {
    val main = mainColor()
    val avg = if (hasBanner()) loadBanner(bannerPath)?.second else null
    return if (avg == null) main else lerp(main, avg, bannerOpacity.coerceIn(0, 100) / 100f)
}

/** White or dark text, whichever reads better on the header. */
fun MyCard.headerText(): Color = if (headerTone().luminance() > 0.45f) Color(0xFF14161C) else Color.White

/** Draws the banner image over the card colour; put inside a Box that already has the card colour. */
@Composable
fun BoxScope.BannerImage(card: MyCard) {
    if (!card.hasBanner()) return
    val img = remember(card.bannerPath) { loadBanner(card.bannerPath)?.first } ?: return
    Image(img, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alpha = card.bannerOpacity.coerceIn(0, 100) / 100f)
}

private fun decode(context: Context, uri: Uri): Bitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val max = maxOf(info.size.width, info.size.height)
        if (max > 2400) d.setTargetSampleSize(max / 2400 + 1)
    }
}.getOrNull()

/** Editor part: Colour / Image, crop step, opacity slider, Remove image. */
@Composable
fun BannerEditor(card: MyCard, onChange: (MyCard) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cropping by remember { mutableStateOf<Bitmap?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { cropping = withContext(Dispatchers.IO) { decode(context, uri) } }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.banner_title), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(stringResource(if (card.hasBanner()) R.string.banner_change else R.string.banner_add))
            }
            if (card.bannerPath.isNotEmpty()) TextButton(onClick = { onChange(card.copy(bannerPath = "")) }) {
                Text(stringResource(R.string.banner_remove))
            }
        }
        Text(stringResource(R.string.banner_size_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (card.hasBanner()) {
            Text(stringResource(R.string.banner_opacity, card.bannerOpacity), style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = card.bannerOpacity.toFloat(), onValueChange = { onChange(card.copy(bannerOpacity = it.toInt())) },
                valueRange = 0f..100f,
            )
        }
    }
    cropping?.let { bmp ->
        BannerCropDialog(bmp, onDismiss = { cropping = null }) { cropped ->
            cropping = null
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    val file = File(context.filesDir, "my_banner_${System.currentTimeMillis()}.jpg")
                    file.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                    file.absolutePath
                }
                onChange(card.copy(bannerPath = path))
            }
        }
    }
}

/** Crop step shaped like the banner (3:1): drag to move, pinch to zoom. Gives a 1200 × 400 image. */
@Composable
private fun BannerCropDialog(source: Bitmap, onDismiss: () -> Unit, onDone: (Bitmap) -> Unit) {
    val image = remember(source) { source.asImageBitmap() }
    var zoom by remember { mutableFloatStateOf(1f) }
    var ox by remember { mutableFloatStateOf(Float.NaN) }
    var oy by remember { mutableFloatStateOf(Float.NaN) }
    var window by remember { mutableStateOf(IntSize.Zero) }

    fun baseScale() = maxOf(window.width / source.width.toFloat(), window.height / source.height.toFloat())
    fun clamp() {
        val s = baseScale() * zoom
        ox = ox.coerceIn(window.width - source.width * s, 0f)
        oy = oy.coerceIn(window.height - source.height * s, 0f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.banner_crop)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoxWithConstraints(
                    Modifier.fillMaxWidth().aspectRatio(3f).clipToBounds()
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
                ) {
                    Canvas(
                        Modifier.matchParentSize().pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val before = baseScale() * zoom
                                zoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                                val after = baseScale() * zoom
                                // Zoom around the window centre, then move with the finger.
                                val cx = window.width / 2f; val cy = window.height / 2f
                                ox = cx - (cx - ox) * after / before + pan.x
                                oy = cy - (cy - oy) * after / before + pan.y
                                clamp()
                            }
                        },
                    ) {
                        val w = size.width.toInt(); val h = size.height.toInt()
                        if (window.width != w || window.height != h) {
                            window = IntSize(w, h)
                            if (ox.isNaN()) {
                                val s = baseScale()
                                ox = (w - source.width * s) / 2f; oy = (h - source.height * s) / 2f
                            }
                            clamp()
                        }
                        val s = baseScale() * zoom
                        drawImage(
                            image, dstOffset = IntOffset(ox.toInt(), oy.toInt()),
                            dstSize = IntSize((source.width * s).toInt(), (source.height * s).toInt()),
                        )
                    }
                }
                Text(stringResource(R.string.banner_crop_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = window.width > 0, onClick = {
                val s = baseScale() * zoom
                val x = (-ox / s).toInt().coerceIn(0, source.width - 1)
                val y = (-oy / s).toInt().coerceIn(0, source.height - 1)
                val w = (window.width / s).toInt().coerceIn(1, source.width - x)
                val h = (window.height / s).toInt().coerceIn(1, source.height - y)
                val cut = Bitmap.createBitmap(source, x, y, w, h)
                onDone(Bitmap.createScaledBitmap(cut, 1200, 400, true))
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

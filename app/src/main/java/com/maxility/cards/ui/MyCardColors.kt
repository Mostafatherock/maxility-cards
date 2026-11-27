package com.maxility.cards.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.maxility.cards.R
import com.maxility.cards.data.MyCard
import java.io.File

/** ~24 curated swatches: deep and light tones around the colour wheel, plus corporate black, charcoal and navy. */
val MyCardPresets: List<Color> = listOf(
    0xFF0B6E4F, 0xFF00A88E, 0xFF2E7D32, 0xFF7CB342, 0xFF00838F, 0xFF0277BD,
    0xFF1565C0, 0xFF1A237E, 0xFF3949AB, 0xFF5E35B1, 0xFF8E24AA, 0xFFAD1457,
    0xFFD81B60, 0xFFC62828, 0xFFE4002B, 0xFFE65100, 0xFFF57C00, 0xFFF9A825,
    0xFF6D4C41, 0xFF8D6E63, 0xFF546E7A, 0xFF37474F, 0xFF1F2937, 0xFF000000,
).map { Color(it) }

/** The card's main colour: the custom one if set, otherwise the chosen preset. */
fun MyCard.mainColor(): Color = if (color != 0L) Color(color.toInt()) else MyCardThemes[theme.coerceIn(0, MyCardThemes.lastIndex)]

/** Icons and shapes: the second colour if set, otherwise the main colour. */
fun MyCard.accentColor(): Color = if (accent != 0L) Color(accent.toInt()) else mainColor()

/** White on dark colours, near-black on light ones, so any brand colour stays readable. */
fun contentOn(c: Color): Color = if (c.luminance() > 0.45f) Color(0xFF14161C) else Color.White

fun Color.toHex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

fun parseHex(text: String): Color? {
    val t = text.trim().removePrefix("#")
    if (!Regex("[0-9a-fA-F]{6}").matches(t)) return null
    return Color(0xFF000000 or t.toLong(16))
}

/** Main colours of the user's photo / logo, computed on the phone. */
fun photoColors(path: String): List<Color> {
    if (path.isEmpty() || !File(path).exists()) return emptyList()
    val bmp = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return emptyList()
    val p = Palette.from(bmp).maximumColorCount(16).generate()
    return listOfNotNull(p.vibrantSwatch, p.darkVibrantSwatch, p.mutedSwatch, p.darkMutedSwatch, p.lightVibrantSwatch, p.dominantSwatch)
        .map { Color(it.rgb) }.distinctBy { it.toArgb() }.take(6)
}

/**
 * Picks a colour: presets, colours from the photo / logo, recently used, and a custom picker
 * (hue + shade square) with a hex code field. [allowNone] adds a "Same as main colour" choice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColourPickerDialog(
    title: String,
    initial: Color,
    fromPhoto: List<Color>,
    recent: List<Color>,
    allowNone: Boolean,
    onDismiss: () -> Unit,
    onPick: (Color?) -> Unit,
) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val current = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    var hex by remember { mutableStateOf(initial.toHex()) }
    fun set(c: Color) {
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]; hex = c.toHex()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Swatches(MyCardPresets, current, ::set)
                if (fromPhoto.isNotEmpty()) {
                    Text(stringResource(R.string.colours_from_photo), style = MaterialTheme.typography.labelMedium)
                    Swatches(fromPhoto, current, ::set)
                }
                if (recent.isNotEmpty()) {
                    Text(stringResource(R.string.colours_recent), style = MaterialTheme.typography.labelMedium)
                    Swatches(recent, current, ::set)
                }
                Text(stringResource(R.string.colour_custom), style = MaterialTheme.typography.labelMedium)
                // Shade square: left→right = saturation, top→bottom = brightness.
                Box(
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(8.dp))
                        .pointerInput(Unit) {
                            fun at(o: Offset) {
                                sat = (o.x / size.width).coerceIn(0f, 1f); value = 1f - (o.y / size.height).coerceIn(0f, 1f)
                                hex = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))).toHex()
                            }
                            detectTapGestures { at(it) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                                hex = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))).toHex()
                            }
                        },
                ) {
                    val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    Canvas(Modifier.matchParentSizeCompat()) {
                        drawRect(Brush.horizontalGradient(listOf(Color.White, pure)))
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(sat * size.width, (1f - value) * size.height), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                    }
                }
                Slider(
                    value = hue, onValueChange = { hue = it; hex = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))).toHex() },
                    valueRange = 0f..359f,
                    colors = SliderDefaults.colors(thumbColor = current, activeTrackColor = current),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(current).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { t -> hex = t; parseHex(t)?.let { c -> val h = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), h); hue = h[0]; sat = h[1]; value = h[2] } },
                        label = { Text(stringResource(R.string.hex_code)) },
                        singleLine = true,
                        isError = parseHex(hex) == null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(current); onDismiss() }) { Text(stringResource(R.string.ok)) } },
        dismissButton = {
            Row {
                if (allowNone) TextButton(onClick = { onPick(null); onDismiss() }) { Text(stringResource(R.string.colour_same_as_main)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().height(150.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(colors: List<Color>, current: Color, onPick: (Color) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { c ->
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(c)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) { if (c.toArgb() == current.toArgb()) Icon(Icons.Filled.Check, null, tint = contentOn(c), modifier = Modifier.size(18.dp)) }
        }
    }
}

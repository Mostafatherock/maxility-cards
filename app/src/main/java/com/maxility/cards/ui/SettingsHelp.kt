package com.maxility.cards.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A section title with a (?) that explains the section, optionally with a short animation (no text in it). */
@Composable
fun SettingsSectionTitle(title: String, help: String?, animation: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(title, Modifier.weight(1f, fill = false))
        if (help != null) InfoButton(title, help, Modifier.padding(top = 10.dp), illustration = animation)
    }
}

/** True when the phone's "Remove animations" is on: show a still picture instead. */
@Composable
fun reduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

@Composable
private fun loop(durationMs: Int, reverse: Boolean = false): Float {
    if (reduceMotion()) return 0.6f
    val t = rememberInfiniteTransition(label = "help")
    val v by t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(durationMs, easing = LinearEasing), if (reverse) RepeatMode.Reverse else RepeatMode.Restart),
        label = "help",
    )
    return v
}

/** Scanning: a card slides into the frame, then the frame flashes green (read). */
@Composable
fun ScanAnimation() {
    val p = loop(2400)
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val fw = size.width * 0.55f; val fh = fw / 1.75f
        val fx = (size.width - fw) / 2; val fy = (size.height - fh) / 2
        val slide = (p / 0.5f).coerceAtMost(1f)
        val cardX = fx + (1f - slide) * size.width * 0.5f
        drawRoundRect(surface, Offset(cardX, fy), Size(fw, fh), CornerRadius(8.dp.toPx()))
        for (i in 0..2) drawRoundRect(primary.copy(alpha = 0.35f), Offset(cardX + fw * 0.1f, fy + fh * (0.25f + i * 0.2f)), Size(fw * (0.6f - i * 0.12f), fh * 0.08f), CornerRadius(3f))
        val read = p > 0.6f
        drawRoundRect(if (read) Color(0xFF2E9E5B) else primary, Offset(fx, fy), Size(fw, fh), CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx()))
    }
}

/** Card list: one row switching between the card picture and the initials. */
@Composable
fun ListPictureAnimation() {
    val p = loop(3000)
    ListRowPreview(cardPhoto = p < 0.5f)
}

/** A sample list row with either a card-shaped picture or the initials (used as the live preview too). */
@Composable
fun ListRowPreview(cardPhoto: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cardPhoto) {
            Box(Modifier.width(88.dp).height(55.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFF2F0EA))) {
                Box(Modifier.padding(8.dp).size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                    Box(Modifier.width(48.dp).height(5.dp).background(Color(0xFF3C4250)))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(32.dp).height(4.dp).background(Color(0xFF9AA0AC)))
                }
            }
        } else {
            Box(Modifier.width(88.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Text("JR", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Jordan Rivers", fontWeight = FontWeight.SemiBold)
            Text("Northwind Logistics", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        }
    }
}

/** My card: the QR grows and shrinks, like the size setting. */
@Composable
fun QrAnimation() {
    val p = loop(1800, reverse = true)
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val side = size.height * (0.45f + 0.5f * p)
        val x = (size.width - side) / 2; val y = (size.height - side) / 2
        drawRect(Color.White, Offset(x, y), Size(side, side))
        val cell = side / 9
        val pattern = listOf("111101111", "101000101", "111011111", "000110000", "110101011", "000011010", "111100110", "101011001", "111010111")
        pattern.forEachIndexed { r, row -> row.forEachIndexed { c, ch -> if (ch == '1') drawRect(ink, Offset(x + c * cell, y + r * cell), Size(cell, cell)) } }
    }
}

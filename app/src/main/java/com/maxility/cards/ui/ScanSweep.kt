package com.maxility.cards.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * How long reads take on this phone (from the shutter press to the reply). The scan line uses the average
 * of the last few reads, so its pace follows the real reading time.
 */
internal object ReadTiming {
    /** The line never finishes sooner than this, so a fast read is still visible. */
    const val MIN_MS = 2000L
    private const val DEFAULT_MS = 5000L
    private const val MAX_MS = 20000L
    private const val KEEP = 5
    private const val KEY = "read_times"

    fun target(context: Context): Long {
        val times = load(context)
        return if (times.isEmpty()) DEFAULT_MS else times.average().toLong().coerceIn(MIN_MS, MAX_MS)
    }

    fun record(context: Context, ms: Long) {
        val times = (load(context) + ms.coerceIn(0L, MAX_MS)).takeLast(KEEP)
        runCatching { prefs(context).edit().putString(KEY, times.joinToString(",")).apply() }
    }

    private fun load(context: Context): List<Long> = runCatching {
        prefs(context).getString(KEY, "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }
    }.getOrDefault(emptyList())

    private fun prefs(context: Context) = context.getSharedPreferences("scan_timing", Context.MODE_PRIVATE)
}

/**
 * The scan line's position while a card is read: 0 at the top of the card, 1 at the bottom. It moves down
 * once, never back. It takes the pace of recent reads (at least [ReadTiming.MIN_MS]). If the reply comes
 * early, the line finishes at its minimum time; if it comes late, the line waits at the bottom until the
 * reply arrives. Returns null when the line is hidden.
 */
@Composable
internal fun rememberScanSweep(sweeping: Boolean): Float? {
    val context = LocalContext.current
    val still = reduceMotion()
    val anim = remember { Animatable(0f) }
    val startMs = remember { mutableLongStateOf(0L) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(sweeping) {
        if (sweeping) {
            visible = true
            startMs.longValue = SystemClock.elapsedRealtime()
            anim.snapTo(0f)
            // "Remove animations" is on: the line stays in the middle instead of moving.
            if (still) { anim.snapTo(0.5f); return@LaunchedEffect }
            anim.animateTo(1f, tween(ReadTiming.target(context).toInt(), easing = LinearEasing))
        } else if (visible) {
            val elapsed = SystemClock.elapsedRealtime() - startMs.longValue
            ReadTiming.record(context, elapsed)
            // The reply is here: finish the rest of the pass, but not before the minimum time.
            if (!still && anim.value < 1f) {
                val restMs = (ReadTiming.MIN_MS - elapsed).coerceAtLeast(250L)
                anim.animateTo(1f, tween(restMs.toInt(), easing = LinearEasing))
            }
            visible = false
        }
    }
    return if (visible) anim.value else null
}

/** The blue line with a soft band above it, drawn at [progress] (0 = top, 1 = bottom) of its own area. */
@Composable
internal fun CardSweepLine(progress: Float, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxSize()) {
        val y = size.height * progress.coerceIn(0f, 1f)
        val band = minOf(60.dp.toPx(), y)
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.35f)), startY = y - band, endY = y),
            topLeft = Offset(0f, y - band),
            size = Size(size.width, band),
        )
        drawLine(accent, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
    }
}

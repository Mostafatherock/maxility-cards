package com.maxility.cards.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Watches the camera preview and the phone's movement so the photo is taken when it will read well:
 * - [still]: the phone hasn't moved for a moment (accelerometer);
 * - [sharp]: the middle of the preview is as sharp as it has recently been (no blur from moving or focusing);
 * - [glare]: a patch of the card is blown out white (a reflection), so text there can't be read.
 * Nothing is saved or sent; it only steers when the shutter fires and what the frame shows.
 */
class ShotQuality(context: Context) : SensorEventListener {
    var still by mutableStateOf(false)
        private set
    var sharp by mutableStateOf(false)
        private set
    var glare by mutableStateOf(false)
        private set

    /** Sharp and still: the frame turns the app colour. */
    val ready: Boolean get() = still && sharp

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val last = FloatArray(3)
    private var hasLast = false
    private var lastMoveAt = SystemClock.elapsedRealtime()
    private var peak = 0.0
    private var glareFrames = 0

    /** No accelerometer: count the phone as still (sharpness alone decides). */
    private val hasMotionSensor = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null

    fun start() {
        val s = sensors ?: return
        val acc = s.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (acc == null) { still = true; return }
        hasLast = false
        lastMoveAt = SystemClock.elapsedRealtime()
        s.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        sensors?.unregisterListener(this)
        still = !hasMotionSensor
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        if (hasLast) {
            val d = sqrt(sq(v[0] - last[0]) + sq(v[1] - last[1]) + sq(v[2] - last[2]))
            val now = SystemClock.elapsedRealtime()
            if (d > MOVE_THRESHOLD) lastMoveAt = now
            val isStill = now - lastMoveAt > STILL_MS
            if (isStill != still) still = isStill
        }
        v.copyInto(last, endIndex = 3)
        hasLast = true
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    /** Measures one preview frame (the brightness plane only; the middle of the picture, where the card is). */
    fun analyze(image: ImageProxy) {
        val plane = image.planes.firstOrNull() ?: return
        val buf = plane.buffer
        val rowStride = plane.rowStride
        val pixStride = plane.pixelStride
        val w = image.width
        val h = image.height
        // Middle area, every 2nd pixel: fast enough for every frame.
        val x0 = w / 4; val x1 = w * 3 / 4
        val y0 = h / 4; val y1 = h * 3 / 4
        val step = 2
        var sum = 0.0; var sumSq = 0.0; var n = 0
        var bright = 0; var total = 0
        fun px(x: Int, y: Int): Int = buf.get(y * rowStride + x * pixStride).toInt() and 0xFF
        var y = y0 + step
        while (y < y1 - step) {
            var x = x0 + step
            while (x < x1 - step) {
                val c = px(x, y)
                val lap = 4 * c - px(x - step, y) - px(x + step, y) - px(x, y - step) - px(x, y + step)
                sum += lap; sumSq += lap.toDouble() * lap; n++
                if (c >= 250) bright++
                total++
                x += step
            }
            y += step
        }
        if (n == 0) return
        val mean = sum / n
        val variance = sumSq / n - mean * mean
        // Sharp = close to the best seen lately (the peak slowly fades, so a new card or new light resets it).
        peak = maxOf(variance, peak * 0.97)
        val isSharp = variance > MIN_DETAIL && variance >= peak * 0.7
        if (isSharp != sharp) sharp = isSharp
        // Glare: more than 1.5 % of the middle blown out, on a few frames in a row.
        glareFrames = if (bright > total * 0.015) (glareFrames + 1).coerceAtMost(10) else (glareFrames - 1).coerceAtLeast(0)
        val isGlare = if (glare) glareFrames > 2 else glareFrames >= 6
        if (isGlare != glare) glare = isGlare
    }

    /** Waits until the phone is still and the picture sharp, at most [timeoutMs]. True when it got there. */
    suspend fun awaitReady(timeoutMs: Long = 1500): Boolean =
        withTimeoutOrNull(timeoutMs) { snapshotFlow { ready }.first { it } } ?: false

    private fun sq(f: Float) = f * f

    private companion object {
        const val MOVE_THRESHOLD = 0.35f   // m/s² change between readings
        const val STILL_MS = 350L
        const val MIN_DETAIL = 25.0
    }
}

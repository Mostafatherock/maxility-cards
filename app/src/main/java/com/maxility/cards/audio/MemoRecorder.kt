package com.maxility.cards.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/** Records a voice memo to an .m4a file. */
class MemoRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    var file: File? = null
        private set

    fun start(dir: File): File {
        stop()
        dir.mkdirs()
        val out = File(dir, "memo_${System.currentTimeMillis()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioChannels(1)
        r.setAudioSamplingRate(44_100)
        r.setAudioEncodingBitRate(64_000)
        r.setOutputFile(out.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        file = out
        return out
    }

    /** Stops recording; returns the file if something was recorded. */
    fun stop(): File? {
        val r = recorder ?: return null
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        if (!ok) { file?.delete(); file = null }
        return file
    }

    val isRecording get() = recorder != null
}

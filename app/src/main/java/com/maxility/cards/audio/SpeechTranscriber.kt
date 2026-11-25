package com.maxility.cards.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.maxility.cards.R

/**
 * Continuous dictation built on Android's speech recognizer. Android stops listening after a
 * pause, so we restart automatically until [stop] is called, appending each finished sentence.
 * Must be used from the main thread.
 */
class SpeechTranscriber(
    private val context: Context,
    private val onText: (committed: String, partial: String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private val committed = StringBuilder()

    val isAvailable get() = SpeechRecognizer.isRecognitionAvailable(context)

    private var languageTag: String? = null

    fun start(existingText: String, language: String? = null) {
        languageTag = language
        if (!isAvailable) { onError(context.getString(R.string.speech_unavailable)); return }
        committed.clear().append(existingText.trim())
        active = true
        onListeningChanged(true)
        listen()
    }

    fun stop() {
        active = false
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        onListeningChanged(false)
    }

    private fun listen() {
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onText(committed.toString(), partial)
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    if (committed.isNotEmpty()) committed.append(' ')
                    committed.append(text.trim().replaceFirstChar { it.uppercase() })
                    if (!committed.endsWith(".") && !committed.endsWith("?") && !committed.endsWith("!")) committed.append('.')
                }
                onText(committed.toString(), "")
                if (active) listen()
            }

            override fun onError(error: Int) {
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (active) listen()
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (active) listen()
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { onError(context.getString(R.string.mic_needed)); stop() }
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                        onError(context.getString(R.string.speech_needs_network)); stop()
                    }
                    else -> if (active) listen()
                }
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            languageTag?.let {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, it)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, it)
            }
            // Android 13+: ask for punctuation and capitalisation, like dictation in chat apps.
            if (Build.VERSION.SDK_INT >= 33) {
                putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
            }
        }
        r.startListening(intent)
    }
}

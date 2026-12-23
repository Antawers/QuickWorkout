package com.boycovd.quickworkout.feature.workout

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Continuous hands-free listening while [active] is true (an exercise set is running).
 * Uses the system speech recognizer with quick restarts between phrases.
 * Requires RECORD_AUDIO; callers are responsible for the permission check.
 * Can be paused during rest phases and resumed during work phases.
 */
@Composable
internal fun rememberWorkoutHandsFreeVoice(
    active: Boolean,
    onSpoken: (String) -> Unit,
    paused: Boolean = false,
) {
    val context = LocalContext.current
    val latestOnSpoken by rememberUpdatedState(onSpoken)
    DisposableEffect(active, paused, context) {
        if (!active) {
            onDispose { }
        } else if (paused) {
            // Just ensure it's paused, don't start
            onDispose { }
        } else {
            val controller = HandsFreeSpeechController(context.applicationContext) { text ->
                latestOnSpoken(text)
            }
            controller.start()
            onDispose { controller.stop() }
        }
    }
}

/**
 * Controls the hands-free speech recognition loop.
 * Can be explicitly paused and resumed.
 */
private class HandsFreeSpeechController(
    private val context: Context,
    private val onSpoken: (String) -> Unit,
) : RecognitionListener {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var stopped = false
    private var idleRetries = 0
    private var currentSpeech: SpeechRecognizer? = null
    private var isListening = false

    override fun onReadyForSpeech(params: Bundle?) = Unit

    override fun onBeginningOfSpeech() = Unit

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() = Unit

    override fun onRmsChanged(rmsdB: Float) = Unit

    override fun onPartialResults(partialResults: Bundle?) = Unit

    override fun onResults(results: Bundle?) {
        if (stopped || recognizer !== currentSpeech) return
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
        idleRetries = 0
        if (!text.isNullOrBlank()) onSpoken(text)
    }

    override fun onError(error: Int) {
        if (stopped || recognizer !== currentSpeech) return
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                idleRetries = (idleRetries + 1).coerceAtMost(6)
                schedule(80L * idleRetries)
            }

            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> schedule(400)
            SpeechRecognizer.ERROR_CLIENT,
            SpeechRecognizer.ERROR_AUDIO -> schedule(350)

            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> schedule(900)

            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> stop()
            else -> schedule(700)
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    fun start() {
        stopped = false
        isListening = true
        schedule(120)
    }

    fun pause() {
        stopped = true
        isListening = false
        handler.removeCallbacksAndMessages(null)
        release()
    }

    fun resume() {
        if (isListening) return
        stopped = false
        isListening = true
        schedule(120)
    }

    fun stop() {
        stopped = true
        isListening = false
        handler.removeCallbacksAndMessages(null)
        release()
    }

    private fun schedule(delayMs: Long) {
        if (stopped || !isListening) return
        release()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (isListening && !stopped) startListening() }, delayMs.coerceAtLeast(50L))
    }

    private fun release() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            current.cancel()
            current.destroy()
        }
        currentSpeech = null
    }

    private fun startListening() {
        if (stopped || !isListening) return
        release()
        val speech = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (speech == null) {
            schedule(1000)
            return
        }
        currentSpeech = speech
        recognizer = speech
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onResults(results: Bundle?) {
                if (stopped || recognizer !== currentSpeech) return
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                idleRetries = 0
                if (!text.isNullOrBlank()) onSpoken(text)
                schedule(150)
            }

            override fun onError(error: Int) {
                if (stopped || recognizer !== currentSpeech) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        idleRetries = (idleRetries + 1).coerceAtMost(6)
                        schedule(80L * idleRetries)
                    }

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> schedule(400)
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_AUDIO -> schedule(350)

                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> schedule(900)

                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> stop()
                    else -> schedule(700)
                }
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { speech.startListening(intent) }.onFailure {
            if (recognizer === currentSpeech) schedule(700)
        }
    }
}
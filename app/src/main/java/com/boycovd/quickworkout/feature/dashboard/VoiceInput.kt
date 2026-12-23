package com.boycovd.quickworkout.feature.dashboard

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.boycovd.quickworkout.core.domain.VoiceNumberParser

data class VoiceResult(
    val text: String,
    val number: Int?,
)

data class VoiceInput(
    val available: Boolean,
    val launch: () -> Unit,
)

/**
 * Uses the system speech recognizer. No RECORD_AUDIO permission is needed because
 * the recognizer handles the microphone itself.
 */
@Composable
fun rememberVoiceInput(onResult: (VoiceResult) -> Unit): VoiceInput {
    val context = LocalContext.current
    val available = remember(context) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .resolveActivity(context.packageManager) != null
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            onResult(VoiceResult(spoken, VoiceNumberParser.parse(spoken)))
        } else {
            onResult(VoiceResult("", null))
        }
    }
    return VoiceInput(available = available, launch = {
        if (!available) return@VoiceInput
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите упражнение и число")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        launcher.launch(intent)
    })
}

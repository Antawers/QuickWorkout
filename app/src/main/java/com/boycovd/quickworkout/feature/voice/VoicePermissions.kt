package com.boycovd.quickworkout.feature.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

object VoicePermissions {
    fun required(): List<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun microphoneGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun recognizerAvailable(context: Context): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context) &&
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .resolveActivity(context.packageManager) != null

    fun canRunHandsFree(context: Context): Boolean =
        microphoneGranted(context) && recognizerAvailable(context)

    fun start(context: Context) {
        val intent = Intent(context, VoiceListenerService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, VoiceListenerService::class.java))
    }
}

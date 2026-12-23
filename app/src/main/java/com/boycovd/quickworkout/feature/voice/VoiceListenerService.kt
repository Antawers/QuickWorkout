package com.boycovd.quickworkout.feature.voice

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.boycovd.quickworkout.MainActivity
import com.boycovd.quickworkout.core.domain.VoiceInputParser
import com.boycovd.quickworkout.core.domain.VoiceNumberParser
import com.boycovd.quickworkout.core.domain.VoiceWords
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.VoiceFeedback
import com.boycovd.quickworkout.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight opt-in hands-free listener.
 *
 * Waits for the trigger word ("Запиши"), then recognizes one phrase and saves it
 * through VoiceCommandCoordinator. Audio is processed only by the system speech
 * recognizer; nothing is sent by the app over the network.
 */
class VoiceListenerService : Service() {
    private val container: AppContainer get() = (application as com.boycovd.quickworkout.QuickWorkoutApp).container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var settings: AppSettings = AppSettings()
    private var state = State.TRIGGER
    private var stopped = false
    private var idleRestarts = 0
    private var phraseBuffer = ""

    private enum class State { TRIGGER, PHRASE }

    override fun onCreate() {
        super.onCreate()
        if (!VoicePermissions.microphoneGranted(this)) {
            stopSelf()
            return
        }
        ensureChannel()
        startForeground(ONGOING_ID, ongoingNotification())
        scope.launch {
            container.settingsRepository.observe().collect { value ->
                settings = value
                updateOngoingNotification()
                if (!value.handsFreeVoice || !VoicePermissions.microphoneGranted(this@VoiceListenerService)) {
                    stopSelf()
                }
            }
        }
        restart(0)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            scope.launch { container.settingsRepository.update { it.copy(handsFreeVoice = false) } }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopped = true
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        releaseRecognizer()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun restart(delayMs: Long) {
        if (stopped) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ startRecognition() }, delayMs)
    }

    private fun releaseRecognizer() {
        recognizer?.let {
            runCatching { it.cancel() }
            it.destroy()
        }
        recognizer = null
    }

    private fun startRecognition() {
        if (stopped || !VoicePermissions.microphoneGranted(this)) {
            stopSelf()
            return
        }
        releaseRecognizer()
        val speech = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = speech
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partial: Bundle?) = Unit
            override fun onResults(results: Bundle?) {
                val text = readResults(results)
                if (text == null || !handleText(text)) restart(200)
            }
            override fun onError(error: Int) {
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        if (state == State.PHRASE && settings.handsFreeVoice) {
                            notifyResult(VoiceFeedback("Не распознал фразу", isError = true))
                        }
                        state = State.TRIGGER
                        phraseBuffer = ""
                        idleRestarts = (idleRestarts + 1).coerceAtMost(8)
                        restart(250L * idleRestarts)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> restart(600)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        notifyResult(VoiceFeedback("Нет доступа к микрофону", isError = true))
                        scope.launch { container.settingsRepository.update { it.copy(handsFreeVoice = false) } }
                        stopSelf()
                    }
                    else -> {
                        if (settings.handsFreeVoice) {
                            notifyResult(VoiceFeedback("Голосовой ввод остановлен", isError = true))
                            scope.launch { container.settingsRepository.update { it.copy(handsFreeVoice = false) } }
                        }
                        stopSelf()
                    }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { speech.startListening(intent) }.onFailure {
            notifyResult(VoiceFeedback("Не удалось включить микрофон", isError = true))
            scope.launch { container.settingsRepository.update { it.copy(handsFreeVoice = false) } }
            stopSelf()
        }
    }

    /** Returns true when the phrase was committed or a follow-up listening session was launched. */
    private fun handleText(spoken: String): Boolean {
        val text = VoiceWords.normalize(spoken)
        if (text.isBlank()) return false

        if (state == State.TRIGGER) {
            if (!VoiceInputParser.hasTrigger(text, settings.voiceTrigger)) return false
            idleRestarts = 0
            val afterTrigger = VoiceInputParser.stripTrigger(text, settings.voiceTrigger)
            return if (VoiceNumberParser.parse(afterTrigger) != null) {
                commit(text)
                true
            } else {
                phraseBuffer = afterTrigger
                state = State.PHRASE
                restart(250)
                true
            }
        }

        val combined = listOf(phraseBuffer, text).filter { it.isNotBlank() }.joinToString(" ")
        commit(combined)
        return true
    }

    private fun commit(spoken: String) {
        state = State.TRIGGER
        phraseBuffer = ""
        releaseRecognizer()
        scope.launch {
            val feedback = runCatching { container.voiceCoordinator.process(spoken) }
                .getOrDefault(VoiceFeedback("Ошибка распознавания", isError = true))
            if (!isAppForeground()) notifyResult(feedback)
        }
        restart(350)
    }

    private fun readResults(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_STATUS,
                "Голосовой ввод",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Слушает слово-триггер для быстрой записи подходов"
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RESULT,
                "Результат голосовой команды",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { setShowBadge(false) },
        )
    }

    private fun ongoingNotification(): Notification {
        val title = "Слушаю «${settings.voiceTrigger.ifBlank { "запиши" }}»"
        val text = "Упражнение, число — после паузы"
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getBroadcast(
            this, 1, Intent(this, StopReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_STATUS)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Выключить", stop)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateOngoingNotification() {
        runCatching { getSystemService(NotificationManager::class.java).notify(ONGOING_ID, ongoingNotification()) }
    }

    private fun notifyResult(feedback: VoiceFeedback) {
        val notification = NotificationCompat.Builder(this, CHANNEL_RESULT)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Голосовой ввод")
            .setContentText(feedback.message)
            .setAutoCancel(true)
            .build()
        runCatching { getSystemService(NotificationManager::class.java).notify(RESULT_ID, notification) }
    }

    private fun isAppForeground(): Boolean {
        val processes = getSystemService(ActivityManager::class.java).runningAppProcesses ?: return false
        return processes.any {
            it.processName == packageName &&
                it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
    }

    class StopReceiver : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_STOP) {
                context.stopService(Intent(context, VoiceListenerService::class.java))
            }
        }
    }

    private companion object {
        const val ACTION_STOP = "com.boycovd.quickworkout.VOICE_STOP"
        const val CHANNEL_STATUS = "voice_status"
        const val CHANNEL_RESULT = "voice_result"
        const val ONGOING_ID = 9101
        const val RESULT_ID = 9102
    }
}

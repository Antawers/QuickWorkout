package com.boycovd.quickworkout.feature.workout

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.boycovd.quickworkout.core.model.WorkoutCue

/**
 * Plays short tones and vibration patterns for workout cues.
 * Both channels are controlled by their own settings switches.
 */
class WorkoutCuePlayer(context: Context) {
    private val appContext = context.applicationContext
    private val vibrator: Vibrator? = resolveVibrator(appContext)
    private var tones: ToneGenerator? = null

    fun play(cue: WorkoutCue, sound: Boolean, vibration: Boolean) {
        if (sound) playTone(cue)
        if (vibration) vibrate(cue)
    }

    private fun playTone(cue: WorkoutCue) {
        runCatching {
            val generator = tones ?: ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME).also { tones = it }
            when (cue) {
                WorkoutCue.TIMED_TICK -> generator.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
                WorkoutCue.REST_DONE -> generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
            }
        }
    }

    private fun vibrate(cue: WorkoutCue) {
        runCatching {
            val device = vibrator ?: return
            if (!device.hasVibrator()) return
            val duration = when (cue) {
                WorkoutCue.TIMED_TICK -> 35L
                WorkoutCue.REST_DONE -> 160L
            }
            val amplitude = when (cue) {
                WorkoutCue.TIMED_TICK -> 140
                WorkoutCue.REST_DONE -> 220
            }
            device.vibrate(VibrationEffect.createOneShot(duration, amplitude))
        }
    }

    fun release() {
        runCatching { tones?.release() }
        tones = null
    }

    private companion object {
        const val VOLUME = 80

        fun resolveVibrator(context: Context): Vibrator? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
    }
}

package com.boycovd.quickworkout.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf

interface Haptics {
    fun tap()
    fun toggle()
}

object NoopHaptics : Haptics {
    override fun tap() = Unit
    override fun toggle() = Unit
}

class AndroidHaptics(
    context: Context,
    private val enabled: Boolean,
) : Haptics {
    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)

    override fun tap() {
        if (!enabled) return
        vibrate { vibrator ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(22L, 180))
            }
        }
    }

    override fun toggle() {
        if (!enabled) return
        vibrate { vibrator ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(12L, 140))
            }
        }
    }

    private inline fun vibrate(block: (Vibrator) -> Unit) {
        runCatching {
            val vibrator = vibrator ?: return
            if (vibrator.hasVibrator()) block(vibrator)
        }
    }

    private companion object {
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

val LocalHaptics = staticCompositionLocalOf<Haptics> { NoopHaptics }

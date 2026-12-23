package com.boycovd.quickworkout.ui.util

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

fun tap(context: Context, enabled: Boolean) {
    if (!enabled) return
    runCatching {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(18, 120))
    }
}

package com.nova.q20iglass.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Small, failure-tolerant haptic helper gated by the Haptic Feedback setting. */
class Haptics(context: Context) {
    private val vibrator: Vibrator? = runCatching {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tick(enabled: Boolean) = vibrate(enabled, VibrationEffect.EFFECT_TICK)

    fun click(enabled: Boolean) = vibrate(enabled, VibrationEffect.EFFECT_CLICK)

    fun heavy(enabled: Boolean) = vibrate(enabled, VibrationEffect.EFFECT_HEAVY_CLICK)

    private fun vibrate(enabled: Boolean, effect: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        runCatching {
            if (v.hasVibrator()) {
                v.vibrate(VibrationEffect.createPredefined(effect))
            }
        }.onFailure {
            runCatching { v.vibrate(VibrationEffect.createOneShot(12L, 90)) }
        }
    }
}

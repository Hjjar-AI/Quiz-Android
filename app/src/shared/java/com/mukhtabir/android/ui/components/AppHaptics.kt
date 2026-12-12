package com.mukhtabir.android.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View

/** User-initiated feedback only; callers own the app preference and foreground gate. */
@Suppress("DEPRECATION")
fun performAppHaptic(view: View, confirmed: Boolean = false) {
    if (!view.isHapticFeedbackEnabled) return
    val context = view.context
    try {
        if (Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
        if (context.checkSelfPermission(Manifest.permission.VIBRATE) == PackageManager.PERMISSION_GRANTED) {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            }
            if (vibrator?.hasVibrator() == true) {
                val duration = if (confirmed) 45L else 30L
                if (Build.VERSION.SDK_INT >= 26) {
                    val effect = if (Build.VERSION.SDK_INT >= 29) {
                        VibrationEffect.createPredefined(if (confirmed) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK)
                    } else {
                        VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE)
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
                    } else {
                        vibrator.vibrate(effect, touchAudioAttributes)
                    }
                } else {
                    vibrator.vibrate(duration, touchAudioAttributes)
                }
                return
            }
        }
    } catch (_: SecurityException) {
        // Let the view apply system policy if direct access is restricted.
    }
    val feedback = if (!confirmed) HapticFeedbackConstants.CLOCK_TICK
        else if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.LONG_PRESS
    view.performHapticFeedback(feedback)
}

private val touchAudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
    .build()

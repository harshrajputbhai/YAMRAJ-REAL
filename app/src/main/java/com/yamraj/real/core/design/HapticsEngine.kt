package com.yamraj.real.core.design

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticStrength(val label: String) {
    OFF("Off"),
    LIGHT("Light"),
    CRISP("Crisp"),
    STRONG("Strong")
}

object HapticsEngine {
    private fun vibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun tick(context: Context, strength: HapticStrength) {
        if (strength == HapticStrength.OFF) return
        val v = vibrator(context) ?: return
        if (!v.hasVibrator()) return
        runCatching {
            val scale = when (strength) {
                HapticStrength.LIGHT -> 0.45f
                HapticStrength.CRISP -> 0.78f
                HapticStrength.STRONG -> 1.0f
                HapticStrength.OFF -> return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale)
                    .compose()
                v.vibrate(effect)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                v.vibrate(VibrationEffect.createOneShot(12L, (scale * 255).toInt().coerceIn(40, 255)))
            }
        }
    }

    fun click(context: Context, strength: HapticStrength) {
        if (strength == HapticStrength.OFF) return
        val v = vibrator(context) ?: return
        if (!v.hasVibrator()) return
        runCatching {
            val scale = when (strength) {
                HapticStrength.LIGHT -> 0.55f
                HapticStrength.CRISP -> 0.85f
                HapticStrength.STRONG -> 1.0f
                HapticStrength.OFF -> return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale)
                    .compose()
                v.vibrate(effect)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                v.vibrate(VibrationEffect.createOneShot(18L, (scale * 255).toInt().coerceIn(60, 255)))
            }
        }
    }

    fun thud(context: Context, strength: HapticStrength) {
        if (strength == HapticStrength.OFF) return
        val v = vibrator(context) ?: return
        if (!v.hasVibrator()) return
        runCatching {
            val scale = when (strength) {
                HapticStrength.LIGHT -> 0.6f
                HapticStrength.CRISP -> 0.9f
                HapticStrength.STRONG -> 1.0f
                HapticStrength.OFF -> return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scale)
                    .compose()
                v.vibrate(effect)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            } else {
                v.vibrate(VibrationEffect.createOneShot(28L, (scale * 255).toInt().coerceIn(80, 255)))
            }
        }
    }
}

package com.yamraj.real.core.design

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticKind {
    TICK,
    CLICK,
    HEAVY_CLICK,
    DOUBLE_CLICK,
    SUCCESS,
    WARNING,
    SLIDER_TICK
}

data class HapticMotorInfo(
    val hasVibrator: Boolean,
    val hasAmplitudeControl: Boolean,
    val supportsPrimitives: Boolean,
    val supportsPredefined: Boolean,
    val summary: String
)

class HapticsEngine(private val context: Context) {

    @Suppress("DEPRECATION")
    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private var lastSliderTickMs: Long = 0L

    fun describeMotor(): HapticMotorInfo {
        val vib = vibrator ?: return HapticMotorInfo(false, false, false, false, "No vibrator detected")
        val hasVib = runCatching { vib.hasVibrator() }.getOrDefault(false)
        if (!hasVib) return HapticMotorInfo(false, false, false, false, "No vibrator hardware")
        val hasAmp = runCatching { vib.hasAmplitudeControl() }.getOrDefault(false)
        val hasPredefined = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val hasPrimitives = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                vib.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            }.getOrDefault(false)
        } else false

        val label = when {
            hasPrimitives -> "Linear primitives + amplitude"
            hasPredefined && hasAmp -> "Predefined effects + amplitude"
            hasAmp -> "Amplitude control (API ${Build.VERSION.SDK_INT})"
            else -> "Standard pulse motor"
        }
        return HapticMotorInfo(hasVib, hasAmp, hasPrimitives, hasPredefined, label)
    }

    @SuppressLint("MissingPermission")
    fun play(kind: HapticKind, strength: HapticStrength) {
        if (strength == HapticStrength.OFF) return
        val vib = vibrator ?: return
        if (!runCatching { vib.hasVibrator() }.getOrDefault(false)) return

        if (kind == HapticKind.SLIDER_TICK) {
            val now = System.currentTimeMillis()
            if (now - lastSliderTickMs < 24L) return
            lastSliderTickMs = now
        }

        val scale = strength.scale.coerceIn(0.25f, 1.0f)
        val hasAmp = runCatching { vib.hasAmplitudeControl() }.getOrDefault(false)

        runCatching {
            val effect = buildEffect(vib, kind, scale, hasAmp)
            vib.vibrate(effect)
        }
    }

    private fun buildEffect(
        vib: Vibrator,
        kind: HapticKind,
        scale: Float,
        hasAmp: Boolean
    ): VibrationEffect {
        // API 30+: crisp Taptic-style hardware primitives when supported
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val compEffect = runCatching {
                when (kind) {
                    HapticKind.SLIDER_TICK, HapticKind.TICK -> {
                        if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (0.58f * scale).coerceIn(0.15f, 1f))
                                .compose()
                        } else null
                    }
                    HapticKind.CLICK -> {
                        if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.80f * scale).coerceIn(0.20f, 1f))
                                .compose()
                        } else null
                    }
                    HapticKind.HEAVY_CLICK -> {
                        if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)) {
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.95f * scale).coerceIn(0.30f, 1f))
                                .compose()
                        } else null
                    }
                    HapticKind.DOUBLE_CLICK -> {
                        if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.65f * scale).coerceIn(0.2f, 1f))
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.90f * scale).coerceIn(0.3f, 1f), 65)
                                .compose()
                        } else null
                    }
                    HapticKind.SUCCESS -> {
                        if (vib.areAllPrimitivesSupported(
                                VibrationEffect.Composition.PRIMITIVE_TICK,
                                VibrationEffect.Composition.PRIMITIVE_CLICK
                            )
                        ) {
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (0.55f * scale).coerceIn(0.2f, 1f))
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.95f * scale).coerceIn(0.3f, 1f), 55)
                                .compose()
                        } else null
                    }
                    HapticKind.WARNING -> {
                        if (vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)) {
                            VibrationEffect.startComposition()
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.85f * scale).coerceIn(0.3f, 1f))
                                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.65f * scale).coerceIn(0.2f, 1f), 90)
                                .compose()
                        } else null
                    }
                }
            }.getOrNull()
            if (compEffect != null) return compEffect
        }

        // API 29+: predefined platform effects
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return when (kind) {
                HapticKind.SLIDER_TICK, HapticKind.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                HapticKind.CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                HapticKind.HEAVY_CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                HapticKind.DOUBLE_CLICK, HapticKind.SUCCESS -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                HapticKind.WARNING -> VibrationEffect.createWaveform(longArrayOf(0, 22, 65, 28), -1)
            }
        }

        // API 26–28 fallback: crisp short pulses
        val amp = if (hasAmp) (255f * scale).toInt().coerceIn(45, 255) else VibrationEffect.DEFAULT_AMPLITUDE
        val softAmp = if (hasAmp) (140f * scale).toInt().coerceIn(30, 200) else VibrationEffect.DEFAULT_AMPLITUDE
        return when (kind) {
            HapticKind.SLIDER_TICK -> VibrationEffect.createOneShot(7L, softAmp)
            HapticKind.TICK -> VibrationEffect.createOneShot(10L, softAmp)
            HapticKind.CLICK -> VibrationEffect.createOneShot(15L, amp)
            HapticKind.HEAVY_CLICK -> VibrationEffect.createOneShot(26L, amp)
            HapticKind.DOUBLE_CLICK, HapticKind.SUCCESS -> VibrationEffect.createWaveform(
                longArrayOf(0, 12, 48, 20),
                if (hasAmp) intArrayOf(0, softAmp, 0, amp) else intArrayOf(0, -1, 0, -1),
                -1
            )
            HapticKind.WARNING -> VibrationEffect.createWaveform(
                longArrayOf(0, 24, 60, 28),
                if (hasAmp) intArrayOf(0, amp, 0, amp) else intArrayOf(0, -1, 0, -1),
                -1
            )
        }
    }
}

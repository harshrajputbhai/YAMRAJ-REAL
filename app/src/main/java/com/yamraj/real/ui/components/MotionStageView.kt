package com.yamraj.real.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HeroAnimPreset
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LottieJsonParser
import com.yamraj.real.core.design.LottieLoadResult
import com.yamraj.real.core.design.LottieRenderCache
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.drawLottieComposition
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.findLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
private fun rememberLoopProgressState(active: Boolean, durationMs: Int): State<Float> {
    val state = remember { mutableFloatStateOf(0.25f) }
    val safeDurNs = (durationMs.coerceAtLeast(300) * 1_000_000L).toDouble()
    androidx.compose.runtime.LaunchedEffect(active, durationMs) {
        if (!active) return@LaunchedEffect
        var startNs = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (startNs == 0L) startNs = now
                val elapsed = (now - startNs).toDouble()
                state.floatValue = ((elapsed % safeDurNs) / safeDurNs).toFloat()
            }
        }
    }
    return state
}

@Composable
fun MotionStageCard(
    preset: HeroAnimPreset,
    height: Dp = 112.dp,
    speed: Float = 1.0f,
    paused: Boolean = false,
    lottieFilePath: String = "",
    tiltX: Float = 0f,
    tiltY: Float = 0f,
    modifier: Modifier = Modifier,
    caption: String? = null,
    onClick: (() -> Unit)? = null
) {
    if (preset == HeroAnimPreset.NONE) return
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val lottieCache = remember { LottieRenderCache() }
    val wavePath1 = remember { Path() }
    val wavePath2 = remember { Path() }

    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(context) {
        val lc = context.findLifecycleOwner()?.lifecycle
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lc?.addObserver(obs)
        onDispose { lc?.removeObserver(obs) }
    }

    val lottieResult by produceState<LottieLoadResult?>(initialValue = null, preset, lottieFilePath) {
        if (preset != HeroAnimPreset.LOTTIE_ASSET || lottieFilePath.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) { LottieJsonParser.loadFromFile(lottieFilePath) }
    }

    val animateNow = isResumed && !paused && !config.motion.reduceMotion
    val lottieComp = (lottieResult as? LottieLoadResult.Ok)?.comp
    val baseDurationMs = if (lottieComp != null) {
        (lottieComp.durationMs / speed.coerceIn(0.25f, 2.5f)).toInt()
    } else {
        (6000f / speed.coerceIn(0.25f, 2.5f)).toInt()
    }
    // Read progressState.value ONLY inside Canvas DrawScope -> zero parent recompositions!
    val progressState = rememberLoopProgressState(animateNow, baseDurationMs)

    val accent = Color(config.accentColor)
    val secondary = Color(config.accentSecondary)
    val strokeTint = if (config.isDark) Color.White else Color(0xFF0F172A)
    val shape = RoundedCornerShape(config.cardRadiusDp.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .yamrajSurface(config, shape = shape, elevated = false, accentHighlight = true, enableAnimatedShimmer = true)
            .clip(shape)
            .clickable(enabled = onClick != null) {
                ctrl.haptic(HapticKind.TICK)
                ctrl.sound(SoundEvent.TICK)
                onClick?.invoke()
            }
    ) {
        if (preset == HeroAnimPreset.LOTTIE_ASSET && lottieComp != null) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val frame = lottieComp.inFrame + progressState.value * lottieComp.totalFrames
                drawLottieComposition(lottieComp, frame, lottieCache)
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val progress = progressState.value
                val phase = progress * (2.0 * PI).toFloat()
                val w = size.width
                val h = size.height
                val cx = w * 0.5f + tiltY * 22f
                val cy = h * 0.5f + tiltX * 14f
                val baseR = min(w, h) * 0.36f

                when (if (preset == HeroAnimPreset.LOTTIE_ASSET) HeroAnimPreset.LIQUID_ORB else preset) {
                    HeroAnimPreset.LIQUID_ORB -> {
                        val ox1 = cx + cos(phase) * (w * 0.18f)
                        val oy1 = cy + sin(phase * 1.2f) * (h * 0.16f)
                        val ox2 = cx - cos(phase * 0.9f) * (w * 0.22f)
                        val oy2 = cy + sin(phase) * (h * 0.18f)
                        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.72f), Color.Transparent), Offset(ox1, oy1), baseR * 1.9f), baseR * 1.9f, Offset(ox1, oy1))
                        drawCircle(Brush.radialGradient(listOf(secondary.copy(alpha = 0.64f), Color.Transparent), Offset(ox2, oy2), baseR * 1.75f), baseR * 1.75f, Offset(ox2, oy2))
                        drawCircle(strokeTint.copy(alpha = 0.28f), baseR * (0.72f + sin(phase * 2f) * 0.08f), Offset(cx, cy), style = Stroke(width = 1.6.dp.toPx()))
                    }
                    HeroAnimPreset.PULSE_RADAR -> {
                        for (i in 0..2) {
                            val frac = (progress + i / 3f) % 1f
                            val r = baseR * (0.25f + frac * 1.8f)
                            drawCircle(accent.copy(alpha = (1f - frac) * 0.60f), r, Offset(cx, cy), style = Stroke(1.8.dp.toPx()))
                        }
                        val sx = cx + cos(phase) * (baseR * 1.8f)
                        val sy = cy + sin(phase) * (baseR * 1.8f)
                        drawLine(Brush.linearGradient(listOf(accent, Color.Transparent), Offset(cx, cy), Offset(sx, sy)), Offset(cx, cy), Offset(sx, sy), 2.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(accent, 4.dp.toPx(), Offset(cx, cy))
                    }
                    HeroAnimPreset.NEURAL_GRID -> {
                        val cols = 7
                        val rows = 3
                        val pts = ArrayList<Offset>(cols * rows)
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val px = w * (0.10f + 0.80f * (c / (cols - 1).toFloat()))
                                val py = h * (0.24f + 0.52f * (r / (rows - 1).toFloat())) + sin(phase + c * 0.7f + r * 1.2f) * (h * 0.08f)
                                pts.add(Offset(px, py))
                            }
                        }
                        for (i in pts.indices) {
                            val p = pts[i]
                            if ((i + 1) % cols != 0) drawLine(accent.copy(alpha = 0.28f), p, pts[i + 1], 1.dp.toPx())
                            if (i + cols < pts.size) drawLine(secondary.copy(alpha = 0.24f), p, pts[i + cols], 1.dp.toPx())
                            val pulse = sin(phase * 1.4f + i * 0.55f) * 0.5f + 0.5f
                            drawCircle(if (i % 2 == 0) accent.copy(alpha = 0.40f + pulse * 0.60f) else secondary.copy(alpha = 0.40f + pulse * 0.60f), (2.2f + pulse * 2f).dp.toPx(), p)
                        }
                    }
                    HeroAnimPreset.ORBIT_RING -> {
                        drawCircle(accent.copy(alpha = 0.26f), baseR * 1.15f, Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
                        drawCircle(secondary.copy(alpha = 0.26f), baseR * 0.72f, Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
                        for (k in 0..2) {
                            val ang = phase + k * (2f * PI.toFloat() / 3f)
                            drawCircle(accent, 4.5.dp.toPx(), Offset(cx + cos(ang) * baseR * 1.15f, cy + sin(ang) * baseR * 1.15f))
                        }
                        drawCircle(secondary, 3.8.dp.toPx(), Offset(cx + cos(-phase * 1.6f) * baseR * 0.72f, cy + sin(-phase * 1.6f) * baseR * 0.72f))
                        drawCircle(strokeTint.copy(alpha = 0.88f), 3.dp.toPx(), Offset(cx, cy))
                    }
                    HeroAnimPreset.WAVEFORM -> {
                        wavePath1.reset()
                        wavePath2.reset()
                        val steps = 44
                        for (i in 0..steps) {
                            val frac = i / steps.toFloat()
                            val x = frac * w
                            val y1 = cy + sin(frac * 10f + phase * 1.4f) * (h * 0.22f) * sin(frac * PI.toFloat())
                            val y2 = cy + cos(frac * 8f - phase * 1.1f) * (h * 0.16f) * sin(frac * PI.toFloat())
                            if (i == 0) { wavePath1.moveTo(x, y1); wavePath2.moveTo(x, y2) }
                            else { wavePath1.lineTo(x, y1); wavePath2.lineTo(x, y2) }
                        }
                        drawPath(wavePath1, Brush.horizontalGradient(listOf(accent, secondary)), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(wavePath2, strokeTint.copy(alpha = 0.35f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
                    }
                    HeroAnimPreset.NONE, HeroAnimPreset.LOTTIE_ASSET -> Unit
                }
            }
        }

        val resolvedCaption = when {
            preset == HeroAnimPreset.LOTTIE_ASSET && lottieComp != null -> lottieComp.summary
            preset == HeroAnimPreset.LOTTIE_ASSET && lottieResult is LottieLoadResult.Error -> "Fallback Orb • ${(lottieResult as LottieLoadResult.Error).message}"
            else -> caption
        }
        if (!resolvedCaption.isNullOrBlank()) {
            Text(
                text = resolvedCaption,
                style = MaterialTheme.typography.labelSmall,
                color = Color(config.textSecondary),
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.findLifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun MotionStageCard(
    preset: HeroAnimPreset,
    height: Dp = 112.dp,
    speed: Float = 1.0f,
    paused: Boolean = false,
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

    val animateNow = isResumed && !paused && !config.motion.reduceMotion
    val phase = if (animateNow) {
        val inf = rememberInfiniteTransition(label = "motion_stage")
        val dur = (6000f / speed.coerceIn(0.25f, 2.5f)).toInt().coerceAtLeast(1800)
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(dur, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "motion_phase"
        )
        p
    } else 0.7f

    val accent = Color(config.accentColor)
    val secondary = Color(config.accentSecondary)
    val shape = RoundedCornerShape(config.cardRadiusDp.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .yamrajSurface(config, shape = shape, elevated = false, accentHighlight = true)
            .clip(shape)
            .clickable(enabled = onClick != null) {
                ctrl.haptic(HapticKind.TICK)
                ctrl.sound(SoundEvent.TICK)
                onClick?.invoke()
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f + tiltY * 22f
            val cy = h * 0.5f + tiltX * 14f
            val baseR = min(w, h) * 0.36f

            when (preset) {
                HeroAnimPreset.LIQUID_ORB -> {
                    val ox1 = cx + cos(phase) * (w * 0.18f)
                    val oy1 = cy + sin(phase * 1.2f) * (h * 0.16f)
                    val ox2 = cx - cos(phase * 0.9f) * (w * 0.22f)
                    val oy2 = cy + sin(phase) * (h * 0.18f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(ox1, oy1),
                            radius = baseR * 1.9f
                        ),
                        radius = baseR * 1.9f,
                        center = Offset(ox1, oy1)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.58f), Color.Transparent),
                            center = Offset(ox2, oy2),
                            radius = baseR * 1.75f
                        ),
                        radius = baseR * 1.75f,
                        center = Offset(ox2, oy2)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = baseR * (0.72f + sin(phase * 2f) * 0.08f),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                HeroAnimPreset.PULSE_RADAR -> {
                    for (i in 0..2) {
                        val frac = ((phase / (2f * PI.toFloat())) + i / 3f) % 1f
                        val r = baseR * (0.25f + frac * 1.8f)
                        drawCircle(
                            color = accent.copy(alpha = (1f - frac) * 0.55f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                    val sx = cx + cos(phase) * (baseR * 1.8f)
                    val sy = cy + sin(phase) * (baseR * 1.8f)
                    drawLine(
                        brush = Brush.linearGradient(listOf(accent, Color.Transparent), Offset(cx, cy), Offset(sx, sy)),
                        start = Offset(cx, cy),
                        end = Offset(sx, sy),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(accent, radius = 4.dp.toPx(), center = Offset(cx, cy))
                }

                HeroAnimPreset.NEURAL_GRID -> {
                    val cols = 7
                    val rows = 3
                    val pts = ArrayList<Offset>(cols * rows)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val px = w * (0.10f + 0.80f * (c / (cols - 1).toFloat()))
                            val wave = sin(phase + c * 0.7f + r * 1.2f) * (h * 0.08f)
                            val py = h * (0.24f + 0.52f * (r / (rows - 1).toFloat())) + wave
                            pts.add(Offset(px, py))
                        }
                    }
                    for (i in pts.indices) {
                        val p = pts[i]
                        if ((i + 1) % cols != 0) {
                            drawLine(accent.copy(alpha = 0.25f), p, pts[i + 1], strokeWidth = 1.dp.toPx())
                        }
                        if (i + cols < pts.size) {
                            drawLine(secondary.copy(alpha = 0.22f), p, pts[i + cols], strokeWidth = 1.dp.toPx())
                        }
                        val pulse = (sin(phase * 1.4f + i * 0.55f) * 0.5f + 0.5f)
                        drawCircle(
                            color = if (i % 2 == 0) accent.copy(alpha = 0.35f + pulse * 0.65f) else secondary.copy(alpha = 0.35f + pulse * 0.65f),
                            radius = (2.2f + pulse * 2.0f).dp.toPx(),
                            center = p
                        )
                    }
                }

                HeroAnimPreset.ORBIT_RING -> {
                    drawCircle(
                        color = accent.copy(alpha = 0.22f),
                        radius = baseR * 1.15f,
                        center = Offset(cx, cy),
                        style = Stroke(1.4.dp.toPx())
                    )
                    drawCircle(
                        color = secondary.copy(alpha = 0.22f),
                        radius = baseR * 0.72f,
                        center = Offset(cx, cy),
                        style = Stroke(1.4.dp.toPx())
                    )
                    for (k in 0..2) {
                        val ang = phase + k * (2f * PI.toFloat() / 3f)
                        val ox = cx + cos(ang) * baseR * 1.15f
                        val oy = cy + sin(ang) * baseR * 1.15f
                        drawCircle(accent, radius = 4.5.dp.toPx(), center = Offset(ox, oy))
                    }
                    val ix = cx + cos(-phase * 1.6f) * baseR * 0.72f
                    val iy = cy + sin(-phase * 1.6f) * baseR * 0.72f
                    drawCircle(secondary, radius = 3.8.dp.toPx(), center = Offset(ix, iy))
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 3.dp.toPx(), center = Offset(cx, cy))
                }

                HeroAnimPreset.WAVEFORM -> {
                    val path1 = Path()
                    val path2 = Path()
                    val steps = 44
                    for (i in 0..steps) {
                        val frac = i / steps.toFloat()
                        val x = frac * w
                        val y1 = cy + sin(frac * 10f + phase * 1.4f) * (h * 0.22f) * sin(frac * PI.toFloat())
                        val y2 = cy + cos(frac * 8f - phase * 1.1f) * (h * 0.16f) * sin(frac * PI.toFloat())
                        if (i == 0) {
                            path1.moveTo(x, y1)
                            path2.moveTo(x, y2)
                        } else {
                            path1.lineTo(x, y1)
                            path2.lineTo(x, y2)
                        }
                    }
                    drawPath(path1, brush = Brush.horizontalGradient(listOf(accent, secondary)), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(path2, color = Color.White.copy(alpha = 0.35f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
                }

                HeroAnimPreset.NONE -> Unit
            }
        }

        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = Color(config.textSecondary),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

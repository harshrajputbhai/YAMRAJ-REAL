package com.yamraj.real.ui.boot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Pure Compose Android -> iOS boot/unlock intro matching the clean
 * Bugdroid-lifts-lid + glowing Apple core drop-in + chest glow pulse.
 *
 * - compact = false (~1350ms): Full cold-start sequence on pure #000000.
 * - compact = true  (~650ms):  Short post-unlock core glow pulse + dissolve.
 * - reduceMotion = true:       Minimal 180ms fade-through.
 */
@Composable
fun AndroidToIosBootOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    reduceMotion: Boolean = false,
    tapToSkip: Boolean = true,
    androidColor: Color = Color(0xFF34E29A),
    coreColor: Color = Color.White
) {
    val latestFinish = rememberUpdatedState(onFinished)
    val startProgress = when {
        reduceMotion -> 0.84f
        compact -> 0.56f
        else -> 0f
    }
    val durationMs = when {
        reduceMotion -> 180f
        compact -> 1050f
        else -> 2200f
    }
    val progress = remember(compact, reduceMotion) {
        mutableFloatStateOf(startProgress)
    }

    LaunchedEffect(compact, reduceMotion) {
        var startNanos = -1L
        while (true) {
            val done = withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                val elapsedMs = (now - startNanos) / 1_000_000f
                val frac = (elapsedMs / durationMs).coerceIn(0f, 1f)
                progress.floatValue = startProgress + (1f - startProgress) * frac
                frac >= 1f
            }
            if (done) break
        }
        latestFinish.value()
    }

    val t = progress.floatValue
    val enterScale = when {
        compact || reduceMotion -> 1f
        t < 0.18f -> lerpF(0.76f, 1.0f, easeOutCubic(seg(t, 0.00f, 0.18f)))
        t > 0.84f -> lerpF(1.0f, 1.12f, easeInCubic(seg(t, 0.84f, 1.00f)))
        else -> 1f
    }
    val overlayAlpha = when {
        t < 0.12f && !compact && !reduceMotion -> easeOutCubic(seg(t, 0.00f, 0.12f))
        t > 0.84f -> 1f - easeInCubic(seg(t, 0.84f, 1.00f))
        else -> 1f
    }

    val skipModifier = if (tapToSkip) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { latestFinish.value() }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (t > 0.84f) 1f - easeInCubic(seg(t, 0.84f, 1.00f)) else 1f))
            .then(skipModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(164.dp)
                .graphicsLayer {
                    scaleX = enterScale
                    scaleY = enterScale
                    alpha = overlayAlpha
                }
        ) {
            val s = size.minDimension / 100f
            scale(scale = s, pivot = Offset.Zero) {
                drawAndroidWithCore(
                    t = t,
                    compact = compact,
                    androidColor = androidColor,
                    coreColor = coreColor
                )
            }
        }
    }
}

private fun DrawScope.drawAndroidWithCore(
    t: Float,
    compact: Boolean,
    androidColor: Color,
    coreColor: Color
) {
    val armAngleDeg = when {
        compact -> 0f
        t < 0.18f -> 0f
        t < 0.34f -> lerpF(0f, 112f, easeOutCubic(seg(t, 0.18f, 0.34f)))
        t < 0.48f -> 112f
        t < 0.60f -> lerpF(112f, 0f, easeInOutCubic(seg(t, 0.48f, 0.60f)))
        else -> 0f
    }
    val lidAngleDeg = when {
        compact -> 0f
        t < 0.20f -> 0f
        t < 0.36f -> lerpF(0f, 56f, easeOutCubic(seg(t, 0.20f, 0.36f)))
        t < 0.48f -> 56f
        t < 0.60f -> lerpF(56f, 0f, easeOutBackSoft(seg(t, 0.48f, 0.60f)))
        else -> 0f
    }

    val coreGlow = when {
        t < 0.22f -> 0f
        t < 0.56f -> 0.55f
        t < 0.72f -> lerpF(0.55f, 1.0f, easeOutCubic(seg(t, 0.56f, 0.72f)))
        else -> lerpF(1.0f, 0.72f, seg(t, 0.72f, 1.00f))
    }

    // Torso
    val bodyPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = 31f, top = 44f, right = 69f, bottom = 72.5f,
                topLeftCornerRadius = CornerRadius(1.5f),
                topRightCornerRadius = CornerRadius(1.5f),
                bottomLeftCornerRadius = CornerRadius(7f),
                bottomRightCornerRadius = CornerRadius(7f)
            )
        )
    }
    drawPath(bodyPath, color = androidColor)

    // Legs
    drawRoundRect(androidColor, Offset(37.5f, 70f), Size(7.2f, 14.5f), CornerRadius(3.6f))
    drawRoundRect(androidColor, Offset(55.3f, 70f), Size(7.2f, 14.5f), CornerRadius(3.6f))

    // Right arm (viewer's right, resting)
    drawRoundRect(androidColor, Offset(71.3f, 44.5f), Size(6.2f, 20.5f), CornerRadius(3.1f))

    // Left arm (raises to toss glowing Apple core)
    rotate(degrees = armAngleDeg, pivot = Offset(25.6f, 47.6f)) {
        drawRoundRect(androidColor, Offset(22.5f, 44.5f), Size(6.2f, 20.5f), CornerRadius(3.1f))
    }

    // Chest reactor glow once lid closes
    if (t >= 0.50f || compact) {
        val pulse = if (t >= 0.56f) coreGlow else easeOutCubic(seg(t, 0.50f, 0.56f)) * 0.5f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    coreColor.copy(alpha = 0.92f * pulse),
                    androidColor.copy(alpha = 0.55f * pulse),
                    Color.Transparent
                ),
                center = Offset(50f, 58f),
                radius = 28f * (0.78f + 0.32f * pulse)
            ),
            radius = 30f,
            center = Offset(50f, 58f)
        )
    }

    // Glowing Apple silhouette: arcs from raised left hand into torso cavity
    val appleVisible = compact || t >= 0.22f
    if (appleVisible) {
        val (ax, ay, aScale, aAlpha) = when {
            compact -> Quad(50f, 58f, 0.88f, 0.95f)
            t < 0.32f -> {
                val p = easeOutCubic(seg(t, 0.22f, 0.32f))
                Quad(16f, lerpF(38f, 29f, p), lerpF(0.45f, 0.80f, p), p)
            }
            t < 0.48f -> {
                val p = easeInOutCubic(seg(t, 0.32f, 0.48f))
                val arcX = lerpF(16f, 50f, p)
                val arcY = lerpF(29f, 57.5f, p) - 14f * kotlin.math.sin(p * Math.PI.toFloat())
                Quad(arcX, arcY, lerpF(0.80f, 0.78f, p), 1f)
            }
            t < 0.58f -> Quad(50f, 57.5f, 0.78f, lerpF(1f, 0.92f, seg(t, 0.48f, 0.58f)))
            else -> Quad(50f, 57.5f, lerpF(0.78f, 0.90f, easeOutCubic(seg(t, 0.58f, 0.76f))), 0.95f)
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(coreColor.copy(alpha = 0.55f * aAlpha), Color.Transparent),
                center = Offset(ax, ay),
                radius = 16f * aScale
            ),
            radius = 16f * aScale,
            center = Offset(ax, ay)
        )
        translate(left = ax, top = ay) {
            scale(scale = aScale, pivot = Offset.Zero) {
                drawPath(appleCorePath(), color = coreColor.copy(alpha = aAlpha))
            }
        }
    }

    // Hinged Android head dome (rotates around right neck corner (69, 41.5))
    rotate(degrees = lidAngleDeg, pivot = Offset(69f, 41.5f)) {
        drawLine(
            color = androidColor,
            start = Offset(41.0f, 26.6f),
            end = Offset(36.5f, 19.4f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = androidColor,
            start = Offset(59.0f, 26.6f),
            end = Offset(63.5f, 19.4f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        val headPath = Path().apply {
            arcTo(
                rect = Rect(left = 31f, top = 22f, right = 69f, bottom = 60f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            close()
        }
        drawPath(headPath, color = androidColor)
        drawCircle(color = Color.Black, radius = 2.1f, center = Offset(42.5f, 34.5f))
        drawCircle(color = Color.Black, radius = 2.1f, center = Offset(57.5f, 34.5f))
        drawArc(
            color = coreColor.copy(alpha = 0.24f),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(32f, 23f),
            size = Size(36f, 36f),
            style = Stroke(width = 0.8f, cap = StrokeCap.Round)
        )
    }
}

private fun appleCorePath(): Path = Path().apply {
    moveTo(0f, -4.6f)
    cubicTo(-2.0f, -6.2f, -5.6f, -6.0f, -7.2f, -3.2f)
    cubicTo(-9.0f, 0.2f, -8.2f, 5.2f, -5.6f, 8.2f)
    cubicTo(-4.0f, 9.8f, -2.0f, 9.4f, 0f, 8.4f)
    cubicTo(2.0f, 9.4f, 4.0f, 9.8f, 5.6f, 8.2f)
    cubicTo(8.0f, 5.5f, 9.0f, 1.8f, 7.8f, -1.6f)
    cubicTo(5.8f, -1.2f, 4.6f, -3.0f, 5.4f, -4.8f)
    cubicTo(3.8f, -6.2f, 1.6f, -6.0f, 0f, -4.6f)
    close()
    moveTo(0.4f, -5.8f)
    cubicTo(0.6f, -8.4f, 2.4f, -10.2f, 4.8f, -10.2f)
    cubicTo(4.6f, -7.8f, 2.8f, -6.0f, 0.4f, -5.8f)
    close()
}

private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

private fun seg(t: Float, start: Float, end: Float): Float =
    ((t - start) / (end - start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)

private fun lerpF(a: Float, b: Float, p: Float): Float = a + (b - a) * p

private fun easeOutCubic(x: Float): Float {
    val inv = 1f - x
    return 1f - inv * inv * inv
}

private fun easeInCubic(x: Float): Float = x * x * x

private fun easeInOutCubic(x: Float): Float =
    if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f) * (-2f * x + 2f) * (-2f * x + 2f) / 2f

private fun easeOutBackSoft(x: Float): Float {
    val c1 = 0.85f
    val c3 = c1 + 1f
    val m = x - 1f
    return 1f + c3 * m * m * m + c1 * m * m
}

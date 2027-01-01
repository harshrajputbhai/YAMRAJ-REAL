package com.yamraj.real.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

private val ModeEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
fun NeumorphicAuthShell(
    isDark: Boolean,
    accentColor: Color,
    title: String,
    subtitle: String,
    isError: Boolean = false,
    isLockedOut: Boolean = false,
    bottomClearance: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(if (entered) 1f else 0f, tween(300, easing = ModeEaseOut), label = "authAlpha")
    val scale by animateFloatAsState(if (entered) 1f else 1.03f, tween(340, easing = ModeEaseOut), label = "authScale")

    val bgTop = if (isDark) Color(0xFF191B22) else Color(0xFFF6F7FB)
    val bgBottom = if (isDark) Color(0xFF111216) else Color(0xFFEBECEF)
    val surface = if (isDark) Color(0xFF1B1D24) else Color(0xFFF2F3F7)
    val lightShadow = if (isDark) Color(0xFF2B2F3C) else Color(0xFFFFFFFF)
    val darkShadow = if (isDark) Color(0xFF08090C) else Color(0xFFC2C7D4)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val trackColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF111827).copy(alpha = 0.07f)

    val ringColor by animateColorAsState(
        if (isError || isLockedOut) Color(0xFFEF4444) else accentColor,
        tween(220),
        label = "modeRing"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(99f)
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(top = 20.dp, bottom = 20.dp + bottomClearance)
                .scale(scale)
                .alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(4.dp))

            // Same soft-3D double concentric shield badge as PIN lock
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .modeNeumorphicRaised(62.dp, true, lightShadow, darkShadow, 10.dp, 18.dp)
                        .background(surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        val sw = 7.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                        if (isError || isLockedOut) {
                            drawArc(
                                color = ringColor.copy(alpha = 0.25f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = sw + 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .modeNeumorphicRaised(37.dp, true, lightShadow, darkShadow, 5.dp, 10.dp)
                            .background(surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(32.dp)) {
                            val w = size.width
                            val h = size.height
                            val leftHalf = Path().apply {
                                moveTo(w * 0.50f, h * 0.08f)
                                lineTo(w * 0.13f, h * 0.24f)
                                lineTo(w * 0.13f, h * 0.52f)
                                cubicTo(w * 0.13f, h * 0.74f, w * 0.32f, h * 0.88f, w * 0.50f, h * 0.94f)
                                close()
                            }
                            val rightHalf = Path().apply {
                                moveTo(w * 0.50f, h * 0.08f)
                                lineTo(w * 0.87f, h * 0.24f)
                                lineTo(w * 0.87f, h * 0.52f)
                                cubicTo(w * 0.87f, h * 0.74f, w * 0.68f, h * 0.88f, w * 0.50f, h * 0.94f)
                                close()
                            }
                            val outline = Path().apply {
                                moveTo(w * 0.50f, h * 0.08f)
                                lineTo(w * 0.87f, h * 0.24f)
                                lineTo(w * 0.87f, h * 0.52f)
                                cubicTo(w * 0.87f, h * 0.74f, w * 0.68f, h * 0.88f, w * 0.50f, h * 0.94f)
                                cubicTo(w * 0.32f, h * 0.88f, w * 0.13f, h * 0.74f, w * 0.13f, h * 0.52f)
                                lineTo(w * 0.13f, h * 0.24f)
                                close()
                            }
                            drawPath(leftHalf, color = ringColor.copy(alpha = 0.18f))
                            drawPath(rightHalf, color = ringColor.copy(alpha = 0.42f))
                            drawPath(
                                outline,
                                color = ringColor,
                                style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(title, color = textPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(5.dp))
                Text(
                    subtitle,
                    color = if (isError || isLockedOut) Color(0xFFEF4444) else textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun NeumorphicBioButton(
    isDark: Boolean,
    accentColor: Color,
    label: String = "Fingerprint",
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "bioScale")
    val dip by animateDpAsState(if (pressed) 1.dp else 0.dp, spring(stiffness = Spring.StiffnessHigh), label = "bioDip")

    val surface = if (isDark) Color(0xFF1B1D24) else Color(0xFFF2F3F7)
    val lightShadow = if (isDark) Color(0xFF2B2F3C) else Color(0xFFFFFFFF)
    val darkShadow = if (isDark) Color(0xFF08090C) else Color(0xFFC2C7D4)
    val rimTop = if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.92f)
    val rimBottom = if (isDark) Color.Black.copy(alpha = 0.30f) else Color(0xFFC8CDD9).copy(alpha = 0.45f)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .scale(scale)
            .modeNeumorphicRaised(18.dp, false, lightShadow, darkShadow, if (pressed) 2.dp else 6.dp, if (pressed) 4.dp else 11.dp)
            .clip(shape)
            .background(surface)
            .border(1.dp, Brush.verticalGradient(listOf(rimTop, rimBottom)), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    try { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } catch (_: Throwable) {}
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.offset(y = dip),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModeFingerprintIcon(color = accentColor, modifier = Modifier.size(22.dp))
            Text(label, color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ModeFingerprintIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val cx = w * 0.5f; val cy = h * 0.54f
        val sw = 2.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        fun arc(rx: Float, ry: Float, start: Float, sweep: Float) {
            drawArc(color, start, sweep, false, Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f), style = stroke)
        }
        drawLine(color, Offset(cx, cy - h * 0.08f), Offset(cx, cy + h * 0.16f), sw, StrokeCap.Round)
        arc(w * 0.14f, h * 0.18f, -155f, 200f)
        arc(w * 0.25f, h * 0.29f, -165f, 240f)
        arc(w * 0.36f, h * 0.39f, -150f, 130f)
        arc(w * 0.36f, h * 0.39f, 10f, 105f)
        arc(w * 0.45f, h * 0.47f, -130f, 80f)
        arc(w * 0.45f, h * 0.47f, -15f, 82f)
    }
}

private fun Modifier.modeNeumorphicRaised(
    cornerRadius: Dp,
    isCircle: Boolean,
    lightShadow: Color,
    darkShadow: Color,
    elevation: Dp,
    blur: Dp
): Modifier = drawBehind {
    val offsetPx = elevation.toPx()
    val blurPx = blur.toPx()
    val radiusPx = if (isCircle) size.minDimension / 2f else cornerRadius.toPx()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                isAntiAlias = true
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            paint.color = darkShadow.copy(alpha = 0.62f).toArgb()
            canvas.nativeCanvas.drawRoundRect(offsetPx, offsetPx, size.width + offsetPx, size.height + offsetPx, radiusPx, radiusPx, paint)
            paint.color = lightShadow.copy(alpha = 0.72f).toArgb()
            canvas.nativeCanvas.drawRoundRect(-offsetPx, -offsetPx, size.width - offsetPx, size.height - offsetPx, radiusPx, radiusPx, paint)
        }
    } else {
        drawRoundRect(darkShadow.copy(alpha = 0.28f), Offset(offsetPx * 0.65f, offsetPx * 0.65f), size, CornerRadius(radiusPx))
        drawRoundRect(lightShadow.copy(alpha = 0.38f), Offset(-offsetPx * 0.55f, -offsetPx * 0.55f), size, CornerRadius(radiusPx))
    }
}

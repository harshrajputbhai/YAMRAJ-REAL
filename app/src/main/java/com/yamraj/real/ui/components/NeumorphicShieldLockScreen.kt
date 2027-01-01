package com.yamraj.real.ui.components

import android.graphics.BlurMaskFilter
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Full-screen soft-3D (neumorphic) App Lock screen.
 * - Adapts cleanly to Light (#F2F3F7) and Dark (#15161B) modes.
 * - Dynamic PIN box count (4, 6, 8, etc.) synced to security settings.
 * - No "Forgot PIN?" action.
 * - Smooth 180ms fade-to-black before triggering [onFadeToBlackComplete].
 */
@Composable
fun NeumorphicShieldLockScreen(
    isDark: Boolean,
    pinLength: Int,
    enteredPin: String,
    accentColor: Color = Color(0xFF6366F1),
    title: String = "Unlock App",
    subtitle: String = "Enter your secure PIN",
    isError: Boolean = false,
    isSuccess: Boolean = false,
    showBiometric: Boolean = true,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometricClick: () -> Unit = {},
    onFadeToBlackComplete: () -> Unit = {},
) {
    val safeLength = pinLength.coerceIn(4, 12)
    val haptics = LocalHapticFeedback.current

    // Palette
    val bgColor = if (isDark) Color(0xFF15161B) else Color(0xFFF2F3F7)
    val surfaceColor = if (isDark) Color(0xFF1B1D24) else Color(0xFFF2F3F7)
    val lightShadow = if (isDark) Color(0xFF282B36) else Color(0xFFFFFFFF)
    val darkShadow = if (isDark) Color(0xFF0A0B0E) else Color(0xFFC8CCD6)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val ringColor = when {
        isError -> Color(0xFFEF4444)
        isSuccess -> Color(0xFF22C55E)
        else -> accentColor
    }

    // Shake animation on wrong PIN
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(isError) {
        if (isError) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val pattern = listOf(-18f, 18f, -12f, 12f, -6f, 6f, 0f)
            pattern.forEach { target ->
                shakeOffset.animateTo(target, tween(42))
            }
        }
    }

    // 180ms smooth fade-to-black when unlocked
    val fadeBlackAlpha by animateFloatAsState(
        targetValue = if (isSuccess) 1f else 0f,
        animationSpec = tween(durationMillis = 180, delayMillis = 260, easing = FastOutSlowInEasing),
        label = "unlockFadeToBlack"
    )
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(450L)
            onFadeToBlackComplete()
        }
    }

    val progressTarget = if (isSuccess) 1f else (enteredPin.length.toFloat() / safeLength.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "shieldProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(8.dp))

            // 1. Shield + Circular Progress Ring
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ShieldProgressRing(
                    progress = animatedProgress,
                    accent = ringColor,
                    surfaceColor = surfaceColor,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    isSuccess = isSuccess,
                    isDark = isDark
                )

                Spacer(Modifier.height(22.dp))

                Text(
                    text = title,
                    color = textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isError) "Incorrect PIN. Try again" else subtitle,
                    color = if (isError) Color(0xFFEF4444) else textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // 2. Dynamic Recessed PIN Digit Boxes (4 / 6 / 8)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                contentAlignment = Alignment.Center
            ) {
                PinBoxesGrid(
                    pinLength = safeLength,
                    enteredCount = enteredPin.length,
                    surfaceColor = surfaceColor,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    accent = ringColor,
                    dotColor = if (isDark) accentColor else textPrimary,
                    isError = isError
                )
            }

            // 3. Tactile Soft-3D 3x4 Keypad
            NeumorphicKeypad(
                surfaceColor = surfaceColor,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accentColor,
                showBiometric = showBiometric,
                enabled = !isSuccess && enteredPin.length < safeLength,
                onDigit = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDigit(it)
                },
                onBackspace = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackspace()
                },
                onBiometricClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onBiometricClick()
                }
            )
        }

        // Smooth black veil right before Android-to-iOS unlock morph
        if (fadeBlackAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = fadeBlackAlpha))
            )
        }
    }
}

@Composable
private fun ShieldProgressRing(
    progress: Float,
    accent: Color,
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    isSuccess: Boolean,
    isDark: Boolean
) {
    val ringColor by animateColorAsState(accent, tween(220), label = "ringTint")
    val trackColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF111827).copy(alpha = 0.07f)

    Box(
        modifier = Modifier
            .size(126.dp)
            .neumorphicRaised(
                shape = CircleShape,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                elevation = 10.dp,
                blur = 18.dp
            )
            .background(surfaceColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokeWidth = 7.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(ringColor.copy(alpha = 0.75f), ringColor)),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        // Inner raised disc + Shield / Checkmark icon
        Box(
            modifier = Modifier
                .size(74.dp)
                .neumorphicRaised(
                    shape = CircleShape,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    elevation = 5.dp,
                    blur = 10.dp
                )
                .background(surfaceColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(32.dp)) {
                val w = size.width
                val h = size.height
                if (isSuccess) {
                    val check = Path().apply {
                        moveTo(w * 0.2f, h * 0.54f)
                        lineTo(w * 0.42f, h * 0.74f)
                        lineTo(w * 0.82f, h * 0.28f)
                    }
                    drawPath(
                        path = check,
                        color = ringColor,
                        style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                } else {
                    val shield = Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        lineTo(w * 0.88f, h * 0.24f)
                        lineTo(w * 0.88f, h * 0.52f)
                        cubicTo(w * 0.88f, h * 0.74f, w * 0.68f, h * 0.88f, w * 0.5f, h * 0.94f)
                        cubicTo(w * 0.32f, h * 0.88f, w * 0.12f, h * 0.74f, w * 0.12f, h * 0.52f)
                        lineTo(w * 0.12f, h * 0.24f)
                        close()
                    }
                    drawPath(shield, color = ringColor.copy(alpha = 0.2f))
                    drawPath(
                        path = shield,
                        color = ringColor,
                        style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun PinBoxesGrid(
    pinLength: Int,
    enteredCount: Int,
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    accent: Color,
    dotColor: Color,
    isError: Boolean
) {
    // Dynamic compact sizing: 4, 6, and 8 digits all stay in ONE clean row
    val boxSize = when {
        pinLength <= 4 -> 48.dp
        pinLength <= 6 -> 40.dp
        pinLength <= 8 -> 34.dp
        else -> 28.dp
    }
    val gap = when {
        pinLength <= 4 -> 12.dp
        pinLength <= 6 -> 8.dp
        else -> 6.dp
    }
    val cornerDp = when {
        pinLength <= 4 -> 14.dp
        pinLength <= 6 -> 12.dp
        else -> 10.dp
    }
    val dotSize = when {
        pinLength <= 4 -> 12.dp
        pinLength <= 6 -> 10.dp
        else -> 8.dp
    }
    val cursorHeight = if (pinLength <= 4) 16.dp else 13.dp
    val shape = RoundedCornerShape(cornerDp)

    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until pinLength) {
            val isFilled = idx < enteredCount
            val isActive = idx == enteredCount && !isError
            val borderColor by animateColorAsState(
                targetValue = when {
                    isError -> Color(0xFFEF4444)
                    isActive -> accent
                    else -> Color.Transparent
                },
                animationSpec = tween(160),
                label = "pinBoxBorder"
            )

            Box(
                modifier = Modifier
                    .size(boxSize)
                    .clip(shape)
                    .background(surfaceColor)
                    .drawBehind {
                        val stroke = 1.6.dp.toPx()
                        val cr = CornerRadius(cornerDp.toPx())
                        drawRoundRect(
                            color = darkShadow.copy(alpha = 0.45f),
                            topLeft = Offset(0f, 0f),
                            size = size,
                            cornerRadius = cr,
                            style = Stroke(stroke)
                        )
                        drawRoundRect(
                            color = lightShadow.copy(alpha = 0.55f),
                            topLeft = Offset(stroke, stroke),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius((cornerDp - 1.dp).toPx()),
                            style = Stroke(stroke * 0.7f)
                        )
                    }
                    .border(
                        width = if (isActive || isError) 1.6.dp else 0.dp,
                        color = borderColor,
                        shape = shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isFilled) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .background(dotColor, CircleShape)
                    )
                } else if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(width = 2.dp, height = cursorHeight)
                            .background(accent, RoundedCornerShape(1.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun NeumorphicKeypad(
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    showBiometric: Boolean,
    enabled: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometricClick: () -> Unit
) {
    val rows = listOf(
        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ")
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                row.forEach { (digit, letters) ->
                    NeumorphicKey(
                        modifier = Modifier.weight(1f),
                        surfaceColor = surfaceColor,
                        lightShadow = lightShadow,
                        darkShadow = darkShadow,
                        enabled = enabled,
                        onClick = { onDigit(digit) }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = digit,
                                color = textPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (letters.isNotEmpty()) {
                                Text(
                                    text = letters,
                                    color = textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom row: Biometric | 0 | Backspace
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showBiometric) {
                NeumorphicKey(
                    modifier = Modifier.weight(1f),
                    surfaceColor = surfaceColor,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    enabled = true,
                    onClick = onBiometricClick
                ) {
                    Text(
                        text = "ID",
                        color = accent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f).height(64.dp))
            }

            NeumorphicKey(
                modifier = Modifier.weight(1f),
                surfaceColor = surfaceColor,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                enabled = enabled,
                onClick = { onDigit("0") }
            ) {
                Text(
                    text = "0",
                    color = textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            NeumorphicKey(
                modifier = Modifier.weight(1f),
                surfaceColor = surfaceColor,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                enabled = true,
                onClick = onBackspace
            ) {
                Text(
                    text = "⌫",
                    color = textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun NeumorphicKey(
    modifier: Modifier = Modifier,
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "keyPressScale"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .height(64.dp)
            .scale(scale)
            .neumorphicRaised(
                shape = shape,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                elevation = if (pressed) 2.dp else 6.dp,
                blur = if (pressed) 5.dp else 12.dp
            )
            .clip(shape)
            .background(surfaceColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

private fun Modifier.neumorphicRaised(
    shape: RoundedCornerShape,
    lightShadow: Color,
    darkShadow: Color,
    elevation: Dp,
    blur: Dp
): Modifier = drawBehind {
    val offsetPx = elevation.toPx()
    val blurPx = blur.toPx()
    val radiusPx = if (shape == CircleShape) size.minDimension / 2f else 18.dp.toPx()

    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }

        // Bottom-right dark shadow
        paint.color = darkShadow.copy(alpha = 0.65f).toArgb()
        canvas.nativeCanvas.drawRoundRect(
            offsetPx,
            offsetPx,
            size.width + offsetPx,
            size.height + offsetPx,
            radiusPx,
            radiusPx,
            paint
        )

        // Top-left light highlight
        paint.color = lightShadow.copy(alpha = 0.72f).toArgb()
        canvas.nativeCanvas.drawRoundRect(
            -offsetPx,
            -offsetPx,
            size.width - offsetPx,
            size.height - offsetPx,
            radiusPx,
            radiusPx,
            paint
        )
    }
}

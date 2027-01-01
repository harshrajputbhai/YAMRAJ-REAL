package com.yamraj.real.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private val PremiumEaseOut = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)
private val PremiumEaseIn = CubicBezierEasing(0.40f, 0.0f, 0.20f, 1.0f)

/**
 * Unified full-screen soft-3D neumorphic PIN lock screen for the entire app
 * (App Lock, Labs, Vault, Private Gates).
 * - Official, concise system wording only.
 * - Safe bottom clearance so floating bottom navigation never overlaps the keypad.
 * - Silky Apple-grade entrance and theme-matched unlock dissolve (no black flash strip).
 */
@Composable
fun NeumorphicShieldLockScreen(
    isDark: Boolean,
    pinLength: Int,
    enteredPin: String,
    accentColor: Color = Color(0xFF6366F1),
    title: String = "Unlock App",
    subtitle: String = "Enter PIN",
    isError: Boolean = false,
    isSuccess: Boolean = false,
    isVerifying: Boolean = false,
    isLockedOut: Boolean = false,
    isUnknownLength: Boolean = false,
    showBiometric: Boolean = true,
    bottomClearance: Dp = 0.dp,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit = {},
    onSubmitClick: () -> Unit = {},
    onBiometricClick: () -> Unit = {},
    onFadeToBlackComplete: () -> Unit = {},
) {
    val safeLength = pinLength.coerceIn(4, 8)
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val audioScope = rememberCoroutineScope()

    val feedbackEngine = remember(context) { LockFeedbackEngine(context.applicationContext) }
    DisposableEffect(feedbackEngine) {
        onDispose { feedbackEngine.release() }
    }

    // Smooth entrance from splash/previous screen
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val entranceAlpha by animateFloatAsState(
        targetValue = if (entered && !isSuccess) 1f else if (isSuccess) 0f else 0f,
        animationSpec = if (isSuccess) {
            tween(durationMillis = 280, delayMillis = 240, easing = PremiumEaseIn)
        } else {
            tween(durationMillis = 320, easing = PremiumEaseOut)
        },
        label = "lockAlpha"
    )
    val entranceScale by animateFloatAsState(
        targetValue = when {
            isSuccess -> 0.94f
            entered -> 1f
            else -> 1.03f
        },
        animationSpec = if (isSuccess) {
            tween(durationMillis = 300, delayMillis = 220, easing = PremiumEaseIn)
        } else {
            tween(durationMillis = 360, easing = PremiumEaseOut)
        },
        label = "lockScale"
    )

    // System bars adapt smoothly to Light/Dark lock background
    DisposableEffect(isDark) {
        val window = context.findLockActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !isDark
        controller?.isAppearanceLightNavigationBars = !isDark
        onDispose {
            controller?.let { c ->
                prevStatus?.let { c.isAppearanceLightStatusBars = it }
                prevNav?.let { c.isAppearanceLightNavigationBars = it }
            }
        }
    }

    val bgTop = if (isDark) Color(0xFF191B22) else Color(0xFFF6F7FB)
    val bgBottom = if (isDark) Color(0xFF111216) else Color(0xFFEBECEF)
    val surfaceColor = if (isDark) Color(0xFF1B1D24) else Color(0xFFF2F3F7)
    val lightShadow = if (isDark) Color(0xFF2B2F3C) else Color(0xFFFFFFFF)
    val darkShadow = if (isDark) Color(0xFF08090C) else Color(0xFFC2C7D4)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val rimTop = if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.92f)
    val rimBottom = if (isDark) Color.Black.copy(alpha = 0.30f) else Color(0xFFC8CDD9).copy(alpha = 0.45f)

    val ringColor = when {
        isError || isLockedOut -> Color(0xFFEF4444)
        isSuccess -> Color(0xFF22C55E)
        else -> accentColor
    }

    // Wrong PIN shake + sound + reject haptic
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(isError) {
        if (isError) {
            triggerHaptic(view, haptics, HapticKindLocal.REJECT)
            audioScope.launch(Dispatchers.Default) { feedbackEngine.playError() }
            listOf(-18f, 18f, -13f, 13f, -7f, 7f, -3f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(36))
            }
        }
    }

    // Success chime + confirm haptic + seamless theme-matched dissolve (no harsh black cut)
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            triggerHaptic(view, haptics, HapticKindLocal.CONFIRM)
            audioScope.launch(Dispatchers.Default) { feedbackEngine.playUnlock() }
            delay(460L)
            onFadeToBlackComplete()
        }
    }

    val rawProgress = if (isSuccess) 1f else (enteredPin.length.toFloat() / safeLength.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "shieldProgress"
    )

    // Keep copy strictly concise & official
    val subtitleText = when {
        isSuccess -> "Unlocked"
        isVerifying -> "Verifying..."
        isError && subtitle.isBlank() -> "Incorrect PIN"
        subtitle.length > 42 -> "Enter PIN to enable Biometrics"
        else -> subtitle.ifBlank { "Enter PIN" }
    }
    val subtitleColor = when {
        isSuccess -> Color(0xFF22C55E)
        isError || isLockedOut -> Color(0xFFEF4444)
        else -> textSecondary
    }

    val keyInputEnabled = !isSuccess && !isVerifying && !isLockedOut

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(99f)
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
            .alpha(if (isSuccess) entranceAlpha else 1f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 18.dp + bottomClearance)
                .scale(entranceScale)
                .alpha(if (isSuccess) 1f else entranceAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(4.dp))

            // 1. Shield + Glowing Circular Progress Ring
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ShieldProgressRing(
                    progress = animatedProgress,
                    accent = ringColor,
                    surfaceColor = surfaceColor,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    isSuccess = isSuccess,
                    isVerifying = isVerifying,
                    isDark = isDark
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = title,
                    color = textPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = subtitleText,
                    color = subtitleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }

            // 2. Single-Row Dynamic Compact Digit Boxes (4 / 6 / 8)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                    contentAlignment = Alignment.Center
                ) {
                    PinBoxesRow(
                        pinLength = safeLength,
                        enteredCount = enteredPin.length,
                        surfaceColor = surfaceColor,
                        lightShadow = lightShadow,
                        darkShadow = darkShadow,
                        accent = ringColor,
                        dotColor = if (isDark) accentColor else textPrimary,
                        isError = isError || isLockedOut,
                        isDark = isDark
                    )
                }

                AnimatedVisibility(
                    visible = isUnknownLength && enteredPin.length >= 4 && keyInputEnabled,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140))
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(accentColor, accentColor.copy(alpha = 0.82f))
                                )
                            )
                            .clickable {
                                triggerHaptic(view, haptics, HapticKindLocal.KEY)
                                audioScope.launch(Dispatchers.Default) { feedbackEngine.playKeyTap() }
                                onSubmitClick()
                            }
                            .padding(horizontal = 32.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Unlock",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. Soft-3D Tactile 3x4 Keypad
            NeumorphicKeypad(
                modifier = Modifier.widthIn(max = 360.dp),
                surfaceColor = surfaceColor,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                rimTop = rimTop,
                rimBottom = rimBottom,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accentColor,
                showBiometric = showBiometric,
                digitEnabled = keyInputEnabled && enteredPin.length < safeLength,
                backspaceEnabled = keyInputEnabled && enteredPin.isNotEmpty(),
                biometricEnabled = !isSuccess && !isVerifying,
                dimmed = isLockedOut,
                onDigit = { digit ->
                    triggerHaptic(view, haptics, HapticKindLocal.KEY)
                    audioScope.launch(Dispatchers.Default) { feedbackEngine.playKeyTap() }
                    onDigit(digit)
                },
                onBackspace = {
                    triggerHaptic(view, haptics, HapticKindLocal.TICK)
                    audioScope.launch(Dispatchers.Default) { feedbackEngine.playBackTap() }
                    onBackspace()
                },
                onClearAll = {
                    triggerHaptic(view, haptics, HapticKindLocal.TICK)
                    audioScope.launch(Dispatchers.Default) { feedbackEngine.playBackTap() }
                    onClearAll()
                },
                onBiometricClick = {
                    triggerHaptic(view, haptics, HapticKindLocal.BIO)
                    audioScope.launch(Dispatchers.Default) { feedbackEngine.playKeyTap() }
                    onBiometricClick()
                }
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
    isVerifying: Boolean,
    isDark: Boolean
) {
    val ringColor by animateColorAsState(accent, tween(220), label = "ringColor")
    val trackColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF111827).copy(alpha = 0.07f)

    val checkDraw by animateFloatAsState(
        targetValue = if (isSuccess) 1f else 0f,
        animationSpec = tween(durationMillis = 250, easing = PremiumEaseOut),
        label = "checkDraw"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (isSuccess) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "badgeScale"
    )
    val rippleProgress by animateFloatAsState(
        targetValue = if (isSuccess) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = PremiumEaseOut),
        label = "successRipple"
    )

    val pulse = rememberInfiniteTransition(label = "verifyPulse")
    val verifyAlpha by pulse.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "verifyAlpha"
    )
    val activeAlpha = if (isVerifying) verifyAlpha else 1f

    Box(
        modifier = Modifier
            .size(134.dp)
            .scale(badgeScale),
        contentAlignment = Alignment.Center
    ) {
        if (rippleProgress > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = ringColor.copy(alpha = (1f - rippleProgress) * 0.35f),
                    radius = (size.minDimension / 2f) * (0.95f + rippleProgress * 0.32f),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        Box(
            modifier = Modifier
                .size(124.dp)
                .neumorphicRaised(
                    cornerRadius = 62.dp,
                    isCircle = true,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    elevation = 10.dp,
                    blur = 18.dp
                )
                .background(surfaceColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val strokeW = 7.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                if (progress > 0f) {
                    rotate(degrees = -90f) {
                        val sweep = 360f * progress
                        drawArc(
                            color = ringColor.copy(alpha = (if (isDark) 0.28f else 0.16f) * activeAlpha),
                            startAngle = 0f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeW + 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to ringColor.copy(alpha = 0.60f * activeAlpha),
                                0.7f to ringColor.copy(alpha = activeAlpha),
                                1.0f to ringColor.copy(alpha = 0.92f * activeAlpha)
                            ),
                            startAngle = 0f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(74.dp)
                    .neumorphicRaised(
                        cornerRadius = 37.dp,
                        isCircle = true,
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
                    if (isSuccess || checkDraw > 0f) {
                        val p1x = w * 0.20f
                        val p1y = h * 0.54f
                        val p2x = w * 0.42f
                        val p2y = h * 0.75f
                        val p3x = w * 0.82f
                        val p3y = h * 0.28f
                        val path = Path().apply {
                            moveTo(p1x, p1y)
                            val t1 = (checkDraw / 0.42f).coerceIn(0f, 1f)
                            lineTo(p1x + (p2x - p1x) * t1, p1y + (p2y - p1y) * t1)
                            if (checkDraw > 0.42f) {
                                val t2 = ((checkDraw - 0.42f) / 0.58f).coerceIn(0f, 1f)
                                lineTo(p2x + (p3x - p2x) * t2, p2y + (p3y - p2y) * t2)
                            }
                        }
                        drawPath(
                            path = path,
                            color = ringColor,
                            style = Stroke(
                                width = 3.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    } else {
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
                        drawPath(leftHalf, color = ringColor.copy(alpha = 0.18f * activeAlpha))
                        drawPath(rightHalf, color = ringColor.copy(alpha = 0.42f * activeAlpha))
                        drawPath(
                            path = outline,
                            color = ringColor.copy(alpha = activeAlpha),
                            style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinBoxesRow(
    pinLength: Int,
    enteredCount: Int,
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    accent: Color,
    dotColor: Color,
    isError: Boolean,
    isDark: Boolean
) {
    val boxSize = when {
        pinLength <= 4 -> 50.dp
        pinLength <= 6 -> 40.dp
        else -> 32.dp
    }
    val gap = when {
        pinLength <= 4 -> 12.dp
        pinLength <= 6 -> 8.dp
        else -> 5.dp
    }
    val cornerDp = when {
        pinLength <= 4 -> 14.dp
        pinLength <= 6 -> 12.dp
        else -> 9.dp
    }
    val dotSize = when {
        pinLength <= 4 -> 12.dp
        pinLength <= 6 -> 10.dp
        else -> 8.dp
    }
    val cursorHeight = if (pinLength <= 4) 16.dp else if (pinLength <= 6) 13.dp else 11.dp
    val shape = RoundedCornerShape(cornerDp)

    val blink = rememberInfiniteTransition(label = "cursorBlink")
    val cursorAlpha by blink.animateFloat(
        initialValue = 1f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "cursorAlpha"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until pinLength) {
            val isFilled = idx < enteredCount
            val isActive = idx == enteredCount && !isError
            val dotScale by animateFloatAsState(
                targetValue = if (isFilled) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                label = "dotScale"
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    isError -> Color(0xFFEF4444)
                    isActive -> accent
                    else -> Color.Transparent
                },
                animationSpec = tween(160),
                label = "boxBorder"
            )

            Box(
                modifier = Modifier
                    .size(boxSize)
                    .clip(shape)
                    .background(surfaceColor)
                    .drawBehind {
                        val s = 2.dp.toPx()
                        val cr = CornerRadius(cornerDp.toPx())
                        if (size.width > s * 2f && size.height > s * 2f) {
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        darkShadow.copy(alpha = if (isDark) 0.75f else 0.52f),
                                        Color.Transparent,
                                        lightShadow.copy(alpha = if (isDark) 0.45f else 0.78f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                ),
                                cornerRadius = cr,
                                style = Stroke(width = s * 1.4f)
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        darkShadow.copy(alpha = if (isDark) 0.35f else 0.16f),
                                        Color.Transparent
                                    ),
                                    endY = size.height * 0.42f
                                ),
                                cornerRadius = cr
                            )
                        }
                    }
                    .border(
                        width = if (isActive || isError) 1.6.dp else 0.dp,
                        color = borderColor,
                        shape = shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (dotScale > 0.01f) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .scale(dotScale)
                            .background(if (isError) Color(0xFFEF4444) else dotColor, CircleShape)
                    )
                } else if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(width = 2.dp, height = cursorHeight)
                            .alpha(cursorAlpha)
                            .background(accent, RoundedCornerShape(1.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun NeumorphicKeypad(
    modifier: Modifier = Modifier,
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    rimTop: Color,
    rimBottom: Color,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    showBiometric: Boolean,
    digitEnabled: Boolean,
    backspaceEnabled: Boolean,
    biometricEnabled: Boolean,
    dimmed: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onBiometricClick: () -> Unit
) {
    val rows = listOf(
        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.45f else 1f),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { (digit, letters) ->
                    NeumorphicKey(
                        modifier = Modifier.weight(1f),
                        surfaceColor = surfaceColor,
                        lightShadow = lightShadow,
                        darkShadow = darkShadow,
                        rimTop = rimTop,
                        rimBottom = rimBottom,
                        enabled = digitEnabled,
                        onClick = { onDigit(digit) }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = digit,
                                color = textPrimary,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 25.sp
                            )
                            if (letters.isNotEmpty()) {
                                Text(
                                    text = letters,
                                    color = textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 1.1.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showBiometric) {
                NeumorphicKey(
                    modifier = Modifier.weight(1f),
                    surfaceColor = surfaceColor,
                    lightShadow = lightShadow,
                    darkShadow = darkShadow,
                    rimTop = rimTop,
                    rimBottom = rimBottom,
                    enabled = biometricEnabled,
                    onClick = onBiometricClick
                ) {
                    FingerprintVectorIcon(color = accent, modifier = Modifier.size(26.dp))
                }
            } else {
                Spacer(modifier = Modifier.weight(1f).height(60.dp))
            }

            NeumorphicKey(
                modifier = Modifier.weight(1f),
                surfaceColor = surfaceColor,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                rimTop = rimTop,
                rimBottom = rimBottom,
                enabled = digitEnabled,
                onClick = { onDigit("0") }
            ) {
                Text(
                    text = "0",
                    color = textPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            NeumorphicKey(
                modifier = Modifier.weight(1f),
                surfaceColor = surfaceColor,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                rimTop = rimTop,
                rimBottom = rimBottom,
                enabled = backspaceEnabled,
                onClick = onBackspace,
                onLongClick = onClearAll
            ) {
                BackspaceVectorIcon(color = textPrimary, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NeumorphicKey(
    modifier: Modifier = Modifier,
    surfaceColor: Color,
    lightShadow: Color,
    darkShadow: Color,
    rimTop: Color,
    rimBottom: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "keyScale"
    )
    val pressDip by animateDpAsState(
        targetValue = if (pressed) 1.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "keyDip"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .height(60.dp)
            .scale(scale)
            .neumorphicRaised(
                cornerRadius = 18.dp,
                isCircle = false,
                lightShadow = lightShadow,
                darkShadow = darkShadow,
                elevation = if (pressed) 2.dp else 6.dp,
                blur = if (pressed) 4.dp else 11.dp
            )
            .clip(shape)
            .background(surfaceColor)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(rimTop, rimBottom)),
                shape = shape
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.offset(y = pressDip)) {
            content()
        }
    }
}

@Composable
private fun FingerprintVectorIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.54f
        val sw = 2.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)

        fun arc(rx: Float, ry: Float, start: Float, sweep: Float) {
            drawArc(
                color = color,
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
                style = stroke
            )
        }

        drawLine(
            color = color,
            start = Offset(cx, cy - h * 0.08f),
            end = Offset(cx, cy + h * 0.16f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        arc(w * 0.14f, h * 0.18f, -155f, 200f)
        arc(w * 0.25f, h * 0.29f, -165f, 240f)
        arc(w * 0.36f, h * 0.39f, -150f, 130f)
        arc(w * 0.36f, h * 0.39f, 10f, 105f)
        arc(w * 0.45f, h * 0.47f, -130f, 80f)
        arc(w * 0.45f, h * 0.47f, -15f, 82f)
    }
}

@Composable
private fun BackspaceVectorIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        val outline = Path().apply {
            moveTo(w * 0.32f, h * 0.16f)
            lineTo(w * 0.92f, h * 0.16f)
            lineTo(w * 0.92f, h * 0.84f)
            lineTo(w * 0.32f, h * 0.84f)
            lineTo(w * 0.08f, h * 0.50f)
            close()
        }
        drawPath(outline, color = color, style = Stroke(width = sw, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.48f, h * 0.36f), Offset(w * 0.72f, h * 0.64f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.36f), Offset(w * 0.48f, h * 0.64f), sw, StrokeCap.Round)
    }
}

private fun Modifier.neumorphicRaised(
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
            canvas.nativeCanvas.drawRoundRect(
                offsetPx,
                offsetPx,
                size.width + offsetPx,
                size.height + offsetPx,
                radiusPx,
                radiusPx,
                paint
            )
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
    } else {
        drawRoundRect(
            color = darkShadow.copy(alpha = 0.28f),
            topLeft = Offset(offsetPx * 0.65f, offsetPx * 0.65f),
            size = size,
            cornerRadius = CornerRadius(radiusPx)
        )
        drawRoundRect(
            color = lightShadow.copy(alpha = 0.38f),
            topLeft = Offset(-offsetPx * 0.55f, -offsetPx * 0.55f),
            size = size,
            cornerRadius = CornerRadius(radiusPx)
        )
    }
}

private enum class HapticKindLocal { KEY, TICK, BIO, CONFIRM, REJECT }

private fun triggerHaptic(
    view: View,
    haptics: androidx.compose.ui.hapticfeedback.HapticFeedback,
    kind: HapticKindLocal
) {
    val ok = try {
        when (kind) {
            HapticKindLocal.KEY -> view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            HapticKindLocal.TICK -> view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            HapticKindLocal.BIO -> view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            HapticKindLocal.CONFIRM ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            HapticKindLocal.REJECT ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
        }
    } catch (_: Throwable) {
        false
    }
    if (!ok) {
        when (kind) {
            HapticKindLocal.KEY, HapticKindLocal.TICK ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            else ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}

private class LockFeedbackEngine(context: Context) {
    private class SoundClip(val track: AudioTrack?, var played: Boolean = false)

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val lock = Any()
    @Volatile private var released = false

    private val keyTap = buildTone(18) { t ->
        exp(-t * 240.0) * (sin(2.0 * PI * 680.0 * t) * 0.55 + sin(2.0 * PI * 1420.0 * t) * 0.25) * 0.42
    }
    private val backTap = buildTone(16) { t ->
        exp(-t * 260.0) * sin(2.0 * PI * 360.0 * t) * 0.35
    }
    private val errorTap = buildTone(145) { t ->
        val p1 = if (t < 0.055) exp(-t * 75.0) * sin(2.0 * PI * 185.0 * t) else 0.0
        val p2 = if (t > 0.075) exp(-(t - 0.075) * 70.0) * sin(2.0 * PI * 140.0 * t) else 0.0
        (p1 + p2) * 0.45
    }
    private val unlockChime = buildTone(215) { t ->
        val n1 = exp(-t * 16.0) * sin(2.0 * PI * 523.25 * t) * 0.30
        val n2 = if (t > 0.065) exp(-(t - 0.065) * 14.0) * sin(2.0 * PI * 783.99 * t) * 0.36 else 0.0
        n1 + n2
    }

    private fun buildTone(durationMs: Int, wave: (Double) -> Double): SoundClip {
        return try {
            val sampleRate = 44100
            val count = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(count) { i ->
                val t = i.toDouble() / sampleRate.toDouble()
                (wave(t).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.write(pcm, 0, pcm.size)
                SoundClip(track)
            } else {
                track.release()
                SoundClip(null)
            }
        } catch (_: Throwable) {
            SoundClip(null)
        }
    }

    fun playKeyTap() = play(keyTap)
    fun playBackTap() = play(backTap)
    fun playError() = play(errorTap)
    fun playUnlock() = play(unlockChime)

    private fun play(clip: SoundClip) {
        if (released) return
        val mode = try { audioManager?.ringerMode } catch (_: Throwable) { null }
        if (mode != null && mode != AudioManager.RINGER_MODE_NORMAL) return
        val track = clip.track ?: return
        synchronized(lock) {
            if (released) return
            try {
                if (clip.played) {
                    if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
                    track.reloadStaticData()
                }
                track.play()
                clip.played = true
            } catch (_: Throwable) {}
        }
    }

    fun release() {
        released = true
        synchronized(lock) {
            listOf(keyTap, backTap, errorTap, unlockChime).forEach { clip ->
                clip.track?.let { t ->
                    try { t.stop() } catch (_: Throwable) {}
                    try { t.release() } catch (_: Throwable) {}
                }
            }
        }
    }
}

private tailrec fun Context.findLockActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLockActivity()
    else -> null
}

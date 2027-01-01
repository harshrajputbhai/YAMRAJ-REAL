package com.yamraj.real.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.hypot
import kotlin.math.roundToInt

private val AuthEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

private data class NeumorphicPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val wellFill: Color,
    val lightShadow: Color,
    val darkShadow: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val trackColor: Color
)

@Composable
private fun rememberNeumorphicPalette(isDark: Boolean): NeumorphicPalette = remember(isDark) {
    if (isDark) {
        NeumorphicPalette(
            bgTop = Color(0xFF191B22),
            bgBottom = Color(0xFF111216),
            surface = Color(0xFF1B1D24),
            wellFill = Color(0xFF13151B),
            lightShadow = Color(0xFF2B2F3C),
            darkShadow = Color(0xFF07080B),
            rimTop = Color.White.copy(alpha = 0.08f),
            rimBottom = Color.Black.copy(alpha = 0.38f),
            textPrimary = Color(0xFFF3F4F6),
            textSecondary = Color(0xFF9CA3AF),
            trackColor = Color.White.copy(alpha = 0.08f)
        )
    } else {
        NeumorphicPalette(
            bgTop = Color(0xFFF6F7FB),
            bgBottom = Color(0xFFEAECEF),
            surface = Color(0xFFF0F2F6),
            wellFill = Color(0xFFE6E9F0),
            lightShadow = Color(0xFFFFFFFF),
            darkShadow = Color(0xFFC2C8D4),
            rimTop = Color.White.copy(alpha = 0.94f),
            rimBottom = Color(0xFFC4CAD6).copy(alpha = 0.45f),
            textPrimary = Color(0xFF111827),
            textSecondary = Color(0xFF6B7280),
            trackColor = Color(0xFF111827).copy(alpha = 0.07f)
        )
    }
}

@Composable
fun NeumorphicAuthShell(
    isDark: Boolean,
    accentColor: Color,
    title: String,
    subtitle: String,
    progress: Float = 0f,
    isError: Boolean = false,
    isSuccess: Boolean = false,
    isVerifying: Boolean = false,
    isLockedOut: Boolean = false,
    bottomClearance: Dp = 0.dp,
    onBiometricClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val effectiveBottomClearance = if (isImeVisible) 0.dp else bottomClearance
    val isCompact = bottomClearance > 0.dp

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(if (entered) 1f else 0f, tween(280, easing = AuthEaseOut), label = "authAlpha")
    val scale by animateFloatAsState(if (entered) 1f else 1.03f, tween(320, easing = AuthEaseOut), label = "authScale")

    val shake = remember { Animatable(0f) }
    LaunchedEffect(isError) {
        if (isError) {
            for (v in listOf(14f, -14f, 10f, -10f, 5f, -5f, 0f)) {
                shake.animateTo(v, tween(45, easing = LinearEasing))
            }
        }
    }

    val ringColor by animateColorAsState(
        when {
            isSuccess -> Color(0xFF10B981)
            isError || isLockedOut -> Color(0xFFEF4444)
            else -> accentColor
        },
        tween(200),
        label = "ringColor"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = when {
            isSuccess || isError || isLockedOut -> 1f
            else -> progress.coerceIn(0f, 1f)
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "ringProgress"
    )

    val infinite = rememberInfiniteTransition(label = "pulse")
    val verifySweepStart by infinite.animateFloat(
        initialValue = -90f,
        targetValue = 270f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "verifySweep"
    )

    val badgeSize = if (isCompact) 108.dp else 124.dp
    val innerDiscSize = if (isCompact) 66.dp else 74.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(99f)
            .background(Brush.linearGradient(listOf(pal.bgTop, pal.bgBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(
                    top = if (isCompact) 14.dp else 24.dp,
                    bottom = if (isCompact) 16.dp + effectiveBottomClearance else 28.dp
                )
                .scale(scale)
                .alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Double concentric soft-3D shield disc
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }
            ) {
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .nmRaised(badgeSize / 2, true, pal, if (isCompact) 8.dp else 10.dp, if (isCompact) 15.dp else 18.dp)
                        .background(pal.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(if (isCompact) 9.dp else 10.dp)) {
                        val sw = (if (isCompact) 6.dp else 7.dp).toPx()
                        drawArc(
                            color = pal.trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                        val startA = if (isVerifying) verifySweepStart else -90f
                        val sweepA = if (isVerifying) 110f else animatedProgress * 360f
                        if (sweepA > 1f) {
                            drawArc(
                                color = ringColor.copy(alpha = 0.28f),
                                startAngle = startA,
                                sweepAngle = sweepA,
                                useCenter = false,
                                style = Stroke(width = sw + 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = startA,
                                sweepAngle = sweepA,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(innerDiscSize)
                            .nmRaised(innerDiscSize / 2, true, pal, 5.dp, 10.dp)
                            .background(pal.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(if (isCompact) 28.dp else 32.dp)) {
                            val w = size.width; val h = size.height
                            if (isSuccess) {
                                val check = Path().apply {
                                    moveTo(w * 0.22f, h * 0.52f)
                                    lineTo(w * 0.42f, h * 0.72f)
                                    lineTo(w * 0.80f, h * 0.30f)
                                }
                                drawPath(
                                    check,
                                    color = ringColor,
                                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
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
                                drawPath(leftHalf, color = ringColor.copy(alpha = 0.20f))
                                drawPath(rightHalf, color = ringColor.copy(alpha = 0.45f))
                                drawPath(
                                    outline,
                                    color = ringColor,
                                    style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(if (isCompact) 12.dp else 18.dp))
                Text(
                    text = title,
                    color = pal.textPrimary,
                    fontSize = if (isCompact) 21.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = when {
                        isSuccess -> Color(0xFF10B981)
                        isError || isLockedOut -> Color(0xFFEF4444)
                        else -> pal.textSecondary
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            // Center Mode Input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )

            // Bottom circular Fingerprint button (hidden when disabled/unavailable)
            if (onBiometricClick != null && !isImeVisible) {
                Spacer(Modifier.height(10.dp))
                NeumorphicFingerprintCircle(
                    isDark = isDark,
                    accentColor = accentColor,
                    size = if (isCompact) 68.dp else 74.dp,
                    onClick = onBiometricClick
                )
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun NeumorphicPatternPad(
    isDark: Boolean,
    accentColor: Color,
    isError: Boolean = false,
    enabled: Boolean = true,
    onProgressChange: (Int) -> Unit = {},
    onPatternComplete: (String) -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val view = LocalView.current
    val selected = remember { mutableStateListOf<Int>() }
    var dragPos by remember { mutableStateOf<Offset?>(null) }

    val activeColor by animateColorAsState(
        if (isError) Color(0xFFEF4444) else accentColor,
        tween(180),
        label = "patCol"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth(0.84f)
            .widthIn(max = 290.dp)
            .aspectRatio(1f)
            .nmInset(26.dp, pal)
            .clip(RoundedCornerShape(26.dp))
            .background(pal.wellFill)
            .border(1.dp, Brush.verticalGradient(listOf(pal.rimBottom.copy(alpha = 0.35f), pal.rimTop.copy(alpha = 0.25f))), RoundedCornerShape(26.dp))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                fun centerOf(index: Int): Offset {
                    val col = index % 3
                    val row = index / 3
                    val cellW = size.width / 3f
                    val cellH = size.height / 3f
                    return Offset(cellW * (col + 0.5f), cellH * (row + 0.5f))
                }
                fun hitNode(pos: Offset): Int {
                    val hitRadius = size.width / 6.2f
                    for (i in 0..8) {
                        val c = centerOf(i)
                        if (hypot((pos.x - c.x).toDouble(), (pos.y - c.y).toDouble()) <= hitRadius) {
                            return i
                        }
                    }
                    return -1
                }
                detectDragGestures(
                    onDragStart = { start ->
                        selected.clear()
                        dragPos = start
                        val idx = hitNode(start)
                        if (idx != -1) {
                            selected.add(idx)
                            onProgressChange(selected.size)
                            try { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (_: Throwable) {}
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragPos = change.position
                        val idx = hitNode(change.position)
                        if (idx != -1 && idx !in selected) {
                            selected.add(idx)
                            onProgressChange(selected.size)
                            try { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (_: Throwable) {}
                        }
                    },
                    onDragEnd = {
                        dragPos = null
                        if (selected.isNotEmpty()) {
                            val pat = selected.joinToString("-")
                            selected.clear()
                            onProgressChange(0)
                            onPatternComplete(pat)
                        }
                    },
                    onDragCancel = {
                        dragPos = null
                        selected.clear()
                        onProgressChange(0)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val cellW = size.width / 3f
            val cellH = size.height / 3f
            fun centerOf(index: Int): Offset =
                Offset(cellW * ((index % 3) + 0.5f), cellH * ((index / 3) + 0.5f))

            // Draw glowing connecting lines
            if (selected.size > 1) {
                for (i in 0 until selected.size - 1) {
                    val a = centerOf(selected[i])
                    val b = centerOf(selected[i + 1])
                    drawLine(activeColor.copy(alpha = 0.25f), a, b, strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(activeColor, a, b, strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            val currentDrag = dragPos
            if (selected.isNotEmpty() && currentDrag != null) {
                val last = centerOf(selected.last())
                val clamped = Offset(
                    (currentDrag.x - 14.dp.toPx()).coerceIn(0f, size.width),
                    (currentDrag.y - 14.dp.toPx()).coerceIn(0f, size.height)
                )
                drawLine(activeColor.copy(alpha = 0.55f), last, clamped, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }

            // Draw 3x3 concave wells and nodes
            val wellR = size.minDimension * 0.10f
            for (i in 0..8) {
                val c = centerOf(i)
                val isActive = i in selected
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) listOf(Color(0xFF0A0C10), Color(0xFF1F222C))
                        else listOf(Color(0xFFD5DAE3), Color(0xFFF6F8FC)),
                        center = Offset(c.x + wellR * 0.25f, c.y + wellR * 0.25f),
                        radius = wellR * 1.4f
                    ),
                    radius = wellR,
                    center = c
                )
                if (isActive) {
                    drawCircle(activeColor.copy(alpha = 0.24f), radius = wellR * 1.15f, center = c)
                    drawCircle(activeColor, radius = wellR * 0.44f, center = c)
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = wellR * 0.17f, center = c)
                } else {
                    drawCircle(
                        color = if (isDark) Color(0xFF6B7280).copy(alpha = 0.65f) else Color(0xFF9CA3AF),
                        radius = wellR * 0.24f,
                        center = c
                    )
                }
            }
        }
    }
}

@Composable
fun NeumorphicPasswordField(
    isDark: Boolean,
    accentColor: Color,
    value: String,
    placeholder: String = "Enter password",
    enabled: Boolean = true,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    var visible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .nmInset(18.dp, pal)
            .clip(RoundedCornerShape(18.dp))
            .background(pal.wellFill)
            .border(
                1.dp,
                if (value.isNotEmpty()) accentColor.copy(alpha = 0.45f) else pal.rimBottom.copy(alpha = 0.30f),
                RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LockVectorIcon(color = accentColor, modifier = Modifier.size(20.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = pal.textSecondary.copy(alpha = 0.78f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { if (enabled) onValueChange(it.take(64)) },
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = pal.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(accentColor),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable { visible = !visible },
                contentAlignment = Alignment.Center
            ) {
                EyeVectorIcon(
                    visible = visible,
                    color = pal.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun NeumorphicUnlockButton(
    isDark: Boolean,
    accentColor: Color,
    text: String = "Unlock",
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.96f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "uScale")
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .scale(scale)
            .nmRaised(18.dp, false, pal, if (pressed) 2.dp else 6.dp, if (pressed) 4.dp else 11.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(accentColor, accentColor.copy(alpha = 0.85f))
                    else listOf(pal.surface, pal.surface)
                )
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    try { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } catch (_: Throwable) {}
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else pal.textSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun NeumorphicFingerprintCircle(
    isDark: Boolean,
    accentColor: Color,
    size: Dp = 70.dp,
    onClick: () -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "fpScale")

    Box(
        modifier = Modifier
            .requiredSize(size)
            .aspectRatio(1f)
            .scale(scale)
            .nmRaised(size / 2, true, pal, if (pressed) 2.dp else 6.dp, if (pressed) 4.dp else 12.dp)
            .clip(CircleShape)
            .background(pal.surface)
            .border(1.dp, Brush.verticalGradient(listOf(pal.rimTop, pal.rimBottom)), CircleShape)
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
        FingerprintVectorIcon(color = accentColor, modifier = Modifier.size(size * 0.48f))
    }
}

@Composable
private fun LockVectorIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = 2.dp.toPx()
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.12f),
            size = Size(w * 0.44f, h * 0.42f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.42f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.64f))
    }
}

@Composable
private fun EyeVectorIcon(visible: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = 1.9.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.14f, w * 0.90f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.86f, w * 0.10f, h * 0.50f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = sw, join = StrokeJoin.Round))
        drawCircle(color = color, radius = w * 0.11f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = sw))
        if (!visible) {
            drawLine(color, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.82f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun FingerprintVectorIcon(color: Color, modifier: Modifier = Modifier) {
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

private fun Modifier.nmRaised(
    cornerRadius: Dp,
    isCircle: Boolean,
    pal: NeumorphicPalette,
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
            paint.color = pal.darkShadow.copy(alpha = 0.65f).toArgb()
            canvas.nativeCanvas.drawRoundRect(offsetPx, offsetPx, size.width + offsetPx, size.height + offsetPx, radiusPx, radiusPx, paint)
            paint.color = pal.lightShadow.copy(alpha = 0.72f).toArgb()
            canvas.nativeCanvas.drawRoundRect(-offsetPx, -offsetPx, size.width - offsetPx, size.height - offsetPx, radiusPx, radiusPx, paint)
        }
    } else {
        drawRoundRect(pal.darkShadow.copy(alpha = 0.30f), Offset(offsetPx * 0.6f, offsetPx * 0.6f), size, CornerRadius(radiusPx))
        drawRoundRect(pal.lightShadow.copy(alpha = 0.40f), Offset(-offsetPx * 0.5f, -offsetPx * 0.5f), size, CornerRadius(radiusPx))
    }
}

private fun Modifier.nmInset(
    cornerRadius: Dp,
    pal: NeumorphicPalette
): Modifier = drawBehind {
    val r = cornerRadius.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(pal.darkShadow.copy(alpha = 0.55f), Color.Transparent, pal.lightShadow.copy(alpha = 0.35f)),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        cornerRadius = CornerRadius(r)
    )
}

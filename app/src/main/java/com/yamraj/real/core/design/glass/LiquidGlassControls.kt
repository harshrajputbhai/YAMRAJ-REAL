package com.yamraj.real.core.design.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yamraj.real.core.design.tokens.HapticCue
import com.yamraj.real.core.design.tokens.LocalDesignTokens
import com.yamraj.real.core.design.tokens.LocalHaptics
import com.yamraj.real.core.design.tokens.MotionTokens
import kotlin.math.roundToInt

/**
 * Apple iOS 27 Optical Liquid Glass Toggle (120Hz zero-relayout GPU translation).
 */
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null
) {
    val tokens = LocalDesignTokens.current
    val a11y = tokens.accessibility
    val haptics = LocalHaptics.current
    val density = LocalDensity.current

    val trackWidth: Dp = 54.dp
    val trackHeight: Dp = 32.dp
    val knobSize: Dp = 26.dp
    val pad: Dp = 3.dp
    val travelPx = with(density) { (trackWidth - knobSize - pad * 2).toPx() }.coerceAtLeast(1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val animatedFraction by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else if (checked) 1f else 0f,
        animationSpec = MotionTokens.respectMotion(
            a11y.reduceMotion,
            if (isDragging) MotionTokens.DragFollow else MotionTokens.ToggleSlide
        ),
        label = "toggle_knob_fraction"
    )

    val stretchX by animateFloatAsState(
        targetValue = if (isDragging && !a11y.reduceMotion) 1.14f else 1f,
        animationSpec = MotionTokens.respectMotion(a11y.reduceMotion, MotionTokens.PressScale),
        label = "toggle_knob_stretch_x"
    )
    val stretchY by animateFloatAsState(
        targetValue = if (isDragging && !a11y.reduceMotion) 0.94f else 1f,
        animationSpec = MotionTokens.respectMotion(a11y.reduceMotion, MotionTokens.PressScale),
        label = "toggle_knob_stretch_y"
    )

    val trackTint = if (animatedFraction > 0.5f) {
        tokens.color.accentSuccess
    } else {
        tokens.glassBaseTint
    }

    val updatedOnChange by rememberUpdatedState(onCheckedChange)
    val updatedChecked by rememberUpdatedState(checked)
    val updatedHaptics by rememberUpdatedState(haptics)

    val knobBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFFE2E8F0).copy(alpha = 0.90f)
            )
        )
    }
    val knobRim = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color.White.copy(alpha = 0.35f)
            )
        )
    }

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .then(
                if (contentDescription != null)
                    Modifier.semantics { this.contentDescription = contentDescription }
                else Modifier
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = {
                        updatedHaptics.fire(HapticCue.TOGGLE_SNAP)
                        updatedOnChange(!updatedChecked)
                    }
                )
            }
            .pointerInput(enabled, travelPx) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = if (updatedChecked) 1f else 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragFraction = (dragFraction + dragAmount / travelPx).coerceIn(0f, 1f)
                    },
                    onDragCancel = { isDragging = false },
                    onDragEnd = {
                        isDragging = false
                        val next = dragFraction >= 0.5f
                        if (next != updatedChecked) {
                            updatedHaptics.fire(HapticCue.TOGGLE_SNAP)
                            updatedOnChange(next)
                        }
                    }
                )
            }
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight),
            variant = GlassVariant.REGULAR,
            tint = trackTint,
            cornerRadius = tokens.radius.capsule,
            elevation = 4.dp,
            lightDirX = -0.35f + (animatedFraction - 0.5f) * 0.4f,
            contentPadding = PaddingValues(0.dp)
        ) {}

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(pad)
                .size(knobSize)
                .graphicsLayer {
                    translationX = travelPx * animatedFraction
                    scaleX = stretchX
                    scaleY = stretchY
                    alpha = if (enabled) 1f else 0.45f
                }
                .clip(CircleShape)
                .background(knobBrush, CircleShape)
                .border(0.75.dp, knobRim, CircleShape)
        )
    }
}

@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    contentDescription: String? = null
) {
    val tokens = LocalDesignTokens.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current

    val trackHeight: Dp = 8.dp
    val thumbSize: Dp = 26.dp
    val range = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val normalized = ((value - valueRange.start) / range).coerceIn(0f, 1f)

    val updatedOnChange by rememberUpdatedState(onValueChange)
    val updatedHaptics by rememberUpdatedState(haptics)
    var lastStepIndex by remember { mutableIntStateOf(-1) }

    fun snapValue(fraction: Float): Pair<Float, Int> {
        val clamped = fraction.coerceIn(0f, 1f)
        if (steps <= 0) {
            return (valueRange.start + clamped * range) to -1
        }
        val intervals = steps + 1
        val idx = (clamped * intervals).roundToInt().coerceIn(0, intervals)
        val snapped = valueRange.start + (idx.toFloat() / intervals) * range
        return snapped.coerceIn(valueRange.start, valueRange.endInclusive) to idx
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(thumbSize + 8.dp)
            .then(
                if (contentDescription != null)
                    Modifier.semantics { this.contentDescription = contentDescription }
                else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val thumbPx = with(density) { thumbSize.toPx() }
        val travelPx = (widthPx - thumbPx).coerceAtLeast(1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(tokens.radius.capsule))
                .background(tokens.color.obsidianSurface.copy(alpha = 0.75f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = ((travelPx * normalized + thumbPx * 0.5f) / widthPx).coerceIn(0f, 1f))
                .height(trackHeight)
                .clip(RoundedCornerShape(tokens.radius.capsule))
                .background(tokens.color.accentPrimary.copy(alpha = if (enabled) 0.90f else 0.40f))
        )
        Box(
            modifier = Modifier
                .size(thumbSize)
                .graphicsLayer {
                    translationX = travelPx * normalized
                    alpha = if (enabled) 1f else 0.5f
                }
        ) {
            LiquidGlassSurface(
                modifier = Modifier.size(thumbSize),
                variant = GlassVariant.REGULAR,
                tint = Color.White,
                cornerRadius = tokens.radius.capsule,
                elevation = 6.dp,
                contentPadding = PaddingValues(0.dp)
            ) {}
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbSize + 8.dp)
                .pointerInput(enabled, valueRange, steps, widthPx) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val (snapped, idx) = snapValue(offset.x / widthPx)
                            lastStepIndex = idx
                            updatedOnChange(snapped)
                        },
                        onHorizontalDrag = { change, _ ->
                            val (snapped, idx) = snapValue(change.position.x / widthPx)
                            if (steps > 0 && idx != lastStepIndex) {
                                lastStepIndex = idx
                                updatedHaptics.fire(HapticCue.SLIDER_STEP)
                            }
                            updatedOnChange(snapped)
                        },
                        onDragEnd = {
                            if (steps <= 0) updatedHaptics.fire(HapticCue.SLIDER_STEP)
                        }
                    )
                }
                .pointerInput(enabled, valueRange, steps, widthPx) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val (snapped, idx) = snapValue(offset.x / widthPx)
                        lastStepIndex = idx
                        updatedOnChange(snapped)
                        updatedHaptics.fire(HapticCue.SLIDER_STEP)
                    }
                }
        )
    }
}

@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    leadingGlyph: (@Composable () -> Unit)? = null
) {
    LiquidGlassPill(
        text = text,
        onClick = onClick,
        modifier = modifier,
        accent = accent,
        enabled = enabled,
        leadingIcon = leadingGlyph
    )
}

@Composable
fun LiquidGlassSheetHeader(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val tokens = LocalDesignTokens.current
    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        variant = GlassVariant.REGULAR,
        tint = tokens.glassBaseTint,
        cornerRadius = tokens.radius.sheet,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                color = tokens.textPrimary,
                fontSize = tokens.typography.title,
                fontFamily = tokens.typography.sansFamily,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (trailing != null) {
                trailing()
                Spacer(Modifier.width(8.dp))
            }
            LiquidGlassIconTile(
                contentDescription = "Close",
                onClick = onDismiss,
                size = 36.dp
            ) {
                Text(
                    "×",
                    color = tokens.textPrimary,
                    fontSize = 18.sp
                )
            }
        }
    }
}

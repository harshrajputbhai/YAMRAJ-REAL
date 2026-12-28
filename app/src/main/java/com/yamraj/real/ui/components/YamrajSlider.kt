package com.yamraj.real.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import kotlin.math.roundToInt

@Composable
fun YamrajSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    label: String? = null,
    valueLabel: String? = null,
    steps: Int = 0,
    accentColor: Color? = null,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val accent = accentColor ?: Color(config.accentColor)
    val trackBg = if (config.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.10f)

    // Always capture freshest callbacks/ranges inside pointerInput gestures (prevents stale closures!)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val currentSteps by rememberUpdatedState(steps)
    val currentScrollHaptics by rememberUpdatedState(config.motion.hapticOnScrollTicks)
    val currentCtrl by rememberUpdatedState(ctrl)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var lastBucket by remember { mutableIntStateOf(-1) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val thumbRadiusDp by animateDpAsState(
        targetValue = if (dragging) 11.dp else 9.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "slider_thumb_r"
    )
    val trackHeightDp by animateDpAsState(
        targetValue = if (dragging) 10.dp else 7.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "slider_track_h"
    )

    fun mapOffsetToValue(x: Float): Float {
        val range = currentRange
        val st = currentSteps
        val localSpan = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
        val rawFrac = (x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val snapped = if (st > 0) {
            (rawFrac * st).roundToInt() / st.toFloat()
        } else {
            rawFrac
        }
        val bucket = if (st > 0) (snapped * st).roundToInt() else (snapped * 24f).roundToInt()
        if (currentScrollHaptics && bucket != lastBucket) {
            lastBucket = bucket
            currentCtrl.haptic(HapticKind.SLIDER_TICK)
        }
        return range.start + snapped * localSpan
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank() || !valueLabel.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(config.textPrimary)
                )
                if (!valueLabel.isNullOrBlank()) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = accent
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 4.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        lastBucket = -1
                        currentOnValueChange(mapOffsetToValue(offset.x))
                        currentOnFinished?.invoke()
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            lastBucket = -1
                            currentOnValueChange(mapOffsetToValue(offset.x))
                        },
                        onDragEnd = {
                            dragging = false
                            currentOnFinished?.invoke()
                        },
                        onDragCancel = {
                            dragging = false
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            currentOnValueChange(mapOffsetToValue(change.position.x))
                        }
                    )
                }
        ) {
            val th = trackHeightDp.toPx()
            val tr = thumbRadiusDp.toPx()
            val cy = size.height / 2f
            val pad = tr * 0.65f
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cx = pad + fraction * usableW

            drawRoundRect(
                color = trackBg,
                topLeft = Offset(pad, cy - th / 2f),
                size = Size(usableW, th),
                cornerRadius = CornerRadius(th / 2f, th / 2f)
            )

            val activeW = (cx - pad).coerceAtLeast(0f)
            if (activeW > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.78f), accent)
                    ),
                    topLeft = Offset(pad, cy - th / 2f),
                    size = Size(activeW, th),
                    cornerRadius = CornerRadius(th / 2f, th / 2f)
                )
            }

            if (steps in 2..12) {
                for (s in 0..steps) {
                    val sx = pad + (s / steps.toFloat()) * usableW
                    drawCircle(
                        color = if (sx <= cx) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f),
                        radius = 2.dp.toPx(),
                        center = Offset(sx, cy)
                    )
                }
            }

            if (dragging) {
                drawCircle(
                    color = accent.copy(alpha = 0.24f),
                    radius = tr + 6.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }

            drawCircle(
                color = Color.White,
                radius = tr,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = accent,
                radius = tr * 0.42f,
                center = Offset(cx, cy)
            )
        }
    }
}

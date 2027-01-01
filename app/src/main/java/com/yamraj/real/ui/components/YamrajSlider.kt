package com.yamraj.real.ui.components

import android.os.SystemClock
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
import com.yamraj.real.core.design.SoundEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs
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
    val mono = LocalYamrajMonoFamily.current
    val density = LocalDensity.current
    val feedbackScope = rememberCoroutineScope()
    val accent = accentColor ?: Color(config.accentColor)
    val trackBg = if (config.isDark) Color.White.copy(alpha = 0.16f) else Color(0xFF0F172A).copy(alpha = 0.14f)
    val dotTint = if (config.isDark) Color.White else Color(0xFF0F172A)

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val currentSteps by rememberUpdatedState(steps)
    val currentScrollHaptics by rememberUpdatedState(config.motion.hapticOnScrollTicks)
    val currentCtrl by rememberUpdatedState(ctrl)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    var lastBucket by remember { mutableIntStateOf(-1) }
    var lastEmitMs by remember { mutableLongStateOf(0L) }
    var lastEmittedValue by remember { mutableFloatStateOf(value) }
    var dragVelocityPx by remember { mutableFloatStateOf(0f) }

    val displayValue = if (dragging) dragValue else value
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((displayValue - valueRange.start) / span).coerceIn(0f, 1f)

    val thumbRadiusDp by animateDpAsState(if (dragging) 11.dp else 9.dp, spring(0.72f, 560f), label = "slider_thumb_r")
    val tiltDeg by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (dragging && !config.motion.reduceMotion) (dragVelocityPx * 0.45f).coerceIn(-14f, 14f) else 0f,
        animationSpec = spring(0.65f, 420f),
        label = "slider_vel_tilt"
    )
    val trackHeightDp by animateDpAsState(if (dragging) 10.dp else 7.dp, spring(0.78f, 520f), label = "slider_track_h")
    val padPx = with(density) { (9.dp * 0.65f).toPx() }

    fun fireTickAsync() {
        val doHaptic = currentScrollHaptics
        val c = currentCtrl
        feedbackScope.launch(Dispatchers.Default) {
            if (doHaptic) c.haptic(HapticKind.SLIDER_TICK)
            c.sound(SoundEvent.SLIDER)
        }
    }

    fun mapOffsetToValue(x: Float): Float {
        val range = currentRange
        val st = currentSteps
        val localSpan = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
        // Aligned strictly with drawn track insets so thumb lands exactly under finger!
        val usableW = (widthPx - padPx * 2f).coerceAtLeast(1f)
        val rawFrac = ((x - padPx) / usableW).coerceIn(0f, 1f)
        val snapped = if (st > 0) (rawFrac * st).roundToInt() / st.toFloat() else rawFrac
        val bucket = if (st > 0) (snapped * st).roundToInt() else (snapped * 24f).roundToInt()
        if (bucket != lastBucket) {
            lastBucket = bucket
            fireTickAsync()
        }
        return range.start + snapped * localSpan
    }

    fun emitLive(nextVal: Float, force: Boolean) {
        val now = SystemClock.uptimeMillis()
        val st = currentSteps
        val localSpan = (currentRange.endInclusive - currentRange.start).coerceAtLeast(0.0001f)
        val changedEnough = st > 0 || abs(nextVal - lastEmittedValue) >= localSpan * 0.002f
        if (force || (changedEnough && now - lastEmitMs >= 16L)) {
            lastEmitMs = now
            lastEmittedValue = nextVal
            currentOnValueChange(nextVal)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank() || !valueLabel.isNullOrBlank()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label ?: "", style = MaterialTheme.typography.labelLarge, color = Color(config.textPrimary))
                if (!valueLabel.isNullOrBlank()) {
                    Text(
                        text = valueLabel,
                        style = FontManager.tabular(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), mono),
                        color = accent
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Box(modifier = Modifier.fillMaxWidth()) {
        if (dragging && !valueLabel.isNullOrBlank()) {
            val pillX = with(density) { (padPx + fraction * (widthPx - padPx * 2f).coerceAtLeast(1f)).toDp() }
            Box(
                modifier = Modifier
                    .offset(x = (pillX - 20.dp).coerceAtLeast(0.dp), y = (-26).dp)
                    .graphicsLayer { rotationZ = tiltDeg }
                    .background(
                        Brush.verticalGradient(listOf(accent.copy(alpha = 0.88f), accent.copy(alpha = 0.65f))),
                        CircleShape
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valueLabel,
                    style = FontManager.tabular(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), mono),
                    color = Color.White,
                    maxLines = 1
                )
            }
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
                        val nextVal = mapOffsetToValue(offset.x)
                        dragValue = nextVal
                        emitLive(nextVal, force = true)
                        currentOnFinished?.invoke()
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            lastBucket = -1
                            lastEmitMs = 0L
                            val nextVal = mapOffsetToValue(offset.x)
                            dragValue = nextVal
                            emitLive(nextVal, force = true)
                        },
                        onDragEnd = {
                            emitLive(dragValue, force = true)
                            dragging = false
                            dragVelocityPx = 0f
                            currentOnFinished?.invoke()
                        },
                        onDragCancel = {
                            emitLive(dragValue, force = true)
                            dragging = false
                            dragVelocityPx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragVelocityPx = dragAmount
                            val nextVal = mapOffsetToValue(change.position.x)
                            dragValue = nextVal
                            emitLive(nextVal, force = false)
                        }
                    )
                }
        ) {
            val th = trackHeightDp.toPx()
            val tr = thumbRadiusDp.toPx()
            val cy = size.height / 2f
            val pad = padPx
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cx = pad + fraction * usableW

            val trackCorner = CornerRadius(th / 2f, th / 2f)
            drawRoundRect(trackBg, Offset(pad, cy - th / 2f), Size(usableW, th), trackCorner)
            // Subtle hairline rim on frosted track
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.30f))),
                topLeft = Offset(pad, cy - th / 2f),
                size = Size(usableW, th),
                cornerRadius = trackCorner,
                style = Stroke(width = 0.8.dp.toPx())
            )
            val activeW = (cx - pad).coerceAtLeast(0f)
            if (activeW > 1f) {
                drawRoundRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.78f), accent)), Offset(pad, cy - th / 2f), Size(activeW, th), trackCorner)
            }
            if (steps in 2..12) {
                for (s in 0..steps) {
                    val sx = pad + (s / steps.toFloat()) * usableW
                    drawCircle(
                        color = if (sx <= cx) Color.White.copy(alpha = 0.72f) else dotTint.copy(alpha = 0.30f),
                        radius = 2.dp.toPx(),
                        center = Offset(sx, cy)
                    )
                }
            }
            val knobW = if (dragging) tr * 2.95f else tr * 2.35f
            val knobH = if (dragging) tr * 2.15f else tr * 1.90f
            val knobTL = Offset(cx - knobW / 2f, cy - knobH / 2f)
            val knobSize = Size(knobW, knobH)
            val knobCorner = CornerRadius(knobH / 2f, knobH / 2f)
            if (dragging) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.24f),
                    topLeft = Offset(knobTL.x - 5.dp.toPx(), knobTL.y - 5.dp.toPx()),
                    size = Size(knobW + 10.dp.toPx(), knobH + 10.dp.toPx()),
                    cornerRadius = CornerRadius((knobH + 10.dp.toPx()) / 2f, (knobH + 10.dp.toPx()) / 2f)
                )
            }
            // Drop shadow + translucent Liquid Glass capsule knob
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(knobTL.x, knobTL.y + 1.5.dp.toPx()),
                size = knobSize,
                cornerRadius = knobCorner
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = if (dragging) listOf(Color.White.copy(alpha = 0.56f), Color.White.copy(alpha = 0.22f))
                    else listOf(Color.White.copy(alpha = 0.96f), Color(0xFFE4EAF3).copy(alpha = 0.88f)),
                    startY = knobTL.y,
                    endY = knobTL.y + knobH
                ),
                topLeft = knobTL,
                size = knobSize,
                cornerRadius = knobCorner
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.30f)),
                    startY = knobTL.y,
                    endY = knobTL.y + knobH
                ),
                topLeft = knobTL,
                size = knobSize,
                cornerRadius = knobCorner,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        }
    }
}

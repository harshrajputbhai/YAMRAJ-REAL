package com.yamraj.real.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.HapticsEngine
import com.yamraj.real.core.design.LocalMotionConfig

@Composable
fun YamrajSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val motion = LocalMotionConfig.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    var lastBucket by remember { mutableIntStateOf(-1) }
    val onChangeState by rememberUpdatedState(onValueChange)
    val motionState by rememberUpdatedState(motion)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun updateAt(x: Float) {
        if (size.width <= 0) return
        val f = (x / size.width).coerceIn(0f, 1f)
        val bucket = (f * 20f).toInt()
        if (bucket != lastBucket) {
            lastBucket = bucket
            if (motionState.hapticsEnabled) {
                HapticsEngine.tick(context, motionState.hapticStrength)
            }
        }
        onChangeState(valueRange.start + f * span)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { size = it }
            .pointerInput(valueRange) {
                detectTapGestures { pos -> updateAt(pos.x) }
            }
            .pointerInput(valueRange) {
                detectDragGestures { change, _ ->
                    change.consume()
                    updateAt(change.position.x)
                }
            }
    ) {
        val trackH = 6.dp.toPx()
        val thumbR = 9.dp.toPx()
        val usableW = (this.size.width - thumbR * 2f).coerceAtLeast(1f)
        val cy = this.size.height / 2f
        val tx = thumbR + fraction * usableW

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(thumbR, cy - trackH / 2f),
            size = Size(usableW, trackH),
            cornerRadius = CornerRadius(trackH / 2f)
        )
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(thumbR, cy - trackH / 2f),
            size = Size((tx - thumbR).coerceAtLeast(0f), trackH),
            cornerRadius = CornerRadius(trackH / 2f)
        )
        drawCircle(
            color = activeColor.copy(alpha = 0.28f),
            radius = thumbR + 4.dp.toPx(),
            center = Offset(tx, cy)
        )
        drawCircle(
            color = Color.White,
            radius = thumbR,
            center = Offset(tx, cy)
        )
    }
}

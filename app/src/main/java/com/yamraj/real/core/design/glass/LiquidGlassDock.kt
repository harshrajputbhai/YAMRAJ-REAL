package com.yamraj.real.core.design.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.tokens.HapticCue
import com.yamraj.real.core.design.tokens.LocalDesignTokens
import com.yamraj.real.core.design.tokens.LocalHaptics
import com.yamraj.real.core.design.tokens.MotionTokens
import kotlin.math.roundToInt

@Immutable
data class LiquidDockTab(
    val id: String,
    val label: String,
    val icon: @Composable (selected: Boolean) -> Unit
)

/**
 * Apple iOS 27 Floating Capsule Dock (120Hz zero-relayout GPU translation).
 */
@Composable
fun LiquidGlassDock(
    tabs: List<LiquidDockTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dockHeight: Dp = 64.dp
) {
    if (tabs.isEmpty()) return

    val tokens = LocalDesignTokens.current
    val a11y = tokens.accessibility
    val haptics = LocalHaptics.current
    val density = LocalDensity.current

    val clampedIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    var isDragging by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(clampedIndex.toFloat()) }
    var lastDetent by remember { mutableIntStateOf(clampedIndex) }

    val activePos by animateFloatAsState(
        targetValue = if (isDragging) dragIndexFloat else clampedIndex.toFloat(),
        animationSpec = MotionTokens.respectMotion(
            a11y.reduceMotion,
            if (isDragging) MotionTokens.DragFollow else MotionTokens.TabDetent
        ),
        label = "dock_active_pos"
    )

    val stretchX by animateFloatAsState(
        targetValue = if (isDragging && !a11y.reduceMotion) 1.07f else 1f,
        animationSpec = MotionTokens.respectMotion(a11y.reduceMotion, MotionTokens.CapsuleMorph),
        label = "dock_stretch_x"
    )

    val updatedOnSelect by rememberUpdatedState(onSelect)
    val updatedHaptics by rememberUpdatedState(haptics)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(dockHeight),
        variant = GlassVariant.REGULAR,
        tint = tokens.glassBaseTint,
        cornerRadius = tokens.radius.capsule,
        elevation = 14.dp,
        contentPadding = PaddingValues(4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabs.size) {
                    val slotWidth = (size.width.toFloat() / tabs.size).coerceAtLeast(1f)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val idx = (offset.x / slotWidth - 0.5f).coerceIn(0f, tabs.lastIndex.toFloat())
                            dragIndexFloat = idx
                            lastDetent = idx.roundToInt()
                        },
                        onHorizontalDrag = { change, _ ->
                            val idx = (change.position.x / slotWidth - 0.5f).coerceIn(0f, tabs.lastIndex.toFloat())
                            dragIndexFloat = idx
                            val detent = idx.roundToInt().coerceIn(0, tabs.lastIndex)
                            if (detent != lastDetent) {
                                lastDetent = detent
                                updatedHaptics.fire(HapticCue.TAB_DETENT)
                            }
                        },
                        onDragCancel = { isDragging = false },
                        onDragEnd = {
                            isDragging = false
                            val target = dragIndexFloat.roundToInt().coerceIn(0, tabs.lastIndex)
                            updatedHaptics.fire(HapticCue.BUTTON_CONFIRM)
                            updatedOnSelect(target)
                        }
                    )
                }
        ) {
            val slotWidthDp = maxWidth / tabs.size
            val slotWidthPx = with(density) { slotWidthDp.toPx() }
            val pillShape = RoundedCornerShape(tokens.radius.capsule)

            val lensBrush = remember(tokens.color.accentPrimary) {
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.color.accentPrimary.copy(alpha = 0.42f),
                        tokens.color.accentPrimary.copy(alpha = 0.20f)
                    )
                )
            }
            val lensRim = remember {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.14f)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .width(slotWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = activePos * slotWidthPx
                        scaleX = stretchX
                    }
                    .clip(pillShape)
                    .background(lensBrush, pillShape)
                    .border(0.85.dp, lensRim, pillShape)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = if (isDragging) {
                        dragIndexFloat.roundToInt() == index
                    } else {
                        clampedIndex == index
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (index != clampedIndex) {
                                        updatedHaptics.fire(HapticCue.TAB_DETENT)
                                        updatedOnSelect(index)
                                    }
                                }
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        tab.icon(isSelected)
                        Text(
                            text = tab.label,
                            color = if (isSelected) tokens.textPrimary else tokens.textSecondary,
                            fontSize = tokens.typography.badge,
                            fontFamily = tokens.typography.sansFamily,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

package com.yamraj.real.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yamraj.real.core.design.DockStyle
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.toComposeColor
import com.yamraj.real.core.design.yamrajSurfaceCard
import kotlin.math.abs
import kotlin.math.roundToInt

data class DockItem(
    val index: Int,
    val label: String,
    val icon: ImageVector
)

@Composable
fun ElasticDock(
    items: List<DockItem>,
    currentPage: Int,
    pagerOffsetFraction: Float,
    config: ThemeConfig,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (config.dockStyle == DockStyle.HIDDEN || items.isEmpty()) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val lastIdx = (items.size - 1).coerceAtLeast(1)

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(currentPage.toFloat()) }
    var lastHapticTab by remember { mutableIntStateOf(currentPage) }

    val onSelectState by rememberUpdatedState(onSelect)
    val motionState by rememberUpdatedState(config.motion)

    val livePagePos = (currentPage + pagerOffsetFraction).coerceIn(0f, lastIdx.toFloat())
    val targetPos = if (isDragging) dragPos else livePagePos

    val animatedPos by animateFloatAsState(
        targetValue = targetPos,
        animationSpec = config.motion.spec(),
        label = "dock_pos"
    )

    val displayPos = if (isDragging) dragPos else animatedPos
    val travelFrac = abs(displayPos - displayPos.roundToInt()) * 2f
    val pillScaleX = if (config.motion.reduceMotion) 1f else 1f + travelFrac * 0.14f
    val pillScaleY = if (config.motion.reduceMotion) 1f else 1f - travelFrac * 0.08f

    val isFloating = config.dockStyle == DockStyle.FLOATING_GLASS
    val cornerDp = if (isFloating) config.dockCornerRadiusDp.dp else 0.dp
    val accent = config.accentColor.toComposeColor()
    val glow = config.glowColor.toComposeColor()
    val muted = config.textMuted.toComposeColor()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isFloating) {
                    Modifier
                        .padding(horizontal = config.outerPaddingDp.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .yamrajSurfaceCard(
                    config = config,
                    cornerRadiusDp = cornerDp,
                    accentHighlight = false
                )
                .then(if (isFloating) Modifier else Modifier.navigationBarsPadding())
                .height(66.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(items.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            if (trackWidthPx <= 0f) return@detectHorizontalDragGestures
                            isDragging = true
                            val initial = ((start.x / trackWidthPx) * items.size - 0.5f)
                                .coerceIn(0f, lastIdx.toFloat())
                            dragPos = initial
                            lastHapticTab = initial.roundToInt()
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectHorizontalDragGestures
                            val settled = dragPos.roundToInt().coerceIn(0, items.lastIndex)
                            isDragging = false
                            onSelectState(settled)
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onHorizontalDrag = { change, _ ->
                            if (trackWidthPx <= 0f) return@detectHorizontalDragGestures
                            change.consume()
                            val next = ((change.position.x / trackWidthPx) * items.size - 0.5f)
                                .coerceIn(0f, lastIdx.toFloat())
                            dragPos = next
                            val nearest = next.roundToInt().coerceIn(0, items.lastIndex)
                            if (nearest != lastHapticTab && motionState.hapticsEnabled) {
                                lastHapticTab = nearest
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    )
                }
        ) {
            if (trackWidthPx > 0f) {
                val segmentPx = trackWidthPx / items.size
                val segmentDp = with(density) { segmentPx.toDp() }
                val xOffset = (displayPos * segmentPx).roundToInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(xOffset, 0) }
                        .width(segmentDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pillScaleX
                            scaleY = pillScaleY
                        }
                        .clip(RoundedCornerShape((config.dockCornerRadiusDp - 6f).coerceAtLeast(8f).dp))
                        .drawBehind {
                            if (config.glowIntensity > 0.02f) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            glow.copy(alpha = (0.34f * config.glowIntensity).coerceAtMost(0.45f)),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = size.maxDimension * 0.72f
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.maxDimension * 0.72f
                                )
                            }
                        }
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    accent.copy(alpha = 0.22f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = (0.38f + config.rimHighlightAlpha * 0.4f).coerceAtMost(0.75f)),
                                    accent.copy(alpha = 0.42f)
                                )
                            ),
                            shape = RoundedCornerShape((config.dockCornerRadiusDp - 6f).coerceAtLeast(8f).dp)
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEach { item ->
                    val distance = abs(displayPos - item.index).coerceIn(0f, 1f)
                    val active = distance < 0.45f
                    val iconTint by animateColorAsState(
                        targetValue = if (active) accent else muted,
                        animationSpec = config.motion.spec(),
                        label = "dock_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (active && !config.motion.reduceMotion) 1.08f else 0.96f,
                        animationSpec = config.motion.spec(),
                        label = "dock_icon_scale"
                    )
                    val interaction = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                if (config.motion.hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelect(item.index)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) config.textPrimary.toComposeColor() else muted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

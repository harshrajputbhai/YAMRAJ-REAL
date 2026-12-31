package com.yamraj.real.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.DockTabId
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.glass.RealBackdropGlassSurface
import com.yamraj.real.core.design.yamrajSurface

@Composable
fun ElasticDock(
    selectedTab: DockTabId,
    onSelect: (DockTabId) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val tabs = DockTabId.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val dockShape = RoundedCornerShape(config.dockRadiusDp.dp)
    val innerRadius = (config.dockRadiusDp - 5f).coerceAtLeast(10f).dp
    val accent = Color(config.accentColor)
    val bgOpaque = Color(ThemeConfig.enforceOpaque(config.bgColor))

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentCtrl by rememberUpdatedState(ctrl)
    var dockWidthPx by remember { mutableFloatStateOf(1f) }
    var lastScrubIdx by remember { mutableIntStateOf(selectedIndex) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.55f to bgOpaque.copy(alpha = 0.14f),
                    1.0f to bgOpaque.copy(alpha = 0.30f)
                )
            )
            .navigationBarsPadding()
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 14.dp,
                bottom = config.layout.dockBottomOffsetDp.dp
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            RealBackdropGlassSurface(
                modifier = Modifier.matchParentSize(),
                tint = Color(config.surfaceElevated),
                cornerRadius = config.dockRadiusDp.dp,
                blurRadius = if (config.surfaceMode.name == "OLED_SOLID") 0.dp else 18.dp,
                tintAlpha = if (config.isDark) 0.26f else 0.36f,
                refractionDp = 10.dp,
                dispersion = 0.14f,
                shadowElevation = 14.dp,
                sampleContentLayer = true
            ) {}
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(dockShape)
                .onSizeChanged { dockWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(tabs.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { lastScrubIdx = -1 },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val idx = ((change.position.x / dockWidthPx.coerceAtLeast(1f)) * tabs.size)
                                .toInt()
                                .coerceIn(0, tabs.lastIndex)
                            if (idx != lastScrubIdx) {
                                lastScrubIdx = idx
                                currentCtrl.haptic(HapticKind.SLIDER_TICK)
                                currentCtrl.sound(SoundEvent.DOCK)
                                currentOnSelect(tabs[idx])
                            }
                        }
                    )
                }
                .padding(5.dp)
        ) {
            val slotW = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotW * selectedIndex,
                animationSpec = if (config.motion.reduceMotion) tween(60) else spring(
                    dampingRatio = config.motion.dampingRatio,
                    stiffness = config.motion.stiffness
                ),
                label = "dock_pill_offset"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(innerRadius))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.42f),
                                accent.copy(alpha = 0.14f)
                            )
                        ),
                        RoundedCornerShape(innerRadius)
                    )
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.36f),
                                Color.Transparent
                            )
                        ),
                        RoundedCornerShape(innerRadius)
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    accent.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.18f)
                                )
                            )
                        ),
                        RoundedCornerShape(innerRadius)
                    )
            )

            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val label = config.brand.labelFor(tab)
                    val elemOverride = config.brand.fontFor(tab)
                    val customTint = elemOverride.colorArgb?.let { Color(it) }
                    val icon = when (tab) {
                        DockTabId.HOME -> YamrajIcons.Home
                        DockTabId.LABS -> YamrajIcons.Labs
                        DockTabId.SETTINGS -> YamrajIcons.Studio
                    }
                    val baseLabelStyle = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    )
                    val scopedStyle = remember(
                        context,
                        config.fontSource,
                        config.importedFontPath,
                        config.lineHeightMultiplier,
                        elemOverride,
                        isSelected,
                        baseLabelStyle
                    ) {
                        FontManager.resolveElementTextStyle(context, config, baseLabelStyle, elemOverride)
                    }
                    val activeTextColor = customTint ?: Color(config.textPrimary)
                    val inactiveTextColor = customTint?.copy(alpha = 0.70f) ?: Color(config.textSecondary)
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) activeTextColor else inactiveTextColor,
                        animationSpec = tween(config.motion.effectiveDuration(180)),
                        label = "dock_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.14f else 0.94f,
                        animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f),
                        label = "dock_icon_scale"
                    )
                    val iconLift by animateDpAsState(
                        targetValue = if (isSelected) (-2).dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = 440f),
                        label = "dock_icon_lift"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(innerRadius))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (tab != selectedTab) {
                                    ctrl.haptic(HapticKind.CLICK)
                                    ctrl.sound(SoundEvent.DOCK)
                                } else {
                                    ctrl.haptic(HapticKind.TICK)
                                    ctrl.sound(SoundEvent.TICK)
                                }
                                onSelect(tab)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (isSelected) (customTint ?: accent) else tint,
                            modifier = Modifier
                                .size(21.dp)
                                .offset(y = iconLift)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = label,
                            style = scopedStyle,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        }
    }
}

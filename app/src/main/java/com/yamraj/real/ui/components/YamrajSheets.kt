package com.yamraj.real.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import java.util.Locale

@Composable
fun YamrajMorphSheet(
    visible: Boolean,
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    var dragY by remember(visible) { mutableFloatStateOf(0f) }
    val animOffsetY by animateFloatAsState(
        targetValue = dragY.coerceAtLeast(0f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
        label = "morph_sheet_drag"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    ctrl.haptic(HapticKind.TICK)
                    onDismiss()
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = config.motion.dampingRatio,
                        stiffness = config.motion.stiffness
                    )
                ) { it },
                exit = slideOutVertically(tween(180)) { it }
            ) {
                val shape = RoundedCornerShape(
                    topStart = (config.cardRadiusDp + 6f).dp,
                    topEnd = (config.cardRadiusDp + 6f).dp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = animOffsetY }
                        .yamrajSurface(config, shape = shape, elevated = true)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragY > 170f) {
                                        ctrl.haptic(HapticKind.TICK)
                                        onDismiss()
                                    }
                                    dragY = 0f
                                },
                                onDragCancel = { dragY = 0f },
                                onVerticalDrag = { _, delta ->
                                    dragY = (dragY + delta).coerceAtLeast(0f)
                                }
                            )
                        }
                        .navigationBarsPadding()
                        .padding(bottom = (config.layout.dockBottomOffsetDp + 76f).dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                            if (!subtitle.isNullOrBlank()) {
                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(config.surfaceElevated), CircleShape)
                                .clickable {
                                    ctrl.haptic(HapticKind.TICK)
                                    ctrl.sound(SoundEvent.TICK)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(YamrajIcons.Close, "Close", tint = Color(config.textSecondary), modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    content()
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun TileMicroInspectorSheet(
    moduleKey: String?,
    moduleLabel: String,
    onDismiss: () -> Unit,
    onOpenModule: () -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val isVisible = moduleKey != null
    val key = moduleKey ?: "STUDIO"

    YamrajMorphSheet(
        visible = isVisible,
        title = "$moduleLabel Inspector",
        subtitle = "Long-press live tweak • instant preview",
        onDismiss = onDismiss
    ) {
        YamrajSlider(
            value = config.tileRadiusDp,
            onValueChange = { r -> ctrl.updateConfig { it.copy(tileRadiusDp = r) } },
            valueRange = 6f..36f,
            label = "Tile Radius",
            valueLabel = "${config.tileRadiusDp.toInt()} dp"
        )
        YamrajSlider(
            value = config.layout.iconSizeDp,
            onValueChange = { s -> ctrl.updateConfig { it.copy(layout = it.layout.copy(iconSizeDp = s)) } },
            valueRange = 18f..34f,
            label = "Icon Size",
            valueLabel = "${config.layout.iconSizeDp.toInt()} dp"
        )
        YamrajSlider(
            value = config.layout.borderWidthDp,
            onValueChange = { b -> ctrl.updateConfig { it.copy(layout = it.layout.copy(borderWidthDp = b)) } },
            valueRange = 0.5f..2.5f,
            label = "Border Thickness",
            valueLabel = String.format(Locale.US, "%.1f dp", config.layout.borderWidthDp)
        )
        YamrajSlider(
            value = config.rimOpacity,
            onValueChange = { r -> ctrl.updateConfig { it.copy(rimOpacity = r) } },
            valueRange = 0f..0.60f,
            label = "Glass Top Rim",
            valueLabel = "${(config.rimOpacity * 100).toInt()}%"
        )

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val isFirst = config.layout.moduleOrder.indexOf(key) <= 0
            val isLast = config.layout.moduleOrder.indexOf(key) >= config.layout.moduleOrder.lastIndex
            YamrajPrimaryButton(
                text = "Move Left",
                icon = YamrajIcons.ArrowUp,
                outlined = true,
                enabled = !isFirst,
                onClick = {
                    ctrl.updateConfig { cur ->
                        val ord = cur.layout.moduleOrder.toMutableList()
                        val idx = ord.indexOf(key)
                        if (idx > 0) {
                            ord[idx] = ord[idx - 1].also { ord[idx - 1] = ord[idx] }
                        }
                        cur.copy(layout = cur.layout.copy(moduleOrder = ord))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            YamrajPrimaryButton(
                text = "Move Right",
                icon = YamrajIcons.ArrowDown,
                outlined = true,
                enabled = !isLast,
                onClick = {
                    ctrl.updateConfig { cur ->
                        val ord = cur.layout.moduleOrder.toMutableList()
                        val idx = ord.indexOf(key)
                        if (idx in 0 until ord.lastIndex) {
                            ord[idx] = ord[idx + 1].also { ord[idx + 1] = ord[idx] }
                        }
                        cur.copy(layout = cur.layout.copy(moduleOrder = ord))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (key != "STUDIO") {
                YamrajPrimaryButton(
                    text = "Hide Tile",
                    icon = YamrajIcons.EyeOff,
                    outlined = true,
                    containerColor = Color(config.warningColor),
                    onClick = {
                        ctrl.updateConfig { cur ->
                            cur.copy(layout = cur.layout.copy(hiddenModules = (cur.layout.hiddenModules + key).distinct()))
                        }
                        ctrl.notifyToast("Hidden (restore in Studio → Layout)")
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            YamrajPrimaryButton(
                text = "Open $moduleLabel",
                onClick = {
                    onDismiss()
                    onOpenModule()
                },
                modifier = Modifier.weight(1.2f)
            )
        }
    }
}

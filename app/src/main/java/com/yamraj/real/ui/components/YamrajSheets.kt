package com.yamraj.real.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.TileOverride
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface

private val TILE_ACCENT_SWATCHES = listOf(
    0xFF22C55E.toInt(),
    0xFF38BDF8.toInt(),
    0xFF0A84FF.toInt(),
    0xFFA855F7.toInt(),
    0xFFF43F5E.toInt(),
    0xFFF59E0B.toInt(),
    0xFF14B8A6.toInt(),
    0xFF0F172A.toInt()
)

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
    val chromeContrast = if (config.isDark) Color.White else Color(0xFF0F172A)

    BackHandler(enabled = visible) { onDismiss() }

    var dragY by remember(visible) { mutableFloatStateOf(0f) }
    val animOffsetY by animateFloatAsState(dragY.coerceAtLeast(0f), spring(0.82f, 460f), label = "morph_sheet_drag")

    AnimatedVisibility(visible = visible, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    ctrl.haptic(HapticKind.TICK); onDismiss()
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(spring(config.motion.dampingRatio, config.motion.stiffness)) { it },
                exit = slideOutVertically(tween(180)) { it }
            ) {
                val shape = RoundedCornerShape((config.cardRadiusDp + 6f).dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = (config.layout.dockBottomOffsetDp + 86f).dp)
                        .graphicsLayer { translationY = animOffsetY }
                        .yamrajSurface(config, shape = shape, elevated = true, alphaFloor = 0.96f)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    // Drag-to-dismiss attached ONLY to handle + header so verticalScroll body never collides!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragY > 120f) { ctrl.haptic(HapticKind.TICK); onDismiss() }
                                        dragY = 0f
                                    },
                                    onDragCancel = { dragY = 0f },
                                    onVerticalDrag = { _, delta -> dragY = (dragY + delta).coerceAtLeast(0f) }
                                )
                            }
                    ) {
                        Box(modifier = Modifier.align(Alignment.CenterHorizontally).width(42.dp).height(5.dp).clip(CircleShape).background(chromeContrast.copy(alpha = 0.34f)))
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                                if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                            }
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(config.surfaceElevated), CircleShape)
                                    .clickable { ctrl.haptic(HapticKind.TICK); ctrl.sound(SoundEvent.TICK); onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(YamrajIcons.Close, "Close", tint = Color(config.textSecondary), modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        content = content
                    )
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
    val curOv = config.layout.tileOverrides[key] ?: TileOverride()
    val chromeContrast = if (config.isDark) Color.White else Color(0xFF0F172A)

    YamrajMorphSheet(
        visible = isVisible,
        title = "$moduleLabel Tile Override",
        subtitle = "Drag header down or Back to close",
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = curOv.customLabel ?: "",
            onValueChange = { txt ->
                ctrl.updateConfig { c -> c.copy(layout = c.layout.withTileOverride(key, curOv.copy(customLabel = txt))) }
            },
            label = { Text("Custom Label (blank = default)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(config.accentColor),
                unfocusedBorderColor = Color(config.borderColor),
                focusedTextColor = Color(config.textPrimary),
                unfocusedTextColor = Color(config.textPrimary)
            )
        )

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = curOv.customSubtitle ?: "",
            onValueChange = { txt ->
                ctrl.updateConfig { c -> c.copy(layout = c.layout.withTileOverride(key, curOv.copy(customSubtitle = txt))) }
            },
            label = { Text("Custom Subtitle (blank = live badge)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(config.accentColor),
                unfocusedBorderColor = Color(config.borderColor),
                focusedTextColor = Color(config.textPrimary),
                unfocusedTextColor = Color(config.textPrimary)
            )
        )

        Spacer(Modifier.height(10.dp))
        Text("Tile Accent Color", style = MaterialTheme.typography.labelLarge, color = Color(config.textPrimary))
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TILE_ACCENT_SWATCHES.forEach { sw ->
                val sel = curOv.accentArgb == sw
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(sw), CircleShape)
                        .border(BorderStroke(if (sel) 2.5.dp else 1.dp, if (sel) chromeContrast else chromeContrast.copy(alpha = 0.28f)), CircleShape)
                        .clickable {
                            ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
                            ctrl.updateConfig { c -> c.copy(layout = c.layout.withTileOverride(key, curOv.copy(accentArgb = if (sel) null else sw))) }
                        }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        YamrajSlider(
            value = curOv.radiusDp ?: config.tileRadiusDp,
            onValueChange = { r ->
                ctrl.updateConfig { c -> c.copy(layout = c.layout.withTileOverride(key, curOv.copy(radiusDp = r))) }
            },
            valueRange = 6f..36f,
            label = if (curOv.radiusDp != null) "This Tile Radius (Custom)" else "This Tile Radius (Global)",
            valueLabel = "${(curOv.radiusDp ?: config.tileRadiusDp).toInt()} dp"
        )

        Text("This Tile Surface", style = MaterialTheme.typography.labelLarge, color = Color(config.textPrimary))
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YamrajChip("Global", curOv.surfaceMode == null, {
                ctrl.updateConfig { c -> c.copy(layout = c.layout.withTileOverride(key, curOv.copy(surfaceMode = null))) }
            })
            SurfaceMode.entries.forEach { mode ->
                YamrajChip(mode.label, curOv.surfaceMode == mode, {
                    ctrl.updateConfig { c -> c.copy(layout = c.layout.withTileOverride(key, curOv.copy(surfaceMode = mode))) }
                })
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val isFirst = config.layout.moduleOrder.indexOf(key) <= 0
            val isLast = config.layout.moduleOrder.indexOf(key) >= config.layout.moduleOrder.lastIndex
            YamrajPrimaryButton("Left", {
                ctrl.updateConfig { cur ->
                    val ord = cur.layout.moduleOrder.toMutableList()
                    val idx = ord.indexOf(key)
                    if (idx > 0) ord[idx] = ord[idx - 1].also { ord[idx - 1] = ord[idx] }
                    cur.copy(layout = cur.layout.copy(moduleOrder = ord))
                }
            }, icon = YamrajIcons.ArrowUp, outlined = true, enabled = !isFirst, modifier = Modifier.weight(1f))
            YamrajPrimaryButton("Right", {
                ctrl.updateConfig { cur ->
                    val ord = cur.layout.moduleOrder.toMutableList()
                    val idx = ord.indexOf(key)
                    if (idx in 0 until ord.lastIndex) ord[idx] = ord[idx + 1].also { ord[idx + 1] = ord[idx] }
                    cur.copy(layout = cur.layout.copy(moduleOrder = ord))
                }
            }, icon = YamrajIcons.ArrowDown, outlined = true, enabled = !isLast, modifier = Modifier.weight(1f))
            YamrajPrimaryButton("Reset", {
                ctrl.updateConfig { cur -> cur.copy(layout = cur.layout.withTileOverride(key, TileOverride())) }
                ctrl.notifyToast("Reset $moduleLabel tile")
            }, icon = YamrajIcons.Restore, outlined = true, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (key != "STUDIO") {
                YamrajPrimaryButton("Hide", {
                    ctrl.updateConfig { cur ->
                        cur.copy(layout = cur.layout.copy(hiddenModules = (cur.layout.hiddenModules + key).distinct()))
                    }
                    ctrl.notifyToast("Hidden (restore in Settings → Appearance)")
                    onDismiss()
                }, icon = YamrajIcons.EyeOff, outlined = true, containerColor = Color(config.warningColor), modifier = Modifier.weight(0.9f))
            }
            YamrajPrimaryButton("Open $moduleLabel", { onDismiss(); onOpenModule() }, modifier = Modifier.weight(1.3f))
        }
        Spacer(Modifier.height(6.dp))
    }
}

package com.yamraj.real.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HapticStrength
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabsScreen(modifier: Modifier = Modifier) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val accent = Color(config.accentColor)
    val motor = remember { ctrl.hapticsEngine.describeMotor() }

    var springOnRight by remember { mutableStateOf(false) }
    var cardExpanded by remember { mutableStateOf(false) }
    var rotX by remember { mutableFloatStateOf(0f) }
    var rotY by remember { mutableFloatStateOf(0f) }

    val animRotX by animateFloatAsState(
        targetValue = if (config.motion.enable3DTilt) rotX else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f),
        label = "tilt_x"
    )
    val animRotY by animateFloatAsState(
        targetValue = if (config.motion.enable3DTilt) rotY else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f),
        label = "tilt_y"
    )
    val density = LocalDensity.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp)
    ) {
        YamrajTopBar(
            title = "Labs",
            subtitle = "Spring physics, 3D tilt & Taptic haptics"
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Spring Motion Playground
            YamrajSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Spring Playground", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    Text(
                        text = "${config.motion.effectiveDuration(360)}ms",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = accent
                    )
                }
                Spacer(Modifier.height(8.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(CircleShape)
                        .background(Color(config.surfaceElevated), CircleShape)
                        .border(BorderStroke(1.dp, Color(config.borderColor)), CircleShape)
                        .clickable {
                            ctrl.haptic(HapticKind.CLICK)
                            springOnRight = !springOnRight
                        }
                        .padding(6.dp)
                ) {
                    val travel = (maxWidth - 42.dp).coerceAtLeast(0.dp)
                    val ballOffset by animateDpAsState(
                        targetValue = if (springOnRight) travel else 0.dp,
                        animationSpec = if (config.motion.reduceMotion) tween(60) else spring(
                            dampingRatio = config.motion.dampingRatio,
                            stiffness = config.motion.stiffness
                        ),
                        label = "spring_ball"
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = ballOffset)
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accent, CircleShape)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Tap track • stiffness ${config.motion.stiffness.toInt()} • damping ${String.format(java.util.Locale.US, "%.2f", config.motion.dampingRatio)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(config.textSecondary)
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MotionPreset.entries.forEach { preset ->
                        YamrajChip(
                            label = preset.label,
                            selected = config.motion.preset == preset,
                            onClick = {
                                ctrl.updateConfig {
                                    it.copy(
                                        motion = it.motion.copy(
                                            preset = preset,
                                            stiffness = preset.stiffness,
                                            dampingRatio = preset.dampingRatio,
                                            durationScale = preset.durationScale,
                                            staggerMs = preset.staggerMs,
                                            pressScale = preset.pressScale,
                                            reduceMotion = preset == MotionPreset.REDUCED
                                        )
                                    )
                                }
                                springOnRight = !springOnRight
                            }
                        )
                    }
                }
            }

            // Interactive 3D Touch Tilt Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationX = animRotX
                        rotationY = animRotY
                        cameraDistance = 12f * density.density
                    }
                    .clip(RoundedCornerShape(config.cardRadiusDp.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = 0.28f),
                                Color(config.surfaceElevated),
                                Color(config.accentSecondary).copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(
                        BorderStroke(1.2.dp, Color.White.copy(alpha = 0.28f)),
                        RoundedCornerShape(config.cardRadiusDp.dp)
                    )
                    .pointerInput(config.motion.enable3DTilt) {
                        detectDragGestures(
                            onDragEnd = { rotX = 0f; rotY = 0f },
                            onDragCancel = { rotX = 0f; rotY = 0f },
                            onDrag = { change, drag ->
                                change.consume()
                                rotY = (rotY + drag.x * 0.08f).coerceIn(-14f, 14f)
                                rotX = (rotX - drag.y * 0.08f).coerceIn(-12f, 12f)
                            }
                        )
                    }
                    .clickable {
                        ctrl.haptic(HapticKind.CLICK)
                        cardExpanded = !cardExpanded
                    }
                    .animateContentSize()
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "3D Tilt & Morph Preview",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(config.textPrimary)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Drag finger across card for live parallax tilt. Tap to morph height.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.textSecondary)
                    )
                    if (cardExpanded) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Surface: ${config.surfaceMode.label}  •  Tilt: ${if (config.motion.enable3DTilt) "Enabled" else "Off"}\nReady for Phase 5 Rive/Lottie & Phase 6 AGSL Liquid Glass.",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = accent
                        )
                    }
                }
            }

            // Taptic Haptics Deck
            YamrajSectionCard {
                Text("Taptic Haptics Deck", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Motor: ${motor.summary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary)
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HapticStrength.entries.forEach { hs ->
                        YamrajChip(
                            label = hs.label,
                            selected = config.motion.hapticStrength == hs,
                            onClick = {
                                ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticStrength = hs)) }
                                ctrl.hapticsEngine.play(HapticKind.CLICK, hs)
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    YamrajPrimaryButton("Tick", { ctrl.haptic(HapticKind.TICK) }, outlined = true)
                    YamrajPrimaryButton("Click", { ctrl.haptic(HapticKind.CLICK) }, outlined = true)
                    YamrajPrimaryButton("Heavy", { ctrl.haptic(HapticKind.HEAVY_CLICK) }, outlined = true)
                    YamrajPrimaryButton("Success", { ctrl.haptic(HapticKind.SUCCESS) }, outlined = true)
                    YamrajPrimaryButton("Warning", { ctrl.haptic(HapticKind.WARNING) }, outlined = true)
                }
            }

            // Live Surface Mode Gallery
            YamrajSectionCard {
                Text("Surface Modes", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SurfaceMode.entries.forEach { mode ->
                        val active = config.surfaceMode == mode
                        Box(
                            modifier = Modifier
                                .yamrajSurface(
                                    config.copy(surfaceMode = mode),
                                    shape = RoundedCornerShape(14.dp),
                                    accentHighlight = active
                                )
                                .clickable {
                                    ctrl.haptic(HapticKind.CLICK)
                                    ctrl.updateConfig { it.copy(surfaceMode = mode) }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) accent else Color(config.textPrimary)
                            )
                        }
                    }
                }
            }
        }
    }
}

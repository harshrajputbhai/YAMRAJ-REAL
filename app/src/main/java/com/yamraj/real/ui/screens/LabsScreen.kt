package com.yamraj.real.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.db.MotionAssetRecord
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.ClickSoundStyle
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HapticStrength
import com.yamraj.real.core.design.HeroAnimPreset
import com.yamraj.real.core.design.ImportResult
import com.yamraj.real.core.design.LiquidGlassEngine
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.MotionAssetEngine
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.ui.components.MotionStageCard
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabsScreen(
    db: YamrajDb,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val scope = rememberCoroutineScope()
    val accent = Color(config.accentColor)
    val motor = remember { ctrl.hapticsEngine.describeMotor() }

    var springOnRight by remember { mutableStateOf(false) }
    var cardExpanded by remember { mutableStateOf(false) }
    var rotX by remember { mutableFloatStateOf(0f) }
    var rotY by remember { mutableFloatStateOf(0f) }
    var assets by remember { mutableStateOf<List<MotionAssetRecord>>(emptyList()) }

    suspend fun reloadAssets() {
        assets = withContext(Dispatchers.IO) { db.getAllMotionAssets() }
    }

    LaunchedEffect(Unit) { reloadAssets() }

    val assetImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { MotionAssetEngine.importMotionAsset(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    withContext(Dispatchers.IO) {
                        db.insertMotionAsset(res.value.name, res.value.format, res.value.filePath, res.value.summary, res.value.fileSizeBytes)
                    }
                    reloadAssets()
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Stored ${res.value.format}: ${res.value.name}")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val animRotX by animateFloatAsState(if (config.motion.enable3DTilt) rotX else 0f, spring(0.7f, 360f), label = "tilt_x")
    val animRotY by animateFloatAsState(if (config.motion.enable3DTilt) rotY else 0f, spring(0.7f, 360f), label = "tilt_y")
    val density = LocalDensity.current

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 112.dp)) {
        YamrajTopBar(
            title = "Labs",
            subtitle = "Motion engine, SFX, shaders & .json/.riv slots"
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Live Procedural Motion Stage
            YamrajSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Live Motion Stage", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    YamrajChip(
                        label = if (config.anim.paused) "Play" else "Pause",
                        selected = !config.anim.paused,
                        leadingIcon = if (config.anim.paused) YamrajIcons.Play else YamrajIcons.Pause,
                        onClick = { ctrl.updateConfig { it.copy(anim = it.anim.copy(paused = !it.anim.paused)) } }
                    )
                }
                Spacer(Modifier.height(10.dp))
                MotionStageCard(
                    preset = if (config.anim.heroPreset == HeroAnimPreset.NONE) HeroAnimPreset.LIQUID_ORB else config.anim.heroPreset,
                    height = 132.dp,
                    speed = config.anim.speed,
                    paused = config.anim.paused
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroAnimPreset.entries.forEach { preset ->
                        YamrajChip(preset.label, config.anim.heroPreset == preset, {
                            ctrl.updateConfig { it.copy(anim = it.anim.copy(heroPreset = preset)) }
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                YamrajSlider(
                    value = config.anim.speed,
                    onValueChange = { s -> ctrl.updateConfig { it.copy(anim = it.anim.copy(speed = s)) } },
                    valueRange = 0.25f..2.5f,
                    label = "Playback Speed",
                    valueLabel = String.format(Locale.US, "%.2fx", config.anim.speed)
                )
            }

            // Lottie / Rive / AGSL Import Slots Registry
            YamrajSectionCard {
                Text("Animation & Shader Slots", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Import .json (Lottie/spec), .riv or .agsl files locally for .ympack.zip backup. Built-in procedural animations run natively with zero heavy binaries.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(10.dp))
                YamrajPrimaryButton(
                    text = "Import .json / .riv / .agsl",
                    icon = YamrajIcons.Plus,
                    outlined = true,
                    onClick = { assetImporter.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (assets.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    assets.forEach { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(config.surfaceElevated))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.name} (${rec.format})", style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                Text(rec.summary, style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                            }
                            Icon(YamrajIcons.Trash, "Remove", tint = Color(config.textMuted), modifier = Modifier.size(18.dp).clickable {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching { File(rec.filePath).delete() }
                                        db.deleteMotionAsset(rec.id)
                                    }
                                    reloadAssets()
                                }
                            })
                        }
                    }
                }
            }

            // Micro-Click SoundPool Deck
            YamrajSectionCard {
                Text("SoundPool Micro-Click Deck", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Synthesized 16-bit PCM clicks (44.1 kHz) synced with Taptic haptics", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClickSoundStyle.entries.forEach { st ->
                        YamrajChip(st.label, config.sound.clickStyle == st, {
                            ctrl.updateConfig { it.copy(sound = it.sound.copy(clickStyle = st)) }
                            ctrl.soundEngine.play(SoundEvent.CLICK, config.sound.copy(enabled = true, clickStyle = st))
                        })
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton("Click", { ctrl.soundEngine.play(SoundEvent.CLICK, config.sound.copy(enabled = true)) }, outlined = true)
                    YamrajPrimaryButton("Lock", { ctrl.soundEngine.play(SoundEvent.VAULT_LOCK, config.sound.copy(enabled = true)) }, outlined = true)
                    YamrajPrimaryButton("Unlock", { ctrl.soundEngine.play(SoundEvent.VAULT_UNLOCK, config.sound.copy(enabled = true)) }, outlined = true)
                    YamrajPrimaryButton("Success", { ctrl.soundEngine.play(SoundEvent.SUCCESS, config.sound.copy(enabled = true)) }, outlined = true)
                }
            }

            // Spring Motion Playground
            YamrajSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Spring Playground", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    Text("${config.motion.effectiveDuration(360)}ms", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace), color = accent)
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
                            ctrl.sound(SoundEvent.CLICK)
                            springOnRight = !springOnRight
                        }
                        .padding(6.dp)
                ) {
                    val travel = (maxWidth - 42.dp).coerceAtLeast(0.dp)
                    val ballOffset by animateDpAsState(
                        targetValue = if (springOnRight) travel else 0.dp,
                        animationSpec = if (config.motion.reduceMotion) tween(60) else spring(config.motion.dampingRatio, config.motion.stiffness),
                        label = "spring_ball"
                    )
                    Box(modifier = Modifier.offset(x = ballOffset).size(42.dp).clip(CircleShape).background(accent, CircleShape))
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotionPreset.entries.forEach { preset ->
                        YamrajChip(preset.label, config.motion.preset == preset, {
                            ctrl.updateConfig {
                                it.copy(motion = it.motion.copy(preset = preset, stiffness = preset.stiffness, dampingRatio = preset.dampingRatio, durationScale = preset.durationScale, staggerMs = preset.staggerMs, pressScale = preset.pressScale, reduceMotion = preset == MotionPreset.REDUCED))
                            }
                            springOnRight = !springOnRight
                        })
                    }
                }
            }

            // Interactive 3D Touch Tilt Liquid Glass Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationX = animRotX
                        rotationY = animRotY
                        cameraDistance = 12f * density.density
                    }
                    .clip(RoundedCornerShape(config.cardRadiusDp.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), Color(config.surfaceElevated), Color(config.accentSecondary).copy(alpha = 0.24f))))
                    .border(BorderStroke(1.2.dp, Color.White.copy(alpha = 0.30f)), RoundedCornerShape(config.cardRadiusDp.dp))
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
                    .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); cardExpanded = !cardExpanded }
                    .animateContentSize()
                    .padding(20.dp)
            ) {
                Column {
                    Text("3D Tilt & Liquid Glass Lab", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                    Spacer(Modifier.height(4.dp))
                    Text("Drag across card for parallax tilt. Tap to expand GPU status.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    if (cardExpanded) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "RenderEffect Blur: ${if (LiquidGlassEngine.supportsBackdropBlur) "Active (API 31+)" else "Fallback"}\nAGSL RuntimeShader: ${if (LiquidGlassEngine.supportsAgslShaders) "Active (API 33+)" else "Fallback"}\nTier: ${config.glass.gpuTier.label}",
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
                Text("Motor: ${motor.summary}", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HapticStrength.entries.forEach { hs ->
                        YamrajChip(hs.label, config.motion.hapticStrength == hs, {
                            ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticStrength = hs)) }
                            ctrl.hapticsEngine.play(HapticKind.CLICK, hs)
                        })
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton("Tick", { ctrl.haptic(HapticKind.TICK) }, outlined = true)
                    YamrajPrimaryButton("Click", { ctrl.haptic(HapticKind.CLICK) }, outlined = true)
                    YamrajPrimaryButton("Heavy", { ctrl.haptic(HapticKind.HEAVY_CLICK) }, outlined = true)
                    YamrajPrimaryButton("Success", { ctrl.haptic(HapticKind.SUCCESS) }, outlined = true)
                }
            }

            // Surface Modes Gallery
            YamrajSectionCard {
                Text("Surface Modes", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SurfaceMode.entries.forEach { mode ->
                        val active = config.surfaceMode == mode
                        Box(
                            modifier = Modifier
                                .yamrajSurface(config.copy(surfaceMode = mode), shape = RoundedCornerShape(14.dp), accentHighlight = active)
                                .clickable {
                                    ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
                                    ctrl.updateConfig { it.copy(surfaceMode = mode) }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (active) accent else Color(config.textPrimary))
                        }
                    }
                }
            }
        }
    }
}

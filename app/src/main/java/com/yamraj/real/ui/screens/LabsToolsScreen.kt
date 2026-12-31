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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.db.MotionAssetRecord
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.AgslCompileResult
import com.yamraj.real.core.design.ClickSoundStyle
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.GpuTier
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HapticStrength
import com.yamraj.real.core.design.HeroAnimPreset
import com.yamraj.real.core.design.ImportResult
import com.yamraj.real.core.design.LiquidGlassEngine
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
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
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabsToolsScreen(
    db: YamrajDb,
    onBack: () -> Unit,
    backLabel: String = "Settings",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val mono = LocalYamrajMonoFamily.current
    val scope = rememberCoroutineScope()
    val accent = Color(config.accentColor)
    val chromeContrast = if (config.isDark) Color.White else Color(0xFF0F172A)
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp
    val motor = remember { ctrl.hapticsEngine.describeMotor() }

    var springOnRight by remember { mutableStateOf(false) }
    var cardExpanded by remember { mutableStateOf(false) }
    var rotX by remember { mutableFloatStateOf(0f) }
    var rotY by remember { mutableFloatStateOf(0f) }
    var assets by remember { mutableStateOf<List<MotionAssetRecord>>(emptyList()) }
    var activeLottiePath by remember { mutableStateOf("") }

    var shaderDraft by remember {
        mutableStateOf(config.glass.customAgslCode.ifBlank { LiquidGlassEngine.builtInTemplates.first().code })
    }
    var shaderStatus by remember { mutableStateOf<String?>(null) }
    var shaderIsError by remember { mutableStateOf(false) }

    suspend fun reloadAssets() {
        val list = withContext(Dispatchers.IO) { db.getAllMotionAssets() }
        assets = list
        activeLottiePath = list.firstOrNull { it.id == config.anim.activeAssetId && it.format == "JSON" }?.filePath ?: ""
    }

    LaunchedEffect(config.anim.activeAssetId) { reloadAssets() }

    val sfxExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val modJson = com.yamraj.real.core.design.ModulePresetIO.extractModuleJson(config.toJson(), "sfx")
            com.yamraj.real.core.design.ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Sound JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val sfxImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            com.yamraj.real.core.design.ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = com.yamraj.real.core.design.ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { com.yamraj.real.core.design.ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Sound JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val motionExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val modJson = com.yamraj.real.core.design.ModulePresetIO.extractModuleJson(config.toJson(), "motion")
            com.yamraj.real.core.design.ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Motion JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val motionImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            com.yamraj.real.core.design.ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = com.yamraj.real.core.design.ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { com.yamraj.real.core.design.ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Motion JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val hapticsLabExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val modJson = com.yamraj.real.core.design.ModulePresetIO.extractModuleJson(config.toJson(), "haptics")
            com.yamraj.real.core.design.ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Haptics JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val hapticsLabImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            com.yamraj.real.core.design.ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = com.yamraj.real.core.design.ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { com.yamraj.real.core.design.ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Haptics JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val surfaceExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val modJson = com.yamraj.real.core.design.ModulePresetIO.extractModuleJson(config.toJson(), "surface")
            com.yamraj.real.core.design.ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Surface JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val surfaceImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            com.yamraj.real.core.design.ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = com.yamraj.real.core.design.ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { com.yamraj.real.core.design.ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Surface JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val agslExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(config.glass.customAgslCode.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { ctrl.notifyToast("AGSL shader exported") }
             .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val agslImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            }.onSuccess { code ->
                if (code.isNotBlank()) {
                    ctrl.updateConfig { it.copy(glass = it.glass.copy(customAgslCode = code.take(16_000), customAgslEnabled = true)) }
                    ctrl.notifyToast("AGSL shader imported")
                } else {
                    ctrl.notifyToast("Selected shader file is empty")
                }
            }.onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val assetImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { MotionAssetEngine.importMotionAsset(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    val fileName = File(res.value.filePath).name
                    val insertedId = withContext(Dispatchers.IO) {
                        db.upsertMotionAssetByPath(res.value.name, res.value.format, res.value.filePath, res.value.summary, res.value.fileSizeBytes)
                    }
                    if (res.value.format == "JSON") {
                        ctrl.updateConfig {
                            it.copy(anim = it.anim.copy(heroPreset = HeroAnimPreset.LOTTIE_ASSET, activeAssetId = insertedId, activeAssetFileName = fileName))
                        }
                    } else if (res.value.format == "AGSL") {
                        runCatching { shaderDraft = File(res.value.filePath).readText(Charsets.UTF_8) }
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = dockClearance)
    ) {
        YamrajTopBar("Motion & Shader Lab", "", onBack = onBack, backLabel = backLabel)

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YamrajSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Live Motion Stage", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    YamrajChip(if (config.anim.paused) "Play" else "Pause", !config.anim.paused, {
                        ctrl.updateConfig { it.copy(anim = it.anim.copy(paused = !it.anim.paused)) }
                    }, leadingIcon = if (config.anim.paused) YamrajIcons.Play else YamrajIcons.Pause)
                }
                Spacer(Modifier.height(10.dp))
                if (config.anim.heroPreset == HeroAnimPreset.NONE) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .clip(RoundedCornerShape(config.cardRadiusDp.dp))
                            .background(Color(config.bgColor).copy(alpha = 0.65f))
                            .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(config.cardRadiusDp.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Stage Off • Pick a preset below", style = MaterialTheme.typography.labelMedium, color = Color(config.textMuted))
                    }
                } else {
                    MotionStageCard(
                        preset = config.anim.heroPreset,
                        height = 142.dp,
                        speed = config.anim.speed,
                        paused = config.anim.paused,
                        lottieFilePath = activeLottiePath
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroAnimPreset.entries.forEach { preset ->
                        YamrajChip(preset.label, config.anim.heroPreset == preset, {
                            ctrl.updateConfig { it.copy(anim = it.anim.copy(heroPreset = preset)) }
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                YamrajSlider(config.anim.speed, { s -> ctrl.updateConfig { it.copy(anim = it.anim.copy(speed = s)) } }, valueRange = 0.25f..2.5f, label = "Playback Speed", valueLabel = String.format(Locale.US, "%.2fx", config.anim.speed))
            Spacer(Modifier.height(10.dp))
            Text("Show On Screen", style = MaterialTheme.typography.labelMedium, color = Color(config.textSecondary))
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("OFF" to "Off", "HOME" to "Home", "ALL" to "All").forEach { (key, label) ->
                    YamrajChip(label, config.anim.overlayTarget == key, {
                        ctrl.updateConfig { it.copy(anim = it.anim.copy(overlayTarget = key)) }
                    })
                }
            }
            if (config.anim.overlayTarget != "OFF") {
                Spacer(Modifier.height(8.dp))
                YamrajSlider(config.anim.overlayPosX, { v -> ctrl.updateConfig { it.copy(anim = it.anim.copy(overlayPosX = v)) } }, valueRange = 0f..1f, label = "Position X", valueLabel = "${(config.anim.overlayPosX * 100).toInt()}%")
                YamrajSlider(config.anim.overlayPosY, { v -> ctrl.updateConfig { it.copy(anim = it.anim.copy(overlayPosY = v)) } }, valueRange = 0f..1f, label = "Position Y", valueLabel = "${(config.anim.overlayPosY * 100).toInt()}%")
                YamrajSlider(config.anim.overlaySizeDp, { v -> ctrl.updateConfig { it.copy(anim = it.anim.copy(overlaySizeDp = v)) } }, valueRange = 24f..800f, label = "Width", valueLabel = "${config.anim.overlaySizeDp.toInt()} dp")
                    YamrajSlider(config.anim.overlayHeightDp, { v -> ctrl.updateConfig { it.copy(anim = it.anim.copy(overlayHeightDp = v)) } }, valueRange = 24f..1000f, label = "Height", valueLabel = "${config.anim.overlayHeightDp.toInt()} dp")
                YamrajSlider(config.anim.overlayOpacity, { v -> ctrl.updateConfig { it.copy(anim = it.anim.copy(overlayOpacity = v)) } }, valueRange = 0.05f..1f, label = "Opacity", valueLabel = "${(config.anim.overlayOpacity * 100).toInt()}%")
            }
            }

            YamrajSectionCard {
                Text("Lottie (.json/.lottie) / .riv / .agsl/.sksl", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Supports Lottie v4 & v5+ keyframes, split dimensions, morph paths, layer parenting & trim paths.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(10.dp))
                YamrajPrimaryButton("Import .json / .lottie / .riv / .agsl / .sksl", { assetImporter.launch(arrayOf("*/*")) }, icon = YamrajIcons.Plus, outlined = true, modifier = Modifier.fillMaxWidth())
                if (assets.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    assets.forEach { rec ->
                        val isPlaying = rec.id == config.anim.activeAssetId && config.anim.heroPreset == HeroAnimPreset.LOTTIE_ASSET
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isPlaying) accent.copy(alpha = 0.18f) else Color(config.surfaceElevated))
                                .border(BorderStroke(1.dp, if (isPlaying) accent else Color(config.borderColor)), RoundedCornerShape(12.dp))
                                .clickable {
                                    if (rec.format == "JSON") {
                                        val fn = File(rec.filePath).name
                                        ctrl.updateConfig { it.copy(anim = it.anim.copy(heroPreset = HeroAnimPreset.LOTTIE_ASSET, activeAssetId = rec.id, activeAssetFileName = fn)) }
                                        ctrl.notifyToast("Loaded ${rec.name} in stage")
                                    } else if (rec.format == "AGSL") {
                                        runCatching { shaderDraft = File(rec.filePath).readText(Charsets.UTF_8) }
                                        ctrl.notifyToast("Loaded ${rec.name} into AGSL Sandbox")
                                    } else {
                                        ctrl.notifyToast("Rive stored (optional native player for v1.2+)")
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.name} (${rec.format})", style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                Text(rec.summary, style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary))
                            }
                            Icon(YamrajIcons.Trash, "Remove", tint = Color(config.textMuted), modifier = Modifier.size(18.dp).clickable {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching { File(rec.filePath).delete() }
                                        db.deleteMotionAsset(rec.id)
                                    }
                                    if (rec.id == config.anim.activeAssetId) {
                                        ctrl.updateConfig { it.copy(anim = it.anim.copy(heroPreset = HeroAnimPreset.LIQUID_ORB, activeAssetId = -1L, activeAssetFileName = "")) }
                                    }
                                    reloadAssets()
                                }
                            })
                        }
                    }
                }
            }

            YamrajSectionCard(accentHighlight = config.glass.customAgslEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(YamrajIcons.Code, null, tint = accent, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Custom AGSL Shader Sandbox", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YamrajPrimaryButton(text = "Export .agsl", onClick = { agslExportLauncher.launch("custom_shader.agsl") }, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(text = "Import .agsl", onClick = { agslImportLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
            }
                Spacer(Modifier.height(4.dp))
                Text("Edit & compile live SkSL shaders on Android 13+. Uniforms parsed once on compile.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassEngine.builtInTemplates.forEach { tpl ->
                        YamrajChip(tpl.name, false, { shaderDraft = tpl.code; shaderStatus = null })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = shaderDraft,
                    onValueChange = { shaderDraft = it.take(16_000) },
                    minLines = 6,
                    maxLines = 12,
                    textStyle = FontManager.tabular(MaterialTheme.typography.bodySmall, mono),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = Color(config.borderColor),
                        focusedTextColor = Color(config.textPrimary),
                        unfocusedTextColor = Color(config.textPrimary),
                        focusedContainerColor = Color(config.bgColor).copy(alpha = 0.72f),
                        unfocusedContainerColor = Color(config.bgColor).copy(alpha = 0.65f)
                    )
                )
                if (!shaderStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(shaderStatus ?: "", style = MaterialTheme.typography.labelSmall, color = if (shaderIsError) Color(config.dangerColor) else Color(config.successColor))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton("Compile & Apply", {
                        when (val res = LiquidGlassEngine.validateAndCompileCustomAgsl(shaderDraft)) {
                            is AgslCompileResult.Ok -> {
                                shaderIsError = false
                                shaderStatus = "${res.summary} • ${res.uniforms.size} uniforms"
                                ctrl.updateConfig {
                                    it.copy(glass = it.glass.copy(gpuTier = GpuTier.ULTRA, customAgslEnabled = true, customAgslCode = shaderDraft))
                                }
                                ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                            }
                            is AgslCompileResult.Error -> {
                                shaderIsError = true
                                shaderStatus = res.message
                                ctrl.haptic(HapticKind.WARNING)
                            }
                        }
                    }, icon = YamrajIcons.Sparkle, modifier = Modifier.weight(1.3f))
                    YamrajPrimaryButton("Off", {
                        shaderStatus = "Switched back to built-in Aurora"
                        shaderIsError = false
                        ctrl.updateConfig { it.copy(glass = it.glass.copy(customAgslEnabled = false)) }
                    }, outlined = true, modifier = Modifier.weight(0.7f))
                }
            }

            YamrajSectionCard {
                Text("Click Sound Effects", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton(text = "Export", onClick = { sfxExportLauncher.launch("yamraj_sound.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { sfxImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                }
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

            YamrajSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Spring Playground", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    Text("${config.motion.effectiveDuration(360)}ms", style = FontManager.tabular(MaterialTheme.typography.labelMedium, mono), color = accent)
                }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YamrajPrimaryButton(text = "Export", onClick = { motionExportLauncher.launch("yamraj_motion.json") }, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(text = "Import", onClick = { motionImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
            }
                Spacer(Modifier.height(8.dp))
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(Color(config.surfaceElevated), CircleShape).border(BorderStroke(1.dp, Color(config.borderColor)), CircleShape)
                        .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); springOnRight = !springOnRight }.padding(6.dp)
                ) {
                    val travel = (maxWidth - 42.dp).coerceAtLeast(0.dp)
                    val ballOffset by animateDpAsState(if (springOnRight) travel else 0.dp, if (config.motion.reduceMotion) tween(60) else spring(config.motion.dampingRatio, config.motion.stiffness), label = "spring_ball")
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
                Spacer(Modifier.height(10.dp))
                YamrajSlider(config.motion.stiffness, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(stiffness = v)) } }, valueRange = 120f..1200f, label = "Stiffness", valueLabel = "${config.motion.stiffness.toInt()}")
                YamrajSlider(config.motion.dampingRatio, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(dampingRatio = v)) } }, valueRange = 0.35f..1.0f, label = "Damping Ratio", valueLabel = String.format(Locale.US, "%.2f", config.motion.dampingRatio))
                YamrajSlider(config.motion.durationScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(durationScale = v)) } }, valueRange = 0.2f..2.2f, label = "Duration Scale", valueLabel = String.format(Locale.US, "%.2fx", config.motion.durationScale))
                YamrajSlider(config.motion.pressScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(pressScale = v)) } }, valueRange = 0.88f..0.99f, label = "Press Scale", valueLabel = String.format(Locale.US, "%.2f", config.motion.pressScale))
            }

            YamrajSectionCard {
                Text("Taptic Haptics Deck", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton(text = "Export", onClick = { hapticsLabExportLauncher.launch("yamraj_haptics.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { hapticsLabImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                }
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

            YamrajSectionCard {
                Text("Surface Modes", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton(text = "Export", onClick = { surfaceExportLauncher.launch("yamraj_surface.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { surfaceImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SurfaceMode.entries.forEach { mode ->
                        val active = config.surfaceMode == mode
                        Box(
                            modifier = Modifier
                                .yamrajSurface(config.copy(surfaceMode = mode), shape = RoundedCornerShape(14.dp), accentHighlight = active)
                                .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); ctrl.updateConfig { it.copy(surfaceMode = mode).markCustomEdited() } }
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

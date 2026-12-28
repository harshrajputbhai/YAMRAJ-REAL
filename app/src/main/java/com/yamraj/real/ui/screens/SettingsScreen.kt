package com.yamraj.real.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.core.db.SavedThemeRecord
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.BgMode
import com.yamraj.real.core.design.ClickSoundStyle
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.FontSourceType
import com.yamraj.real.core.design.GpuTier
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HapticStrength
import com.yamraj.real.core.design.HeaderWeightOption
import com.yamraj.real.core.design.HeroAnimPreset
import com.yamraj.real.core.design.ImportResult
import com.yamraj.real.core.design.LayoutConfig
import com.yamraj.real.core.design.LiquidGlassEngine
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.PackManager
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.ThemeStore
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.YamrajPresets
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.system.ShizukuBridge
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajColorPickerDialog
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSegmentedControl
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajToggleRow
import com.yamraj.real.ui.components.YamrajTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

private enum class StudioSection(val label: String) {
    PRESETS("Presets"),
    COLORS("Colors"),
    GLASS("Glass"),
    SHAPE("Shape"),
    FONTS("Fonts"),
    MOTION("Motion & SFX"),
    LAYOUT("Layout"),
    SECURITY("Security")
}

private data class ColorTokenSpec(
    val key: String,
    val label: String,
    val description: String,
    val value: Int,
    val lockOpaque: Boolean = false,
    val contrastRef: Int? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    db: YamrajDb,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val scope = rememberCoroutineScope()

    var section by remember { mutableStateOf(StudioSection.PRESETS) }
    var savedThemes by remember { mutableStateOf<List<SavedThemeRecord>>(emptyList()) }
    var activePicker by remember { mutableStateOf<ColorTokenSpec?>(null) }

    var showSaveThemeDialog by remember { mutableStateOf(false) }
    var renameCandidate by remember { mutableStateOf<SavedThemeRecord?>(null) }
    var deleteThemeCandidate by remember { mutableStateOf<SavedThemeRecord?>(null) }
    var showPasteImportDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    var fontRefreshKey by remember { mutableIntStateOf(0) }
    val bundledStatus = remember { FontManager.checkBundledStatus(context) }
    val importedFonts = remember(fontRefreshKey) { FontManager.listImportedFonts(context) }
    val motorInfo = remember { ctrl.hapticsEngine.describeMotor() }
    val shizukuStatus = remember { ShizukuBridge.checkStatus(context) }

    suspend fun reloadThemes() {
        savedThemes = withContext(Dispatchers.IO) { db.getAllThemes() }
    }

    LaunchedEffect(Unit) { reloadThemes() }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { ThemeStore.importFontFromUri(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    fontRefreshKey++
                    ctrl.updateConfig {
                        it.copy(
                            fontSource = FontSourceType.IMPORTED,
                            importedFontPath = res.value.path,
                            importedFontName = res.value.name
                        )
                    }
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Font imported: ${res.value.name}")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val sfxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { ctrl.soundEngine.importCustomSfx(uri) }
            when (res) {
                is ImportResult.Ok -> {
                    ctrl.updateConfig {
                        it.copy(sound = it.sound.copy(customClickPath = res.value.first, customClickName = res.value.second))
                    }
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.notifyToast("Custom SFX loaded: ${res.value.second}")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { ThemeStore.importWallpaperFromUri(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    ctrl.updateConfig { it.copy(bgMode = BgMode.WALLPAPER, wallpaperPath = res.value) }
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.notifyToast("Wallpaper applied")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val exportThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = ThemeStore.exportYmThemeJson(config)
            val res = withContext(Dispatchers.IO) { ThemeStore.writeTextToUri(context, uri, json) }
            when (res) {
                is ImportResult.Ok -> {
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Exported .ymtheme JSON")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val importThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readRes = withContext(Dispatchers.IO) { ThemeStore.readTextFromUri(context, uri) }
            when (readRes) {
                is ImportResult.Ok -> when (val parsed = ThemeStore.importYmThemeJson(readRes.value)) {
                    is ImportResult.Ok -> {
                        ctrl.replaceConfig(parsed.value.copy(recentColors = config.recentColors))
                        ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                        ctrl.notifyToast("Imported ${parsed.value.name}")
                    }
                    is ImportResult.Error -> ctrl.notifyToast(parsed.message)
                }
                is ImportResult.Error -> ctrl.notifyToast(readRes.message)
            }
        }
    }

    val exportPackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { PackManager.exportYmPackZip(context, uri, config) }
            when (res) {
                is ImportResult.Ok -> {
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Exported .ympack.zip (${res.value} items)")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val importPackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { PackManager.importYmPackZip(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    fontRefreshKey++
                    ctrl.replaceConfig(res.value.config.copy(recentColors = config.recentColors))
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Restored ${res.value.config.name} (+${res.value.restoredAssetCount} assets)")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(bottom = 104.dp)) {
        YamrajTopBar(
            title = "Design Studio",
            subtitle = "Phase 5 • Live tokens, Glass, SFX & Packs",
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .yamrajSurface(config, shape = CircleShape, elevated = true)
                        .clickable {
                            ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
                            showSaveThemeDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(YamrajIcons.Save, "Save Theme", tint = Color(config.accentColor), modifier = Modifier.size(18.dp))
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 24.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioSection.entries.forEach { s ->
                YamrajChip(
                    label = s.label,
                    selected = section == s,
                    onClick = { section = s },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                StudioSection.PRESETS -> {
                    YamrajSectionCard {
                        Text("Built-in Style Packs", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Includes new Liquid Aurora (AGSL + Frosted Glass).", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPresets.all.forEach { preset ->
                                val active = config.id == preset.id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) Color(preset.accentColor).copy(alpha = 0.22f) else Color(config.surfaceElevated))
                                        .border(BorderStroke(if (active) 1.4.dp else 1.dp, if (active) Color(preset.accentColor) else Color(config.borderColor)), RoundedCornerShape(14.dp))
                                        .clickable {
                                            ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
                                            ctrl.replaceConfig(preset.copy(recentColors = config.recentColors))
                                            ctrl.notifyToast("Applied ${preset.name}")
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(preset.accentColor), CircleShape))
                                    Spacer(Modifier.width(8.dp))
                                    Text(preset.name, style = MaterialTheme.typography.labelLarge, color = Color(config.textPrimary))
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text(".ympack.zip Full Portable Backup", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Bundles theme + font + wallpaper + custom SFX + assets into 1 zip for S26 Ultra migration.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            YamrajPrimaryButton("Export .zip", {
                                val safe = config.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "yamraj" }
                                exportPackLauncher.launch("$safe.ympack.zip")
                            }, icon = YamrajIcons.Archive, modifier = Modifier.weight(1f))
                            YamrajPrimaryButton("Import .zip", { importPackLauncher.launch(arrayOf("*/*")) }, icon = YamrajIcons.Download, outlined = true, modifier = Modifier.weight(1f))
                        }
                    }

                    YamrajSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Saved Themes Library", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                            YamrajChip("Save Current", true, { showSaveThemeDialog = true }, leadingIcon = YamrajIcons.Plus)
                        }
                        Spacer(Modifier.height(10.dp))
                        if (savedThemes.isEmpty()) {
                            Text("No custom themes saved yet.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        } else {
                            savedThemes.forEachIndexed { idx, rec ->
                                if (idx > 0) HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(rec.bgArgb), CircleShape).border(BorderStroke(2.5.dp, Color(rec.accentArgb)), CircleShape))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f).clickable {
                                        val parsed = runCatching { ThemeConfig.fromJson(JSONObject(rec.jsonPayload)) }.getOrNull()
                                        if (parsed != null) {
                                            ctrl.replaceConfig(parsed.copy(recentColors = config.recentColors))
                                            ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                                            ctrl.notifyToast("Applied ${rec.name}")
                                        }
                                    }) {
                                        Text(rec.name, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (rec.isDark) "Dark pack • Tap to apply" else "Light pack • Tap to apply", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(YamrajIcons.Edit, "Rename", tint = Color(config.textSecondary), modifier = Modifier.size(18.dp).clickable { renameCandidate = rec })
                                        Icon(YamrajIcons.Copy, "Duplicate", tint = Color(config.textSecondary), modifier = Modifier.size(18.dp).clickable {
                                            scope.launch { withContext(Dispatchers.IO) { db.duplicateTheme(rec.id) }; reloadThemes() }
                                        })
                                        Icon(YamrajIcons.Trash, "Delete", tint = Color(config.textMuted), modifier = Modifier.size(18.dp).clickable { deleteThemeCandidate = rec })
                                    }
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text(".ymtheme JSON Quick Backup", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            YamrajPrimaryButton("Export JSON", {
                                val safe = config.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "theme" }
                                exportThemeLauncher.launch("$safe.ymtheme.json")
                            }, icon = YamrajIcons.Upload, outlined = true, modifier = Modifier.weight(1f))
                            YamrajPrimaryButton("Import JSON", { importThemeLauncher.launch(arrayOf("*/*")) }, icon = YamrajIcons.Download, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            YamrajPrimaryButton("Copy JSON", {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("ymtheme", ThemeStore.exportYmThemeJson(config)))
                                ctrl.notifyToast("Theme JSON copied")
                            }, outlined = true, modifier = Modifier.weight(1f))
                            YamrajPrimaryButton("Paste JSON", { showPasteImportDialog = true }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajPrimaryButton("Reset All Defaults", { showResetConfirm = true }, containerColor = Color(config.dangerColor), outlined = true, modifier = Modifier.fillMaxWidth())
                    }
                }

                StudioSection.COLORS -> {
                    YamrajSectionCard {
                        Text("Background Engine", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(BgMode.entries.map { it.label }, BgMode.entries.indexOf(config.bgMode), { idx ->
                            ctrl.updateConfig { it.copy(bgMode = BgMode.entries[idx]) }
                        })
                        if (config.bgMode == BgMode.GRADIENT_LINEAR) {
                            Spacer(Modifier.height(10.dp))
                            YamrajSlider(config.bgGradientAngle, { a -> ctrl.updateConfig { it.copy(bgGradientAngle = a) } }, valueRange = 0f..360f, label = "Gradient Angle", valueLabel = "${config.bgGradientAngle.toInt()}°")
                        }
                        if (config.bgMode == BgMode.WALLPAPER) {
                            Spacer(Modifier.height(10.dp))
                            YamrajPrimaryButton(if (config.wallpaperPath.isBlank()) "Pick Gallery Wallpaper" else "Change Wallpaper", { wallpaperPicker.launch(arrayOf("image/*")) }, icon = YamrajIcons.Image, outlined = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            YamrajSlider(config.wallpaperDim, { d -> ctrl.updateConfig { it.copy(wallpaperDim = d) } }, valueRange = 0.15f..0.94f, label = "OLED Dim Overlay", valueLabel = "${(config.wallpaperDim * 100).toInt()}%")
                        }
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Dark Mode Palette", config.isDark, { dark -> ctrl.updateConfig { it.copy(isDark = dark) } }, subtitle = "Switches status bar icon tint & rim lighting")
                    }

                    val colorTokens = listOf(
                        ColorTokenSpec("bgColor", "Background", "Alpha locked 100% (prevents haze)", config.bgColor, lockOpaque = true, contrastRef = config.textPrimary),
                        ColorTokenSpec("bgGradientEnd", "Gradient End", "Secondary backdrop tone (locked 100%)", config.bgGradientEnd, lockOpaque = true),
                        ColorTokenSpec("surfaceColor", "Card Surface", "Supports translucent glass alpha", config.surfaceColor),
                        ColorTokenSpec("surfaceElevated", "Elevated Surface", "Dock, sheets & active chips", config.surfaceElevated),
                        ColorTokenSpec("accentColor", "Primary Accent", "Buttons, active dock & highlights", config.accentColor, contrastRef = config.bgColor),
                        ColorTokenSpec("accentSecondary", "Secondary Accent", "Dual-tone aurora & shaders", config.accentSecondary),
                        ColorTokenSpec("glowColor", "Glow Aura", "Radial ambient backdrop bloom", config.glowColor),
                        ColorTokenSpec("borderColor", "Border / Rim", "Hairline edges on cards & tiles", config.borderColor),
                        ColorTokenSpec("textPrimary", "Primary Text", "Headlines & labels", config.textPrimary, contrastRef = config.bgColor),
                        ColorTokenSpec("textSecondary", "Secondary Text", "Subtitles & descriptions", config.textSecondary, contrastRef = config.bgColor)
                    )

                    YamrajSectionCard {
                        Text("Color Tokens", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        colorTokens.forEachIndexed { idx, spec ->
                            if (idx > 0) HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.42f))
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { ctrl.haptic(HapticKind.TICK); activePicker = spec }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(spec.value)).border(BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)), RoundedCornerShape(10.dp)))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(spec.label, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                        if (spec.lockOpaque) { Spacer(Modifier.width(6.dp)); Icon(YamrajIcons.Lock, null, tint = Color(config.accentColor), modifier = Modifier.size(13.dp)) }
                                    }
                                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(ColorMath.toHex(spec.value, !spec.lockOpaque), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = Color(config.textMuted))
                            }
                        }
                    }
                }

                StudioSection.GLASS -> {
                    YamrajSectionCard(accentHighlight = config.glass.gpuTier == GpuTier.ULTRA) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(YamrajIcons.Layers, null, tint = Color(config.accentColor), modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("GPU Rendering Tier", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Use Lite/Balanced on M35 5G for battery, Ultra on S26 Ultra for live AGSL aurora.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(GpuTier.entries.map { it.label }, GpuTier.entries.indexOf(config.glass.gpuTier), { idx ->
                            ctrl.updateConfig { it.copy(glass = it.glass.copy(gpuTier = GpuTier.entries[idx])) }
                        })
                        Spacer(Modifier.height(8.dp))
                        Text("RenderEffect Blur: ${if (LiquidGlassEngine.supportsBackdropBlur) "Available (API 31+)" else "API < 31 Fallback"}  •  AGSL Shaders: ${if (LiquidGlassEngine.supportsAgslShaders) "Available (API 33+)" else "Fallback"}", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                    }

                    YamrajSectionCard {
                        Text("Backdrop Blur & AGSL Aurora", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.glass.backdropBlurDp, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(backdropBlurDp = v)) } }, valueRange = 0f..42f, label = "Isolated Backdrop Blur", valueLabel = "${config.glass.backdropBlurDp.toInt()} dp")
                        YamrajToggleRow("Live AGSL Aurora Mesh", config.glass.agslShaderEnabled, { e -> ctrl.updateConfig { it.copy(glass = it.glass.copy(agslShaderEnabled = e)) } }, subtitle = "Active on Ultra tier (auto-pauses on background)")
                        YamrajToggleRow("Glass Card Top Shimmer", config.glass.cardEdgeShimmer, { e -> ctrl.updateConfig { it.copy(glass = it.glass.copy(cardEdgeShimmer = e)) } }, subtitle = "Liquid bevel reflection on Soft/Frosted Glass")
                        YamrajSlider(config.glass.shaderIntensity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(shaderIntensity = v)) } }, valueRange = 0f..0.85f, label = "Aurora Intensity", valueLabel = "${(config.glass.shaderIntensity * 100).toInt()}%")
                        YamrajSlider(config.glass.shaderSpeed, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(shaderSpeed = v)) } }, valueRange = 0.1f..2.2f, label = "Aurora Speed", valueLabel = String.format(Locale.US, "%.2fx", config.glass.shaderSpeed))
                        YamrajSlider(config.glass.iridescence, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(iridescence = v)) } }, valueRange = 0f..1f, label = "Prism Iridescence", valueLabel = "${(config.glass.iridescence * 100).toInt()}%")
                        YamrajSlider(config.glass.grainOpacity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(grainOpacity = v)) } }, valueRange = 0f..0.14f, label = "OLED Film Grain", valueLabel = "${(config.glass.grainOpacity * 100).toInt()}%")
                    }
                }

                StudioSection.SHAPE -> {
                    YamrajSectionCard {
                        Text("Surface Style", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SurfaceMode.entries.forEach { mode ->
                                YamrajChip(mode.label, config.surfaceMode == mode, { ctrl.updateConfig { it.copy(surfaceMode = mode) } })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow("iOS-Style Controls", config.useIosControls, { ios -> ctrl.updateConfig { it.copy(useIosControls = ios) } }, subtitle = "Off = classic Material 3 switches")
                    }

                    YamrajSectionCard {
                        Text("Separate Corner Radii", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.tileRadiusDp, { v -> ctrl.updateConfig { it.copy(tileRadiusDp = v) } }, valueRange = 6f..36f, label = "Home Tiles", valueLabel = "${config.tileRadiusDp.toInt()} dp")
                        YamrajSlider(config.cardRadiusDp, { v -> ctrl.updateConfig { it.copy(cardRadiusDp = v) } }, valueRange = 6f..36f, label = "Cards & Sheets", valueLabel = "${config.cardRadiusDp.toInt()} dp")
                        YamrajSlider(config.dockRadiusDp, { v -> ctrl.updateConfig { it.copy(dockRadiusDp = v) } }, valueRange = 10f..40f, label = "Bottom Dock", valueLabel = "${config.dockRadiusDp.toInt()} dp")
                        YamrajSlider(config.buttonRadiusDp, { v -> ctrl.updateConfig { it.copy(buttonRadiusDp = v) } }, valueRange = 6f..32f, label = "Buttons & Inputs", valueLabel = "${config.buttonRadiusDp.toInt()} dp")
                    }

                    YamrajSectionCard {
                        Text("Glow & Specular Rim", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.glowIntensity, { v -> ctrl.updateConfig { it.copy(glowIntensity = v) } }, valueRange = 0f..0.85f, label = "Ambient Glow", valueLabel = "${(config.glowIntensity * 100).toInt()}%")
                        YamrajSlider(config.rimOpacity, { v -> ctrl.updateConfig { it.copy(rimOpacity = v) } }, valueRange = 0f..0.60f, label = "Specular Top Rim", valueLabel = "${(config.rimOpacity * 100).toInt()}%")
                    }
                }

                StudioSection.FONTS -> {
                    YamrajSectionCard {
                        Text("Font Source", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajChip("System Sans", config.fontSource == FontSourceType.SYSTEM_SANS, { ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_SANS) } })
                            YamrajChip("Mono", config.fontSource == FontSourceType.SYSTEM_MONO, { ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_MONO) } })
                            YamrajChip(
                                label = bundledStatus.primaryLabel,
                                selected = config.fontSource == FontSourceType.BUNDLED_INTER,
                                onClick = {
                                    if (bundledStatus.hasBundledPrimary) {
                                        ctrl.updateConfig { it.copy(fontSource = FontSourceType.BUNDLED_INTER) }
                                    } else {
                                        ctrl.notifyToast("Place nunito_*.ttf or inter_*.ttf in res/font/ or Import below")
                                    }
                                }
                            )
                            YamrajChip(
                                label = if (bundledStatus.hasBundledMono) "JB Mono" else "JB Mono (Missing)",
                                selected = config.fontSource == FontSourceType.BUNDLED_MONO,
                                onClick = {
                                    if (bundledStatus.hasBundledMono) ctrl.updateConfig { it.copy(fontSource = FontSourceType.BUNDLED_MONO) }
                                    else ctrl.notifyToast("Drop jetbrains_mono_regular.ttf in res/font/")
                                }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        YamrajPrimaryButton("Import Font (.ttf / .otf)", { fontPicker.launch(arrayOf("*/*")) }, icon = YamrajIcons.Plus, outlined = true, modifier = Modifier.fillMaxWidth())

                        if (importedFonts.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            importedFonts.forEach { item ->
                                val active = config.fontSource == FontSourceType.IMPORTED && config.importedFontPath == item.path
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) Color(config.accentColor).copy(alpha = 0.18f) else Color(config.surfaceElevated))
                                        .border(BorderStroke(1.dp, if (active) Color(config.accentColor) else Color(config.borderColor)), RoundedCornerShape(12.dp))
                                        .clickable {
                                            ctrl.updateConfig { it.copy(fontSource = FontSourceType.IMPORTED, importedFontPath = item.path, importedFontName = item.name) }
                                            ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                        Text("${item.sizeBytes / 1024} KB • ${if (active) "Active" else "Tap to use"}", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                                    }
                                    Icon(YamrajIcons.Trash, "Remove", tint = Color(config.textMuted), modifier = Modifier.size(18.dp).clickable {
                                        FontManager.deleteImportedFont(item.path)
                                        FontManager.clearCache()
                                        if (active) ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_SANS, importedFontPath = "") }
                                        fontRefreshKey++
                                    })
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text("Typography Scale & Rhythm", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Follow Phone Font Size", config.followSystemFontScale, { f -> ctrl.updateConfig { it.copy(followSystemFontScale = f) } })
                        YamrajSlider(config.appFontScale, { v -> ctrl.updateConfig { it.copy(appFontScale = v) } }, valueRange = 0.78f..1.38f, label = "App Font Scale", valueLabel = String.format(Locale.US, "%.2fx", config.appFontScale))
                        YamrajSlider(config.letterSpacingSp, { v -> ctrl.updateConfig { it.copy(letterSpacingSp = v) } }, valueRange = -0.3f..1.6f, label = "Letter Spacing", valueLabel = String.format(Locale.US, "%.2f sp", config.letterSpacingSp))
                        YamrajSlider(config.lineHeightMultiplier, { v -> ctrl.updateConfig { it.copy(lineHeightMultiplier = v) } }, valueRange = 1.12f..1.70f, label = "Line Height", valueLabel = String.format(Locale.US, "%.2fx", config.lineHeightMultiplier))
                        Spacer(Modifier.height(8.dp))
                        YamrajSegmentedControl(HeaderWeightOption.entries.map { it.label }, HeaderWeightOption.entries.indexOf(config.headerWeight), { idx ->
                            ctrl.updateConfig { it.copy(headerWeight = HeaderWeightOption.entries[idx]) }
                        })
                    }
                }

                StudioSection.MOTION -> {
                    YamrajSectionCard {
                        Text("Motion Preset & Parallax", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MotionPreset.entries.forEach { preset ->
                                YamrajChip(preset.label, config.motion.preset == preset, {
                                    ctrl.updateConfig {
                                        it.copy(motion = it.motion.copy(preset = preset, stiffness = preset.stiffness, dampingRatio = preset.dampingRatio, durationScale = preset.durationScale, staggerMs = preset.staggerMs, pressScale = preset.pressScale, reduceMotion = preset == MotionPreset.REDUCED))
                                    }
                                })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow("Reduce Motion", config.motion.reduceMotion, { r -> ctrl.updateConfig { it.copy(motion = it.motion.copy(reduceMotion = r)) } }, subtitle = "Accessibility fast fades")
                        YamrajToggleRow("Gyro Parallax Tilt", config.anim.gyroParallax, { g -> ctrl.updateConfig { it.copy(anim = it.anim.copy(gyroParallax = g)) } }, subtitle = "Subtle 3D tilt on Home Motion Hero")
                        YamrajToggleRow("3D Touch Card Tilt", config.motion.enable3DTilt, { t -> ctrl.updateConfig { it.copy(motion = it.motion.copy(enable3DTilt = t)) } }, subtitle = "Interactive drag tilt inside Labs")
                        YamrajSlider(config.motion.durationScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(durationScale = v)) } }, valueRange = 0.2f..2.0f, label = "Duration Scale", valueLabel = String.format(Locale.US, "%.2fx", config.motion.durationScale))
                        YamrajSlider(config.motion.pressScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(pressScale = v)) } }, valueRange = 0.88f..0.99f, label = "Press Bounce Scale", valueLabel = String.format(Locale.US, "%.2fx", config.motion.pressScale))
                    }

                    YamrajSectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(YamrajIcons.Volume, null, tint = Color(config.accentColor), modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Micro-Click SFX (SoundPool)", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        }
                        Spacer(Modifier.height(6.dp))
                        YamrajToggleRow("Enable Click SFX", config.sound.enabled, { e -> ctrl.updateConfig { it.copy(sound = it.sound.copy(enabled = e)) } })
                        YamrajToggleRow("Respect Silent / Vibrate Mode", config.sound.respectRingerMode, { r -> ctrl.updateConfig { it.copy(sound = it.sound.copy(respectRingerMode = r)) } })
                        YamrajSlider(config.sound.masterVolume, { v -> ctrl.updateConfig { it.copy(sound = it.sound.copy(masterVolume = v)) } }, valueRange = 0f..1f, label = "SFX Volume", valueLabel = "${(config.sound.masterVolume * 100).toInt()}%")
                        Spacer(Modifier.height(6.dp))
                        YamrajSegmentedControl(ClickSoundStyle.entries.map { it.label }, ClickSoundStyle.entries.indexOf(config.sound.clickStyle), { idx ->
                            val st = ClickSoundStyle.entries[idx]
                            ctrl.updateConfig { it.copy(sound = it.sound.copy(clickStyle = st)) }
                            ctrl.soundEngine.play(SoundEvent.CLICK, config.sound.copy(enabled = true, clickStyle = st))
                        })
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Dock Tab Sound", config.sound.playOnDock, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnDock = b)) } })
                        YamrajToggleRow("Slider Detent Sound", config.sound.playOnSliderTick, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnSliderTick = b)) } })
                        YamrajToggleRow("Vault Lock/Unlock Sound", config.sound.playOnVault, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnVault = b)) } })
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(if (config.sound.customClickName.isBlank()) "Import Custom SFX" else "SFX: ${config.sound.customClickName}", { sfxPicker.launch(arrayOf("audio/*", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                            if (config.sound.customClickPath.isNotBlank()) {
                                YamrajPrimaryButton("Clear", { ctrl.updateConfig { it.copy(sound = it.sound.copy(customClickPath = "", customClickName = "")) } }, outlined = true)
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text("Apple Taptic-Style Haptics", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Motor: ${motorInfo.summary}", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(HapticStrength.entries.map { it.label }, HapticStrength.entries.indexOf(config.motion.hapticStrength), { idx ->
                            val hs = HapticStrength.entries[idx]
                            ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticStrength = hs)) }
                            ctrl.hapticsEngine.play(HapticKind.CLICK, hs)
                        })
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Slider Detent Ticks", config.motion.hapticOnScrollTicks, { t -> ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticOnScrollTicks = t)) } })
                    }
                }

                StudioSection.LAYOUT -> {
                    YamrajSectionCard(accentHighlight = config.layout.proModeEnabled) {
                        YamrajToggleRow("Pro Mode Micro-Inspector", config.layout.proModeEnabled, { p -> ctrl.updateConfig { it.copy(layout = it.layout.copy(proModeEnabled = p)) } }, subtitle = "Granular spacing, icon size, border & dock offset controls")
                    }

                    YamrajSectionCard {
                        Text("Home Hero Motion", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroAnimPreset.entries.forEach { preset ->
                                YamrajChip(preset.label, config.anim.heroPreset == preset, {
                                    ctrl.updateConfig { it.copy(anim = it.anim.copy(heroPreset = preset)) }
                                })
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text("Home Grid & Labels", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(listOf("3 Cols", "4 Cols", "5 Cols"), (config.layout.gridColumns - 3).coerceIn(0, 2), { idx ->
                            ctrl.updateConfig { it.copy(layout = it.layout.copy(gridColumns = idx + 3)) }
                        })
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Show Tile Labels", config.layout.showTileLabels, { s -> ctrl.updateConfig { it.copy(layout = it.layout.copy(showTileLabels = s)) } })
                        YamrajToggleRow("Compact Header", config.layout.compactHeader, { c -> ctrl.updateConfig { it.copy(layout = it.layout.copy(compactHeader = c)) } })
                    }

                    YamrajSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Module Order & Visibility", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                            YamrajChip("Restore All", false, {
                                ctrl.updateConfig { it.copy(layout = it.layout.copy(moduleOrder = LayoutConfig.DEFAULT_MODULE_ORDER, hiddenModules = emptyList())) }
                            })
                        }
                        Spacer(Modifier.height(6.dp))
                        config.layout.moduleOrder.forEachIndexed { idx, modKey ->
                            val isHidden = modKey in config.layout.hiddenModules
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(modKey.lowercase(Locale.US).replaceFirstChar { it.uppercase(Locale.US) }, style = MaterialTheme.typography.titleSmall, color = if (isHidden) Color(config.textMuted) else Color(config.textPrimary), modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(YamrajIcons.ArrowUp, "Up", tint = if (idx > 0) Color(config.textSecondary) else Color(config.textMuted).copy(alpha = 0.4f), modifier = Modifier.size(18.dp).clickable(enabled = idx > 0) {
                                        ctrl.updateConfig { cur ->
                                            val ord = cur.layout.moduleOrder.toMutableList()
                                            ord[idx] = ord[idx - 1].also { ord[idx - 1] = ord[idx] }
                                            cur.copy(layout = cur.layout.copy(moduleOrder = ord))
                                        }
                                    })
                                    Icon(YamrajIcons.ArrowDown, "Down", tint = if (idx < config.layout.moduleOrder.lastIndex) Color(config.textSecondary) else Color(config.textMuted).copy(alpha = 0.4f), modifier = Modifier.size(18.dp).clickable(enabled = idx < config.layout.moduleOrder.lastIndex) {
                                        ctrl.updateConfig { cur ->
                                            val ord = cur.layout.moduleOrder.toMutableList()
                                            ord[idx] = ord[idx + 1].also { ord[idx + 1] = ord[idx] }
                                            cur.copy(layout = cur.layout.copy(moduleOrder = ord))
                                        }
                                    })
                                    if (modKey != "STUDIO") {
                                        Icon(if (isHidden) YamrajIcons.EyeOff else YamrajIcons.Eye, "Toggle", tint = if (isHidden) Color(config.warningColor) else Color(config.accentColor), modifier = Modifier.size(18.dp).clickable {
                                            ctrl.updateConfig { cur ->
                                                val nextHid = if (isHidden) cur.layout.hiddenModules - modKey else cur.layout.hiddenModules + modKey
                                                cur.copy(layout = cur.layout.copy(hiddenModules = nextHid.distinct()))
                                            }
                                        })
                                    }
                                }
                            }
                        }
                    }

                    if (config.layout.proModeEnabled) {
                        YamrajSectionCard {
                            Text("Micro Geometry (Pro)", style = MaterialTheme.typography.titleMedium, color = Color(config.accentColor))
                            Spacer(Modifier.height(8.dp))
                            YamrajSlider(config.layout.tileGapDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(tileGapDp = v)) } }, valueRange = 6f..22f, label = "Tile Gap", valueLabel = "${config.layout.tileGapDp.toInt()} dp")
                            YamrajSlider(config.layout.cardPaddingDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(cardPaddingDp = v)) } }, valueRange = 10f..24f, label = "Card Padding", valueLabel = "${config.layout.cardPaddingDp.toInt()} dp")
                            YamrajSlider(config.layout.iconSizeDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(iconSizeDp = v)) } }, valueRange = 18f..34f, label = "Grid Icon Size", valueLabel = "${config.layout.iconSizeDp.toInt()} dp")
                            YamrajSlider(config.layout.borderWidthDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(borderWidthDp = v)) } }, valueRange = 0.5f..2.5f, label = "Border Stroke", valueLabel = String.format(Locale.US, "%.1f dp", config.layout.borderWidthDp))
                            YamrajSlider(config.layout.dockBottomOffsetDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(dockBottomOffsetDp = v)) } }, valueRange = 2f..28f, label = "Dock Float Offset", valueLabel = "${config.layout.dockBottomOffsetDp.toInt()} dp")
                        }
                    }
                }

                StudioSection.SECURITY -> {
                    YamrajSectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(YamrajIcons.Shield, null, tint = Color(config.successColor), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Security & Compatibility", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        }
                        Spacer(Modifier.height(10.dp))
                        SpecRow("Release", "Phase 5 (Schema v5 / DB v3)"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Cloud Backups", "Disabled (allowBackup=false)"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Vault Crypto", "KeyStore AES-256-GCM"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Vault Screen Guard", "FLAG_SECURE + Auto-lock"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Knox / UPI Safety", "Non-root Android SDK only"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Edge-to-Edge Guard", "API 35+ Safe Insets"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Runtime API", "${Build.VERSION.SDK_INT} (minSdk 26)"); HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Shizuku Bridge", if (shizukuStatus.installed) "v${shizukuStatus.versionName} (Idle)" else "Optional / Not Installed")
                    }

                    YamrajSectionCard {
                        Text("Archive & Migration Guards", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "• .ympack.zip blocks Zip-Slip path traversal and enforces 40 MB unzip cap.\n• SQLite v2→v3 upgrade is strictly non-destructive (preserves Phase 4 Notes, Themes & Vault).\n• ThemeStore auto-migrates Phase 4 prefs to v5.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    val picker = activePicker
    if (picker != null) {
        YamrajColorPickerDialog(
            title = picker.label,
            initialColor = picker.value,
            recentColors = config.recentColors,
            lockOpaque = picker.lockOpaque,
            contrastReferenceArgb = picker.contrastRef,
            onDismiss = { activePicker = null },
            onApply = { chosen ->
                activePicker = null
                ctrl.updateConfig { cur ->
                    val updated = when (picker.key) {
                        "bgColor" -> cur.copy(bgColor = ThemeConfig.enforceOpaque(chosen))
                        "bgGradientEnd" -> cur.copy(bgGradientEnd = ThemeConfig.enforceOpaque(chosen))
                        "surfaceColor" -> cur.copy(surfaceColor = chosen)
                        "surfaceElevated" -> cur.copy(surfaceElevated = chosen)
                        "accentColor" -> cur.copy(accentColor = chosen)
                        "accentSecondary" -> cur.copy(accentSecondary = chosen)
                        "glowColor" -> cur.copy(glowColor = chosen)
                        "borderColor" -> cur.copy(borderColor = chosen)
                        "textPrimary" -> cur.copy(textPrimary = chosen)
                        "textSecondary" -> cur.copy(textSecondary = chosen)
                        else -> cur
                    }
                    updated.withRecentColor(chosen)
                }
            }
        )
    }

    if (showSaveThemeDialog) {
        SimpleTextInputDialog("Save Theme to Library", "Theme name", config.name, "Save", { showSaveThemeDialog = false }) { name ->
            showSaveThemeDialog = false
            scope.launch {
                withContext(Dispatchers.IO) { db.saveTheme(name, config) }
                ctrl.updateConfig { it.copy(name = name) }
                reloadThemes()
                ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                ctrl.notifyToast("Saved \"$name\"")
            }
        }
    }

    val ren = renameCandidate
    if (ren != null) {
        SimpleTextInputDialog("Rename Theme", "New name", ren.name, "Rename", { renameCandidate = null }) { name ->
            renameCandidate = null
            scope.launch { withContext(Dispatchers.IO) { db.renameTheme(ren.id, name) }; reloadThemes() }
        }
    }

    val delTheme = deleteThemeCandidate
    if (delTheme != null) {
        AlertDialog(
            onDismissRequest = { deleteThemeCandidate = null },
            containerColor = Color(config.surfaceElevated),
            title = { Text("Delete saved theme?", color = Color(config.textPrimary)) },
            text = { Text("Remove \"${delTheme.name}\" from local library?", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteThemeCandidate = null
                    scope.launch { withContext(Dispatchers.IO) { db.deleteTheme(delTheme.id) }; reloadThemes() }
                }) { Text("Delete", color = Color(config.dangerColor)) }
            },
            dismissButton = { TextButton(onClick = { deleteThemeCandidate = null }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }

    if (showPasteImportDialog) {
        PasteJsonImportDialog({ showPasteImportDialog = false }) { raw ->
            showPasteImportDialog = false
            when (val res = ThemeStore.importYmThemeJson(raw)) {
                is ImportResult.Ok -> {
                    ctrl.replaceConfig(res.value.copy(recentColors = config.recentColors))
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Imported ${res.value.name}")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = Color(config.surfaceElevated),
            title = { Text("Reset all theme defaults?", color = Color(config.textPrimary)) },
            text = { Text("Notes, Vault entries, assets and saved library themes remain untouched.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    ctrl.replaceConfig(YamrajPresets.CyberKernel)
                    ctrl.notifyToast("Reset to Cyber Kernel")
                }) { Text("Reset", color = Color(config.dangerColor)) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }
}

@Composable
private fun SimpleTextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val config = LocalYamrajConfig.current
    var text by remember { mutableStateOf(initial) }
    Dialog(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true).padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(config.accentColor),
                    unfocusedBorderColor = Color(config.borderColor),
                    focusedTextColor = Color(config.textPrimary),
                    unfocusedTextColor = Color(config.textPrimary)
                )
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(confirmText, { if (text.isNotBlank()) onConfirm(text.trim()) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PasteJsonImportDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    val config = LocalYamrajConfig.current
    var raw by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true).padding(18.dp)) {
            Text("Paste .ymtheme JSON", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = raw,
                onValueChange = { raw = it },
                placeholder = { Text("{\"format\":\"ymtheme\", ...}") },
                minLines = 6,
                maxLines = 12,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(config.accentColor),
                    unfocusedBorderColor = Color(config.borderColor),
                    focusedTextColor = Color(config.textPrimary),
                    unfocusedTextColor = Color(config.textPrimary)
                )
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton("Import", { onImport(raw) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

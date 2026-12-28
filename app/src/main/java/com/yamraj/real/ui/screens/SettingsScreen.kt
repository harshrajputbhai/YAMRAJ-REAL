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
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.FontSourceType
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HapticStrength
import com.yamraj.real.core.design.HeaderWeightOption
import com.yamraj.real.core.design.ImportResult
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.ThemeStore
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.YamrajPresets
import com.yamraj.real.core.design.yamrajSurface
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
    SHAPE("Shape"),
    FONTS("Fonts"),
    MOTION("Motion"),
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

    suspend fun reloadThemes() {
        savedThemes = withContext(Dispatchers.IO) { db.getAllThemes() }
    }

    LaunchedEffect(Unit) { reloadThemes() }

    // SAF Launchers (Zero storage permission needed on Android 10–15/16)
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
                    ctrl.notifyToast("Font imported: ${res.value.name}")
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

    val exportThemeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = ThemeStore.exportYmThemeJson(config)
            val res = withContext(Dispatchers.IO) { ThemeStore.writeTextToUri(context, uri, json) }
            when (res) {
                is ImportResult.Ok -> {
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.notifyToast("Exported .ymtheme successfully")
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
                is ImportResult.Ok -> {
                    when (val parsed = ThemeStore.importYmThemeJson(readRes.value)) {
                        is ImportResult.Ok -> {
                            ctrl.replaceConfig(parsed.value.copy(recentColors = config.recentColors))
                            ctrl.haptic(HapticKind.SUCCESS)
                            ctrl.notifyToast("Imported ${parsed.value.name}")
                        }
                        is ImportResult.Error -> ctrl.notifyToast(parsed.message)
                    }
                }
                is ImportResult.Error -> ctrl.notifyToast(readRes.message)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 104.dp)
    ) {
        YamrajTopBar(
            title = "Design Studio",
            subtitle = "Live tokens • zero rebuild customization",
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .yamrajSurface(config, shape = CircleShape, elevated = true)
                        .clickable {
                            ctrl.haptic(HapticKind.CLICK)
                            showSaveThemeDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(YamrajIcons.Save, "Save Theme", tint = Color(config.accentColor), modifier = Modifier.size(18.dp))
                }
            }
        )

        // Polished horizontal chip bar with clean end padding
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
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                StudioSection.PRESETS -> {
                    YamrajSectionCard {
                        Text("Built-in Style Packs", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("1-tap switch between Cyber Kernel, OLED, iOS, Glass & Material 3.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            YamrajPresets.all.forEach { preset ->
                                val active = config.id == preset.id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (active) Color(preset.accentColor).copy(alpha = 0.22f)
                                            else Color(config.surfaceElevated)
                                        )
                                        .border(
                                            BorderStroke(
                                                if (active) 1.4.dp else 1.dp,
                                                if (active) Color(preset.accentColor) else Color(config.borderColor)
                                            ),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            ctrl.haptic(HapticKind.CLICK)
                                            ctrl.replaceConfig(preset.copy(recentColors = config.recentColors))
                                            ctrl.notifyToast("Applied ${preset.name}")
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.accentColor), CircleShape)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(config.textPrimary)
                                    )
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Saved Themes Library", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                            YamrajChip(
                                label = "Save Current",
                                selected = true,
                                leadingIcon = YamrajIcons.Plus,
                                onClick = { showSaveThemeDialog = true }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        if (savedThemes.isEmpty()) {
                            Text(
                                text = "No custom themes saved yet. Save your active look for instant switching later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(config.textSecondary)
                            )
                        } else {
                            savedThemes.forEachIndexed { idx, rec ->
                                if (idx > 0) HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(rec.bgArgb), CircleShape)
                                            .border(BorderStroke(2.5.dp, Color(rec.accentArgb)), CircleShape)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                val parsed = runCatching {
                                                    ThemeConfig.fromJson(JSONObject(rec.jsonPayload))
                                                }.getOrNull()
                                                if (parsed != null) {
                                                    ctrl.replaceConfig(parsed.copy(recentColors = config.recentColors))
                                                    ctrl.haptic(HapticKind.SUCCESS)
                                                    ctrl.notifyToast("Applied ${rec.name}")
                                                }
                                            }
                                    ) {
                                        Text(rec.name, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (rec.isDark) "Dark pack • Tap to apply" else "Light pack • Tap to apply", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            YamrajIcons.Edit, "Rename", tint = Color(config.textSecondary),
                                            modifier = Modifier.size(18.dp).clickable { renameCandidate = rec }
                                        )
                                        Icon(
                                            YamrajIcons.Copy, "Duplicate", tint = Color(config.textSecondary),
                                            modifier = Modifier.size(18.dp).clickable {
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { db.duplicateTheme(rec.id) }
                                                    reloadThemes()
                                                    ctrl.notifyToast("Duplicated ${rec.name}")
                                                }
                                            }
                                        )
                                        Icon(
                                            YamrajIcons.Trash, "Delete", tint = Color(config.textMuted),
                                            modifier = Modifier.size(18.dp).clickable { deleteThemeCandidate = rec }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text(".ymtheme Pack Backup", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Move your full setup directly to S26 Ultra or share as JSON — zero rebuild.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            YamrajPrimaryButton(
                                text = "Export File",
                                icon = YamrajIcons.Upload,
                                onClick = {
                                    val safeName = config.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "theme" }
                                    exportThemeLauncher.launch("$safeName.ymtheme.json")
                                },
                                modifier = Modifier.weight(1f)
                            )
                            YamrajPrimaryButton(
                                text = "Import File",
                                icon = YamrajIcons.Download,
                                outlined = true,
                                onClick = { importThemeLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            YamrajPrimaryButton(
                                text = "Copy JSON",
                                outlined = true,
                                onClick = {
                                    val json = ThemeStore.exportYmThemeJson(config)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("ymtheme", json))
                                    ctrl.notifyToast("Theme JSON copied")
                                },
                                modifier = Modifier.weight(1f)
                            )
                            YamrajPrimaryButton(
                                text = "Paste JSON",
                                outlined = true,
                                onClick = { showPasteImportDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajPrimaryButton(
                            text = "Reset All Defaults",
                            containerColor = Color(config.dangerColor),
                            outlined = true,
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                StudioSection.COLORS -> {
                    // Background Engine
                    YamrajSectionCard {
                        Text("Background Engine", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(
                            options = BgMode.entries.map { it.label },
                            selectedIndex = BgMode.entries.indexOf(config.bgMode),
                            onSelect = { idx -> ctrl.updateConfig { it.copy(bgMode = BgMode.entries[idx]) } }
                        )
                        if (config.bgMode == BgMode.GRADIENT_LINEAR) {
                            Spacer(Modifier.height(10.dp))
                            YamrajSlider(
                                value = config.bgGradientAngle,
                                onValueChange = { a -> ctrl.updateConfig { it.copy(bgGradientAngle = a) } },
                                valueRange = 0f..360f,
                                label = "Gradient Angle",
                                valueLabel = "${config.bgGradientAngle.toInt()}°"
                            )
                        }
                        if (config.bgMode == BgMode.WALLPAPER) {
                            Spacer(Modifier.height(10.dp))
                            YamrajPrimaryButton(
                                text = if (config.wallpaperPath.isBlank()) "Pick Gallery Wallpaper" else "Change Wallpaper",
                                icon = YamrajIcons.Image,
                                outlined = true,
                                onClick = { wallpaperPicker.launch(arrayOf("image/*")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            YamrajSlider(
                                value = config.wallpaperDim,
                                onValueChange = { d -> ctrl.updateConfig { it.copy(wallpaperDim = d) } },
                                valueRange = 0.15f..0.94f,
                                label = "OLED Dim Overlay",
                                valueLabel = "${(config.wallpaperDim * 100).toInt()}%"
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow(
                            title = "Dark Mode Palette",
                            subtitle = "Switches status bar icon tint & specular rim color",
                            checked = config.isDark,
                            onCheckedChange = { dark -> ctrl.updateConfig { it.copy(isDark = dark) } }
                        )
                    }

                    val colorTokens = listOf(
                        ColorTokenSpec("bgColor", "Background", "Alpha locked 100% (prevents haze)", config.bgColor, lockOpaque = true, contrastRef = config.textPrimary),
                        ColorTokenSpec("bgGradientEnd", "Gradient End", "Secondary backdrop tone (locked 100%)", config.bgGradientEnd, lockOpaque = true),
                        ColorTokenSpec("surfaceColor", "Card Surface", "Supports translucent glass alpha", config.surfaceColor),
                        ColorTokenSpec("surfaceElevated", "Elevated Surface", "Dock, dialogs & active chips", config.surfaceElevated),
                        ColorTokenSpec("accentColor", "Primary Accent", "Buttons, active dock & highlights", config.accentColor, contrastRef = config.bgColor),
                        ColorTokenSpec("accentSecondary", "Secondary Accent", "Network & dual-tone gradients", config.accentSecondary),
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ctrl.haptic(HapticKind.TICK)
                                        activePicker = spec
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(spec.value))
                                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)), RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(spec.label, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                        if (spec.lockOpaque) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(YamrajIcons.Lock, null, tint = Color(config.accentColor), modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    text = ColorMath.toHex(spec.value, includeAlpha = !spec.lockOpaque),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = Color(config.textMuted)
                                )
                            }
                        }
                    }
                }

                StudioSection.SHAPE -> {
                    YamrajSectionCard {
                        Text("Surface Style", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SurfaceMode.entries.forEach { mode ->
                                YamrajChip(
                                    label = mode.label,
                                    selected = config.surfaceMode == mode,
                                    onClick = { ctrl.updateConfig { it.copy(surfaceMode = mode) } }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow(
                            title = "iOS-Style Controls",
                            subtitle = "Off = classic Material 3 switches",
                            checked = config.useIosControls,
                            onCheckedChange = { ios -> ctrl.updateConfig { it.copy(useIosControls = ios) } }
                        )
                    }

                    YamrajSectionCard {
                        Text("Separate Corner Radii", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Tune Tiles, Cards, Dock and Buttons independently.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSlider(config.tileRadiusDp, { v -> ctrl.updateConfig { it.copy(tileRadiusDp = v) } }, valueRange = 6f..36f, label = "Home Tiles", valueLabel = "${config.tileRadiusDp.toInt()} dp")
                        YamrajSlider(config.cardRadiusDp, { v -> ctrl.updateConfig { it.copy(cardRadiusDp = v) } }, valueRange = 6f..36f, label = "Cards", valueLabel = "${config.cardRadiusDp.toInt()} dp")
                        YamrajSlider(config.dockRadiusDp, { v -> ctrl.updateConfig { it.copy(dockRadiusDp = v) } }, valueRange = 10f..40f, label = "Bottom Dock", valueLabel = "${config.dockRadiusDp.toInt()} dp")
                        YamrajSlider(config.buttonRadiusDp, { v -> ctrl.updateConfig { it.copy(buttonRadiusDp = v) } }, valueRange = 6f..32f, label = "Buttons & Inputs", valueLabel = "${config.buttonRadiusDp.toInt()} dp")
                    }

                    YamrajSectionCard {
                        Text("Glass & Rim Finish", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.glowIntensity, { v -> ctrl.updateConfig { it.copy(glowIntensity = v) } }, valueRange = 0f..0.85f, label = "Ambient Glow", valueLabel = "${(config.glowIntensity * 100).toInt()}%")
                        YamrajSlider(config.rimOpacity, { v -> ctrl.updateConfig { it.copy(rimOpacity = v) } }, valueRange = 0f..0.60f, label = "Specular Top Rim", valueLabel = "${(config.rimOpacity * 100).toInt()}%")
                    }
                }

                StudioSection.FONTS -> {
                    YamrajSectionCard {
                        Text("Font Source", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            YamrajChip("System Sans", config.fontSource == FontSourceType.SYSTEM_SANS, { ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_SANS) } })
                            YamrajChip("Mono", config.fontSource == FontSourceType.SYSTEM_MONO, { ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_MONO) } })
                            YamrajChip(
                                label = if (bundledStatus.hasBundledInter) "Bundled Inter" else "Inter (Missing)",
                                selected = config.fontSource == FontSourceType.BUNDLED_INTER,
                                onClick = {
                                    if (bundledStatus.hasBundledInter) {
                                        ctrl.updateConfig { it.copy(fontSource = FontSourceType.BUNDLED_INTER) }
                                    } else {
                                        ctrl.notifyToast("Drop inter_*.ttf in res/font/ or Import below")
                                    }
                                }
                            )
                            YamrajChip(
                                label = if (bundledStatus.hasBundledMono) "Bundled Mono" else "JB Mono (Missing)",
                                selected = config.fontSource == FontSourceType.BUNDLED_MONO,
                                onClick = {
                                    if (bundledStatus.hasBundledMono) {
                                        ctrl.updateConfig { it.copy(fontSource = FontSourceType.BUNDLED_MONO) }
                                    } else {
                                        ctrl.notifyToast("Drop jetbrains_mono_regular.ttf or Import below")
                                    }
                                }
                            )
                        }

                        if (!bundledStatus.hasBundledInter) {
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(config.accentColor).copy(alpha = 0.11f))
                                    .border(BorderStroke(1.dp, Color(config.accentColor).copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "To override your phone's cursive font permanently, import any .ttf / .otf below (copied safely into app storage) or drop inter_regular/medium/semibold/bold.ttf into res/font/.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(config.textSecondary)
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        YamrajPrimaryButton(
                            text = "Import Font (.ttf / .otf)",
                            icon = YamrajIcons.Plus,
                            outlined = true,
                            onClick = { fontPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (importedFonts.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Imported Fonts", style = MaterialTheme.typography.labelLarge, color = Color(config.textSecondary))
                            Spacer(Modifier.height(6.dp))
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
                                            ctrl.updateConfig {
                                                it.copy(
                                                    fontSource = FontSourceType.IMPORTED,
                                                    importedFontPath = item.path,
                                                    importedFontName = item.name
                                                )
                                            }
                                            ctrl.haptic(HapticKind.CLICK)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                        Text("${item.sizeBytes / 1024} KB • ${if (active) "Active" else "Tap to use"}", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                                    }
                                    Icon(
                                        YamrajIcons.Trash, "Remove Font", tint = Color(config.textMuted),
                                        modifier = Modifier.size(18.dp).clickable {
                                            FontManager.deleteImportedFont(item.path)
                                            FontManager.clearCache()
                                            if (active) ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_SANS, importedFontPath = "") }
                                            fontRefreshKey++
                                        }
                                    )
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text("Typography Scale & Rhythm", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow(
                            title = "Follow Phone Font Size",
                            checked = config.followSystemFontScale,
                            onCheckedChange = { f -> ctrl.updateConfig { it.copy(followSystemFontScale = f) } }
                        )
                        YamrajSlider(config.appFontScale, { v -> ctrl.updateConfig { it.copy(appFontScale = v) } }, valueRange = 0.78f..1.38f, label = "App Font Scale", valueLabel = String.format(Locale.US, "%.2fx", config.appFontScale))
                        YamrajSlider(config.letterSpacingSp, { v -> ctrl.updateConfig { it.copy(letterSpacingSp = v) } }, valueRange = -0.3f..1.6f, label = "Letter Spacing", valueLabel = String.format(Locale.US, "%.2f sp", config.letterSpacingSp))
                        YamrajSlider(config.lineHeightMultiplier, { v -> ctrl.updateConfig { it.copy(lineHeightMultiplier = v) } }, valueRange = 1.12f..1.70f, label = "Line Height", valueLabel = String.format(Locale.US, "%.2fx", config.lineHeightMultiplier))
                        Spacer(Modifier.height(8.dp))
                        Text("Header Weight", style = MaterialTheme.typography.labelLarge, color = Color(config.textSecondary))
                        Spacer(Modifier.height(6.dp))
                        YamrajSegmentedControl(
                            options = HeaderWeightOption.entries.map { it.label },
                            selectedIndex = HeaderWeightOption.entries.indexOf(config.headerWeight),
                            onSelect = { idx -> ctrl.updateConfig { it.copy(headerWeight = HeaderWeightOption.entries[idx]) } }
                        )
                    }
                }

                StudioSection.MOTION -> {
                    YamrajSectionCard {
                        Text("Motion Preset", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow(title = "Reduce Motion", subtitle = "Accessibility fast fades", checked = config.motion.reduceMotion, onCheckedChange = { r ->
                            ctrl.updateConfig { it.copy(motion = it.motion.copy(reduceMotion = r)) }
                        })
                        YamrajToggleRow(title = "3D Card Tilt", subtitle = "Interactive tilt in Labs", checked = config.motion.enable3DTilt, onCheckedChange = { t ->
                            ctrl.updateConfig { it.copy(motion = it.motion.copy(enable3DTilt = t)) }
                        })
                        YamrajSlider(config.motion.durationScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(durationScale = v)) } }, valueRange = 0.2f..2.0f, label = "Duration Scale", valueLabel = String.format(Locale.US, "%.2fx", config.motion.durationScale))
                        YamrajSlider(config.motion.pressScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(pressScale = v)) } }, valueRange = 0.88f..0.99f, label = "Press Bounce Scale", valueLabel = String.format(Locale.US, "%.2fx", config.motion.pressScale))
                    }

                    YamrajSectionCard {
                        Text("Apple Taptic-Style Haptics", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Detected motor: ${motorInfo.summary}", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(
                            options = HapticStrength.entries.map { it.label },
                            selectedIndex = HapticStrength.entries.indexOf(config.motion.hapticStrength),
                            onSelect = { idx ->
                                val hs = HapticStrength.entries[idx]
                                ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticStrength = hs)) }
                                ctrl.hapticsEngine.play(HapticKind.CLICK, hs)
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow(title = "Slider Detent Ticks", subtitle = "Crisp tick while dragging sliders", checked = config.motion.hapticOnScrollTicks, onCheckedChange = { t ->
                            ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticOnScrollTicks = t)) }
                        })
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton("Test Tick", { ctrl.haptic(HapticKind.TICK) }, outlined = true)
                            YamrajPrimaryButton("Test Click", { ctrl.haptic(HapticKind.CLICK) }, outlined = true)
                            YamrajPrimaryButton("Test Success", { ctrl.haptic(HapticKind.SUCCESS) }, outlined = true)
                        }
                    }
                }

                StudioSection.LAYOUT -> {
                    YamrajSectionCard(accentHighlight = config.layout.proModeEnabled) {
                        YamrajToggleRow(
                            title = "Pro Mode Micro-Inspector",
                            subtitle = "Unlocks granular geometry, gap, border & dock offset controls",
                            checked = config.layout.proModeEnabled,
                            onCheckedChange = { p -> ctrl.updateConfig { it.copy(layout = it.layout.copy(proModeEnabled = p)) } }
                        )
                    }

                    YamrajSectionCard {
                        Text("Home Grid & Labels", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(
                            options = listOf("3 Cols", "4 Cols", "5 Cols"),
                            selectedIndex = (config.layout.gridColumns - 3).coerceIn(0, 2),
                            onSelect = { idx -> ctrl.updateConfig { it.copy(layout = it.layout.copy(gridColumns = idx + 3)) } }
                        )
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow(title = "Show Tile Labels", checked = config.layout.showTileLabels, onCheckedChange = { s ->
                            ctrl.updateConfig { it.copy(layout = it.layout.copy(showTileLabels = s)) }
                        })
                        YamrajToggleRow(title = "Compact Header", subtitle = "Saves vertical screen space", checked = config.layout.compactHeader, onCheckedChange = { c ->
                            ctrl.updateConfig { it.copy(layout = it.layout.copy(compactHeader = c)) }
                        })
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
                            Text("Security & Build Status", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        }
                        Spacer(Modifier.height(10.dp))
                        SpecRow("Phase", "Phase 4 (Schema v4)")
                        HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Cloud Backups", "Disabled (allowBackup=false)")
                        HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Vault Crypto", "KeyStore AES-256-GCM")
                        HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Vault Screen Guard", "FLAG_SECURE + Auto-lock")
                        HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Knox / UPI Safety", "Non-root Android SDK only")
                        HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.4f))
                        SpecRow("Android API", "${Build.VERSION.SDK_INT} (minSdk 26)")
                    }

                    YamrajSectionCard {
                        Text("Future Engine Roadmap", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "• Phase 5: Lottie (.json) & Rive (.riv) import slots, micro-click SFX (SoundPool), morph sheets & optional Shizuku bridge.\n• Phase 6: Real backdrop blur (RenderEffect API 31+) & AGSL Liquid Glass refraction shaders (API 33+) with Lite / Ultra GPU toggle for M35 5G vs S26 Ultra.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    // Color Picker Dialog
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
        SimpleTextInputDialog(
            title = "Save Theme to Library",
            label = "Theme name",
            initial = config.name,
            confirmText = "Save",
            onDismiss = { showSaveThemeDialog = false },
            onConfirm = { name ->
                showSaveThemeDialog = false
                scope.launch {
                    withContext(Dispatchers.IO) { db.saveTheme(name, config) }
                    ctrl.updateConfig { it.copy(name = name) }
                    reloadThemes()
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.notifyToast("Saved \"$name\"")
                }
            }
        )
    }

    val ren = renameCandidate
    if (ren != null) {
        SimpleTextInputDialog(
            title = "Rename Theme",
            label = "New name",
            initial = ren.name,
            confirmText = "Rename",
            onDismiss = { renameCandidate = null },
            onConfirm = { name ->
                renameCandidate = null
                scope.launch {
                    withContext(Dispatchers.IO) { db.renameTheme(ren.id, name) }
                    reloadThemes()
                }
            }
        )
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
                    scope.launch {
                        withContext(Dispatchers.IO) { db.deleteTheme(delTheme.id) }
                        reloadThemes()
                    }
                }) { Text("Delete", color = Color(config.dangerColor)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteThemeCandidate = null }) { Text("Cancel", color = Color(config.textSecondary)) }
            }
        )
    }

    if (showPasteImportDialog) {
        PasteJsonImportDialog(
            onDismiss = { showPasteImportDialog = false },
            onImport = { raw ->
                showPasteImportDialog = false
                when (val res = ThemeStore.importYmThemeJson(raw)) {
                    is ImportResult.Ok -> {
                        ctrl.replaceConfig(res.value.copy(recentColors = config.recentColors))
                        ctrl.haptic(HapticKind.SUCCESS)
                        ctrl.notifyToast("Imported ${res.value.name}")
                    }
                    is ImportResult.Error -> ctrl.notifyToast(res.message)
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = Color(config.surfaceElevated),
            title = { Text("Reset all theme defaults?", color = Color(config.textPrimary)) },
            text = { Text("Notes, Vault entries and saved library themes remain untouched.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    ctrl.replaceConfig(YamrajPresets.CyberKernel)
                    ctrl.notifyToast("Reset to Cyber Kernel")
                }) { Text("Reset", color = Color(config.dangerColor)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = Color(config.textSecondary)) }
            }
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true)
                .padding(18.dp)
        ) {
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
private fun PasteJsonImportDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val config = LocalYamrajConfig.current
    var raw by remember { mutableStateOf("") }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true)
                .padding(18.dp)
        ) {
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

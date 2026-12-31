package com.yamraj.real.ui.screens
import com.yamraj.real.core.design.ModulePresetIO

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.BuildConfig
import com.yamraj.real.core.db.SavedThemeRecord
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.BgMode
import com.yamraj.real.core.design.BundledFontStatus
import com.yamraj.real.core.design.ClickSoundStyle
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.DockTabId
import com.yamraj.real.core.design.ElementFontOverride
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.FontSourceType
import com.yamraj.real.core.design.GpuTier
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HapticStrength
import com.yamraj.real.core.design.HeaderWeightOption
import com.yamraj.real.core.design.HomeTitleAlignment
import com.yamraj.real.core.design.ImportResult
import com.yamraj.real.core.design.ImportedFontItem
import com.yamraj.real.core.design.LiquidGlassEngine
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.PackManager
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.ThemeStore
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.YamrajPresets
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.BatterySnapshot
import com.yamraj.real.core.hardware.NetworkSnapshot
import com.yamraj.real.core.hardware.TorchState
import com.yamraj.real.core.security.SafeBootGuard
import com.yamraj.real.core.security.SafeBootState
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

enum class SettingsDestination {
    VAULT,
    LABS_TOOLS,
    NOTES,
    TORCH,
    BATTERY,
    NETWORK,
    TOOLS
}

private enum class SettingsSection(val label: String) {
    HUB("Hub"),
    BRAND("Brand"),
    PRESETS("Presets"),
    COLORS("Colors"),
    GLASS("Glass"),
    SHAPE("Shape"),
    FONTS("Fonts"),
    MOTION("Motion"),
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
    notesCount: Int,
    vaultCount: Int,
    battery: BatterySnapshot,
    network: NetworkSnapshot,
    torch: TorchState,
    onOpenDestination: (SettingsDestination) -> Unit,
    activePillar: SettingsPillar?,
    onActivePillarChange: (SettingsPillar?) -> Unit,
    navEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Home",
    initialSection: String = "HUB",
    onSectionChanged: (String) -> Unit = {}
) {
    val context = LocalContext.current


    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val mono = LocalYamrajMonoFamily.current
    val scope = rememberCoroutineScope()
    val motionExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "motion")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Motion JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val motionImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Motion JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val sfxExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "sfx")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("SFX JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val sfxImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("SFX JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val hapticsExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "haptics")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Haptics JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val hapticsImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Haptics JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val vfxExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "glass")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("VFX JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val bgExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "background")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Background JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val bgImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Background JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val paletteExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "palette")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Palette JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val paletteImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Palette JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val surfaceSetExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "surface")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Surface JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val surfaceSetImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Surface JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val layoutExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "layout")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Layout JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val layoutImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Layout JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val glowExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val modJson = ModulePresetIO.extractModuleJson(config.toJson(), "glow")
            ModulePresetIO.writeJson(context, uri, modJson)
                .onSuccess { ctrl.notifyToast("Glow JSON exported") }
                .onFailure { ctrl.notifyToast("Export failed: ${it.message}") }
        }
    }
    val glowImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("Glow JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val vfxImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { incoming ->
                    val merged = ModulePresetIO.mergeModuleJson(config.toJson(), incoming)
                    ctrl.updateConfig { ThemeConfig.fromJson(merged) }
                    ctrl.notifyToast("VFX JSON imported")
                }
                .onFailure { ctrl.notifyToast("Import failed: ${it.message}") }
        }
    }
    val ymBundleExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.exportFullBundleZip(context, uri, config.toJson().toString(2))
                .onSuccess { count -> ctrl.notifyToast("Exported .ymtheme bundle ($count assets)") }
                .onFailure { ctrl.notifyToast("Bundle export failed: ${it.message}") }
        }
    }
    val ymBundleImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.importFullBundleZip(context, uri)
                .onSuccess { (rawJson, count) ->
                    runCatching { JSONObject(rawJson) }.onSuccess { j -> ctrl.updateConfig { ThemeConfig.fromJson(j) } }
                    ctrl.notifyToast("Imported .ymtheme bundle ($count assets)")
                }
                .onFailure { ctrl.notifyToast("Bundle import failed: ${it.message}") }
        }
    }
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp

    var section by remember(initialSection) { mutableStateOf(SettingsSection.entries.firstOrNull { it.name == initialSection } ?: SettingsSection.HUB) }
    LaunchedEffect(section) { onSectionChanged(section.name) }
    var savedThemes by remember { mutableStateOf<List<SavedThemeRecord>>(emptyList()) }
    var activePicker by remember { mutableStateOf<ColorTokenSpec?>(null) }
    var activeElementColorSlot by remember { mutableStateOf<String?>(null) }
    var pendingFontSlot by remember { mutableStateOf<String?>(null) }

    var showSaveThemeDialog by remember { mutableStateOf(false) }
    var renameCandidate by remember { mutableStateOf<SavedThemeRecord?>(null) }
    var deleteThemeCandidate by remember { mutableStateOf<SavedThemeRecord?>(null) }
    var showPasteImportDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var crashRefresh by remember { mutableIntStateOf(0) }
    var wpTargetKey by remember { mutableStateOf("all") }
    var fontRefreshKey by remember { mutableIntStateOf(0) }

    var importedFonts by remember { mutableStateOf<List<ImportedFontItem>>(emptyList()) }
    var bootState by remember { mutableStateOf(SafeBootState(false, 0, "", "")) }

    val bundledStatus = remember { FontManager.checkBundledStatus(context) }
    val motorInfo = remember { ctrl.hapticsEngine.describeMotor() }
    val shizukuStatus = remember { ShizukuBridge.checkStatus(context) }

    suspend fun reloadThemes() {
        savedThemes = withContext(Dispatchers.IO) { db.getAllThemes() }
    }

    LaunchedEffect(Unit) { reloadThemes() }
    LaunchedEffect(fontRefreshKey) {
        importedFonts = withContext(Dispatchers.IO) { FontManager.listImportedFonts(context) }
    }
    LaunchedEffect(crashRefresh) {
        bootState = withContext(Dispatchers.IO) { SafeBootGuard.readState(context) }
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { ThemeStore.importFontFromUri(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    fontRefreshKey++
                    ctrl.updateConfig { it.copy(fontSource = FontSourceType.IMPORTED, importedFontPath = res.value.path, importedFontName = res.value.name) }
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Global font imported: ${res.value.name}")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val elementFontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val slot = pendingFontSlot
        pendingFontSlot = null
        if (uri == null || slot.isNullOrBlank()) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { ThemeStore.importElementFontFromUri(context, uri, slot) }
            when (res) {
                is ImportResult.Ok -> {
                    ctrl.updateConfig { cur ->
                        if (slot == "title") {
                            cur.copy(
                                brand = cur.brand.copy(
                                    titleFont = cur.brand.titleFont.copy(
                                        useGlobalFont = false,
                                        fontSource = FontSourceType.IMPORTED,
                                        importedFontPath = res.value.path,
                                        importedFontName = res.value.name
                                    )
                                )
                            )
                        } else {
                            val tab = runCatching { DockTabId.valueOf(slot.uppercase(Locale.US)) }.getOrNull()
                            if (tab != null) {
                                cur.copy(
                                    brand = cur.brand.withDockFont(
                                        tab,
                                        cur.brand.fontFor(tab).copy(
                                            useGlobalFont = false,
                                            fontSource = FontSourceType.IMPORTED,
                                            importedFontPath = res.value.path,
                                            importedFontName = res.value.name
                                        )
                                    )
                                )
                            } else cur
                        }
                    }
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                    ctrl.notifyToast("Font applied to ${slot.replaceFirstChar { it.uppercase(Locale.US) }} only")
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
                    ctrl.updateConfig { it.copy(sound = it.sound.copy(customClickPath = res.value.first, customClickName = res.value.second)) }
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.notifyToast("Custom SFX loaded: ${res.value.second}")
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
                    ctrl.updateConfig {
                    if (wpTargetKey == "all") {
                        it.copy(bgMode = BgMode.WALLPAPER, wallpaperPath = res.value)
                    } else {
                        it.copy(
                            bgMode = BgMode.WALLPAPER,
                            screenWallpapers = it.screenWallpapers + (wpTargetKey to res.value)
                        )
                    }
                }
                    ctrl.haptic(HapticKind.SUCCESS); ctrl.notifyToast("Wallpaper applied")
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val exportThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { ThemeStore.writeTextToUri(context, uri, ThemeStore.exportYmThemeJson(config)) }
            when (res) {
                is ImportResult.Ok -> { ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Exported .ymtheme JSON") }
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
            val res = withContext(Dispatchers.IO) { PackManager.exportYmPackZip(context, uri, config, db) }
            when (res) {
                is ImportResult.Ok -> { ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Exported .ympack.zip (${res.value} items)") }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val importPackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { PackManager.importYmPackZip(context, uri, db, ctrl.soundEngine) }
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = dockClearance)
    ) {
        SettingsPillarHubScreen(
            activePillar = activePillar,
            onActivePillarChange = onActivePillarChange,
            navEnabled = navEnabled,
            hubHeader = {
                YamrajTopBar(
                    title = config.brand.labelFor(DockTabId.SETTINGS),
                    subtitle = "",
                    onBack = onBack,
                    backLabel = backLabel
                )
            },
                primaryColor = MaterialTheme.colorScheme.primary,
                surfaceColor = Color(0xFF111827).copy(alpha = 0.85f),
                borderColor = Color.White.copy(alpha = 0.14f),
                textPrimary = Color(config.textPrimary),
                textSecondary = Color(config.textSecondary),
                pillarIcons = mapOf(
                    SettingsPillar.IDENTITY to YamrajIcons.Edit,
                    SettingsPillar.APPEARANCE to YamrajIcons.Layers,
                    SettingsPillar.TYPOGRAPHY to YamrajIcons.Edit,
                    SettingsPillar.MOTION to YamrajIcons.Archive,
                    SettingsPillar.SECURITY to YamrajIcons.Shield
                ),
                identityContent = {
YamrajSectionCard(padding = 6.dp) {
                        SettingsNavRow(
                            icon = YamrajIcons.Notes,
                            tint = Color(config.accentSecondary),
                            title = "Notes",
                            subtitle = "Local notes and Markdown export",
                            badge = "$notesCount",
                            onClick = { onOpenDestination(SettingsDestination.NOTES) }
                        )
                    }

                    YamrajSectionCard(padding = 6.dp) {
                        SettingsNavRow(
                            icon = YamrajIcons.Torch,
                            tint = Color(config.warningColor),
                            title = "Flashlight",
                            subtitle = "Brightness control and screen light",
                            badge = if (torch.isOn) "ON" else "OFF",
                            onClick = { onOpenDestination(SettingsDestination.TORCH) }
                        )
                        RowDivider()
                        SettingsNavRow(
                            icon = YamrajIcons.Battery,
                            tint = if (battery.percent <= 20 && !battery.isCharging) Color(config.dangerColor) else Color(config.successColor),
                            title = "Battery",
                            subtitle = battery.statusLabel,
                            badge = "${battery.percent}%",
                            onClick = { onOpenDestination(SettingsDestination.BATTERY) }
                        )
                        RowDivider()
                        SettingsNavRow(
                            icon = YamrajIcons.Network,
                            tint = if (network.hasValidatedInternet) Color(config.accentSecondary) else Color(config.warningColor),
                            title = "Network",
                            subtitle = if (network.hasValidatedInternet) "Connected" else "Offline",
                            badge = network.shortLabel,
                            onClick = { onOpenDestination(SettingsDestination.NETWORK) }
                        )
                        RowDivider()
                        SettingsNavRow(
                            icon = YamrajIcons.Cpu,
                            tint = Color(config.textPrimary),
                            title = "Device Info",
                            subtitle = "Hardware details and color utilities",
                            badge = "API ${Build.VERSION.SDK_INT}",
                            onClick = { onOpenDestination(SettingsDestination.TOOLS) }
                        )
                    }

                    YamrajSectionCard {
                        YamrajToggleRow(
                            title = "Hide Status Bar on Home",
                            subtitle = "Hide time, signal, and battery on Home",
                            checked = config.brand.hideHomeStatusBar,
                            onCheckedChange = { hide -> ctrl.updateConfig { it.copy(brand = it.brand.copy(hideHomeStatusBar = hide)) } }
                        )
                        YamrajToggleRow(
                            title = "Hide Status Bar Everywhere",
                            subtitle = "Hide status bar on all screens",
                            checked = config.brand.hideStatusBarEverywhere,
                            onCheckedChange = { hide -> ctrl.updateConfig { it.copy(brand = it.brand.copy(hideStatusBarEverywhere = hide)) } }
                        )
                    }

// Home Title (Dedicated isolated editor — affects ONLY Home title!)
                    val titleOv = config.brand.titleFont
                    val baseTitlePreview = MaterialTheme.typography.headlineMedium
                    val titlePreviewStyle = remember(context, config, titleOv, baseTitlePreview) {
                        FontManager.resolveElementTextStyle(context, config, baseTitlePreview, titleOv)
                    }
                    YamrajSectionCard(accentHighlight = true) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Home Title", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                            YamrajChip("Reset", false, {
                                FontManager.deleteElementFontsForSlot(context, "title")
                                ctrl.updateConfig {
                                    it.copy(
                                        brand = it.brand.copy(
                                            homeTitle = "YAMRAJ REAL",
                                            homeTitleAlignment = HomeTitleAlignment.TOP_CENTER,
                                            homeTitleTopOffsetDp = 28f,
                                            titleFont = ElementFontOverride()
                                        )
                                    )
                                }
                                ctrl.notifyToast("Reset Home Title")
                            }, leadingIcon = YamrajIcons.Restore)
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(config.bgColor).copy(alpha = 0.72f))
                                .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(14.dp))
                                .padding(vertical = 14.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = config.brand.homeTitle.ifBlank { "YAMRAJ REAL" },
                                style = titlePreviewStyle,
                                color = titleOv.colorArgb?.let { Color(it) } ?: Color(config.textPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = config.brand.homeTitle,
                            onValueChange = { txt -> ctrl.updateConfig { it.copy(brand = it.brand.copy(homeTitle = txt.take(36))) } },
                            label = { Text("Title Text") },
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
                        YamrajSegmentedControl(
                            options = HomeTitleAlignment.entries.map { it.label },
                            selectedIndex = HomeTitleAlignment.entries.indexOf(config.brand.homeTitleAlignment),
                            onSelect = { idx -> ctrl.updateConfig { it.copy(brand = it.brand.copy(homeTitleAlignment = HomeTitleAlignment.entries[idx])) } }
                        )
                        if (config.brand.homeTitleAlignment != HomeTitleAlignment.CENTER) {
                            Spacer(Modifier.height(8.dp))
                            YamrajSlider(
                                value = config.brand.homeTitleTopOffsetDp,
                                onValueChange = { dp -> ctrl.updateConfig { it.copy(brand = it.brand.copy(homeTitleTopOffsetDp = dp)) } },
                                valueRange = 8f..220f,
                                label = "Top Margin",
                                valueLabel = "${config.brand.homeTitleTopOffsetDp.toInt()} dp"
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        ElementFontEditorBody(
                                slotLabel = "Title",
                                override = titleOv,
                                bundledStatus = bundledStatus,
                                onUpdate = { nextOv -> ctrl.updateConfig { it.copy(brand = it.brand.copy(titleFont = nextOv)) } },
                                onImportFont = {
                                pendingFontSlot = "title"
                                elementFontPicker.launch(arrayOf("*/*"))
                            },
                                onPickColor = { activeElementColorSlot = "title" }
                        
                            )
                    }

                    // 3 Dock Tab Editors (Each strictly isolated to ONLY that single tab!)
                    DockTabId.entries.forEach { tab ->
                        val slotKey = tab.name.lowercase(Locale.US)
                        val tabOv = config.brand.fontFor(tab)
                        YamrajSectionCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Tab ${tab.ordinal + 1}: ${tab.defaultLabel} (Isolated)", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                                YamrajChip("Reset", false, {
                                    FontManager.deleteElementFontsForSlot(context, slotKey)
                                    ctrl.updateConfig {
                                        it.copy(
                                            brand = it.brand
                                                .withDockLabel(tab, tab.defaultLabel)
                                                .withDockFont(tab, ElementFontOverride())
                                        )
                                    }
                                    ctrl.notifyToast("Reset ${tab.defaultLabel} tab")
                                }, leadingIcon = YamrajIcons.Restore)
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = config.brand.dockLabels[tab] ?: tab.defaultLabel,
                                onValueChange = { txt -> ctrl.updateConfig { it.copy(brand = it.brand.withDockLabel(tab, txt)) } },
                                label = { Text("${tab.defaultLabel} Dock Label") },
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
                            ElementFontEditorBody(
                                slotLabel = tab.defaultLabel,
                                override = tabOv,
                                bundledStatus = FontManager.checkBundledStatus(context),
                                onUpdate = { nextOv -> ctrl.updateConfig { it.copy(brand = it.brand.withDockFont(tab, nextOv)) } },
                                onImportFont = {
                                    pendingFontSlot = slotKey
                                    elementFontPicker.launch(arrayOf("*/*"))
                                },
                                onPickColor = { activeElementColorSlot = slotKey }
                            )
                        }
                    }


YamrajSectionCard {
                        Text("Built-in Style Packs", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Switching preserves your brand title, 3 dock fonts, SFX & assets.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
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
                                            ctrl.replaceConfig(config.applyVisualPreset(preset, preserveUserLayoutAndAssets = true))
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
                var showJsonBackup by remember { mutableStateOf(false) }
                Text("Backup & Share", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Full .ympack.zip bundle with theme, fonts, wallpaper, custom SFX & assets.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton("Export .zip", {
                        val safe = config.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "yamraj" }
                        exportPackLauncher.launch("$safe.ympack.zip")
                    }, icon = YamrajIcons.Archive, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton("Import .zip", { importPackLauncher.launch(arrayOf("*/*")) }, icon = YamrajIcons.Download, outlined = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                YamrajChip(
                    label = if (showJsonBackup) "Hide JSON Options" else "Advanced (JSON)",
                    selected = showJsonBackup,
                    onClick = { showJsonBackup = !showJsonBackup }
                )
                if (showJsonBackup) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        YamrajPrimaryButton("Export JSON", {
                            val safe = config.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "theme" }
                            exportThemeLauncher.launch("$safe.ymtheme.json")
                        }, icon = YamrajIcons.Upload, outlined = true, modifier = Modifier.weight(1f))
                        YamrajPrimaryButton("Import JSON", { importThemeLauncher.launch(arrayOf("*/*")) }, icon = YamrajIcons.Download, outlined = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YamrajPrimaryButton("Copy JSON", {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("ymtheme", ThemeStore.exportYmThemeJson(config)))
                            ctrl.notifyToast("Theme JSON copied")
                        }, outlined = true, modifier = Modifier.weight(1f))
                        YamrajPrimaryButton("Paste JSON", { showPasteImportDialog = true }, outlined = true, modifier = Modifier.weight(1f))
                    }
                }
            }

                    YamrajSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Saved Themes Library", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                            YamrajChip("Save Current", true, { showSaveThemeDialog = true }, leadingIcon = YamrajIcons.Plus)
                        }
                        Spacer(Modifier.height(10.dp))
                        if (savedThemes.isEmpty()) Text("No custom themes saved yet.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        else savedThemes.forEachIndexed { idx, rec ->
                            if (idx > 0) HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(rec.bgArgb), CircleShape).border(BorderStroke(2.5.dp, Color(rec.accentArgb)), CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f).clickable {
                                    val parsed = runCatching { ThemeConfig.fromJson(JSONObject(rec.jsonPayload)) }.getOrNull()
                                    if (parsed != null) { ctrl.replaceConfig(parsed.copy(recentColors = config.recentColors)); ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Applied ${rec.name}") }
                                }) {
                                    Text(rec.name, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (rec.isDark) "Dark pack • Tap to apply" else "Light pack • Tap to apply", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(YamrajIcons.Edit, "Rename", tint = Color(config.textSecondary), modifier = Modifier.size(18.dp).clickable { renameCandidate = rec })
                                    Icon(YamrajIcons.Copy, "Duplicate", tint = Color(config.textSecondary), modifier = Modifier.size(18.dp).clickable { scope.launch { withContext(Dispatchers.IO) { db.duplicateTheme(rec.id) }; reloadThemes() } })
                                    Icon(YamrajIcons.Trash, "Delete", tint = Color(config.textMuted), modifier = Modifier.size(18.dp).clickable { deleteThemeCandidate = rec })
                                }
                            }
                        }
                    }

            YamrajSectionCard {
                var showResetOptions by remember { mutableStateOf(false) }
                YamrajPrimaryButton(
                    text = if (showResetOptions) "Close Reset Options" else "Reset",
                    onClick = { showResetOptions = !showResetOptions },
                    icon = YamrajIcons.Restore,
                    containerColor = Color(config.dangerColor),
                    outlined = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showResetOptions) {
                    Spacer(Modifier.height(10.dp))
                    Text("Choose what to reset:", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    Spacer(Modifier.height(8.dp))
                    YamrajPrimaryButton("Reset Visuals + Layout", {
                        ctrl.replaceConfig(config.applyVisualPreset(YamrajPresets.IosMidnight, preserveUserLayoutAndAssets = false))
                        ctrl.notifyToast("Reset visuals + layout to iOS Midnight")
                        showResetOptions = false
                    }, icon = YamrajIcons.Restore, outlined = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    YamrajPrimaryButton("Reset All Defaults", {
                        showResetOptions = false
                        showResetConfirm = true
                    }, containerColor = Color(config.dangerColor), outlined = true, modifier = Modifier.fillMaxWidth())
                }
            }
                },
                appearanceContent = {
YamrajSectionCard {
                        Text("Background", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(text = "Export", onClick = { bgExportLauncher.launch("yamraj_background.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { bgImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(BgMode.entries.map { it.label }, BgMode.entries.indexOf(config.bgMode), { idx -> ctrl.updateConfig { it.copy(bgMode = BgMode.entries[idx]) } })
                        if (config.bgMode == BgMode.GRADIENT_LINEAR) {
                            Spacer(Modifier.height(10.dp))
                            YamrajSlider(config.bgGradientAngle, { a -> ctrl.updateConfig { it.copy(bgGradientAngle = a) } }, valueRange = 0f..360f, label = "Gradient Angle", valueLabel = "${config.bgGradientAngle.toInt()}°")
                        }
                        if (config.bgMode == BgMode.WALLPAPER) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val wpTargets = com.yamraj.real.core.design.GeneratedScreenCatalog.wallpaperTargets
                wpTargets.forEach { (key, label) ->
                                    val hasCustom = key != "all" && !config.screenWallpapers[key].isNullOrBlank()
                                    YamrajChip(label = if (hasCustom) "$label •" else label, selected = wpTargetKey == key, onClick = { wpTargetKey = key })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YamrajPrimaryButton(
                            if (config.wallpaperPath.isBlank()) "Choose Wallpaper" else "Change Wallpaper",
                            { wallpaperPicker.launch(arrayOf("image/*", "video/*")) },
                            icon = YamrajIcons.Image,
                            outlined = true,
                            modifier = Modifier.weight(1f)
                        )
                if (config.wallpaperPath.isNotBlank()) {
                    YamrajPrimaryButton(
                        "Remove",
                        {
                            ctrl.replaceConfig(config.copy(wallpaperPath = ""))
                            ctrl.notifyToast("Wallpaper removed")
                        },
                        icon = YamrajIcons.Trash,
                        containerColor = Color(config.dangerColor),
                        outlined = true
                    )
                }
                        if (config.wallpaperPath.isNotBlank()) {
                            YamrajPrimaryButton(
                                "Remove",
                                { ctrl.updateConfig {
                                    if (wpTargetKey == "all") {
                                        it.copy(wallpaperPath = "", bgMode = if (it.screenWallpapers.isEmpty()) BgMode.GRADIENT_RADIAL else it.bgMode)
                                    } else {
                                        it.copy(screenWallpapers = it.screenWallpapers - wpTargetKey)
                                    }
                                } },
                                outlined = true,
                                modifier = Modifier.weight(0.55f)
                            )
                        }
                    }
                            Spacer(Modifier.height(8.dp))
                            YamrajSlider(config.wallpaperDim, { d -> ctrl.updateConfig { it.copy(wallpaperDim = d) } }, valueRange = 0.15f..0.94f, label = "Wallpaper Dimming", valueLabel = "${(config.wallpaperDim * 100).toInt()}%")
                    Spacer(Modifier.height(8.dp))
                    YamrajSlider(config.wallpaperBlurDp, { b -> ctrl.updateConfig { it.copy(wallpaperBlurDp = b) } }, valueRange = 0f..40f, label = "Wallpaper Blur", valueLabel = "${config.wallpaperBlurDp.toInt()} dp")
                    Spacer(Modifier.height(8.dp))
                    YamrajSlider(config.wallpaperTint, { tv -> ctrl.updateConfig { it.copy(wallpaperTint = tv) } }, valueRange = 0f..0.6f, label = "Accent Tint", valueLabel = "${(config.wallpaperTint * 100).toInt()}%")
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("crop" to "Crop", "fit" to "Fit", "stretch" to "Stretch").forEach { (key, lbl) ->
                            val active = config.wallpaperFit == key
                            YamrajPrimaryButton(
                                text = lbl,
                                onClick = { ctrl.updateConfig { it.copy(wallpaperFit = key) } },
                                outlined = !active,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                        }
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Dark Mode", config.isDark, { dark -> ctrl.updateConfig { it.copy(isDark = dark) } }, subtitle = "Use dark appearance throughout the app")
                    }

                YamrajSectionCard {
                    Text("Theme Package", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    Spacer(Modifier.height(4.dp))
                    Text("Includes colors, fonts, and sounds in one file.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YamrajPrimaryButton(text = "Export Theme", onClick = { ymBundleExportLauncher.launch("yamraj_full_theme.ymtheme.zip") }, outlined = true, modifier = Modifier.weight(1f))
                        YamrajPrimaryButton(text = "Import Theme", onClick = { ymBundleImportLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                    }
                }

                    val colorTokens = listOf(
                        ColorTokenSpec("bgColor", "Background", "Primary background color", config.bgColor, lockOpaque = true, contrastRef = config.textPrimary),
                        ColorTokenSpec("bgGradientEnd", "Gradient End", "Secondary gradient color", config.bgGradientEnd, lockOpaque = true),
                        ColorTokenSpec("surfaceColor", "Card Surface", "Card and panel background", config.surfaceColor),
                        ColorTokenSpec("surfaceElevated", "Elevated Surface", "Navigation bar, sheets, and chips", config.surfaceElevated),
                        ColorTokenSpec("accentColor", "Primary Accent", "Buttons and active highlights", config.accentColor, contrastRef = config.bgColor),
                        ColorTokenSpec("accentSecondary", "Secondary Accent", "Secondary highlights and effects", config.accentSecondary),
                        ColorTokenSpec("glowColor", "Ambient Glow", "Subtle background glow", config.glowColor),
                        ColorTokenSpec("borderColor", "Borders", "Card and control outlines", config.borderColor),
                        ColorTokenSpec("textPrimary", "Primary Text", "Headings and body text", config.textPrimary, contrastRef = config.bgColor),
                        ColorTokenSpec("textSecondary", "Secondary Text", "Subtitles and secondary text", config.textSecondary, contrastRef = config.bgColor),
                        ColorTokenSpec("textMuted", "Muted Text", "Captions and hints", config.textMuted, contrastRef = config.surfaceColor),
                        ColorTokenSpec("successColor", "Success Color", "Success status and badges", config.successColor),
                        ColorTokenSpec("warningColor", "Warning Color", "Alerts and warning states", config.warningColor),
                        ColorTokenSpec("dangerColor", "Danger Color", "Errors and destructive actions", config.dangerColor)
                    )

                    YamrajSectionCard {
                        Text("Color Palette", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(text = "Export", onClick = { paletteExportLauncher.launch("yamraj_palette.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { paletteImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        colorTokens.forEachIndexed { idx, spec ->
                            if (idx > 0) HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.42f))
                            Row(modifier = Modifier.fillMaxWidth().clickable { ctrl.haptic(HapticKind.TICK); activePicker = spec }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(spec.value)).border(BorderStroke(1.dp, if (config.isDark) Color.White.copy(alpha = 0.28f) else Color(0xFF0F172A).copy(alpha = 0.24f)), RoundedCornerShape(10.dp)))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(spec.label, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                        if (spec.lockOpaque) { Spacer(Modifier.width(6.dp)); Icon(YamrajIcons.Lock, null, tint = Color(config.accentColor), modifier = Modifier.size(13.dp)) }
                                    }
                                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(ColorMath.toHex(spec.value, !spec.lockOpaque), style = FontManager.tabular(MaterialTheme.typography.labelSmall, mono), color = Color(config.textMuted))
                            }
                        }
                    }


                    YamrajSectionCard {
                        Text("Glass & Effects", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(text = "Export", onClick = { vfxExportLauncher.launch("yamraj_vfx.json") }, outlined = true, modifier = Modifier.weight(1f))
                            YamrajPrimaryButton(text = "Import", onClick = { vfxImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.glass.dockOpacity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(dockOpacity = v)) } }, valueRange = 0.55f..0.99f, label = "Navigation Bar Opacity", valueLabel = "${(config.glass.dockOpacity * 100).toInt()}%")
                        YamrajSlider(config.glass.backdropBlurDp, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(backdropBlurDp = v)) } }, valueRange = 0f..42f, label = "Background Blur", valueLabel = "${config.glass.backdropBlurDp.toInt()} dp")
                        YamrajToggleRow("Animated Background", config.glass.agslShaderEnabled, { e -> ctrl.updateConfig { it.copy(glass = it.glass.copy(agslShaderEnabled = e)) } }, subtitle = "Requires highest visual quality")
                        YamrajToggleRow("Card Edge Highlight", config.glass.cardEdgeShimmer, { e -> ctrl.updateConfig { it.copy(glass = it.glass.copy(cardEdgeShimmer = e)) } }, subtitle = "Subtle top edge reflection on cards")
                        YamrajToggleRow("Animated Edge Glow", config.glass.animatedRimSweep, { e -> ctrl.updateConfig { it.copy(glass = it.glass.copy(animatedRimSweep = e)) } }, subtitle = "Subtle moving highlight on active items")
                        YamrajToggleRow("Touch Highlight", config.glass.touchRippleShine, { e -> ctrl.updateConfig { it.copy(glass = it.glass.copy(touchRippleShine = e)) } }, subtitle = "Light reflection when tapping controls")
                        if (config.glass.customAgslEnabled) {
                            Spacer(Modifier.height(6.dp))
                            YamrajPrimaryButton("Disable Custom Shader", { ctrl.updateConfig { it.copy(glass = it.glass.copy(customAgslEnabled = false)) } }, outlined = true, containerColor = Color(config.warningColor), modifier = Modifier.fillMaxWidth())
                        }
                        YamrajSlider(config.glass.shaderIntensity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(shaderIntensity = v)) } }, valueRange = 0f..0.85f, label = "Effect Intensity", valueLabel = "${(config.glass.shaderIntensity * 100).toInt()}%")
                        YamrajSlider(config.glass.shaderSpeed, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(shaderSpeed = v)) } }, valueRange = 0.1f..2.2f, label = "Effect Speed", valueLabel = String.format(Locale.US, "%.2fx", config.glass.shaderSpeed))
                        YamrajSlider(config.glass.iridescence, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(iridescence = v)) } }, valueRange = 0f..1f, label = "Color Shimmer", valueLabel = "${(config.glass.iridescence * 100).toInt()}%")
                        YamrajSlider(config.glass.grainOpacity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(grainOpacity = v)) } }, valueRange = 0f..0.14f, label = "Subtle Grain", valueLabel = "${(config.glass.grainOpacity * 100).toInt()}%")
                    }

YamrajSectionCard {
                        Text("Material Style", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(text = "Export", onClick = { surfaceSetExportLauncher.launch("yamraj_surface.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { surfaceSetImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SurfaceMode.entries.forEach { mode -> YamrajChip(mode.label, config.surfaceMode == mode, { ctrl.updateConfig { it.copy(surfaceMode = mode) } }) }
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow("System-Style Switches", config.useIosControls, { ios -> ctrl.updateConfig { it.copy(useIosControls = ios) } }, subtitle = "Off uses standard Android switches")
                        YamrajToggleRow("Compact Headers", config.layout.compactHeader, { c -> ctrl.updateConfig { it.copy(layout = it.layout.copy(compactHeader = c)) } })
                    }
                    YamrajSectionCard {
                        Text("Corner Radii & Spacing", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(text = "Export", onClick = { layoutExportLauncher.launch("yamraj_layout.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { layoutImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.cardRadiusDp, { v -> ctrl.updateConfig { it.copy(cardRadiusDp = v) } }, valueRange = 6f..36f, label = "Cards & Sheets", valueLabel = "${config.cardRadiusDp.toInt()} dp")
                        YamrajSlider(config.dockRadiusDp, { v -> ctrl.updateConfig { it.copy(dockRadiusDp = v) } }, valueRange = 10f..40f, label = "Bottom 3-Tab Dock", valueLabel = "${config.dockRadiusDp.toInt()} dp")
                        YamrajSlider(config.buttonRadiusDp, { v -> ctrl.updateConfig { it.copy(buttonRadiusDp = v) } }, valueRange = 6f..32f, label = "Buttons & Inputs", valueLabel = "${config.buttonRadiusDp.toInt()} dp")
                        YamrajSlider(config.layout.dockBottomOffsetDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(dockBottomOffsetDp = v)) } }, valueRange = 2f..28f, label = "Dock Float Offset", valueLabel = "${config.layout.dockBottomOffsetDp.toInt()} dp")
                        YamrajSlider(config.layout.cardPaddingDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(cardPaddingDp = v)) } }, valueRange = 10f..24f, label = "Card Padding", valueLabel = "${config.layout.cardPaddingDp.toInt()} dp")
                        YamrajSlider(config.layout.borderWidthDp, { v -> ctrl.updateConfig { it.copy(layout = it.layout.copy(borderWidthDp = v)) } }, valueRange = 0.5f..2.5f, label = "Border Stroke", valueLabel = String.format(Locale.US, "%.1f dp", config.layout.borderWidthDp))
                    }
                    YamrajSectionCard {
                        Text("Glow & Specular Rim", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(text = "Export", onClick = { glowExportLauncher.launch("yamraj_glow.json") }, outlined = true, modifier = Modifier.weight(1f))
YamrajPrimaryButton(text = "Import", onClick = { glowImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.glowIntensity, { v -> ctrl.updateConfig { it.copy(glowIntensity = v) } }, valueRange = 0f..0.85f, label = "Ambient Glow", valueLabel = "${(config.glowIntensity * 100).toInt()}%")
                        YamrajSlider(config.rimOpacity, { v -> ctrl.updateConfig { it.copy(rimOpacity = v) } }, valueRange = 0f..0.55f, label = "Specular Top Rim", valueLabel = "${(config.rimOpacity * 100).toInt()}%")
                    }
                },
                typographyContent = {
YamrajSectionCard {
                        Text("Default Font", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Custom fonts set in Identity remain unchanged.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow("Monospace Numbers", config.useSystemMonoForNumbers, { m -> ctrl.updateConfig { it.copy(useSystemMonoForNumbers = m) } }, subtitle = "Use fixed-width digits for alignment")
                        Spacer(Modifier.height(10.dp))
                        YamrajPrimaryButton("Import Font (.ttf / .otf)", { fontPicker.launch(arrayOf("*/*")) }, icon = YamrajIcons.Plus, outlined = true, modifier = Modifier.fillMaxWidth())

                        if (importedFonts.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            importedFonts.forEach { item ->
                                val active = config.fontSource == FontSourceType.IMPORTED && config.importedFontPath == item.path
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (active) Color(config.accentColor).copy(alpha = 0.18f) else Color(config.surfaceElevated)).border(BorderStroke(1.dp, if (active) Color(config.accentColor) else Color(config.borderColor)), RoundedCornerShape(12.dp))
                                        .clickable { ctrl.updateConfig { it.copy(fontSource = FontSourceType.IMPORTED, importedFontPath = item.path, importedFontName = item.name) }; ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary))
                                        Text("${item.sizeBytes / 1024} KB • ${if (active) "Active" else "Tap to use"}", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                                    }
                                    Icon(YamrajIcons.Trash, "Remove", tint = Color(config.textMuted), modifier = Modifier.size(18.dp).clickable {
                                        FontManager.deleteImportedFont(item.path); FontManager.clearCache()
                                        if (active) ctrl.updateConfig { it.copy(fontSource = FontSourceType.SYSTEM_SANS, importedFontPath = "") }
                                        fontRefreshKey++
                                    })
                                }
                            }
                        }
                    }

                    YamrajSectionCard {
                        Text("Text Size & Spacing", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Use System Font Size", config.followSystemFontScale, { f -> ctrl.updateConfig { it.copy(followSystemFontScale = f) } })
                        var draftFontScale by remember(config.appFontScale) { mutableStateOf(config.appFontScale) }
                YamrajSlider(
                    value = draftFontScale,
                    onValueChange = { v -> draftFontScale = v },
                    valueRange = 0.78f..1.38f,
                    label = "Font Size",
                    valueLabel = String.format(Locale.US, "%.2fx", draftFontScale),
                    onValueChangeFinished = { ctrl.updateConfig { it.copy(appFontScale = draftFontScale) } }
                )
                        YamrajSlider(config.letterSpacingSp, { v -> ctrl.updateConfig { it.copy(letterSpacingSp = v) } }, valueRange = -0.3f..1.6f, label = "Character Spacing", valueLabel = String.format(Locale.US, "%.2f sp", config.letterSpacingSp))
                        YamrajSlider(config.lineHeightMultiplier, { v -> ctrl.updateConfig { it.copy(lineHeightMultiplier = v) } }, valueRange = 0.95f..2.20f, label = "Line Spacing", valueLabel = String.format(Locale.US, "%.2fx", config.lineHeightMultiplier))
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(config.bgColor).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Live Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(config.textMuted)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "This is a multi-line preview text.\nMove Font Size, Character Spacing, or Line Spacing sliders to see the exact difference instantly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(config.textPrimary)
                    )
                }
                        Spacer(Modifier.height(8.dp))
                    }
                },
                motionContent = {
            YamrajSectionCard(padding = 6.dp) {
                SettingsNavRow(
                            icon = YamrajIcons.Labs,
                            tint = Color(config.accentColor),
                            title = "Animation Effects",
                            subtitle = "Animations & effects",
                            badge = config.anim.heroPreset.label,
                            onClick = { onOpenDestination(SettingsDestination.LABS_TOOLS) }
                        )
            }
YamrajSectionCard {
                        Text("Motion", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MotionPreset.entries.forEach { preset ->
                                YamrajChip(preset.label, config.motion.preset == preset, {
                                    ctrl.updateConfig { it.copy(motion = it.motion.copy(preset = preset, stiffness = preset.stiffness, dampingRatio = preset.dampingRatio, durationScale = preset.durationScale, staggerMs = preset.staggerMs, pressScale = preset.pressScale, reduceMotion = preset == MotionPreset.REDUCED)) }
                                })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        YamrajToggleRow("Reduce Motion", config.motion.reduceMotion, { r -> ctrl.updateConfig { it.copy(motion = it.motion.copy(reduceMotion = r)) } })
                        YamrajToggleRow("Card Tilt Effect", config.motion.enable3DTilt, { t -> ctrl.updateConfig { it.copy(motion = it.motion.copy(enable3DTilt = t)) } }, subtitle = "Applies to interactive cards")
                        YamrajSlider(config.motion.durationScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(durationScale = v)) } }, valueRange = 0.2f..2.0f, label = "Animation Speed", valueLabel = String.format(Locale.US, "%.2fx", config.motion.durationScale))
                        YamrajSlider(config.motion.pressScale, { v -> ctrl.updateConfig { it.copy(motion = it.motion.copy(pressScale = v)) } }, valueRange = 0.88f..0.99f, label = "Press Feedback Scale", valueLabel = String.format(Locale.US, "%.2fx", config.motion.pressScale))
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton(text = "Export", onClick = { motionExportLauncher.launch("yamraj_motion.json") }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton(text = "Import", onClick = { motionImportLauncher.launch(arrayOf("application/json", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                }
                    }

                    YamrajSectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(YamrajIcons.Volume, null, tint = Color(config.accentColor), modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)); Text("System Sounds", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary)) }
                        Spacer(Modifier.height(6.dp))
                        YamrajToggleRow("UI Sound Effects", config.sound.enabled, { e -> ctrl.updateConfig { it.copy(sound = it.sound.copy(enabled = e)) } })
                        YamrajToggleRow("Respect Silent / Vibrate Mode", config.sound.respectRingerMode, { r -> ctrl.updateConfig { it.copy(sound = it.sound.copy(respectRingerMode = r)) } })
                        YamrajSlider(config.sound.masterVolume, { v -> ctrl.updateConfig { it.copy(sound = it.sound.copy(masterVolume = v)) } }, valueRange = 0f..1f, label = "Sound Volume", valueLabel = "${(config.sound.masterVolume * 100).toInt()}%")
                        Spacer(Modifier.height(6.dp))
                        YamrajSegmentedControl(ClickSoundStyle.entries.map { it.label }, ClickSoundStyle.entries.indexOf(config.sound.clickStyle), { idx ->
                            val st = ClickSoundStyle.entries[idx]
                            ctrl.updateConfig { it.copy(sound = it.sound.copy(clickStyle = st)) }
                            ctrl.soundEngine.play(SoundEvent.CLICK, config.sound.copy(enabled = true, clickStyle = st))
                        })
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Button Tap Sound", config.sound.playOnButtons, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnButtons = b)) } }, subtitle = "Does not silence Success/Warning alerts")
                        YamrajToggleRow("Navigation Sound", config.sound.playOnDock, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnDock = b)) } })
                        YamrajToggleRow("Slider Tick Sound", config.sound.playOnSliderTick, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnSliderTick = b)) } })
                        YamrajToggleRow("Lock Sound", config.sound.playOnVault, { b -> ctrl.updateConfig { it.copy(sound = it.sound.copy(playOnVault = b)) } })
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YamrajPrimaryButton(if (config.sound.customClickName.isBlank()) "Import Sound" else "SFX: ${config.sound.customClickName}", { sfxPicker.launch(arrayOf("audio/*", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton(text = "Export", onClick = { sfxExportLauncher.launch("yamraj_sfx.json") }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton(text = "Import", onClick = { sfxImportLauncher.launch(arrayOf("application/json", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                }
                            if (config.sound.customClickPath.isNotBlank()) YamrajPrimaryButton("Clear", { ctrl.soundEngine.invalidateCustomCache(); ctrl.updateConfig { it.copy(sound = it.sound.copy(customClickPath = "", customClickName = "")) } }, outlined = true)
                        }
                    }

YamrajSectionCard(accentHighlight = config.glass.gpuTier == GpuTier.ULTRA) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(YamrajIcons.Layers, null, tint = Color(config.accentColor), modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)); Text("Visual Effects Quality", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary)) }
                        Spacer(Modifier.height(4.dp))
                        Text("", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(GpuTier.entries.map { it.label }, GpuTier.entries.indexOf(config.glass.gpuTier), { idx -> ctrl.updateConfig { it.copy(glass = it.glass.copy(gpuTier = GpuTier.entries[idx])) } })
                        Spacer(Modifier.height(8.dp))
                        Text("Blur: ${if (LiquidGlassEngine.supportsBackdropBlur) "API 31+ Active" else "Fallback"}  •  AGSL: ${if (LiquidGlassEngine.supportsAgslShaders) "API 33+ Active" else "Fallback"}", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
                        Spacer(Modifier.height(8.dp))
                        YamrajSlider(config.glass.backdropBlurDp, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(backdropBlurDp = v)) } }, valueRange = 0f..42f, label = "Blur Radius", valueLabel = "${config.glass.backdropBlurDp.toInt()} dp")
                        YamrajSlider(config.glass.shaderIntensity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(shaderIntensity = v)) } }, valueRange = 0f..0.85f, label = "Shader Intensity", valueLabel = "${(config.glass.shaderIntensity * 100).toInt()}%")
                        YamrajSlider(config.glass.shaderSpeed, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(shaderSpeed = v)) } }, valueRange = 0.1f..2.2f, label = "Shader Speed", valueLabel = String.format(Locale.US, "%.2fx", config.glass.shaderSpeed))
                        YamrajSlider(config.glass.iridescence, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(iridescence = v)) } }, valueRange = 0f..1f, label = "Iridescence", valueLabel = "${(config.glass.iridescence * 100).toInt()}%")
                        YamrajSlider(config.glass.grainOpacity, { v -> ctrl.updateConfig { it.copy(glass = it.glass.copy(grainOpacity = v)) } }, valueRange = 0f..0.14f, label = "Grain", valueLabel = "${(config.glass.grainOpacity * 100).toInt()}%")
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YamrajPrimaryButton(text = "Export", onClick = { vfxExportLauncher.launch("yamraj_vfx.json") }, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(text = "Import", onClick = { vfxImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
            }
            }

                    YamrajSectionCard {
                        Text("Touch Feedback", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Spacer(Modifier.height(4.dp))
                        Text("Motor: ${motorInfo.summary}", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                        Spacer(Modifier.height(10.dp))
                        YamrajSegmentedControl(HapticStrength.entries.map { it.label }, HapticStrength.entries.indexOf(config.motion.hapticStrength), { idx ->
                            val hs = HapticStrength.entries[idx]
                            ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticStrength = hs)) }
                            ctrl.hapticsEngine.play(HapticKind.CLICK, hs)
                        })
                        Spacer(Modifier.height(8.dp))
                        YamrajToggleRow("Slider Haptics", config.motion.hapticOnScrollTicks, { t -> ctrl.updateConfig { it.copy(motion = it.motion.copy(hapticOnScrollTicks = t)) } })
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPrimaryButton(text = "Export", onClick = { hapticsExportLauncher.launch("yamraj_haptics.json") }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton(text = "Import", onClick = { hapticsImportLauncher.launch(arrayOf("application/json", "*/*")) }, outlined = true, modifier = Modifier.weight(1f))
                }
                    }
                },
                securityContent = {
            com.yamraj.real.ui.screens.SecurityPrivacyScreen(
                onBack = {},
                onOpenKeyBackup = { onOpenDestination(SettingsDestination.VAULT) },
                showHeader = false,
                scrollable = false
            )
        },
        backIcon = YamrajIcons.Archive,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
    }

    val picker = activePicker
    if (picker != null) {
        YamrajColorPickerDialog(picker.label, picker.value, config.recentColors, picker.lockOpaque, picker.contrastRef, { activePicker = null }) { chosen ->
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
                    "textMuted" -> cur.copy(textMuted = chosen)
                    "successColor" -> cur.copy(successColor = chosen)
                    "warningColor" -> cur.copy(warningColor = chosen)
                    "dangerColor" -> cur.copy(dangerColor = chosen)
                    else -> cur
                }
                updated.withRecentColor(chosen)
            }
        }
    }

    val elemColorSlot = activeElementColorSlot
    if (elemColorSlot != null) {
        val currentElemColor = if (elemColorSlot == "title") {
            config.brand.titleFont.colorArgb ?: config.textPrimary
        } else {
            val tab = runCatching { DockTabId.valueOf(elemColorSlot.uppercase(Locale.US)) }.getOrDefault(DockTabId.HOME)
            config.brand.fontFor(tab).colorArgb ?: config.textPrimary
        }
        YamrajColorPickerDialog(
            title = "${elemColorSlot.replaceFirstChar { it.uppercase(Locale.US) }} Color",
            initialColor = currentElemColor,
            recentColors = config.recentColors,
            lockOpaque = false,
            contrastReferenceArgb = config.bgColor,
            onDismiss = { activeElementColorSlot = null }
        ) { chosen ->
            activeElementColorSlot = null
            ctrl.updateConfig { cur ->
                val nextBrand = if (elemColorSlot == "title") {
                    cur.brand.copy(titleFont = cur.brand.titleFont.copy(colorArgb = chosen))
                } else {
                    val tab = runCatching { DockTabId.valueOf(elemColorSlot.uppercase(Locale.US)) }.getOrNull()
                    if (tab != null) cur.brand.withDockFont(tab, cur.brand.fontFor(tab).copy(colorArgb = chosen)) else cur.brand
                }
                cur.copy(brand = nextBrand).withRecentColor(chosen)
            }
        }
    }

    if (showSaveThemeDialog) {
        SimpleTextInputDialog("Save Theme to Library", "Theme name", config.name, "Save", { showSaveThemeDialog = false }) { name ->
            showSaveThemeDialog = false
            scope.launch { withContext(Dispatchers.IO) { db.saveTheme(name, config) }; ctrl.updateConfig { it.copy(name = name) }; reloadThemes(); ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Saved \"$name\"") }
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
            confirmButton = { TextButton(onClick = { deleteThemeCandidate = null; scope.launch { withContext(Dispatchers.IO) { db.deleteTheme(delTheme.id) }; reloadThemes() } }) { Text("Delete", color = Color(config.dangerColor)) } },
            dismissButton = { TextButton(onClick = { deleteThemeCandidate = null }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }

    if (showPasteImportDialog) {
        PasteJsonImportDialog({ showPasteImportDialog = false }) { raw ->
            showPasteImportDialog = false
            when (val res = ThemeStore.importYmThemeJson(raw)) {
                is ImportResult.Ok -> { ctrl.replaceConfig(res.value.copy(recentColors = config.recentColors)); ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Imported ${res.value.name}") }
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
            confirmButton = { TextButton(onClick = { showResetConfirm = false; ctrl.replaceConfig(YamrajPresets.IosMidnight); ctrl.notifyToast("Reset to iOS Midnight") }) { Text("Reset", color = Color(config.dangerColor)) } },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElementFontEditorBody(
    slotLabel: String,
    override: ElementFontOverride,
    bundledStatus: BundledFontStatus,
    onUpdate: (ElementFontOverride) -> Unit,
    onImportFont: () -> Unit,
    onPickColor: () -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current

    YamrajToggleRow(
        title = "Use Default Font",
        subtitle = "Off = dedicated font ONLY for $slotLabel",
        checked = override.useGlobalFont,
        onCheckedChange = { g -> onUpdate(override.copy(useGlobalFont = g)) }
    )
    if (!override.useGlobalFont) {
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YamrajChip("Sans", override.fontSource == FontSourceType.SYSTEM_SANS, { onUpdate(override.copy(fontSource = FontSourceType.SYSTEM_SANS)) })
            YamrajChip("Mono", override.fontSource == FontSourceType.SYSTEM_MONO, { onUpdate(override.copy(fontSource = FontSourceType.SYSTEM_MONO)) })
            YamrajChip(if (bundledStatus.hasBundledPrimary) "Bundled" else "Bundled (N/A)", override.fontSource == FontSourceType.BUNDLED_INTER, {
                if (bundledStatus.hasBundledPrimary) onUpdate(override.copy(fontSource = FontSourceType.BUNDLED_INTER))
                else ctrl.notifyToast("Add nunito_*.ttf to res/font/ or import below")
            })
            YamrajChip(if (bundledStatus.hasBundledMono) "JB Mono" else "JB Mono (N/A)", override.fontSource == FontSourceType.BUNDLED_MONO, {
                if (bundledStatus.hasBundledMono) onUpdate(override.copy(fontSource = FontSourceType.BUNDLED_MONO))
                else ctrl.notifyToast("Add jetbrains_mono_regular.ttf to res/font/")
            })
        }
        Spacer(Modifier.height(8.dp))
        YamrajPrimaryButton(
            text = if (override.importedFontName.isBlank()) "Import .ttf/.otf ($slotLabel Only)" else "Font: ${override.importedFontName}",
            onClick = onImportFont,
            icon = YamrajIcons.Plus,
            outlined = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(Modifier.height(6.dp))
    YamrajSlider(
        value = override.scale,
        onValueChange = { s -> onUpdate(override.copy(scale = s)) },
        valueRange = 0.45f..2.60f,
        label = "$slotLabel Size Scale",
        valueLabel = "${(override.scale * 100).toInt()}%"
    )
    YamrajSlider(
        value = override.letterSpacingSp,
        onValueChange = { sp -> onUpdate(override.copy(letterSpacingSp = sp, hasCustomLetterSpacing = true)) },
        valueRange = -0.6f..4.0f,
        label = "$slotLabel Character Spacing",
        valueLabel = String.format(Locale.US, "%.2f sp", override.letterSpacingSp)
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        YamrajPrimaryButton(
            text = if (override.colorArgb == null) "Custom Color" else "Change Color",
            onClick = onPickColor,
            outlined = true,
            containerColor = override.colorArgb?.let { Color(it) },
            modifier = Modifier.weight(1f)
        )
        if (override.colorArgb != null) {
            YamrajPrimaryButton("Auto", { onUpdate(override.copy(colorArgb = null)) }, outlined = true)
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val mono = LocalYamrajMonoFamily.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                ctrl.haptic(HapticKind.TICK)
                ctrl.sound(SoundEvent.TICK)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, title, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(config.surfaceElevated), CircleShape)
                .border(BorderStroke(1.dp, Color(config.borderColor)), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(badge, style = FontManager.tabular(MaterialTheme.typography.labelSmall, mono), color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun RowDivider() {
    val config = LocalYamrajConfig.current
    HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.38f), modifier = Modifier.padding(horizontal = 10.dp))
}

@Composable
private fun SimpleTextInputDialog(title: String, label: String, initial: String, confirmText: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val config = LocalYamrajConfig.current
    var text by remember { mutableStateOf(initial) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true, alphaFloor = 0.96f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = text, onValueChange = { text = it.take(40) }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true, alphaFloor = 0.96f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text("Paste .ymtheme JSON", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = raw, onValueChange = { raw = it }, placeholder = { Text("{\"format\":\"ymtheme\", ...}") }, minLines = 6, maxLines = 12, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton("Import", { onImport(raw) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

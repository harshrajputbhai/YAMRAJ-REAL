package com.yamraj.real.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.ColorTarget
import com.yamraj.real.core.design.DesignPresets
import com.yamraj.real.core.design.DockStyle
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.FontSource
import com.yamraj.real.core.design.LayoutPreset
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.SurfaceMode
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.TransitionStyle
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.argbToHex
import com.yamraj.real.core.design.toComposeColor
import com.yamraj.real.core.design.yamrajSurfaceCard
import com.yamraj.real.ui.components.YamrajColorPickerDialog

private enum class StudioSection(val label: String) {
    PRESETS("Presets"),
    COLORS("Colors"),
    SHAPE("Shape"),
    FONTS("Fonts"),
    MOTION("Motion"),
    LAYOUT("Layout")
}

@Composable
fun SettingsScreen(
    config: ThemeConfig,
    onUpdateConfig: (ThemeConfig) -> Unit
) {
    val context = LocalContext.current
    var section by remember { mutableStateOf(StudioSection.COLORS) }
    var activePickerTarget by remember { mutableStateOf<ColorTarget?>(null) }
    var importedFonts by remember { mutableStateOf(FontManager.listImportedFonts(context)) }
    var fontMessage by remember { mutableStateOf<String?>(null) }
    val hasInter = remember { FontManager.hasBundledInter(context) }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            FontManager.importFont(context, uri)
                .onSuccess { name ->
                    importedFonts = FontManager.listImportedFonts(context)
                    onUpdateConfig(
                        config.copy(
                            fontSource = FontSource.CUSTOM_IMPORT,
                            customFontName = name
                        )
                    )
                    fontMessage = "Imported & applied: $name"
                }
                .onFailure { err ->
                    fontMessage = "Error: ${err.message ?: "Font import failed"}"
                }
        }
    }

    val bottomClearance = if (config.dockStyle == DockStyle.FLOATING_GLASS) 116.dp
    else if (config.dockStyle == DockStyle.PINNED_BAR) 90.dp else 28.dp
    val accent = config.accentColor.toComposeColor()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = config.outerPaddingDp.dp,
            end = config.outerPaddingDp.dp,
            top = 14.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Design Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = config.textPrimary.toComposeColor()
                    )
                    Text(
                        text = "Live tokens • zero rebuild customization",
                        style = MaterialTheme.typography.bodySmall,
                        color = config.textMuted.toComposeColor()
                    )
                }
                Icon(
                    imageVector = YamrajIcons.Palette,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        item(key = "sections") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioSection.entries.forEach { tab ->
                    val selected = section == tab
                    val bg by animateColorAsState(
                        targetValue = if (selected) accent.copy(alpha = 0.25f) else config.surfaceColor.toComposeColor(),
                        animationSpec = config.motion.spec(),
                        label = "studio_tab_bg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .border(
                                1.dp,
                                if (selected) accent else config.borderColor.toComposeColor(),
                                CircleShape
                            )
                            .clickable { section = tab }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) config.textPrimary.toComposeColor() else config.textMuted.toComposeColor()
                        )
                    }
                }
            }
        }

        when (section) {
            StudioSection.PRESETS -> {
                item(key = "preset_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesignPresets.all.forEach { preset ->
                            val isActive = config.presetName == preset.presetName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .yamrajSurfaceCard(config, accentHighlight = isActive)
                                    .clickable {
                                        onUpdateConfig(
                                            preset.copy(
                                                recentColors = config.recentColors,
                                                customFontName = config.customFontName,
                                                fontSource = if (preset.fontSource == FontSource.SYSTEM_MONO) {
                                                    FontSource.SYSTEM_MONO
                                                } else {
                                                    config.fontSource
                                                },
                                                motion = config.motion
                                            )
                                        )
                                    }
                                    .padding(config.cardPaddingDp.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(preset.accentColor.toComposeColor())
                                            .border(2.dp, preset.surfaceColor.toComposeColor(), CircleShape)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = preset.presetName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = config.textPrimary.toComposeColor()
                                        )
                                        Text(
                                            text = "${preset.surfaceMode.label} • ${argbToHex(preset.bgColor)} / ${argbToHex(preset.accentColor)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = config.textMuted.toComposeColor()
                                        )
                                    }
                                }
                                if (isActive) {
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .yamrajSurfaceCard(config)
                                .clickable { onUpdateConfig(ThemeConfig()) }
                                .padding(config.cardPaddingDp.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = YamrajIcons.Reset,
                                contentDescription = null,
                                tint = config.textMuted.toComposeColor(),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Reset All Defaults",
                                style = MaterialTheme.typography.labelLarge,
                                color = config.textPrimary.toComposeColor()
                            )
                        }
                    }
                }
            }

            StudioSection.COLORS -> {
                item(key = "color_tokens") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ColorTarget.entries.forEach { target ->
                            val argb = config.getColor(target)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .yamrajSurfaceCard(config)
                                    .clickable { activePickerTarget = target }
                                    .padding(config.cardPaddingDp.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(argb.toComposeColor())
                                        .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = config.textPrimary.toComposeColor()
                                    )
                                    Text(
                                        text = target.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = config.textMuted.toComposeColor()
                                    )
                                }
                                Text(
                                    text = argbToHex(argb, includeAlpha = true),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = config.textMuted.toComposeColor()
                                )
                            }
                        }
                    }
                }
            }

            StudioSection.SHAPE -> {
                item(key = "shape_controls") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .yamrajSurfaceCard(config)
                            .padding(config.cardPaddingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Surface Style", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = SurfaceMode.entries.map { it.label },
                            selectedIndex = SurfaceMode.entries.indexOf(config.surfaceMode),
                            config = config,
                            onSelect = { onUpdateConfig(config.copy(surfaceMode = SurfaceMode.entries[it])) }
                        )
                        ConfigSliderRow("Corner Radius", "${config.cornerRadiusDp.toInt()} dp", config.cornerRadiusDp, 0f..36f, config) {
                            onUpdateConfig(config.copy(cornerRadiusDp = it))
                        }
                        ConfigSliderRow("Dock Radius", "${config.dockCornerRadiusDp.toInt()} dp", config.dockCornerRadiusDp, 10f..40f, config) {
                            onUpdateConfig(config.copy(dockCornerRadiusDp = it))
                        }
                        ConfigSliderRow("Surface Opacity", "${(config.surfaceAlpha * 100).toInt()}%", config.surfaceAlpha, 0.25f..1.0f, config) {
                            onUpdateConfig(config.copy(surfaceAlpha = it))
                        }
                        ConfigSliderRow("Border Width", "${"%.1f".format(config.borderWidthDp)} dp", config.borderWidthDp, 0f..2.5f, config) {
                            onUpdateConfig(config.copy(borderWidthDp = it))
                        }
                        ConfigSliderRow("Border Opacity", "${(config.borderAlpha * 100).toInt()}%", config.borderAlpha, 0f..1.0f, config) {
                            onUpdateConfig(config.copy(borderAlpha = it))
                        }
                        ConfigSliderRow("Rim Highlight", "${(config.rimHighlightAlpha * 100).toInt()}%", config.rimHighlightAlpha, 0f..0.8f, config) {
                            onUpdateConfig(config.copy(rimHighlightAlpha = it))
                        }
                        ConfigSliderRow("Ambient Glow", "${(config.glowIntensity * 100).toInt()}%", config.glowIntensity, 0f..1.0f, config) {
                            onUpdateConfig(config.copy(glowIntensity = it))
                        }
                        ConfigSliderRow("Outer Padding", "${config.outerPaddingDp.toInt()} dp", config.outerPaddingDp, 8f..28f, config) {
                            onUpdateConfig(config.copy(outerPaddingDp = it))
                        }
                        ConfigSliderRow("Grid Gap", "${config.gridGapDp.toInt()} dp", config.gridGapDp, 6f..24f, config) {
                            onUpdateConfig(config.copy(gridGapDp = it))
                        }
                        ConfigSliderRow("Tile Height", "${config.tileHeightDp.toInt()} dp", config.tileHeightDp, 68f..124f, config) {
                            onUpdateConfig(config.copy(tileHeightDp = it))
                        }
                    }
                }
            }

            StudioSection.FONTS -> {
                item(key = "font_controls") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .yamrajSurfaceCard(config)
                            .padding(config.cardPaddingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Font Source", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = FontSource.entries.map { it.label },
                            selectedIndex = FontSource.entries.indexOf(config.fontSource),
                            config = config,
                            onSelect = { idx -> onUpdateConfig(config.copy(fontSource = FontSource.entries[idx])) }
                        )

                        if (!hasInter && config.fontSource == FontSource.BUNDLED_INTER) {
                            Text(
                                text = "Tip: res/font/ mein abhi inter_regular.ttf nahi hai, isliye System Sans fallback chal raha hai. Neeche se seedha koi bhi .ttf/.otf import kar sakte ho.",
                                style = MaterialTheme.typography.bodySmall,
                                color = config.secondaryAccent.toComposeColor()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.2f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .clickable { fontPicker.launch(arrayOf("*/*")) }
                                .padding(vertical = 12.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = YamrajIcons.Plus,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Import Font (.ttf / .otf)",
                                style = MaterialTheme.typography.labelLarge,
                                color = config.textPrimary.toComposeColor()
                            )
                        }

                        fontMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = config.secondaryAccent.toComposeColor()
                            )
                        }

                        if (importedFonts.isNotEmpty()) {
                            Text("Imported Library", style = MaterialTheme.typography.labelMedium, color = config.textMuted.toComposeColor())
                            importedFonts.forEach { fileName ->
                                val active = config.fontSource == FontSource.CUSTOM_IMPORT && config.customFontName == fileName
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                                        .clickable {
                                            onUpdateConfig(config.copy(fontSource = FontSource.CUSTOM_IMPORT, customFontName = fileName))
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = fileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (active) config.textPrimary.toComposeColor() else config.textMuted.toComposeColor(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = YamrajIcons.Trash,
                                        contentDescription = "Delete font",
                                        tint = config.textMuted.toComposeColor(),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                FontManager.deleteImportedFont(context, fileName)
                                                importedFonts = FontManager.listImportedFonts(context)
                                                if (active) {
                                                    onUpdateConfig(
                                                        config.copy(
                                                            fontSource = FontSource.SYSTEM_SANS,
                                                            customFontName = ""
                                                        )
                                                    )
                                                }
                                            }
                                    )
                                }
                            }
                        }

                        ConfigToggleRow("Follow Phone Font Size", config.followSystemFontScale, config) {
                            onUpdateConfig(config.copy(followSystemFontScale = it))
                        }
                        if (!config.followSystemFontScale) {
                            ConfigSliderRow("App Font Scale", "${"%.2f".format(config.fontScale)}x", config.fontScale, 0.8f..1.35f, config) {
                                onUpdateConfig(config.copy(fontScale = it))
                            }
                        }
                        ConfigSliderRow("Letter Spacing", "${"%.2f".format(config.letterSpacingSp)} sp", config.letterSpacingSp, -0.3f..1.8f, config) {
                            onUpdateConfig(config.copy(letterSpacingSp = it))
                        }
                    }
                }
            }

            StudioSection.MOTION -> {
                item(key = "motion_controls") {
                    val m = config.motion
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .yamrajSurfaceCard(config)
                            .padding(config.cardPaddingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Motion Preset", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = MotionPreset.entries.map { it.label },
                            selectedIndex = MotionPreset.entries.indexOf(m.preset),
                            config = config,
                            onSelect = { idx ->
                                onUpdateConfig(config.copy(motion = m.withPreset(MotionPreset.entries[idx])))
                            }
                        )
                        Text("Page Transition Style", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = TransitionStyle.entries.map { it.label },
                            selectedIndex = TransitionStyle.entries.indexOf(m.transitionStyle),
                            config = config,
                            onSelect = { idx ->
                                onUpdateConfig(config.copy(motion = m.copy(transitionStyle = TransitionStyle.entries[idx])))
                            }
                        )
                        ConfigSliderRow("Duration", "${m.durationMs} ms", m.durationMs.toFloat(), 60f..900f, config) {
                            onUpdateConfig(config.copy(motion = m.copy(durationMs = it.toInt())))
                        }
                        ConfigSliderRow("Speed Multiplier", "${"%.2f".format(m.speedMultiplier)}x", m.speedMultiplier, 0.5f..2.2f, config) {
                            onUpdateConfig(config.copy(motion = m.copy(speedMultiplier = it)))
                        }
                        ConfigSliderRow("Spring Damping (Bounce)", "${"%.2f".format(m.dampingRatio)}", m.dampingRatio, 0.35f..1.0f, config) {
                            onUpdateConfig(config.copy(motion = m.copy(dampingRatio = it)))
                        }
                        ConfigSliderRow("Spring Stiffness", "${m.stiffness.toInt()}", m.stiffness, 80f..1400f, config) {
                            onUpdateConfig(config.copy(motion = m.copy(stiffness = it)))
                        }
                        ConfigSliderRow("Tap Press Scale", "${"%.2f".format(m.pressScale)}x", m.pressScale, 0.85f..1.0f, config) {
                            onUpdateConfig(config.copy(motion = m.copy(pressScale = it)))
                        }
                        ConfigSliderRow("Stagger Delay", "${m.staggerMs} ms", m.staggerMs.toFloat(), 0f..90f, config) {
                            onUpdateConfig(config.copy(motion = m.copy(staggerMs = it.toInt())))
                        }
                        ConfigToggleRow("Haptics on Dock", m.hapticsEnabled, config) {
                            onUpdateConfig(config.copy(motion = m.copy(hapticsEnabled = it)))
                        }
                        ConfigToggleRow("Reduce Motion (Instant)", m.reduceMotion, config) {
                            onUpdateConfig(config.copy(motion = m.copy(reduceMotion = it)))
                        }
                    }
                }
            }

            StudioSection.LAYOUT -> {
                item(key = "layout_controls") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .yamrajSurfaceCard(config)
                            .padding(config.cardPaddingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Home Preset", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = LayoutPreset.entries.map { it.label },
                            selectedIndex = LayoutPreset.entries.indexOf(config.layoutPreset),
                            config = config,
                            onSelect = { idx -> onUpdateConfig(config.copy(layoutPreset = LayoutPreset.entries[idx])) }
                        )
                        Text("Bottom Dock Style", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = DockStyle.entries.map { it.label },
                            selectedIndex = DockStyle.entries.indexOf(config.dockStyle),
                            config = config,
                            onSelect = { idx -> onUpdateConfig(config.copy(dockStyle = DockStyle.entries[idx])) }
                        )
                        Text("Grid Columns", style = MaterialTheme.typography.titleSmall, color = config.textPrimary.toComposeColor())
                        ChipSelectorRow(
                            options = listOf("3", "4", "5"),
                            selectedIndex = (config.gridColumns - 3).coerceIn(0, 2),
                            config = config,
                            onSelect = { idx -> onUpdateConfig(config.copy(gridColumns = idx + 3)) }
                        )
                        ConfigToggleRow("Show Home Header", config.showHeader, config) {
                            onUpdateConfig(config.copy(showHeader = it))
                        }
                        ConfigToggleRow("Show Status Pill", config.showStatusPill, config) {
                            onUpdateConfig(config.copy(showStatusPill = it))
                        }
                    }
                }
            }
        }
    }

    activePickerTarget?.let { target ->
        YamrajColorPickerDialog(
            title = target.label,
            initialArgb = config.getColor(target),
            recentColors = config.recentColors,
            config = config,
            onDismiss = { activePickerTarget = null },
            onConfirm = { argb ->
                onUpdateConfig(config.withColor(target, argb))
                activePickerTarget = null
            }
        )
    }
}

@Composable
private fun ChipSelectorRow(
    options: List<String>,
    selectedIndex: Int,
    config: ThemeConfig,
    onSelect: (Int) -> Unit
) {
    val accent = config.accentColor.toComposeColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f))
                    .border(
                        1.dp,
                        if (selected) accent else config.borderColor.toComposeColor().copy(alpha = 0.7f),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) config.textPrimary.toComposeColor() else config.textMuted.toComposeColor()
                )
            }
        }
    }
}

@Composable
private fun ConfigSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    config: ThemeConfig,
    onChange: (Float) -> Unit
) {
    val accent = config.accentColor.toComposeColor()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = config.textPrimary.toComposeColor())
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = config.secondaryAccent.toComposeColor())
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = config.borderColor.toComposeColor().copy(alpha = 0.65f)
            )
        )
    }
}

@Composable
private fun ConfigToggleRow(
    label: String,
    checked: Boolean,
    config: ThemeConfig,
    onToggle: (Boolean) -> Unit
) {
    val accent = config.accentColor.toComposeColor()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = config.textPrimary.toComposeColor())
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = config.textMuted.toComposeColor(),
                uncheckedTrackColor = config.borderColor.toComposeColor().copy(alpha = 0.55f)
            )
        )
    }
}

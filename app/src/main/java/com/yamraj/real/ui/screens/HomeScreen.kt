package com.yamraj.real.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.yamraj.real.core.design.ColorTarget
import com.yamraj.real.core.design.DockStyle
import com.yamraj.real.core.design.LayoutPreset
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.argbToHex
import com.yamraj.real.core.design.toComposeColor
import com.yamraj.real.core.design.yamrajPressScale
import com.yamraj.real.core.design.yamrajSurfaceCard
import com.yamraj.real.ui.components.YamrajColorPickerDialog
import kotlinx.coroutines.delay

private data class HomeModule(
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val targetPage: Int? = null
)

private val homeModules = listOf(
    HomeModule("Vault", "Biometric lock shell", "Phase 4", YamrajIcons.Vault, targetPage = 1),
    HomeModule("Notes", "Offline Room storage", "Phase 3", YamrajIcons.Notes),
    HomeModule("Labs", "Motion playground", "Live", YamrajIcons.Labs, targetPage = 2),
    HomeModule("Tools", "Utilities & scripts", "Phase 4", YamrajIcons.Tools),
    HomeModule("Battery", "Live level & temp", "Phase 4", YamrajIcons.Battery),
    HomeModule("Torch", "CameraManager flash", "Phase 4", YamrajIcons.Torch),
    HomeModule("Display", "Appearance engine", "Live", YamrajIcons.Display, targetPage = 3),
    HomeModule("Network", "Connectivity panel", "Phase 4", YamrajIcons.Network)
)

@Composable
fun HomeScreen(
    config: ThemeConfig,
    onUpdateConfig: (ThemeConfig) -> Unit,
    onNavigate: (Int) -> Unit
) {
    var selectedInfo by remember { mutableStateOf<HomeModule?>(null) }
    var showAccentPicker by remember { mutableStateOf(false) }

    val bottomClearance = if (config.dockStyle == DockStyle.FLOATING_GLASS) 116.dp
    else if (config.dockStyle == DockStyle.PINNED_BAR) 90.dp else 28.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = config.outerPaddingDp.dp,
            end = config.outerPaddingDp.dp,
            top = 12.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(config.gridGapDp.dp)
    ) {
        if (config.showHeader) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = if (config.layoutPreset == LayoutPreset.GRID_DOCK) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(config.accentColor.toComposeColor(), CircleShape)
                        )
                        Text(
                            text = "YAMRAJ REAL",
                            style = MaterialTheme.typography.headlineLarge,
                            color = config.textPrimary.toComposeColor(),
                            letterSpacing = 2.sp
                        )
                    }
                    if (config.showStatusPill) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(config.accentColor.toComposeColor().copy(alpha = 0.14f))
                                .border(
                                    1.dp,
                                    config.accentColor.toComposeColor().copy(alpha = 0.35f),
                                    CircleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Phase 2 • ${config.presetName} • ${config.motion.preset.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = config.secondaryAccent.toComposeColor()
                            )
                        }
                    }
                }
            }
        }

        if (config.layoutPreset == LayoutPreset.DASHBOARD) {
            items(homeModules.size, key = { "dash_$it" }) { idx ->
                val mod = homeModules[idx]
                StaggeredReveal(index = idx, config = config) {
                    DashboardModuleCard(
                        module = mod,
                        config = config,
                        onClick = {
                            if (mod.targetPage != null) onNavigate(mod.targetPage) else selectedInfo = mod
                        }
                    )
                }
            }
        } else {
            val rows = homeModules.chunked(config.gridColumns.coerceIn(3, 5))
            items(rows.size, key = { "row_$it" }) { rowIndex ->
                val rowItems = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(config.gridGapDp.dp)
                ) {
                    rowItems.forEachIndexed { colIndex, mod ->
                        val flatIdx = rowIndex * config.gridColumns + colIndex
                        Box(modifier = Modifier.weight(1f)) {
                            StaggeredReveal(index = flatIdx, config = config) {
                                GridModuleTile(
                                    module = mod,
                                    config = config,
                                    onClick = {
                                        if (mod.targetPage != null) onNavigate(mod.targetPage) else selectedInfo = mod
                                    }
                                )
                            }
                        }
                    }
                    repeat((config.gridColumns - rowItems.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item(key = "quick_appearance") {
            StaggeredReveal(index = homeModules.size + 1, config = config) {
                QuickAppearanceCard(
                    config = config,
                    onUpdateConfig = onUpdateConfig,
                    onOpenPicker = { showAccentPicker = true },
                    onOpenStudio = { onNavigate(3) }
                )
            }
        }

        if (config.layoutPreset == LayoutPreset.MIX) {
            item(key = "mix_status") {
                StaggeredReveal(index = homeModules.size + 2, config = config) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .yamrajSurfaceCard(config)
                            .clickable { onNavigate(2) }
                            .padding(config.cardPaddingDp.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Motion Playground",
                                style = MaterialTheme.typography.titleMedium,
                                color = config.textPrimary.toComposeColor()
                            )
                            Text(
                                text = "Tap to test ${config.motion.preset.label} • ${config.motion.durationMs}ms springs",
                                style = MaterialTheme.typography.bodySmall,
                                color = config.textMuted.toComposeColor()
                            )
                        }
                        Icon(
                            imageVector = YamrajIcons.ChevronRight,
                            contentDescription = null,
                            tint = config.accentColor.toComposeColor(),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    selectedInfo?.let { mod ->
        Dialog(onDismissRequest = { selectedInfo = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurfaceCard(config, accentHighlight = true)
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = mod.icon,
                        contentDescription = null,
                        tint = config.accentColor.toComposeColor(),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = mod.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = config.textPrimary.toComposeColor()
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${mod.subtitle}. Ye module ${mod.badge} mein non-root Android API ke saath connect hoga — abhi Phase 2 mein poora Design & Motion engine active hai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = config.textMuted.toComposeColor()
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(10.dp))
                        .background(config.accentColor.toComposeColor().copy(alpha = 0.22f))
                        .clickable { selectedInfo = null }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelLarge,
                        color = config.accentColor.toComposeColor()
                    )
                }
            }
        }
    }

    if (showAccentPicker) {
        YamrajColorPickerDialog(
            title = "Accent Color",
            initialArgb = config.accentColor,
            recentColors = config.recentColors,
            config = config,
            onDismiss = { showAccentPicker = false },
            onConfirm = { picked ->
                onUpdateConfig(
                    config
                        .withColor(ColorTarget.ACCENT, picked)
                        .copy(glowColor = picked)
                )
                showAccentPicker = false
            }
        )
    }
}

@Composable
private fun GridModuleTile(
    module: HomeModule,
    config: ThemeConfig,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isLive = module.badge == "Live"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(config.tileHeightDp.dp)
            .yamrajPressScale(interaction, config.motion)
            .yamrajSurfaceCard(config, accentHighlight = isLive)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = module.icon,
            contentDescription = module.title,
            tint = if (isLive) config.accentColor.toComposeColor() else config.textPrimary.toComposeColor().copy(alpha = 0.85f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = module.title,
            style = MaterialTheme.typography.labelMedium,
            color = config.textPrimary.toComposeColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashboardModuleCard(
    module: HomeModule,
    config: ThemeConfig,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isLive = module.badge == "Live"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .yamrajPressScale(interaction, config.motion)
            .yamrajSurfaceCard(config, accentHighlight = isLive)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(config.cardPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape((config.cornerRadiusDp * 0.6f).coerceAtLeast(8f).dp))
                .background(
                    (if (isLive) config.accentColor else config.borderColor)
                        .toComposeColor()
                        .copy(alpha = if (isLive) 0.2f else 0.4f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = module.icon,
                contentDescription = module.title,
                tint = if (isLive) config.accentColor.toComposeColor() else config.textPrimary.toComposeColor(),
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = module.title,
                style = MaterialTheme.typography.titleMedium,
                color = config.textPrimary.toComposeColor()
            )
            Text(
                text = module.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = config.textMuted.toComposeColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = module.badge,
            style = MaterialTheme.typography.labelSmall,
            color = if (isLive) config.secondaryAccent.toComposeColor() else config.textMuted.toComposeColor()
        )
    }
}

@Composable
private fun QuickAppearanceCard(
    config: ThemeConfig,
    onUpdateConfig: (ThemeConfig) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenStudio: () -> Unit
) {
    val quickAccents = listOf(0xFF2563EBL, 0xFF38BDF8L, 0xFFFF1212L, 0xFF10B981L, 0xFFA855F7L)
    val accent = config.accentColor.toComposeColor()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .yamrajSurfaceCard(config)
            .padding(config.cardPaddingDp.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Settings • Appearance",
                    style = MaterialTheme.typography.titleSmall,
                    color = config.textPrimary.toComposeColor()
                )
                Text(
                    text = "Accent ${argbToHex(config.accentColor)} • Radius ${config.cornerRadiusDp.toInt()}dp",
                    style = MaterialTheme.typography.bodySmall,
                    color = config.textMuted.toComposeColor()
                )
            }
            Text(
                text = "Studio",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenStudio)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            quickAccents.forEach { swatch ->
                val selected = (swatch and 0x00FFFFFFL) == (config.accentColor and 0x00FFFFFFL)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(swatch.toComposeColor())
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                            shape = CircleShape
                        )
                        .clickable {
                            onUpdateConfig(
                                config
                                    .withColor(ColorTarget.ACCENT, swatch)
                                    .copy(glowColor = swatch)
                            )
                        }
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                    .clickable(onClick = onOpenPicker),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = YamrajIcons.Plus,
                    contentDescription = "Custom color",
                    tint = config.textPrimary.toComposeColor(),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Slider(
            value = config.cornerRadiusDp,
            onValueChange = { onUpdateConfig(config.copy(cornerRadiusDp = it)) },
            valueRange = 0f..36f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = config.borderColor.toComposeColor().copy(alpha = 0.65f)
            )
        )
    }
}

@Composable
private fun StaggeredReveal(
    index: Int,
    config: ThemeConfig,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(config.motion.reduceMotion) }
    LaunchedEffect(config.motion.reduceMotion) {
        if (config.motion.reduceMotion) {
            visible = true
        } else {
            delay((index * config.motion.effectiveStaggerMs()).coerceAtMost(450L))
            visible = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = config.motion.spec(),
        label = "reveal_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 22f,
        animationSpec = config.motion.spec(),
        label = "reveal_y"
    )
    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY
        }
    ) {
        content()
    }
}

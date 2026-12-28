package com.yamraj.real.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.YamrajPresets
import com.yamraj.real.core.design.yamrajPressScale
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.BatterySnapshot
import com.yamraj.real.core.hardware.NetworkSnapshot
import com.yamraj.real.core.hardware.TorchState
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajStatPill

enum class HomeDestination {
    NOTES,
    VAULT,
    TORCH,
    BATTERY,
    NETWORK,
    TOOLS,
    STUDIO,
    LABS
}

private data class HomeTileItem(
    val title: String,
    val badge: String,
    val icon: ImageVector,
    val destination: HomeDestination,
    val accentArgb: Int? = null,
    val active: Boolean = false
)

@Composable
fun HomeScreen(
    notesCount: Int,
    vaultCount: Int,
    battery: BatterySnapshot,
    network: NetworkSnapshot,
    torch: TorchState,
    onToggleTorchQuick: () -> Unit,
    onNavigate: (HomeDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val accent = Color(config.accentColor)

    val tiles = listOf(
        HomeTileItem("Notes", "$notesCount saved", YamrajIcons.Notes, HomeDestination.NOTES),
        HomeTileItem("Vault", "$vaultCount locked", YamrajIcons.Shield, HomeDestination.VAULT, accentArgb = 0xFF38BDF8.toInt()),
        HomeTileItem(
            title = "Torch",
            badge = if (torch.isOn) "ON" else "Ready",
            icon = YamrajIcons.Torch,
            destination = HomeDestination.TORCH,
            accentArgb = if (torch.isOn) 0xFFF59E0B.toInt() else null,
            active = torch.isOn
        ),
        HomeTileItem("Battery", "${battery.percent}%", YamrajIcons.Battery, HomeDestination.BATTERY, accentArgb = if (battery.isCharging) 0xFF22C55E.toInt() else null),
        HomeTileItem("Network", network.transportLabel.take(10), YamrajIcons.Network, HomeDestination.NETWORK),
        HomeTileItem("Tools", "Inspector", YamrajIcons.Tools, HomeDestination.TOOLS),
        HomeTileItem("Studio", config.surfaceMode.label, YamrajIcons.Studio, HomeDestination.STUDIO),
        HomeTileItem("Labs", config.motion.preset.label, YamrajIcons.Labs, HomeDestination.LABS)
    )

    val cols = config.layout.gridColumns.coerceIn(3, 5)
    val rows = tiles.chunked(cols)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = if (config.layout.compactHeader) 10.dp else 16.dp, bottom = 112.dp)
    ) {
        // Hero Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "YAMRAJ REAL",
                    style = if (config.layout.compactHeader) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displayLarge,
                    color = Color(config.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${config.name} • ${config.surfaceMode.label} • Non-root",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Quick Torch toggle pill
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (torch.isOn) Color(0xFFF59E0B).copy(alpha = 0.24f) else Color(config.surfaceElevated),
                        CircleShape
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (torch.isOn) Color(0xFFF59E0B) else Color(config.borderColor)
                        ),
                        CircleShape
                    )
                    .clickable {
                        ctrl.haptic(HapticKind.CLICK)
                        onToggleTorchQuick()
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = YamrajIcons.Torch,
                        contentDescription = "Quick Torch",
                        tint = if (torch.isOn) Color(0xFFF59E0B) else Color(config.textSecondary),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (torch.isOn) "ON" else "OFF",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = if (torch.isOn) Color(0xFFF59E0B) else Color(config.textPrimary)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Live Telemetry Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            YamrajStatPill(
                label = "Battery",
                value = "${battery.percent}%${if (battery.isCharging) " ⚡" else ""}",
                accent = if (battery.percent <= 20 && !battery.isCharging) Color(config.dangerColor) else accent,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        ctrl.haptic(HapticKind.TICK)
                        onNavigate(HomeDestination.BATTERY)
                    }
            )
            YamrajStatPill(
                label = "Network",
                value = if (network.hasValidatedInternet) network.transportLabel else "Offline",
                accent = if (network.hasValidatedInternet) Color(config.accentSecondary) else Color(config.warningColor),
                modifier = Modifier
                    .weight(1.25f)
                    .clickable {
                        ctrl.haptic(HapticKind.TICK)
                        onNavigate(HomeDestination.NETWORK)
                    }
            )
            YamrajStatPill(
                label = "Vault",
                value = "$vaultCount",
                accent = Color(config.textPrimary),
                modifier = Modifier
                    .weight(0.75f)
                    .clickable {
                        ctrl.haptic(HapticKind.TICK)
                        onNavigate(HomeDestination.VAULT)
                    }
            )
        }

        Spacer(Modifier.height(18.dp))

        // Adaptive Super-App Grid
        Text(
            text = "Modules",
            style = MaterialTheme.typography.titleMedium,
            color = Color(config.textPrimary)
        )
        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(config.layout.tileGapDp.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(config.layout.tileGapDp.dp)
                ) {
                    rowItems.forEach { item ->
                        HomeModuleTile(
                            item = item,
                            onClick = {
                                ctrl.haptic(HapticKind.CLICK)
                                onNavigate(item.destination)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(cols - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Live Appearance Quick Card
        YamrajSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Appearance • Live",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(config.textPrimary)
                    )
                    Text(
                        text = "Instant token control • zero rebuild",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.textSecondary)
                    )
                }
                Text(
                    text = "Studio →",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            ctrl.haptic(HapticKind.TICK)
                            onNavigate(HomeDestination.STUDIO)
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                YamrajPresets.all.take(5).forEach { preset ->
                    YamrajChip(
                        label = preset.name,
                        selected = config.id == preset.id,
                        accentOverride = Color(preset.accentColor),
                        onClick = {
                            ctrl.replaceConfig(preset.copy(recentColors = config.recentColors))
                            ctrl.notifyToast("Applied ${preset.name}")
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            YamrajSlider(
                value = config.tileRadiusDp,
                onValueChange = { r -> ctrl.updateConfig { it.copy(tileRadiusDp = r) } },
                valueRange = 8f..32f,
                label = "Tile Radius",
                valueLabel = "${config.tileRadiusDp.toInt()} dp"
            )
            YamrajSlider(
                value = config.glowIntensity,
                onValueChange = { g -> ctrl.updateConfig { it.copy(glowIntensity = g) } },
                valueRange = 0f..0.75f,
                label = "Ambient Glow",
                valueLabel = "${(config.glowIntensity * 100).toInt()}%"
            )
        }
    }
}

@Composable
private fun HomeModuleTile(
    item: HomeTileItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val tint = item.accentArgb?.let { Color(it) } ?: Color(config.accentColor)
    val shape = RoundedCornerShape(config.tileRadiusDp.dp)

    Column(
        modifier = modifier
            .yamrajPressScale(pressed, config.motion)
            .yamrajSurface(config, shape = shape, elevated = item.active, accentHighlight = item.active)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size((config.layout.iconSizeDp + 18f).dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (item.active) 0.28f else 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = tint,
                modifier = Modifier.size(config.layout.iconSizeDp.dp)
            )
        }
        if (config.layout.showTileLabels) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(config.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.badge,
                style = MaterialTheme.typography.labelSmall,
                color = Color(config.textMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

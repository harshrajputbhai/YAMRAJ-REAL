package com.yamraj.real.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.DockStyle
import com.yamraj.real.core.design.MotionPreset
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.toComposeColor
import com.yamraj.real.core.design.yamrajPressScale
import com.yamraj.real.core.design.yamrajSurfaceCard
import kotlinx.coroutines.delay

@Composable
fun VaultScreen(
    config: ThemeConfig,
    onOpenSettings: () -> Unit
) {
    val bottomClearance = if (config.dockStyle == DockStyle.FLOATING_GLASS) 116.dp
    else if (config.dockStyle == DockStyle.PINNED_BAR) 90.dp else 28.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = config.outerPaddingDp.dp,
            end = config.outerPaddingDp.dp,
            top = 18.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(config.gridGapDp.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurfaceCard(config, accentHighlight = true)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(config.accentColor.toComposeColor().copy(alpha = 0.16f))
                        .border(1.dp, config.accentColor.toComposeColor().copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = YamrajIcons.Vault,
                        contentDescription = "Vault",
                        tint = config.accentColor.toComposeColor(),
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Private Vault Shell",
                    style = MaterialTheme.typography.headlineMedium,
                    color = config.textPrimary.toComposeColor()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Non-root Keystore encryption aur BiometricPrompt Phase 4 mein connect hoga. Backup rules bhi tabhi restrict kiye jayenge.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = config.textMuted.toComposeColor()
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(config.accentColor.toComposeColor().copy(alpha = 0.22f))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Customize Look in Studio",
                        style = MaterialTheme.typography.labelLarge,
                        color = config.accentColor.toComposeColor()
                    )
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurfaceCard(config)
                    .padding(config.cardPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Phase 4 Planned Modules",
                    style = MaterialTheme.typography.titleSmall,
                    color = config.textPrimary.toComposeColor()
                )
                Text("• BiometricPrompt fingerprint unlock", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
                Text("• Android Keystore + encrypted local files", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
                Text("• allowBackup restriction before sensitive data", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
            }
        }
    }
}

@Composable
fun LabsScreen(
    config: ThemeConfig,
    onUpdateConfig: (ThemeConfig) -> Unit,
    onOpenSettings: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var replayKey by remember { mutableIntStateOf(0) }
    var showChips by remember { mutableStateOf(true) }

    val bottomClearance = if (config.dockStyle == DockStyle.FLOATING_GLASS) 116.dp
    else if (config.dockStyle == DockStyle.PINNED_BAR) 90.dp else 28.dp

    LaunchedEffect(replayKey) {
        if (replayKey > 0) {
            showChips = false
            delay(80)
            showChips = true
        }
    }

    val orbSize by animateDpAsState(
        targetValue = if (expanded) 44.dp else 72.dp,
        animationSpec = config.motion.spec(),
        label = "lab_orb_size"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (expanded) 0.55f else 0.25f,
        animationSpec = config.motion.spec(),
        label = "lab_glow"
    )
    val accent = config.accentColor.toComposeColor()
    val secondary = config.secondaryAccent.toComposeColor()
    val cardBorder by animateColorAsState(
        targetValue = if (expanded) accent else config.borderColor.toComposeColor(),
        animationSpec = config.motion.spec(),
        label = "lab_border"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = config.outerPaddingDp.dp,
            end = config.outerPaddingDp.dp,
            top = 18.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(config.gridGapDp.dp)
    ) {
        item {
            Text(
                text = "Motion & Glass Labs",
                style = MaterialTheme.typography.headlineMedium,
                color = config.textPrimary.toComposeColor()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Neeche card tap karo aur live spring morph + staggered chips feel karo",
                style = MaterialTheme.typography.bodySmall,
                color = config.textMuted.toComposeColor()
            )
        }

        item {
            val interaction = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajPressScale(interaction, config.motion)
                    .yamrajSurfaceCard(config)
                    .border(
                        width = config.borderWidthDp.coerceAtLeast(1f).dp,
                        color = cardBorder.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(config.cornerRadiusDp.dp)
                    )
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    config.glowColor.toComposeColor().copy(alpha = glowAlpha * config.glowIntensity.coerceAtLeast(0.3f)),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.25f),
                                radius = size.maxDimension * 0.75f
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.25f),
                            radius = size.maxDimension * 0.75f
                        )
                    }
                    .clickable(interactionSource = interaction, indication = null) {
                        expanded = !expanded
                        replayKey++
                    }
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(orbSize)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(accent, secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = YamrajIcons.Spark,
                            contentDescription = "Morph orb",
                            tint = Color.White,
                            modifier = Modifier.size(if (expanded) 22.dp else 32.dp)
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "YAMRAJ Motion Live",
                                style = MaterialTheme.typography.titleMedium,
                                color = config.textPrimary.toComposeColor()
                            )
                            Text(
                                text = "${config.motion.preset.label} • damp ${"%.2f".format(config.motion.dampingRatio)} • stiff ${config.motion.stiffness.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = secondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (!expanded) {
                    Text(
                        text = "Tap to Morph & Reveal Chips",
                        style = MaterialTheme.typography.labelLarge,
                        color = config.textPrimary.toComposeColor(),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                } else {
                    val chips = listOf("Spring", "Stagger", "Glow", "Rim")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chips.forEachIndexed { idx, chip ->
                            var chipVisible by remember(replayKey) { mutableStateOf(config.motion.reduceMotion) }
                            LaunchedEffect(showChips, replayKey) {
                                if (showChips && !config.motion.reduceMotion) {
                                    delay(idx * config.motion.effectiveStaggerMs())
                                    chipVisible = true
                                } else if (config.motion.reduceMotion) {
                                    chipVisible = true
                                }
                            }
                            val alpha by animateFloatAsState(
                                targetValue = if (chipVisible) 1f else 0f,
                                animationSpec = config.motion.spec(),
                                label = "chip_alpha"
                            )
                            val y by animateFloatAsState(
                                targetValue = if (chipVisible) 0f else 18f,
                                animationSpec = config.motion.spec(),
                                label = "chip_y"
                            )
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        this.alpha = alpha
                                        translationY = y
                                    }
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.2f))
                                    .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = config.textPrimary.toComposeColor()
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotionPreset.entries.forEach { preset ->
                    val selected = config.motion.preset == preset
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accent.copy(alpha = 0.28f) else config.surfaceColor.toComposeColor())
                            .border(
                                1.dp,
                                if (selected) accent else config.borderColor.toComposeColor(),
                                CircleShape
                            )
                            .clickable {
                                onUpdateConfig(config.copy(motion = config.motion.withPreset(preset)))
                                replayKey++
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) config.textPrimary.toComposeColor() else config.textMuted.toComposeColor()
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurfaceCard(config)
                    .padding(config.cardPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Future Asset Import Slots (Phase 4–6)",
                    style = MaterialTheme.typography.titleSmall,
                    color = config.textPrimary.toComposeColor()
                )
                Text("• .json (Lottie) animated icons & loaders", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
                Text("• .riv (Rive) interactive character/morph assets", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
                Text("• .agsl shaders (API 33+) liquid glass refraction", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
                Text("• .ymtheme / .zip portable full theme packs", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Fine-tune sliders in Settings → Motion",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.clickable(onClick = onOpenSettings)
                )
            }
        }
    }
}

package com.yamraj.real.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.BuildConfig
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.HeroAnimPreset
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.TileOverride
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.YamrajPresets
import com.yamraj.real.core.design.yamrajPressScale
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.BatterySnapshot
import com.yamraj.real.core.hardware.GyroTiltMonitor
import com.yamraj.real.core.hardware.NetworkSnapshot
import com.yamraj.real.core.hardware.TorchState
import com.yamraj.real.core.hardware.findLifecycleOwner
import com.yamraj.real.ui.components.MotionStageCard
import com.yamraj.real.ui.components.TileMicroInspectorSheet
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajStatPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class HomeDestination(val key: String, val label: String) {
    NOTES("NOTES", "Notes"),
    VAULT("VAULT", "Vault"),
    TORCH("TORCH", "Torch"),
    BATTERY("BATTERY", "Battery"),
    NETWORK("NETWORK", "Network"),
    TOOLS("TOOLS", "Tools"),
    STUDIO("STUDIO", "Studio"),
    LABS("LABS", "Labs")
}

private data class HomeTileItem(
    val title: String,
    val badge: String,
    val icon: ImageVector,
    val destination: HomeDestination,
    val accentArgb: Int? = null,
    val active: Boolean = false,
    val override: TileOverride? = null
)

@Composable
fun HomeScreen(
    db: YamrajDb,
    notesCount: Int,
    vaultCount: Int,
    battery: BatterySnapshot,
    network: NetworkSnapshot,
    torch: TorchState,
    onToggleTorchQuick: () -> Unit,
    onNavigate: (HomeDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val mono = LocalYamrajMonoFamily.current
    val accent = Color(config.accentColor)
    val warnColor = Color(config.warningColor)
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp

    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    var inspectedDest by remember { mutableStateOf<HomeDestination?>(null) }
    var lastInspectedLabel by remember { mutableStateOf("Module") }
    var heroLottiePath by remember { mutableStateOf("") }

    LaunchedEffect(config.anim.heroPreset, config.anim.activeAssetId) {
        heroLottiePath = if (config.anim.heroPreset == HeroAnimPreset.LOTTIE_ASSET && config.anim.activeAssetId > 0L) {
            withContext(Dispatchers.IO) { db.getMotionAssetById(config.anim.activeAssetId)?.filePath ?: "" }
        } else ""
    }

    DisposableEffect(context, config.anim.gyroParallax, config.motion.reduceMotion, config.anim.heroPreset) {
        if (!config.anim.gyroParallax || config.motion.reduceMotion || config.anim.heroPreset == HeroAnimPreset.NONE) {
            tiltX = 0f; tiltY = 0f
            return@DisposableEffect onDispose { }
        }
        var listener = GyroTiltMonitor.register(context) { px, py -> tiltX = px; tiltY = py }
        val lc = context.findLifecycleOwner()?.lifecycle
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                GyroTiltMonitor.unregister(context, listener); listener = null
            } else if (event == Lifecycle.Event.ON_RESUME && listener == null) {
                listener = GyroTiltMonitor.register(context) { px, py -> tiltX = px; tiltY = py }
            }
        }
        lc?.addObserver(obs)
        onDispose { lc?.removeObserver(obs); GyroTiltMonitor.unregister(context, listener) }
    }

    val ovMap = config.layout.tileOverrides
    val baseTiles = mapOf(
        "NOTES" to HomeTileItem("Notes", "$notesCount saved", YamrajIcons.Notes, HomeDestination.NOTES, override = ovMap["NOTES"]),
        "VAULT" to HomeTileItem("Vault", "$vaultCount locked", YamrajIcons.Shield, HomeDestination.VAULT, accentArgb = 0xFF38BDF8.toInt(), override = ovMap["VAULT"]),
        "TORCH" to HomeTileItem("Torch", if (torch.isOn) "ON" else "Ready", YamrajIcons.Torch, HomeDestination.TORCH, accentArgb = if (torch.isOn) config.warningColor else null, active = torch.isOn, override = ovMap["TORCH"]),
        "BATTERY" to HomeTileItem("Battery", "${battery.percent}%", YamrajIcons.Battery, HomeDestination.BATTERY, accentArgb = if (battery.isCharging) config.successColor else null, override = ovMap["BATTERY"]),
        "NETWORK" to HomeTileItem("Network", network.shortLabel, YamrajIcons.Network, HomeDestination.NETWORK, override = ovMap["NETWORK"]),
        "TOOLS" to HomeTileItem("Tools", "Inspector", YamrajIcons.Tools, HomeDestination.TOOLS, override = ovMap["TOOLS"]),
        "STUDIO" to HomeTileItem("Studio", config.surfaceMode.label, YamrajIcons.Studio, HomeDestination.STUDIO, override = ovMap["STUDIO"]),
        "LABS" to HomeTileItem("Labs", config.motion.preset.label, YamrajIcons.Labs, HomeDestination.LABS, override = ovMap["LABS"])
    )

    val hiddenSet = config.layout.hiddenModules.toSet()
    val tiles = config.layout.moduleOrder
        .filter { it !in hiddenSet }
        .mapNotNull { baseTiles[it] }
        .ifEmpty { listOfNotNull(baseTiles["STUDIO"]) }

    val cols = config.layout.gridColumns.coerceIn(3, 5)
    val rows = tiles.chunked(cols)

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = if (config.layout.compactHeader) 10.dp else 16.dp, bottom = dockClearance)
        ) {
            // Hero Header
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                        text = "${config.name} • ${config.glass.gpuTier.label} • v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (torch.isOn) warnColor.copy(alpha = 0.24f) else Color(config.surfaceElevated), CircleShape)
                        .border(BorderStroke(1.dp, if (torch.isOn) warnColor else Color(config.borderColor)), CircleShape)
                        .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); onToggleTorchQuick() }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(YamrajIcons.Torch, "Quick Torch", tint = if (torch.isOn) warnColor else Color(config.textSecondary), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (torch.isOn) "ON" else "OFF",
                            style = FontManager.tabular(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), mono),
                            color = if (torch.isOn) warnColor else Color(config.textPrimary)
                        )
                    }
                }
            }

            if (config.anim.heroPreset != HeroAnimPreset.NONE) {
                Spacer(Modifier.height(14.dp))
                MotionStageCard(
                    preset = config.anim.heroPreset,
                    height = 104.dp,
                    speed = config.anim.speed,
                    paused = config.anim.paused,
                    lottieFilePath = heroLottiePath,
                    tiltX = tiltX,
                    tiltY = tiltY,
                    caption = "${config.anim.heroPreset.label} • Tap for Labs",
                    onClick = { onNavigate(HomeDestination.LABS) },
                    modifier = Modifier.graphicsLayer {
                        if (config.anim.gyroParallax && !config.motion.reduceMotion) {
                            rotationX = (tiltX * 5.0f).coerceIn(-8f, 8f)
                            rotationY = (tiltY * 6.0f).coerceIn(-8f, 8f)
                            cameraDistance = 12f * density.density
                        }
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajStatPill(
                    label = "Battery",
                    value = "${battery.percent}%${if (battery.isCharging) " ⚡" else ""}",
                    accent = if (battery.percent <= 20 && !battery.isCharging) Color(config.dangerColor) else accent,
                    modifier = Modifier.weight(1f).clickable { ctrl.haptic(HapticKind.TICK); ctrl.sound(SoundEvent.TICK); onNavigate(HomeDestination.BATTERY) }
                )
                YamrajStatPill(
                    label = "Network",
                    value = if (network.hasValidatedInternet) network.shortLabel else "Offline",
                    accent = if (network.hasValidatedInternet) Color(config.accentSecondary) else warnColor,
                    modifier = Modifier.weight(1.2f).clickable { ctrl.haptic(HapticKind.TICK); ctrl.sound(SoundEvent.TICK); onNavigate(HomeDestination.NETWORK) }
                )
                YamrajStatPill(
                    label = "Vault",
                    value = "$vaultCount",
                    accent = Color(config.textPrimary),
                    modifier = Modifier.weight(0.75f).clickable { ctrl.haptic(HapticKind.TICK); ctrl.sound(SoundEvent.TICK); onNavigate(HomeDestination.VAULT) }
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Modules", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Text("Long-press any tile to override", style = MaterialTheme.typography.labelSmall, color = Color(config.textMuted))
            }
            Spacer(Modifier.height(10.dp))

            var tileCounter = 0
            Column(verticalArrangement = Arrangement.spacedBy(config.layout.tileGapDp.dp)) {
                rows.forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(config.layout.tileGapDp.dp)) {
                        rowItems.forEach { item ->
                            val idx = tileCounter++
                            val staggerDelay = if (config.anim.staggerEntrance && !config.motion.reduceMotion) idx * config.motion.staggerMs else 0
                            // True per-tile staggered entrance (BOTH alpha AND y slide wait for tileEntered!)
                            var tileEntered by remember(item.destination.key) {
                                mutableStateOf(!config.anim.staggerEntrance || config.motion.reduceMotion)
                            }
                            LaunchedEffect(item.destination.key) {
                                if (!tileEntered) {
                                    delay(staggerDelay.toLong())
                                    tileEntered = true
                                }
                            }
                            val alphaAnim by animateFloatAsState(
                                targetValue = if (tileEntered) 1f else 0f,
                                animationSpec = tween(durationMillis = config.motion.effectiveDuration(220)),
                                label = "tile_alpha_$idx"
                            )
                            val yAnim by animateFloatAsState(
                                targetValue = if (tileEntered) 0f else 22f,
                                animationSpec = spring(dampingRatio = config.motion.dampingRatio, stiffness = config.motion.stiffness),
                                label = "tile_y_$idx"
                            )
                            HomeModuleTile(
                                item = item,
                                onClick = { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); onNavigate(item.destination) },
                                onLongClick = {
                                    ctrl.haptic(HapticKind.HEAVY_CLICK)
                                    ctrl.sound(SoundEvent.DOCK)
                                    lastInspectedLabel = item.override?.customLabel ?: item.title
                                    inspectedDest = item.destination
                                },
                                modifier = Modifier.weight(1f).graphicsLayer {
                                    alpha = alphaAnim
                                    translationY = yAnim * density.density
                                }
                            )
                        }
                        repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            YamrajSectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Style Packs • Live", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Text("Preserves layout, fonts & tile overrides", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    }
                    Text(
                        text = "Studio →",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { ctrl.haptic(HapticKind.TICK); ctrl.sound(SoundEvent.TICK); onNavigate(HomeDestination.STUDIO) }.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajPresets.all.take(6).forEach { preset ->
                        YamrajChip(preset.name, config.id == preset.id, {
                            ctrl.replaceConfig(config.applyVisualPreset(preset, preserveUserLayoutAndAssets = true))
                            ctrl.notifyToast("Applied ${preset.name} (layout kept)")
                        }, accentOverride = Color(preset.accentColor))
                    }
                }
                Spacer(Modifier.height(10.dp))
                YamrajSlider(config.tileRadiusDp, { r -> ctrl.updateConfig { it.copy(tileRadiusDp = r).markCustomEdited() } }, valueRange = 6f..36f, label = "Global Tile Radius", valueLabel = "${config.tileRadiusDp.toInt()} dp")
                YamrajSlider(config.glass.dockOpacity, { o -> ctrl.updateConfig { it.copy(glass = it.glass.copy(dockOpacity = o)).markCustomEdited() } }, valueRange = 0.55f..0.99f, label = "Dock Backing Opacity", valueLabel = "${(config.glass.dockOpacity * 100).toInt()}%")
            }
        }

        TileMicroInspectorSheet(
            moduleKey = inspectedDest?.key,
            moduleLabel = inspectedDest?.label ?: lastInspectedLabel,
            onDismiss = { inspectedDest = null },
            onOpenModule = { inspectedDest?.let(onNavigate) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeModuleTile(
    item: HomeTileItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val ov = item.override
    val tint = Color(ov?.accentArgb ?: item.accentArgb ?: config.accentColor)
    val radius = ov?.radiusDp ?: config.tileRadiusDp
    val shape = RoundedCornerShape(radius.dp)
    val displayTitle = ov?.customLabel ?: item.title
    val displayBadge = ov?.customSubtitle ?: item.badge
    val pressShine = if (pressed && config.glass.touchRippleShine) {
        Brush.verticalGradient(listOf(tint.copy(alpha = 0.28f), Color.Transparent))
    } else null

    Column(
        modifier = modifier
            .yamrajPressScale(pressed, config.motion)
            .yamrajSurface(
                config = config,
                shape = shape,
                elevated = item.active,
                accentHighlight = item.active || ov?.accentArgb != null,
                surfaceModeOverride = ov?.surfaceMode,
                accentOverride = ov?.accentArgb?.let { Color(it) },
                enableAnimatedShimmer = item.active
            )
            .let { mod -> if (pressShine != null) mod.background(pressShine, shape) else mod }
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size((config.layout.iconSizeDp + 18f).dp).clip(CircleShape).background(tint.copy(alpha = if (item.active) 0.28f else 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(item.icon, displayTitle, tint = tint, modifier = Modifier.size(config.layout.iconSizeDp.dp))
        }
        if (config.layout.showTileLabels) {
            Spacer(Modifier.height(8.dp))
            Text(displayTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(displayBadge, style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

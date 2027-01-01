package com.yamraj.real.ui.screens
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable

import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.design.DockTabId
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.findActivity
import com.yamraj.real.core.hardware.findLifecycleOwner
import com.yamraj.real.core.security.CryptoResult
import com.yamraj.real.core.security.VaultCrypto
import com.yamraj.real.ui.components.VaultPinDialog
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajGlassBackButton
import androidx.compose.foundation.layout.PaddingValues
import com.yamraj.real.core.design.glass.RealBackdropGlassSurface
import com.yamraj.real.ui.components.YamrajProtectedGate

/**
 * Locked blank Labs tab (v1.2):
 * - Uses the exact same Dual-Wrapped DEK biometric/PIN auth gate as Vault.
 * - Enables FLAG_SECURE while open and auto-locks on ON_STOP & tab exit.
 * - Once unlocked, renders a 100% BLANK empty canvas (all old Labs tools moved into Settings).
 */
@Composable
fun LabsScreen(
    activeRoom: String,
    onRoomChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Home",
    navEnabled: Boolean = true,
    notesCount: Int = 0,
    battery: com.yamraj.real.core.hardware.BatterySnapshot? = null,
    network: com.yamraj.real.core.hardware.NetworkSnapshot? = null,
    torch: com.yamraj.real.core.hardware.TorchState? = null,
    onOpenNotes: () -> Unit = {},
    onOpenTorch: () -> Unit = {},
    onOpenBattery: () -> Unit = {},
    onOpenNetwork: () -> Unit = {},
    onOpenTools: () -> Unit = {},
    onOpenMotionStage: () -> Unit = {}
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val lockRequired = false // Controlled globally via SecurityRegistry & YamrajProtectedGate
    val tabLabel = config.brand.labelFor(DockTabId.LABS)
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp

    var unlocked by remember(lockRequired) { mutableStateOf(!lockRequired) }
    BackHandler(enabled = navEnabled && activeRoom != "hub") { onRoomChange("hub") }
    var authError by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var isSettingPin by remember { mutableStateOf(false) }
    var activeCancelSignal by remember { mutableStateOf<CancellationSignal?>(null) }
    val bioStatus = remember { VaultCrypto.checkBiometricStatus(context) }

    DisposableEffect(context, lockRequired) {
        val window = context.findActivity()?.window
        // FLAG_SECURE controlled globally in MainActivity via Allow Screenshots toggle
        val lifecycle = context.findLifecycleOwner()?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (lockRequired) unlocked = false
                VaultCrypto.lockSession()
                activeCancelSignal?.cancel()
                activeCancelSignal = null
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            activeCancelSignal?.cancel()
            activeCancelSignal = null
            if (lockRequired) unlocked = false
            lifecycle?.removeObserver(observer)
            // FLAG_SECURE cleanup controlled globally in MainActivity
        }
    }

    fun triggerBiometric() {
        authError = null
        activeCancelSignal?.cancel()
        activeCancelSignal = VaultCrypto.authenticateWithBiometrics(
            context = context,
            title = "Unlock $tabLabel",
            subtitle = "Biometric / device lock required",
            onSuccess = {
                activeCancelSignal = null
                when (val hw = VaultCrypto.unlockOrInitWithHardwareAuth(context)) {
                    is CryptoResult.Ok -> {
                        unlocked = true
                        ctrl.haptic(HapticKind.SUCCESS)
                        ctrl.sound(SoundEvent.VAULT_UNLOCK)
                    }
                    is CryptoResult.Error -> {
                        authError = hw.message
                        ctrl.haptic(HapticKind.WARNING)
                        ctrl.sound(SoundEvent.WARNING)
                    }
                }
            },
            onFallbackPin = {
                activeCancelSignal = null
                isSettingPin = !VaultCrypto.hasVaultPin(context)
                showPinDialog = true
            },
            onError = { msg ->
                activeCancelSignal = null
                authError = msg
                ctrl.haptic(HapticKind.WARNING)
                ctrl.sound(SoundEvent.WARNING)
            }
        )
    }

    if (!unlocked) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = dockClearance)
        ) {
            if (onBack != null) {
                YamrajGlassBackButton(
                    label = backLabel,
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 12.dp)
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .yamrajSurface(config, shape = CircleShape, elevated = true, accentHighlight = true),
                contentAlignment = Alignment.Center
            ) {
                Icon(YamrajIcons.Lock, "$tabLabel Locked", tint = Color(config.accentColor), modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(tabLabel, style = MaterialTheme.typography.headlineMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Authenticate to unlock.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(config.textSecondary),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(config.surfaceElevated), CircleShape)
                    .border(BorderStroke(1.dp, Color(config.borderColor)), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(bioStatus.label, style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary))
            }
            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(authError ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.warningColor), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            if (bioStatus.canPrompt) {
                YamrajPrimaryButton("Unlock with Fingerprint", { triggerBiometric() }, icon = YamrajIcons.Fingerprint, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            val hasPin = remember(showPinDialog) { VaultCrypto.hasVaultPin(context) }
            YamrajPrimaryButton(
                text = if (hasPin) "Unlock with ${VaultCrypto.getLockMode(context).label}" else "Set Dedicated App Lock",
                onClick = { isSettingPin = !hasPin; showPinDialog = true },
                icon = YamrajIcons.Key,
                outlined = bioStatus.canPrompt,
                modifier = Modifier.fillMaxWidth()
            )
        }
        }

    } else {
        when (activeRoom) {
            "jarvis" -> YamrajProtectedGate(
                id = "jarvis_room",
                title = "JARVIS ROOM",
                subtitle = "API keystore & secure workspace",
                defaultLocked = false
            ) {
                JarvisRoomScreen(onBack = { onRoomChange("hub") }, backLabel = LocalYamrajConfig.current.brand.labelFor(com.yamraj.real.core.design.DockTabId.LABS))
            }
            else -> Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .padding(bottom = dockClearance),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        YamrajGlassBackButton(label = backLabel, onClick = onBack)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(config.textPrimary)
                        )
                        Text(
                            text = "Assistant, utilities, and creative stage",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    }
                }

                Text(
                    text = "Assistant",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(config.textSecondary),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                RealBackdropGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tint = Color(config.accentColor).copy(alpha = 0.45f),
                    cornerRadius = config.cardRadiusDp.dp,
                    blurRadius = if (config.surfaceMode.name == "OLED_SOLID") 0.dp else config.glass.backdropBlurDp.dp,
                    tintAlpha = config.glass.cardOpacity.coerceIn(0.05f, 1f),
                    refractionDp = 9.dp,
                    shadowElevation = 10.dp,
                    sampleContentLayer = false,
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    LabsHubRow(
                        icon = YamrajIcons.Sparkle,
                        tint = Color(config.accentColor),
                        title = "JARVIS ROOM",
                        subtitle = "AI chat, providers, tools, and memory",
                        badge = "AI",
                        onClick = { onRoomChange("jarvis") }
                    )
                    }
                }

                Text(
                    text = "Utilities",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(config.textSecondary),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                RealBackdropGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tint = if (config.isDark) Color(0xFF0F172A) else Color.White,
                    cornerRadius = config.cardRadiusDp.dp,
                    blurRadius = if (config.surfaceMode.name == "OLED_SOLID") 0.dp else config.glass.backdropBlurDp.dp,
                    tintAlpha = config.glass.cardOpacity.coerceIn(0.05f, 1f),
                    refractionDp = 9.dp,
                    shadowElevation = 10.dp,
                    sampleContentLayer = false,
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    LabsHubRow(
                        icon = YamrajIcons.Notes,
                        tint = Color(config.accentSecondary),
                        title = "Notes",
                        subtitle = "Local notes and Markdown export",
                        badge = "$notesCount",
                        onClick = onOpenNotes
                    )
                    LabsRowDivider()
                    LabsHubRow(
                        icon = YamrajIcons.Torch,
                        tint = Color(config.warningColor),
                        title = "Flashlight",
                        subtitle = "Brightness control and screen light",
                        badge = if (torch?.isOn == true) "ON" else "OFF",
                        onClick = onOpenTorch
                    )
                    LabsRowDivider()
                    LabsHubRow(
                        icon = YamrajIcons.Battery,
                        tint = if (battery != null && battery.percent <= 20 && !battery.isCharging) Color(config.dangerColor) else Color(config.successColor),
                        title = "Battery",
                        subtitle = battery?.statusLabel ?: "Battery status and temperature",
                        badge = if (battery != null) "${battery.percent}%" else "--",
                        onClick = onOpenBattery
                    )
                    LabsRowDivider()
                    LabsHubRow(
                        icon = YamrajIcons.Network,
                        tint = if (network?.hasValidatedInternet == true) Color(config.accentSecondary) else Color(config.warningColor),
                        title = "Network",
                        subtitle = if (network?.hasValidatedInternet == true) "Connected" else "Offline",
                        badge = network?.shortLabel ?: "--",
                        onClick = onOpenNetwork
                    )
                    LabsRowDivider()
                    LabsHubRow(
                        icon = YamrajIcons.Cpu,
                        tint = Color(config.textPrimary),
                        title = "Device Info",
                        subtitle = "Hardware details and system shortcuts",
                        badge = "API ${android.os.Build.VERSION.SDK_INT}",
                        onClick = onOpenTools
                    )
                    }
                }

                Text(
                    text = "Creative",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(config.textSecondary),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                RealBackdropGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tint = if (config.isDark) Color(0xFF0F172A) else Color.White,
                    cornerRadius = config.cardRadiusDp.dp,
                    blurRadius = if (config.surfaceMode.name == "OLED_SOLID") 0.dp else config.glass.backdropBlurDp.dp,
                    tintAlpha = config.glass.cardOpacity.coerceIn(0.05f, 1f),
                    refractionDp = 9.dp,
                    shadowElevation = 10.dp,
                    sampleContentLayer = false,
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    LabsHubRow(
                        icon = YamrajIcons.Layers,
                        tint = Color(config.accentColor),
                        title = "Motion Stage",
                        subtitle = "Live animations, assets, and shaders",
                        badge = config.anim.heroPreset.label,
                        onClick = onOpenMotionStage
                    )
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        VaultPinDialog(
            isSetup = isSettingPin,
            titleOverride = if (isSettingPin) "Set Security PIN (4–8 digits)" else "Unlock $tabLabel",
            onDismiss = { showPinDialog = false }
        ) {
            showPinDialog = false
            unlocked = true
            ctrl.haptic(HapticKind.SUCCESS)
            ctrl.sound(SoundEvent.VAULT_UNLOCK)
        }
    }
}

@Composable
private fun LabsHubRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    val config = LocalYamrajConfig.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.yamraj.real.ui.components.YamrajIconBadge(
            icon = icon,
            tint = tint,
            size = 38.dp,
            iconSize = 19.dp,
            cornerRadius = 11.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color(config.textPrimary),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (config.isDark) 0.12f else 0.45f))
                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = Color(config.textSecondary),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LabsRowDivider() {
    val config = LocalYamrajConfig.current
    androidx.compose.material3.HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 10.dp),
        thickness = 1.dp,
        color = Color(config.borderColor).copy(alpha = 0.45f)
    )
}

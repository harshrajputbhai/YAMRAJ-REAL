package com.yamraj.real.ui.screens
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable

import android.os.CancellationSignal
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

/**
 * Locked blank Labs tab (v1.2):
 * - Uses the exact same Dual-Wrapped DEK biometric/PIN auth gate as Vault.
 * - Enables FLAG_SECURE while open and auto-locks on ON_STOP & tab exit.
 * - Once unlocked, renders a 100% BLANK empty canvas (all old Labs tools moved into Settings).
 */
@Composable
fun LabsScreen(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val lockRequired = config.brand.labsLockEnabled
    val tabLabel = config.brand.labelFor(DockTabId.LABS)
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp

    var unlocked by remember(lockRequired) { mutableStateOf(!lockRequired) }
    var activeRoom by remember { mutableStateOf("hub") }
    var browserUrl by remember { mutableStateOf("https://intelx.io/") }
    var authError by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var isSettingPin by remember { mutableStateOf(false) }
    var activeCancelSignal by remember { mutableStateOf<CancellationSignal?>(null) }
    val bioStatus = remember { VaultCrypto.checkBiometricStatus(context) }

    DisposableEffect(context, lockRequired) {
        val window = context.findActivity()?.window
        if (lockRequired) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
            if (lockRequired) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
        Column(
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = dockClearance),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(config.textPrimary).copy(alpha = 0.08f))
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(YamrajIcons.Back, "Back", tint = Color(config.textPrimary), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(tabLabel, style = MaterialTheme.typography.headlineMedium, color = Color(config.textPrimary))
                }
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
                YamrajPrimaryButton("Unlock with Biometrics / Lock", { triggerBiometric() }, icon = YamrajIcons.Fingerprint, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            val hasPin = remember(showPinDialog) { VaultCrypto.hasVaultPin(context) }
            YamrajPrimaryButton(
                text = if (hasPin) "Unlock with PIN" else "Set Security PIN",
                onClick = { isSettingPin = !hasPin; showPinDialog = true },
                icon = YamrajIcons.Key,
                outlined = bioStatus.canPrompt,
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        when (activeRoom) {
            "osint" -> OsintRoomScreen(onBack = { activeRoom = "hub" }, onOpenBrowser = { u -> browserUrl = u; activeRoom = "browser" })
            "browser" -> GeckoBrowserScreen(initialUrl = browserUrl, onBack = { activeRoom = "osint" })
            "jarvis" -> JarvisRoomScreen(onBack = { activeRoom = "hub" })
            "hacking" -> HackingRoomScreen(onBack = { activeRoom = "hub" })
            else -> Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF0D1117))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .padding(bottom = dockClearance),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(config.textPrimary).copy(alpha = 0.08f))
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(YamrajIcons.Back, "Back", tint = Color(config.textPrimary), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                        Column {
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(config.textPrimary)
                            )
                            Text(
                                text = "Select a modular room",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(config.textSecondary)
                            )
                        }
                    }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(config.surfaceElevated))
                        .border(BorderStroke(1.dp, Color(config.accentColor)), RoundedCornerShape(16.dp))
                        .clickable { activeRoom = "jarvis" }
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "◎  JARVIS Room",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(config.textPrimary)
                        )
                        Text(
                            text = "Multi-brain AI router, telemetry HUD, MCP, RAG memory & Sentinel",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(config.surfaceElevated))
                        .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(16.dp))
                        .clickable { activeRoom = "hacking" }
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "⌘  Hacking Room",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(config.textPrimary)
                        )
                        Text(
                            text = "In-app browser, encoder/hash utility, console & JSON presets",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(config.surfaceElevated))
                        .border(BorderStroke(1.dp, Color(0xFF00E5FF)), RoundedCornerShape(16.dp))
                        .clickable { activeRoom = "osint" }
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "OSINT Intel Room",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF00E5FF)
                        )
                        Text(
                            text = "Auto-detect scan, AI summary, entity graph, vault & case export",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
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

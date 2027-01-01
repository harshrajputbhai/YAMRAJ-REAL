package com.yamraj.real.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.security.AppSecuritySession
import com.yamraj.real.core.security.SecurityRegistry
import com.yamraj.real.core.security.VaultCrypto
import com.yamraj.real.ui.components.VaultPinDialog
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajGlassBackButton
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.GlassIconKey
import com.yamraj.real.ui.components.YamrajSwitch
import com.yamraj.real.ui.boot.LaunchPrefs

private enum class AuthAction { NONE, SET_OR_CHANGE_LOCK, VERIFY_TURN_OFF }

@Composable
fun SecurityPrivacyScreen(
    onBack: () -> Unit,
    backLabel: String = "Settings",
    onOpenKeyBackup: (() -> Unit)? = null,
    showHeader: Boolean = true,
    scrollable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp

    LaunchedEffect(Unit) { SecurityRegistry.ensureLoaded(context) }

    var hasCredential by remember { mutableStateOf(VaultCrypto.hasVaultPin(context)) }
    var appLockEnabled by remember { mutableStateOf(VaultCrypto.isAppLockEnabled(context)) }
    var lockMode by remember { mutableStateOf(VaultCrypto.getLockMode(context)) }
    var timeoutMs by remember { mutableLongStateOf(VaultCrypto.getAppLockTimeoutMs(context)) }
    var fpEnabled by remember { mutableStateOf(VaultCrypto.isFingerprintEnabled(context)) }
    var unlockAnimOn by remember { mutableStateOf(LaunchPrefs.isUnlockAnimationEnabled(context)) }
    val bioReady = remember { VaultCrypto.checkBiometricStatus(context).canPrompt }

    val areas by SecurityRegistry.areas.collectAsState()
    val allowScreenshots by SecurityRegistry.allowScreenshots.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    var authAction by remember { mutableStateOf(AuthAction.NONE) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showAddTargetDialog by remember { mutableStateOf(false) }
    var showKeyMgmtDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    fun refreshState() {
        hasCredential = VaultCrypto.hasVaultPin(context)
        appLockEnabled = VaultCrypto.isAppLockEnabled(context)
        lockMode = VaultCrypto.getLockMode(context)
        timeoutMs = VaultCrypto.getAppLockTimeoutMs(context)
        fpEnabled = VaultCrypto.isFingerprintEnabled(context)
    }

    val timeoutLabel = when (timeoutMs) {
        0L -> "Immediately"
        30_000L -> "After 30 sec"
        60_000L -> "After 1 min"
        300_000L -> "After 5 min"
        else -> "Immediately"
    }

    val filteredAreas = remember(areas, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) areas
        else areas.filter { it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) || it.id.contains(q) }
    }

    val accent = Color(config.accentColor)

    Column(
        modifier = modifier
            .let { if (scrollable) it.fillMaxSize().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp).padding(bottom = dockClearance) else it.fillMaxWidth() },
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (showHeader) {
            YamrajGlassBackButton(label = backLabel, onClick = onBack)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Security & Privacy",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(config.textPrimary)
                )
                Text(
                    text = "Manage encryption, access, and locks",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary)
                )
            }
        }

        // GROUP 1: DEVICE & APP LOCK
        SecurityGroupCard(title = "Device & App Lock") {
            SecurityNavRow(
                title = "App Lock",
                subtitle = if (appLockEnabled) "${lockMode.label} • $timeoutLabel" else if (hasCredential) "Off • ${lockMode.label} configured" else "Not set up",
                trailing = {
                    YamrajSwitch(
                        checked = appLockEnabled,
                        onCheckedChange = { wantOn ->
                            ctrl.haptic(HapticKind.TICK)
                            if (wantOn) {
                                if (!hasCredential) authAction = AuthAction.SET_OR_CHANGE_LOCK
                                else {
                                    VaultCrypto.setAppLockEnabled(context, true)
                                    refreshState()
                                }
                            } else {
                                authAction = AuthAction.VERIFY_TURN_OFF
                            }
                        },
                        iconKey = GlassIconKey.Lock
                    )
                },
                onClick = {
                    if (hasCredential) showTimerDialog = true
                    else authAction = AuthAction.SET_OR_CHANGE_LOCK
                }
            )
            SecurityDivider()
            SecurityNavRow(
                title = "Auto-Lock Timing",
                subtitle = timeoutLabel,
                trailing = { ChevronIcon(Color(config.textSecondary)) },
                onClick = { showTimerDialog = true }
            )
            SecurityDivider()
            SecurityNavRow(
                title = "Fingerprint Unlock",
                subtitle = if (bioReady) "Hardware biometric only (no device PIN fallback)" else "No fingerprint enrolled on this device",
                trailing = {
                    YamrajSwitch(
                        checked = fpEnabled && bioReady,
                        enabled = bioReady,
                        onCheckedChange = { on ->
                            ctrl.haptic(HapticKind.TICK)
                            VaultCrypto.setFingerprintEnabled(context, on)
                            refreshState()
                        },
                        iconKey = GlassIconKey.Biometric
                    )
                },
                onClick = null
            )
            SecurityDivider()
            SecurityNavRow(
                title = "Unlock Animation",
                subtitle = "Android-to-iOS morph glow when unlocking app",
                trailing = {
                    YamrajSwitch(
                        checked = unlockAnimOn,
                        onCheckedChange = { on ->
                            ctrl.haptic(HapticKind.TICK)
                            unlockAnimOn = on
                            LaunchPrefs.setUnlockAnimationEnabled(context, on)
                        },
                        iconKey = GlassIconKey.Biometric
                    )
                },
                onClick = null
            )
            SecurityDivider()
            SecurityNavRow(
                title = if (hasCredential) "Change Lock Type" else "Set Lock Type",
                subtitle = "PIN, Pattern, or Password",
                trailing = { ChevronIcon(Color(config.textSecondary)) },
                onClick = { authAction = AuthAction.SET_OR_CHANGE_LOCK }
            )
            if (hasCredential) {
                SecurityDivider()
                SecurityNavRow(
                    title = "Turn Off App Lock",
                    subtitle = "Verify credential to remove app lock",
                    titleColor = Color(config.dangerColor),
                    trailing = { ChevronIcon(Color(config.dangerColor).copy(alpha = 0.7f)) },
                    onClick = { authAction = AuthAction.VERIFY_TURN_OFF }
                )
            }
        }

        // GROUP 2: PROTECTED AREAS (Hybrid Search + Manual Target)
        SecurityGroupCard(title = "Protected Areas") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(config.bgColor).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else config.glass.cardOpacity.coerceIn(0.05f, 1f)))
                    .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchIcon(Color(config.textSecondary))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            "Search screens or features",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary).copy(alpha = 0.75f)
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color(config.textPrimary), fontSize = 14.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Text(
                        "Clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.clickable { searchQuery = "" }
                    )
                }
            }

            filteredAreas.forEach { area ->
                SecurityDivider()
                SecurityNavRow(
                    title = area.title,
                    subtitle = area.subtitle,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        if (area.isManual) {
                            androidx.compose.material3.Icon(
                                imageVector = com.yamraj.real.core.design.YamrajIcons.Close,
                                contentDescription = "Remove",
                                tint = Color(config.textSecondary),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        ctrl.haptic(HapticKind.TICK)
                                        SecurityRegistry.removeManualTarget(context, area.id)
                                    }
                                    .padding(8.dp)
                                    .size(18.dp)
                            )
                        }
                        YamrajSwitch(
                            checked = area.locked,
                            onCheckedChange = { on ->
                                ctrl.haptic(HapticKind.TICK)
                                SecurityRegistry.setAreaLocked(context, area.id, on)
                            },
                            iconKey = GlassIconKey.Lock
                        )
                    }
                    },
                    onClick = null
                )
            }

            SecurityDivider()
            SecurityNavRow(
                title = "Add Manual Target",
                subtitle = "Protect any screen or feature by name",
                titleColor = accent,
                trailing = { ChevronIcon(accent.copy(alpha = 0.8f)) },
                onClick = { showAddTargetDialog = true }
            )
        }

        // GROUP 3: ENCRYPTION & CREDENTIALS
        SecurityGroupCard(title = "Encryption & Credentials") {
            SecurityNavRow(
                title = "Encryption Status",
                subtitle = "PBKDF2-HMAC-SHA256 • 210k rounds",
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(config.bgColor).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else config.glass.cardOpacity.coerceIn(0.05f, 1f)))
                            .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "AES-256-GCM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(config.textSecondary),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                onClick = null
            )
            SecurityDivider()
            SecurityNavRow(
                title = "Allow Screenshots",
                subtitle = if (allowScreenshots) "Screenshots permitted across the app" else "Screen capture blocked (FLAG_SECURE)",
                trailing = {
                    YamrajSwitch(
                        checked = allowScreenshots,
                        onCheckedChange = { allow ->
                            ctrl.haptic(HapticKind.TICK)
                            SecurityRegistry.setAllowScreenshots(context, allow)
                        },
                        iconKey = GlassIconKey.MediaCapture
                    )
                },
                onClick = null
            )
            SecurityDivider()
            SecurityNavRow(
                title = "Key & Backup Management",
                subtitle = "Encrypted backup and keystore controls",
                trailing = { ChevronIcon(Color(config.textSecondary)) },
                onClick = { showKeyMgmtDialog = true }
            )
        }
    }

    // Auth Modal (Set/Change Lock Type OR Verify Turn Off)
    if (authAction != AuthAction.NONE) {
        val isSetup = authAction == AuthAction.SET_OR_CHANGE_LOCK
        VaultPinDialog(
            isSetup = isSetup,
            titleOverride = if (isSetup) "Change Lock Type" else "Verify to Turn Off App Lock",
            onDismiss = { authAction = AuthAction.NONE },
            onAuthenticated = {
                if (authAction == AuthAction.SET_OR_CHANGE_LOCK) {
                    VaultCrypto.setAppLockEnabled(context, true)
                    ctrl.notifyToast("Lock updated")
                } else if (authAction == AuthAction.VERIFY_TURN_OFF) {
                    VaultCrypto.removeAppLockCredential(context)
                    ctrl.notifyToast("App Lock turned off")
                }
                authAction = AuthAction.NONE
                refreshState()
            }
        )
    }

    // Auto-Lock Timer Dialog
    if (showTimerDialog) {
        Dialog(onDismissRequest = { showTimerDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true, alphaFloor = 0f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Auto-Lock Timing", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                val options = listOf(0L to "Immediately", 30_000L to "After 30 sec", 60_000L to "After 1 min", 300_000L to "After 5 min")
                options.forEach { (ms, label) ->
                    YamrajChip(label, timeoutMs == ms, {
                        AppSecuritySession.setAutoLockSeconds(context, ms / 1000L)
                        refreshState()
                        showTimerDialog = false
                    })
                }
            }
        }
    }

    // Add Manual Target Dialog
    if (showAddTargetDialog) {
        val catalogItems by SecurityRegistry.catalog.collectAsState()
        val activeIds = areas.map { it.id }.toSet()
        var showManualInput by remember { mutableStateOf(false) }
        var newTitle by remember { mutableStateOf("") }
        var newSub by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAddTargetDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true, alphaFloor = 0f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add Protected Area", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))

                if (!showManualInput) {
                    if (catalogItems.isEmpty()) {
                        Text(
                            "Pehle jis screen/feature ko lock karna hai use ek baar open karo — wo yahan automatically aa jayegi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            catalogItems.forEach { item ->
                                val alreadyAdded = item.id in activeIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(config.bgColor).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else (if (alreadyAdded) config.glass.cardOpacity * 0.7f else config.glass.cardOpacity).coerceIn(0.05f, 1f)))
                                        .border(
                                            BorderStroke(1.dp, if (alreadyAdded) accent.copy(alpha = 0.45f) else Color(config.borderColor)),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable(enabled = !alreadyAdded) {
                                            SecurityRegistry.addFromCatalog(context, item)
                                            showAddTargetDialog = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.bodyMedium, color = Color(config.textPrimary))
                                        Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary))
                                    }
                                    Text(
                                        if (alreadyAdded) "Added" else "+ Add",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (alreadyAdded) Color(config.textSecondary) else accent
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        YamrajPrimaryButton("Close", { showAddTargetDialog = false }, outlined = true, modifier = Modifier.weight(1f))
                        YamrajPrimaryButton("Manual", { showManualInput = true }, modifier = Modifier.weight(1f))
                    }
                } else {
                    BasicTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it.take(40) },
                        singleLine = true,
                        textStyle = TextStyle(color = Color(config.textPrimary), fontSize = 15.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(config.bgColor).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else config.glass.cardOpacity.coerceIn(0.05f, 1f)))
                            .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    )
                    Text("Description (optional)", style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary))
                    BasicTextField(
                        value = newSub,
                        onValueChange = { newSub = it.take(60) },
                        singleLine = true,
                        textStyle = TextStyle(color = Color(config.textPrimary), fontSize = 14.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(config.bgColor).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else config.glass.cardOpacity.coerceIn(0.05f, 1f)))
                            .border(BorderStroke(1.dp, Color(config.borderColor)), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        YamrajPrimaryButton("Back", { showManualInput = false }, outlined = true, modifier = Modifier.weight(1f))
                        YamrajPrimaryButton("Add", {
                            if (newTitle.isNotBlank()) {
                                SecurityRegistry.addManualTarget(context, newTitle, newSub)
                                showAddTargetDialog = false
                            }
                        }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    
    // Key & Backup Management Dialog
    if (showKeyMgmtDialog) {
        Dialog(
            onDismissRequest = { showKeyMgmtDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0f)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Key & Backup Management", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                Text(
                    "Hardware-backed AES-256-GCM Data Encryption Key. Resetting the key permanently invalidates previously encrypted Vault entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary)
                )
                if (onOpenKeyBackup != null) {
                    YamrajPrimaryButton("Open Encrypted Vault Backup", {
                        showKeyMgmtDialog = false
                        onOpenKeyBackup()
                    }, outlined = true, modifier = Modifier.fillMaxWidth())
                }
                YamrajPrimaryButton("Reset Encryption Key", {
                    showKeyMgmtDialog = false
                    showResetConfirm = true
                }, outlined = true, modifier = Modifier.fillMaxWidth())
                YamrajPrimaryButton("Close", { showKeyMgmtDialog = false }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (showResetConfirm) {
        Dialog(onDismissRequest = { showResetConfirm = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurface(config, shape = RoundedCornerShape(22.dp), elevated = true, alphaFloor = 0f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Confirm Key Reset", style = MaterialTheme.typography.titleMedium, color = Color(config.dangerColor))
                Text(
                    "This deletes the active Android Keystore key and wrapped DEK. Old encrypted Vault items cannot be decrypted afterward.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton("Cancel", { showResetConfirm = false }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton("Reset", {
                        VaultCrypto.resetKeyStoreKey(context)
                        VaultCrypto.setAppLockEnabled(context, false)
                        ctrl.sound(SoundEvent.VAULT_LOCK)
                        ctrl.notifyToast("Encryption key reset")
                        showResetConfirm = false
                        refreshState()
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SecurityGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalYamrajConfig.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = Color(config.textSecondary).copy(alpha = 0.85f),
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(start = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .yamrajSurface(config, shape = RoundedCornerShape(18.dp), elevated = false, alphaFloor = 0.82f)
        ) {
            content()
        }
    }
}

@Composable
private fun SecurityDivider() {
    val config = LocalYamrajConfig.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 0.6.dp,
        color = Color(config.borderColor).copy(alpha = 0.55f)
    )
}

@Composable
private fun SecurityNavRow(
    title: String,
    subtitle: String,
    titleColor: Color? = null,
    trailing: @Composable () -> Unit,
    onClick: (() -> Unit)?
) {
    val config = LocalYamrajConfig.current
    val baseMod = Modifier
        .fillMaxWidth()
        .let { if (onClick != null) it.clickable { onClick() } else it }
        .padding(horizontal = 14.dp, vertical = 12.dp)
    Row(
        modifier = baseMod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = titleColor ?: Color(config.textPrimary))
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary).copy(alpha = 0.85f))
            }
        }
        trailing()
    }
}

@Composable
private fun ChevronIcon(tint: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        drawLine(tint, Offset(w * 0.34f, h * 0.2f), Offset(w * 0.68f, h * 0.5f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.68f, h * 0.5f), Offset(w * 0.34f, h * 0.8f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    }
}

@Composable
private fun SearchIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val r = size.minDimension * 0.32f
        val c = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(tint, radius = r, center = c, style = Stroke(width = 2.2f))
        drawLine(tint, Offset(c.x + r * 0.72f, c.y + r * 0.72f), Offset(size.width * 0.9f, size.height * 0.9f), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
}

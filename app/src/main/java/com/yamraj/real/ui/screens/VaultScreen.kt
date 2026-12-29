package com.yamraj.real.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.os.PersistableBundle
import android.view.WindowManager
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.db.VaultInsertRow
import com.yamraj.real.core.db.VaultItemRecord
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.ImportResult
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.findActivity
import com.yamraj.real.core.hardware.findLifecycleOwner
import com.yamraj.real.core.security.BackupExportReport
import com.yamraj.real.core.security.CryptoResult
import com.yamraj.real.core.security.PasswordGenerator
import com.yamraj.real.core.security.VaultBackupManager
import com.yamraj.real.core.security.VaultCrypto
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val VAULT_CATEGORIES = listOf("Password", "API Key", "Recovery", "Card/ID", "Private Note")

private data class UnlockedVaultEntry(
    val record: VaultItemRecord,
    val title: String,
    val category: String,
    val secret: String
)

private val SECURE_ALERT_PROPS = DialogProperties(
    dismissOnBackPress = true,
    dismissOnClickOutside = true,
    securePolicy = SecureFlagPolicy.SecureOn
)

@Composable
fun VaultScreen(
    db: YamrajDb,
    onCountChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val mono = LocalYamrajMonoFamily.current
    val scope = rememberCoroutineScope()
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp
    val fabFg = Color(ColorMath.bestOnColor(config.accentColor))

    var unlocked by remember { mutableStateOf(VaultCrypto.isSessionUnlocked()) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var isSettingPin by remember { mutableStateOf(false) }
    var activeCancelSignal by remember { mutableStateOf<CancellationSignal?>(null) }

    // SAF picker suppression guard (prevents ON_STOP from auto-locking mid-export/import!)
    var suppressAutoLockUntilMs by remember { mutableLongStateOf(0L) }
    var clipboardClearJob by remember { mutableStateOf<Job?>(null) }

    var entries by remember { mutableStateOf<List<UnlockedVaultEntry>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var debouncedSearch by remember { mutableStateOf("") }
    val revealedIds = remember { mutableStateMapOf<Long, Boolean>() }

    var showEditor by remember { mutableStateOf(false) }
    var editEntry by remember { mutableStateOf<UnlockedVaultEntry?>(null) }
    var deleteCandidate by remember { mutableStateOf<UnlockedVaultEntry?>(null) }
    var keyInvalidatedBanner by remember { mutableStateOf(false) }
    var showKeyResetConfirm by remember { mutableStateOf(false) }

    var showExportPassDialog by remember { mutableStateOf(false) }
    var pendingExportWarning by remember { mutableStateOf<BackupExportReport?>(null) }
    var showImportPassDialog by remember { mutableStateOf(false) }
    var pendingImportRaw by remember { mutableStateOf("") }
    var mergeOnRestore by remember { mutableStateOf(true) }

    val bioStatus = remember { VaultCrypto.checkBiometricStatus(context) }

    fun lockVaultNow() {
        unlocked = false
        revealedIds.clear()
        entries = emptyList()
        VaultCrypto.lockSession()
        activeCancelSignal?.cancel()
        activeCancelSignal = null
    }

    val exportVaultFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        suppressAutoLockUntilMs = 0L
        val payload = VaultBackupManager.consumePendingEncryptedExport(context)
        if (uri == null || payload.isNullOrBlank()) {
            VaultBackupManager.clearPendingExport(context)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val res = withContext(Dispatchers.IO) { VaultBackupManager.writeBackupToUri(context, uri, payload) }
            when (res) {
                is ImportResult.Ok -> { ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Encrypted .ymvault saved") }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val importVaultFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        suppressAutoLockUntilMs = 0L
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { VaultBackupManager.readBackupFromUri(context, uri) }
            when (res) {
                is ImportResult.Ok -> {
                    pendingImportRaw = res.value
                    showImportPassDialog = true
                }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    // Debounced in-memory search (v4 rows have encrypted metadata in SQLite!)
    LaunchedEffect(search) {
        if (search.isNotEmpty()) delay(180L)
        debouncedSearch = search.trim()
    }

    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val lifecycle = context.findLifecycleOwner()?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (System.currentTimeMillis() > suppressAutoLockUntilMs) {
                    lockVaultNow()
                }
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            activeCancelSignal?.cancel()
            lifecycle?.removeObserver(observer)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Loads, decrypts, and transparently migrates legacy v1 plaintext-metadata rows -> v2 DEK envelopes.
     */
    suspend fun reloadAndMigrateVault() {
        val rawRows = withContext(Dispatchers.IO) { db.getAllVaultItems("") }
        val total = rawRows.size
        var invalidatedSeen = false
        val decoded = withContext(Dispatchers.Default) {
            val out = ArrayList<UnlockedVaultEntry>(rawRows.size)
            for (row in rawRows) {
                val res = VaultCrypto.decryptVaultEnvelope(row.title, row.category, row.ciphertextB64, row.ivB64)
                when (res) {
                    is CryptoResult.Ok -> {
                        val env = res.value
                        if (env.isLegacyV1 && VaultCrypto.isSessionUnlocked()) {
                            // Auto-migrate legacy v1 row -> v2 encrypted metadata envelope
                            val mig = VaultCrypto.encryptVaultEnvelope(env.title, env.category, env.secret)
                            if (mig is CryptoResult.Ok) {
                                withContext(Dispatchers.IO) {
                                    db.upsertVaultItem(row.id, YamrajDb.MASKED_VAULT_TITLE, YamrajDb.MASKED_VAULT_CATEGORY, mig.value.ciphertextB64, mig.value.ivB64)
                                }
                            }
                        }
                        out.add(UnlockedVaultEntry(row, env.title, env.category, env.secret))
                    }
                    is CryptoResult.Error -> {
                        if (res.keyInvalidated) invalidatedSeen = true
                        out.add(UnlockedVaultEntry(row, row.title, row.category, ""))
                    }
                }
            }
            out
        }
        if (invalidatedSeen) keyInvalidatedBanner = true
        entries = decoded
        onCountChanged(total)
    }

    LaunchedEffect(unlocked) {
        if (unlocked && VaultCrypto.isSessionUnlocked()) reloadAndMigrateVault()
    }

    fun triggerBiometric() {
        authError = null
        activeCancelSignal?.cancel()
        activeCancelSignal = VaultCrypto.authenticateWithBiometrics(
            context = context,
            title = "Unlock YAMRAJ Vault",
            subtitle = "Auth-bound AES-256-GCM DEK",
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
                        if (hw.keyInvalidated) keyInvalidatedBanner = true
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
                activeCancelSignal = null; authError = msg
                ctrl.haptic(HapticKind.WARNING); ctrl.sound(SoundEvent.WARNING)
            }
        )
    }

    /**
     * Copies sensitive value with EXTRA_IS_SENSITIVE flag AND auto-clears clipboard after 45s!
     */
    fun copySensitiveText(label: String, secret: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, secret)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        cm.setPrimaryClip(clip)
        ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
        ctrl.notifyToast("Copied (auto-clears in 45s)")

        clipboardClearJob?.cancel()
        clipboardClearJob = scope.launch {
            delay(45_000L)
            runCatching {
                val active = cm.primaryClip
                val curLabel = active?.description?.label?.toString()
                val curText = active?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                if (curLabel == label && curText == secret) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        cm.clearPrimaryClip()
                    } else {
                        cm.setPrimaryClip(ClipData.newPlainText("", ""))
                    }
                }
            }
        }
    }

    val visibleEntries = remember(entries, debouncedSearch) {
        if (debouncedSearch.isEmpty()) entries
        else entries.filter {
            it.title.contains(debouncedSearch, ignoreCase = true) ||
                it.category.contains(debouncedSearch, ignoreCase = true)
        }
    }

    if (!unlocked) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = dockClearance),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(84.dp).yamrajSurface(config, shape = CircleShape, elevated = true, accentHighlight = true), contentAlignment = Alignment.Center) {
                Icon(YamrajIcons.Shield, "Locked Vault", tint = Color(config.accentColor), modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("Encrypted Vault", style = MaterialTheme.typography.headlineMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(6.dp))
            Text("Dual-Wrapped DEK (AES-256-GCM) • FLAG_SECURE active\nAuto-locks on background • Encrypted metadata", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.clip(CircleShape).background(Color(config.surfaceElevated), CircleShape).border(BorderStroke(1.dp, Color(config.borderColor)), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(bioStatus.label, style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary))
            }
            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(authError ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.warningColor))
            }
            Spacer(Modifier.height(24.dp))
            if (bioStatus.canPrompt) {
                YamrajPrimaryButton("Unlock with Biometrics / Lock", { triggerBiometric() }, icon = YamrajIcons.Fingerprint, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            val hasPin = remember(showPinDialog) { VaultCrypto.hasVaultPin(context) }
            YamrajPrimaryButton(if (hasPin) "Unlock with Vault PIN" else "Set Backup Vault PIN", { isSettingPin = !hasPin; showPinDialog = true }, icon = YamrajIcons.Key, outlined = bioStatus.canPrompt, modifier = Modifier.fillMaxWidth())
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = dockClearance)
        ) {
            YamrajTopBar(
                title = "Vault",
                subtitle = "${entries.size} DEK-encrypted • FLAG_SECURE on",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).yamrajSurface(config, shape = CircleShape, elevated = true)
                                .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.VAULT_LOCK); lockVaultNow() },
                            contentAlignment = Alignment.Center
                        ) { Icon(YamrajIcons.Lock, "Lock Vault", tint = Color(config.textPrimary), modifier = Modifier.size(18.dp)) }
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(config.accentColor), CircleShape)
                                .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); editEntry = null; showEditor = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(YamrajIcons.Plus, "Add Secret", tint = fabFg, modifier = Modifier.size(19.dp)) }
                    }
                }
            )

            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YamrajChip("Export .ymvault", false, {
                    if (entries.isEmpty()) ctrl.notifyToast("Add at least 1 secret first")
                    else showExportPassDialog = true
                }, leadingIcon = YamrajIcons.Upload)
                YamrajChip("Restore .ymvault", false, {
                    suppressAutoLockUntilMs = System.currentTimeMillis() + 120_000L
                    importVaultFile.launch(arrayOf("*/*"))
                }, leadingIcon = YamrajIcons.Download)
            }
            Spacer(Modifier.height(6.dp))

            if (keyInvalidatedBanner) {
                YamrajSectionCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("Key mismatch detected", style = MaterialTheme.typography.titleSmall, color = Color(config.warningColor))
                    Text("Some entries could not decrypt. Reset only if you have a .ymvault backup.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    Spacer(Modifier.height(8.dp))
                    YamrajPrimaryButton("Reset Vault Key", { showKeyResetConfirm = true }, containerColor = Color(config.dangerColor))
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search decrypted titles...", color = Color(config.textMuted)) },
                leadingIcon = { Icon(YamrajIcons.Search, null, tint = Color(config.textSecondary), modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(config.buttonRadiusDp.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(config.accentColor),
                    unfocusedBorderColor = Color(config.borderColor),
                    focusedTextColor = Color(config.textPrimary),
                    unfocusedTextColor = Color(config.textPrimary),
                    focusedContainerColor = Color(config.surfaceColor),
                    unfocusedContainerColor = Color(config.surfaceColor)
                )
            )
            Spacer(Modifier.height(10.dp))

            if (visibleEntries.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(YamrajIcons.Unlock, null, tint = Color(config.textMuted), modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(if (entries.isEmpty()) "Vault is empty" else "No matching entries", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Text("Tap + to store AES-256 secrets or Restore .ymvault.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleEntries, key = { it.record.id }) { item ->
                        val isRevealed = revealedIds[item.record.id] == true
                        val unreadable = item.secret.isEmpty()
                        YamrajSectionCard(padding = 14.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (unreadable) "Unreadable (Key mismatch)" else item.category, style = MaterialTheme.typography.labelSmall, color = if (unreadable) Color(config.warningColor) else Color(config.accentColor))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(if (isRevealed) YamrajIcons.EyeOff else YamrajIcons.Eye, "Reveal", tint = if (isRevealed) Color(config.accentColor) else Color(config.textSecondary), modifier = Modifier.size(20.dp).clickable(enabled = !unreadable) {
                                        ctrl.haptic(HapticKind.TICK)
                                        if (isRevealed) revealedIds.remove(item.record.id) else revealedIds[item.record.id] = true
                                    })
                                    Icon(YamrajIcons.Copy, "Copy", tint = Color(config.textSecondary), modifier = Modifier.size(19.dp).clickable(enabled = !unreadable) {
                                        copySensitiveText(item.title, item.secret)
                                    })
                                    Icon(YamrajIcons.Edit, "Edit", tint = Color(config.textSecondary), modifier = Modifier.size(19.dp).clickable(enabled = !unreadable) {
                                        editEntry = item; showEditor = true
                                    })
                                    Icon(YamrajIcons.Trash, "Delete", tint = Color(config.textMuted), modifier = Modifier.size(19.dp).clickable { deleteCandidate = item })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(config.bgColor).copy(alpha = 0.72f)).padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = when {
                                        unreadable -> "Cannot decrypt with current key"
                                        isRevealed -> item.secret
                                        else -> "••••••••••••  (AES-256 DEK sealed)"
                                    },
                                    style = FontManager.tabular(MaterialTheme.typography.bodySmall, mono),
                                    color = if (isRevealed) Color(config.textPrimary) else Color(config.textMuted),
                                    maxLines = if (isRevealed) 6 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        VaultPinDialog(isSetup = isSettingPin, onDismiss = { showPinDialog = false }) {
            showPinDialog = false
            VaultCrypto.bindActiveDekToHardwareIfPossible(context)
            unlocked = true
            ctrl.haptic(HapticKind.SUCCESS)
            ctrl.sound(SoundEvent.VAULT_UNLOCK)
        }
    }

    if (showExportPassDialog) {
        PassphraseBackupDialog(
            title = "Encrypt .ymvault Backup",
            subtitle = "PBKDF2 210k rounds + AES-256-GCM. Remember this passphrase for S26 Ultra restore.",
            confirmMode = true,
            showMergeChoice = false,
            mergeOnRestore = true,
            onToggleMerge = {},
            onDismiss = { showExportPassDialog = false },
            onSubmit = { pass ->
                showExportPassDialog = false
                scope.launch {
                    val allItems = withContext(Dispatchers.IO) { db.getAllVaultItems("") }
                    val encRes = withContext(Dispatchers.Default) { VaultBackupManager.encryptBackupJson(allItems, pass) }
                    when (encRes) {
                        is ImportResult.Ok -> {
                            val report = encRes.value
                            if (report.failedTitles.isNotEmpty()) {
                                pendingExportWarning = report
                            } else {
                                VaultBackupManager.savePendingEncryptedExport(context, report.envelopeJson)
                                suppressAutoLockUntilMs = System.currentTimeMillis() + 120_000L
                                exportVaultFile.launch("yamraj_vault_backup.ymvault")
                            }
                        }
                        is ImportResult.Error -> ctrl.notifyToast(encRes.message)
                    }
                }
            }
        )
    }

    val warnReport = pendingExportWarning
    if (warnReport != null) {
        AlertDialog(
            onDismissRequest = { pendingExportWarning = null },
            properties = SECURE_ALERT_PROPS,
            containerColor = Color(config.surfaceElevated),
            title = { Text("Some entries skipped", color = Color(config.warningColor)) },
            text = {
                Text(
                    "Could not decrypt ${warnReport.failedTitles.size} item(s):\n${warnReport.failedTitles.take(6).joinToString("\n")}\n\nExport the ${warnReport.exportedCount} readable entries anyway?",
                    color = Color(config.textSecondary)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingExportWarning = null
                    VaultBackupManager.savePendingEncryptedExport(context, warnReport.envelopeJson)
                    suppressAutoLockUntilMs = System.currentTimeMillis() + 120_000L
                    exportVaultFile.launch("yamraj_vault_backup.ymvault")
                }) { Text("Export ${warnReport.exportedCount}", color = Color(config.accentColor)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingExportWarning = null }) { Text("Cancel", color = Color(config.textSecondary)) }
            }
        )
    }

    if (showImportPassDialog) {
        PassphraseBackupDialog(
            title = "Restore .ymvault Backup",
            subtitle = "Atomic restore: all entries encrypt first before touching existing Vault.",
            confirmMode = false,
            showMergeChoice = true,
            mergeOnRestore = mergeOnRestore,
            onToggleMerge = { mergeOnRestore = it },
            onDismiss = { showImportPassDialog = false; pendingImportRaw = "" },
            onSubmit = { pass ->
                val raw = pendingImportRaw
                showImportPassDialog = false; pendingImportRaw = ""
                scope.launch {
                    val decRes = withContext(Dispatchers.Default) { VaultBackupManager.decryptBackupJson(raw, pass) }
                    when (decRes) {
                        is ImportResult.Ok -> {
                            if (!VaultCrypto.isSessionUnlocked()) {
                                ctrl.notifyToast("Unlock Vault first before restoring into it")
                                return@launch
                            }
                            if (mergeOnRestore) {
                                // Smart Merge: skip exact (title, category, secret) dupes, append " (Restored)" on conflict!
                                val existingByKey = entries.associateBy { it.title to it.category }
                                val toInsert = ArrayList<VaultInsertRow>()
                                var skippedIdentical = 0
                                for (entry in decRes.value) {
                                    val match = existingByKey[entry.title to entry.category]
                                    if (match != null && match.secret == entry.secret) {
                                        skippedIdentical++
                                        continue
                                    }
                                    val finalTitle = if (match != null) "${entry.title.take(68)} (Restored)" else entry.title
                                    val enc = withContext(Dispatchers.Default) { VaultCrypto.encryptVaultEnvelope(finalTitle, entry.category, entry.secret) }
                                    if (enc is CryptoResult.Error) {
                                        ctrl.notifyToast("Merge aborted: ${enc.message}")
                                        return@launch
                                    }
                                    val payload = (enc as CryptoResult.Ok).value
                                    toInsert.add(VaultInsertRow(YamrajDb.MASKED_VAULT_TITLE, YamrajDb.MASKED_VAULT_CATEGORY, payload.ciphertextB64, payload.ivB64))
                                }
                                withContext(Dispatchers.IO) {
                                    toInsert.forEach { r -> db.upsertVaultItem(null, r.title, r.category, r.ciphertextB64, r.ivB64) }
                                }
                                revealedIds.clear()
                                unlocked = true
                                reloadAndMigrateVault()
                                ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                                ctrl.notifyToast("Merged ${toInsert.size} (${skippedIdentical} unchanged)")
                            } else {
                                // ATOMIC REPLACE-ALL (P0-05 Data-Loss Fix): encrypt ALL first, abort on ANY failure!
                                val prepared = ArrayList<VaultInsertRow>(decRes.value.size)
                                for (entry in decRes.value) {
                                    val enc = withContext(Dispatchers.Default) { VaultCrypto.encryptVaultEnvelope(entry.title, entry.category, entry.secret) }
                                    if (enc is CryptoResult.Error) {
                                        ctrl.haptic(HapticKind.WARNING)
                                        ctrl.notifyToast("Replace aborted (existing Vault untouched): ${enc.message}")
                                        return@launch
                                    }
                                    val payload = (enc as CryptoResult.Ok).value
                                    prepared.add(VaultInsertRow(YamrajDb.MASKED_VAULT_TITLE, YamrajDb.MASKED_VAULT_CATEGORY, payload.ciphertextB64, payload.ivB64))
                                }
                                withContext(Dispatchers.IO) { db.replaceAllVaultItemsTransactional(prepared) }
                                revealedIds.clear()
                                unlocked = true
                                reloadAndMigrateVault()
                                ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                                ctrl.notifyToast("Atomically replaced with ${prepared.size} entries")
                            }
                        }
                        is ImportResult.Error -> { ctrl.haptic(HapticKind.WARNING); ctrl.notifyToast(decRes.message) }
                    }
                }
            }
        )
    }

    if (showEditor) {
        VaultEditorDialog(editEntry, { showEditor = false }) { id, title, category, secret ->
            showEditor = false
            scope.launch {
                val enc = withContext(Dispatchers.Default) { VaultCrypto.encryptVaultEnvelope(title, category, secret) }
                when (enc) {
                    is CryptoResult.Ok -> {
                        withContext(Dispatchers.IO) {
                            db.upsertVaultItem(id, YamrajDb.MASKED_VAULT_TITLE, YamrajDb.MASKED_VAULT_CATEGORY, enc.value.ciphertextB64, enc.value.ivB64)
                        }
                        if (id != null) revealedIds.remove(id)
                        ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                        ctrl.notifyToast("Encrypted & sealed locally")
                        reloadAndMigrateVault()
                    }
                    is CryptoResult.Error -> { if (enc.keyInvalidated) keyInvalidatedBanner = true; ctrl.notifyToast(enc.message) }
                }
            }
        }
    }

    val pendingDel = deleteCandidate
    if (pendingDel != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            properties = SECURE_ALERT_PROPS,
            containerColor = Color(config.surfaceElevated),
            title = { Text("Delete secret?", color = Color(config.textPrimary)) },
            text = { Text("\"${pendingDel.title}\" will be wiped permanently.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = { deleteCandidate = null; scope.launch { withContext(Dispatchers.IO) { db.deleteVaultItem(pendingDel.record.id) }; revealedIds.remove(pendingDel.record.id); reloadAndMigrateVault() } }) {
                    Text("Delete", color = Color(config.dangerColor))
                }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }

    if (showKeyResetConfirm) {
        AlertDialog(
            onDismissRequest = { showKeyResetConfirm = false },
            properties = SECURE_ALERT_PROPS,
            containerColor = Color(config.surfaceElevated),
            title = { Text("Reset Vault Key?", color = Color(config.dangerColor)) },
            text = { Text("This clears unreadable old encrypted rows and creates a fresh dual-wrapped DEK.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = {
                    showKeyResetConfirm = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            db.wipeAllVaultItems()
                            VaultCrypto.resetKeyStoreKey(context)
                        }
                        revealedIds.clear(); entries = emptyList(); keyInvalidatedBanner = false
                        lockVaultNow()
                        onCountChanged(0)
                        ctrl.notifyToast("Vault reset complete")
                    }
                }) { Text("Reset", color = Color(config.dangerColor)) }
            },
            dismissButton = { TextButton(onClick = { showKeyResetConfirm = false }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }
}

@Composable
private fun PassphraseBackupDialog(
    title: String,
    subtitle: String,
    confirmMode: Boolean,
    showMergeChoice: Boolean,
    mergeOnRestore: Boolean,
    onToggleMerge: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val config = LocalYamrajConfig.current
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, securePolicy = SecureFlagPolicy.SecureOn)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0.96f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Passphrase (min 8 chars)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            if (confirmMode) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = confirm, onValueChange = { confirm = it }, label = { Text("Confirm Passphrase") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            }
            if (showMergeChoice) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajChip("Merge", mergeOnRestore, { onToggleMerge(true) })
                    YamrajChip("Replace All", !mergeOnRestore, { onToggleMerge(false) })
                }
            }
            if (!err.isNullOrBlank()) { Spacer(Modifier.height(6.dp)); Text(err ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.dangerColor)) }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(if (confirmMode) "Encrypt" else "Restore", {
                    if (confirmMode && pass.length < 8) { err = "Use at least 8 characters"; return@YamrajPrimaryButton }
                    if (confirmMode && pass != confirm) { err = "Passphrases do not match"; return@YamrajPrimaryButton }
                    if (!confirmMode && pass.isEmpty()) { err = "Enter passphrase"; return@YamrajPrimaryButton }
                    onSubmit(pass)
                }, modifier = Modifier.weight(1.2f))
            }
        }
    }
}

@Composable
private fun VaultPinDialog(isSetup: Boolean, onDismiss: () -> Unit, onAuthenticated: () -> Unit) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, securePolicy = SecureFlagPolicy.SecureOn)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0.96f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Text(if (isSetup) "Set Vault PIN (4–8 digits)" else "Enter Vault PIN", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it }, label = { Text("PIN") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            if (isSetup) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = confirmPin, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it }, label = { Text("Confirm PIN") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            }
            if (!msg.isNullOrBlank()) { Spacer(Modifier.height(8.dp)); Text(msg ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.dangerColor)) }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(if (isSetup) "Save & Open" else "Unlock", {
                    if (isSetup) {
                        if (pin.length < 4) { msg = "Enter at least 4 digits"; return@YamrajPrimaryButton }
                        if (pin != confirmPin) { msg = "PINs do not match"; return@YamrajPrimaryButton }
                        scope.launch { withContext(Dispatchers.Default) { VaultCrypto.setVaultPin(context, pin) }; onAuthenticated() }
                    } else {
                        val waitSec = VaultCrypto.remainingLockoutSeconds(context)
                        if (waitSec > 0) { msg = "Too many attempts. Try in ${waitSec}s."; return@YamrajPrimaryButton }
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) { VaultCrypto.verifyAndUnlockWithPin(context, pin) }
                            if (ok) onAuthenticated() else {
                                val nw = VaultCrypto.remainingLockoutSeconds(context)
                                msg = if (nw > 0) "Locked for ${nw}s" else "Incorrect PIN"
                            }
                        }
                    }
                }, modifier = Modifier.weight(1.2f))
            }
        }
    }
}

@Composable
private fun VaultEditorDialog(initialEntry: UnlockedVaultEntry?, onDismiss: () -> Unit, onSave: (Long?, String, String, String) -> Unit) {
    val config = LocalYamrajConfig.current
    var title by remember { mutableStateOf(initialEntry?.title ?: "") }
    var category by remember { mutableStateOf(initialEntry?.category ?: "Password") }
    var secret by remember { mutableStateOf(initialEntry?.secret ?: "") }
    var showGen by remember { mutableStateOf(false) }
    var genLen by remember { mutableIntStateOf(18) }
    var genUpper by remember { mutableStateOf(true) }
    var genDigits by remember { mutableStateOf(true) }
    var genSymbols by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, securePolicy = SecureFlagPolicy.SecureOn)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0.96f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (initialEntry == null) "New Encrypted Entry" else "Edit Entry", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                YamrajChip(if (showGen) "Hide Gen" else "Generate", showGen, { showGen = !showGen }, leadingIcon = YamrajIcons.Sparkle)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("Label (encrypted inside DEK)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = secret, onValueChange = { secret = it }, label = { Text("Secret value (AES-256 encrypted)") }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
            if (showGen) {
                Spacer(Modifier.height(10.dp))
                val bits = PasswordGenerator.entropyBits(genLen, genUpper, genDigits, genSymbols)
                YamrajSectionCard(padding = 12.dp) {
                    YamrajSlider(genLen.toFloat(), { genLen = it.roundToInt() }, valueRange = 8f..32f, label = "Length • ~$bits bits entropy", valueLabel = "$genLen")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YamrajChip("A-Z", genUpper, { genUpper = !genUpper })
                        YamrajChip("0-9", genDigits, { genDigits = !genDigits })
                        YamrajChip("!@#", genSymbols, { genSymbols = !genSymbols })
                    }
                    Spacer(Modifier.height(8.dp))
                    YamrajPrimaryButton("Roll SecureRandom Password", { secret = PasswordGenerator.generate(genLen, genUpper, genDigits, genSymbols) }, icon = YamrajIcons.Refresh, outlined = true, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VAULT_CATEGORIES.forEach { cat -> YamrajChip(cat, category == cat, { category = cat }) }
            }
            if (!error.isNullOrBlank()) { Spacer(Modifier.height(8.dp)); Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.dangerColor)) }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton("Encrypt & Save", {
                    if (title.isBlank()) { error = "Add a title label"; return@YamrajPrimaryButton }
                    if (secret.isBlank()) { error = "Secret cannot be empty"; return@YamrajPrimaryButton }
                    onSave(initialEntry?.record?.id, title, category, secret)
                }, icon = YamrajIcons.Lock, modifier = Modifier.weight(1.3f))
            }
        }
    }
}

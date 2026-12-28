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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.db.VaultItemRecord
import com.yamraj.real.core.db.YamrajDb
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val VAULT_CATEGORIES = listOf("Password", "API Key", "Recovery", "Card/ID", "Private Note")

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

    var unlocked by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var isSettingPin by remember { mutableStateOf(false) }
    var activeCancelSignal by remember { mutableStateOf<CancellationSignal?>(null) }

    var items by remember { mutableStateOf<List<VaultItemRecord>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    val revealedMap = remember { mutableStateMapOf<Long, String>() }
    var showEditor by remember { mutableStateOf(false) }
    var editItem by remember { mutableStateOf<VaultItemRecord?>(null) }
    var editPlaintext by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<VaultItemRecord?>(null) }
    var keyInvalidatedBanner by remember { mutableStateOf(false) }
    var showKeyResetConfirm by remember { mutableStateOf(false) }

    // .ymvault password-locked backup dialogs
    var showExportPassDialog by remember { mutableStateOf(false) }
    var pendingExportPayload by remember { mutableStateOf("") }
    var showImportPassDialog by remember { mutableStateOf(false) }
    var pendingImportRaw by remember { mutableStateOf("") }
    var mergeOnRestore by remember { mutableStateOf(true) }

    val bioStatus = remember { VaultCrypto.checkBiometricStatus(context) }

    val exportVaultFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val payload = pendingExportPayload
        pendingExportPayload = ""
        if (uri == null || payload.isBlank()) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { VaultBackupManager.writeBackupToUri(context, uri, payload) }
            when (res) {
                is ImportResult.Ok -> { ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS); ctrl.notifyToast("Encrypted .ymvault saved") }
                is ImportResult.Error -> ctrl.notifyToast(res.message)
            }
        }
    }

    val importVaultFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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

    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val lifecycle = context.findLifecycleOwner()?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                unlocked = false
                revealedMap.clear()
                activeCancelSignal?.cancel()
                activeCancelSignal = null
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            activeCancelSignal?.cancel()
            lifecycle?.removeObserver(observer)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    suspend fun reloadVault() {
        val loaded = withContext(Dispatchers.IO) { db.getAllVaultItems(search) }
        val total = withContext(Dispatchers.IO) { db.countVaultItems() }
        items = loaded
        onCountChanged(total)
    }

    LaunchedEffect(unlocked, search) {
        if (unlocked) reloadVault()
    }

    fun triggerBiometric() {
        authError = null
        activeCancelSignal?.cancel()
        activeCancelSignal = VaultCrypto.authenticateWithBiometrics(
            context = context,
            title = "Unlock YAMRAJ Vault",
            subtitle = "AES-256-GCM hardware-backed secrets",
            onSuccess = {
                activeCancelSignal = null; unlocked = true
                ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.VAULT_UNLOCK)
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

    fun copySensitiveText(label: String, secret: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, secret)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        cm.setPrimaryClip(clip)
        ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK)
        ctrl.notifyToast("Copied securely to clipboard")
    }

    if (!unlocked) {
        Column(
            modifier = modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 136.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(84.dp).yamrajSurface(config, shape = CircleShape, elevated = true, accentHighlight = true), contentAlignment = Alignment.Center) {
                Icon(YamrajIcons.Shield, "Locked Vault", tint = Color(config.accentColor), modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("Encrypted Vault", style = MaterialTheme.typography.headlineMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(6.dp))
            Text("AndroidKeyStore AES-256-GCM • FLAG_SECURE active\nAuto-locks on background • .ymvault S26 Ultra backup", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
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
        Column(modifier = modifier.fillMaxSize().imePadding().padding(bottom = 120.dp)) {
            YamrajTopBar(
                title = "Vault",
                subtitle = "${items.size} encrypted • FLAG_SECURE on",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).yamrajSurface(config, shape = CircleShape, elevated = true)
                                .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.VAULT_LOCK); unlocked = false; revealedMap.clear() },
                            contentAlignment = Alignment.Center
                        ) { Icon(YamrajIcons.Lock, "Lock Vault", tint = Color(config.textPrimary), modifier = Modifier.size(18.dp)) }
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(config.accentColor), CircleShape)
                                .clickable { ctrl.haptic(HapticKind.CLICK); ctrl.sound(SoundEvent.CLICK); editItem = null; editPlaintext = ""; showEditor = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(YamrajIcons.Plus, "Add Secret", tint = Color.White, modifier = Modifier.size(19.dp)) }
                    }
                }
            )

            // .ymvault Offline Encrypted Backup Strip
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YamrajChip("Export .ymvault", false, {
                    if (items.isEmpty()) ctrl.notifyToast("Add at least 1 secret first")
                    else showExportPassDialog = true
                }, leadingIcon = YamrajIcons.Upload)
                YamrajChip("Restore .ymvault", false, { importVaultFile.launch(arrayOf("*/*")) }, leadingIcon = YamrajIcons.Download)
            }
            Spacer(Modifier.height(6.dp))

            if (keyInvalidatedBanner) {
                YamrajSectionCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("KeyStore key mismatch detected", style = MaterialTheme.typography.titleSmall, color = Color(config.warningColor))
                    Text("Old entries cannot decrypt if the device lock key changed. Reset to start fresh.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    Spacer(Modifier.height(8.dp))
                    YamrajPrimaryButton("Reset Vault Key", { showKeyResetConfirm = true }, containerColor = Color(config.dangerColor))
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search vault titles...", color = Color(config.textMuted)) },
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

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(YamrajIcons.Unlock, null, tint = Color(config.textMuted), modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Vault is empty", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                        Text("Tap + to store AES-256 secrets or Restore .ymvault.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        val revealed = revealedMap[item.id]
                        YamrajSectionCard(padding = 14.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.category, style = MaterialTheme.typography.labelSmall, color = Color(config.accentColor))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(if (revealed != null) YamrajIcons.EyeOff else YamrajIcons.Eye, "Reveal", tint = if (revealed != null) Color(config.accentColor) else Color(config.textSecondary), modifier = Modifier.size(20.dp).clickable {
                                        ctrl.haptic(HapticKind.TICK)
                                        if (revealed != null) revealedMap.remove(item.id)
                                        else scope.launch {
                                            val res = withContext(Dispatchers.Default) { VaultCrypto.decrypt(item.ciphertextB64, item.ivB64) }
                                            when (res) {
                                                is CryptoResult.Ok -> revealedMap[item.id] = res.value
                                                is CryptoResult.Error -> { if (res.keyInvalidated) keyInvalidatedBanner = true; ctrl.notifyToast(res.message) }
                                            }
                                        }
                                    })
                                    Icon(YamrajIcons.Copy, "Copy", tint = Color(config.textSecondary), modifier = Modifier.size(19.dp).clickable {
                                        scope.launch {
                                            val plain = revealed ?: when (val res = withContext(Dispatchers.Default) { VaultCrypto.decrypt(item.ciphertextB64, item.ivB64) }) {
                                                is CryptoResult.Ok -> res.value
                                                is CryptoResult.Error -> { ctrl.notifyToast(res.message); return@launch }
                                            }
                                            copySensitiveText(item.title, plain)
                                        }
                                    })
                                    Icon(YamrajIcons.Edit, "Edit", tint = Color(config.textSecondary), modifier = Modifier.size(19.dp).clickable {
                                        scope.launch {
                                            val res = withContext(Dispatchers.Default) { VaultCrypto.decrypt(item.ciphertextB64, item.ivB64) }
                                            when (res) {
                                                is CryptoResult.Ok -> { editItem = item; editPlaintext = res.value; showEditor = true }
                                                is CryptoResult.Error -> ctrl.notifyToast(res.message)
                                            }
                                        }
                                    })
                                    Icon(YamrajIcons.Trash, "Delete", tint = Color(config.textMuted), modifier = Modifier.size(19.dp).clickable { deleteCandidate = item })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(config.bgColor).copy(alpha = 0.72f)).padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = revealed ?: "••••••••••••  (AES-256 encrypted)",
                                    style = FontManager.tabular(MaterialTheme.typography.bodySmall, mono),
                                    color = if (revealed != null) Color(config.textPrimary) else Color(config.textMuted),
                                    maxLines = if (revealed != null) 6 else 1,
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
            showPinDialog = false; unlocked = true
            ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.VAULT_UNLOCK)
        }
    }

    if (showExportPassDialog) {
        PassphraseBackupDialog(
            title = "Encrypt .ymvault Backup",
            subtitle = "PBKDF2 210k rounds + AES-256-GCM. Remember this passphrase to restore on S26 Ultra.",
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
                            pendingExportPayload = encRes.value.first
                            exportVaultFile.launch("yamraj_vault_backup.ymvault")
                        }
                        is ImportResult.Error -> ctrl.notifyToast(encRes.message)
                    }
                }
            }
        )
    }

    if (showImportPassDialog) {
        PassphraseBackupDialog(
            title = "Restore .ymvault Backup",
            subtitle = "Enter the passphrase used when creating this backup.",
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
                            val restoredCount = withContext(Dispatchers.IO) {
                                val existingTitles = if (mergeOnRestore) db.getAllVaultItems("").map { it.title }.toSet() else { db.wipeAllVaultItems(); emptySet() }
                                var added = 0
                                for (entry in decRes.value) {
                                    if (mergeOnRestore && entry.title in existingTitles) continue
                                    val enc = VaultCrypto.encrypt(entry.secret)
                                    if (enc is CryptoResult.Ok) {
                                        db.upsertVaultItem(null, entry.title, entry.category, enc.value.ciphertextB64, enc.value.ivB64)
                                        added++
                                    }
                                }
                                added
                            }
                            revealedMap.clear()
                            unlocked = true
                            reloadVault()
                            ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                            ctrl.notifyToast("Restored $restoredCount vault entr${if (restoredCount == 1) "y" else "ies"}")
                        }
                        is ImportResult.Error -> { ctrl.haptic(HapticKind.WARNING); ctrl.notifyToast(decRes.message) }
                    }
                }
            }
        )
    }

    if (showEditor) {
        VaultEditorDialog(editItem, editPlaintext, { showEditor = false }) { id, title, category, secret ->
            showEditor = false
            scope.launch {
                val enc = withContext(Dispatchers.Default) { VaultCrypto.encrypt(secret) }
                when (enc) {
                    is CryptoResult.Ok -> {
                        withContext(Dispatchers.IO) { db.upsertVaultItem(id, title, category, enc.value.ciphertextB64, enc.value.ivB64) }
                        if (id != null) revealedMap.remove(id)
                        ctrl.haptic(HapticKind.SUCCESS); ctrl.sound(SoundEvent.SUCCESS)
                        ctrl.notifyToast("Encrypted & stored locally")
                        reloadVault()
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
            containerColor = Color(config.surfaceElevated),
            title = { Text("Delete secret?", color = Color(config.textPrimary)) },
            text = { Text("\"${pendingDel.title}\" will be wiped permanently.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = { deleteCandidate = null; scope.launch { withContext(Dispatchers.IO) { db.deleteVaultItem(pendingDel.id) }; revealedMap.remove(pendingDel.id); reloadVault() } }) {
                    Text("Delete", color = Color(config.dangerColor))
                }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancel", color = Color(config.textSecondary)) } }
        )
    }

    if (showKeyResetConfirm) {
        AlertDialog(
            onDismissRequest = { showKeyResetConfirm = false },
            containerColor = Color(config.surfaceElevated),
            title = { Text("Reset Vault Key?", color = Color(config.dangerColor)) },
            text = { Text("This clears unreadable old encrypted rows and creates a fresh AES-256-GCM key.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = {
                    showKeyResetConfirm = false
                    scope.launch {
                        withContext(Dispatchers.IO) { db.wipeAllVaultItems(); VaultCrypto.resetKeyStoreKey() }
                        revealedMap.clear(); keyInvalidatedBanner = false; reloadVault()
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SecureDialogFlag()
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0.96f).padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it },
                label = { Text("Passphrase (min 8 chars)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary))
            )
            if (confirmMode) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary))
                )
            }
            if (showMergeChoice) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YamrajChip("Merge", mergeOnRestore, { onToggleMerge(true) })
                    YamrajChip("Replace All", !mergeOnRestore, { onToggleMerge(false) })
                }
            }
            if (!err.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(err ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.dangerColor))
            }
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

    Dialog(onDismissRequest = onDismiss) {
        SecureDialogFlag()
        Column(modifier = Modifier.fillMaxWidth().yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0.96f).padding(18.dp)) {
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
                            val ok = withContext(Dispatchers.Default) { VaultCrypto.verifyVaultPin(context, pin) }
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
private fun VaultEditorDialog(initialItem: VaultItemRecord?, initialSecret: String, onDismiss: () -> Unit, onSave: (Long?, String, String, String) -> Unit) {
    val config = LocalYamrajConfig.current
    var title by remember { mutableStateOf(initialItem?.title ?: "") }
    var category by remember { mutableStateOf(initialItem?.category ?: "Password") }
    var secret by remember { mutableStateOf(initialSecret) }
    var showGen by remember { mutableStateOf(false) }
    var genLen by remember { mutableIntStateOf(18) }
    var genUpper by remember { mutableStateOf(true) }
    var genDigits by remember { mutableStateOf(true) }
    var genSymbols by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SecureDialogFlag()
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp).imePadding().yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true, alphaFloor = 0.96f).padding(18.dp).verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (initialItem == null) "New Encrypted Entry" else "Edit Entry", style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                YamrajChip(if (showGen) "Hide Gen" else "Generate", showGen, { showGen = !showGen }, leadingIcon = YamrajIcons.Sparkle)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("Label (e.g., GitHub Recovery)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(config.accentColor), unfocusedBorderColor = Color(config.borderColor), focusedTextColor = Color(config.textPrimary), unfocusedTextColor = Color(config.textPrimary)))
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
                    onSave(initialItem?.id, title, category, secret)
                }, icon = YamrajIcons.Lock, modifier = Modifier.weight(1.3f))
            }
        }
    }
}

@Composable
private fun SecureDialogFlag() {
    val view = LocalView.current
    DisposableEffect(view) {
        (view.parent as? DialogWindowProvider)?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { }
    }
}

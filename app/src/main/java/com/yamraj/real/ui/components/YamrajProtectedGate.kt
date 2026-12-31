package com.yamraj.real.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.security.AppSecuritySession
import com.yamraj.real.core.security.SecurityRegistry
import com.yamraj.real.core.security.VaultCrypto

/**
 * Reusable Hybrid Lock Gate:
 * Wrap ANY screen, tab, or inner feature with YamrajProtectedGate(id, title, subtitle).
 * It auto-registers inside Settings -> Security & Privacy -> Protected Areas
 * and enforces the centralized App Lock credential live with zero rebuilds.
 */
internal object LockBackdropState {
    val activeCount = androidx.compose.runtime.mutableIntStateOf(0)
}

@Composable
fun YamrajProtectedGate(
    id: String,
    title: String,
    subtitle: String = "Protected area",
    defaultLocked: Boolean = false,
    onOpenSecuritySettings: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    // Load saved lock policy before the first frame, so restored screens never flash unlocked.
    remember(context, id, title, subtitle) {
        SecurityRegistry.ensureLoaded(context)
        SecurityRegistry.registerInCatalog(context, id, title, subtitle)
        true
    }
    LaunchedEffect(id) {
    }
    val areas by SecurityRegistry.areas.collectAsState()
    val cleanId = AppSecuritySession.normalize(id)
    val sessionEpoch by AppSecuritySession.sessionEpoch.collectAsState()
    val isLockedPolicy = areas.firstOrNull { it.id == cleanId }?.locked ?: defaultLocked
    val hasCredential = remember(isLockedPolicy) { VaultCrypto.hasVaultPin(context) }
    var unlocked by remember(cleanId, isLockedPolicy, sessionEpoch) { mutableStateOf(!isLockedPolicy || AppSecuritySession.isTargetUnlocked(cleanId)) }

    // Must stay below the line above: the expiry check runs before this target is re-entered.
    DisposableEffect(cleanId) {
        AppSecuritySession.onTargetEntered(cleanId)
        onDispose { AppSecuritySession.onTargetExited(cleanId) }
    }

    if (!isLockedPolicy || unlocked) {
        content()
    } else if (!hasCredential) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true)
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$title is Protected",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(config.textPrimary),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Set up a lock credential inside Settings → Security & Privacy to unlock this area.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary),
                    textAlign = TextAlign.Center
                )
                if (onOpenSecuritySettings != null) {
                    Spacer(Modifier.height(16.dp))
                    YamrajPrimaryButton(
                        text = "Open Security & Privacy",
                        onClick = onOpenSecuritySettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    } else {
        androidx.compose.runtime.DisposableEffect(Unit) {
            LockBackdropState.activeCount.intValue += 1
            onDispose { LockBackdropState.activeCount.intValue = (LockBackdropState.activeCount.intValue - 1).coerceAtLeast(0) }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(config.bgColor).copy(alpha = 0.98f)),
            contentAlignment = Alignment.Center
        ) {
            YamrajAuthModal(
                isSetup = false,
                titleOverride = "Unlock $title",
                showCancel = false,
                onAuthenticated = { AppSecuritySession.markTargetUnlocked(cleanId); unlocked = true }
            )
        }
    }
}

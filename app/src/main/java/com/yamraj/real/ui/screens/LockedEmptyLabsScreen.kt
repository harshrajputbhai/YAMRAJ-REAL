package com.yamraj.real.ui.screens

import android.os.CancellationSignal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.hardware.findLifecycleOwner
import com.yamraj.real.core.security.CryptoResult
import com.yamraj.real.core.security.VaultCrypto
import com.yamraj.real.ui.components.YamrajPrimaryButton

/**
 * Locked & 100% Blank Labs Tab:
 * - Requires biometric/device authentication (matching Vault security).
 * - Once unlocked, renders an intentionally EMPTY blank canvas (zero tools inside).
 * - All former Labs tools now live inside the unlocked Settings Hub.
 */
@Composable
fun LockedEmptyLabsScreen(
    lockEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current

    var unlocked by remember { mutableStateOf(!lockEnabled) }
    var authError by remember { mutableStateOf<String?>(null) }
    var cancelSignal by remember { mutableStateOf<CancellationSignal?>(null) }

    DisposableEffect(context, lockEnabled) {
        val lc = context.findLifecycleOwner()?.lifecycle
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && lockEnabled) {
                unlocked = false
                cancelSignal?.cancel()
                cancelSignal = null
            }
        }
        lc?.addObserver(obs)
        onDispose {
            cancelSignal?.cancel()
            lc?.removeObserver(obs)
        }
    }

    if (!unlocked) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 120.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .yamrajSurface(config, shape = CircleShape, elevated = true, accentHighlight = true),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = YamrajIcons.Lock,
                    contentDescription = "Locked Labs",
                    tint = Color(config.accentColor),
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Labs Locked",
                style = MaterialTheme.typography.headlineMedium,
                color = Color(config.textPrimary)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Authenticate to enter Labs.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(config.textSecondary),
                textAlign = TextAlign.Center
            )
            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = authError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.warningColor),
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(22.dp))
            YamrajPrimaryButton(
                text = "Unlock Labs",
                icon = YamrajIcons.Fingerprint,
                onClick = {
                    authError = null
                    cancelSignal?.cancel()
                    cancelSignal = VaultCrypto.authenticateWithBiometrics(
                        context = context,
                        title = "Unlock Labs",
                        subtitle = "Encrypted access gate",
                        onSuccess = {
                            cancelSignal = null
                            val res = VaultCrypto.unlockOrInitWithHardwareAuth(context)
                            if (res is CryptoResult.Ok || !VaultCrypto.hasHardwareWrappedDek(context)) {
                                unlocked = true
                                ctrl.haptic(HapticKind.SUCCESS)
                                ctrl.sound(SoundEvent.VAULT_UNLOCK)
                            } else if (res is CryptoResult.Error) {
                                authError = res.message
                                ctrl.haptic(HapticKind.WARNING)
                            }
                        },
                        onFallbackPin = {
                            cancelSignal = null
                            authError = "Open Settings → Vault to configure or verify your Vault PIN."
                        },
                        onError = { msg ->
                            cancelSignal = null
                            authError = msg
                            ctrl.haptic(HapticKind.WARNING)
                        }
                    )
                }
            )
        }
    } else {
        // Intentionally 100% BLANK empty canvas as requested.
        Box(modifier = modifier.fillMaxSize())
    }
}

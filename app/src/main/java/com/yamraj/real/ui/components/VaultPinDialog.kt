package com.yamraj.real.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VaultPinDialog(
    isSetup: Boolean,
    titleOverride: String? = null,
    onDismiss: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            securePolicy = SecureFlagPolicy.SecureOn
        )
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
            Text(
                text = titleOverride ?: if (isSetup) "Set Security PIN (4–8 digits)" else "Enter Security PIN",
                style = MaterialTheme.typography.titleLarge,
                color = Color(config.textPrimary)
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                label = { Text("PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(config.accentColor),
                    unfocusedBorderColor = Color(config.borderColor),
                    focusedTextColor = Color(config.textPrimary),
                    unfocusedTextColor = Color(config.textPrimary)
                )
            )
            if (isSetup) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(config.accentColor),
                        unfocusedBorderColor = Color(config.borderColor),
                        focusedTextColor = Color(config.textPrimary),
                        unfocusedTextColor = Color(config.textPrimary)
                    )
                )
            }
            if (!msg.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(msg ?: "", style = MaterialTheme.typography.bodySmall, color = Color(config.dangerColor))
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(if (isSetup) "Save & Open" else "Unlock", {
                    if (isSetup) {
                        if (pin.length < 4) { msg = "Enter at least 4 digits"; return@YamrajPrimaryButton }
                        if (pin != confirmPin) { msg = "PINs do not match"; return@YamrajPrimaryButton }
                        scope.launch {
                            withContext(Dispatchers.Default) { VaultCrypto.setVaultPin(context, pin) }
                            VaultCrypto.bindActiveDekToHardwareIfPossible(context)
                            onAuthenticated()
                        }
                    } else {
                        val waitSec = VaultCrypto.remainingLockoutSeconds(context)
                        if (waitSec > 0) { msg = "Too many attempts. Try in ${waitSec}s."; return@YamrajPrimaryButton }
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) { VaultCrypto.verifyAndUnlockWithPin(context, pin) }
                            if (ok) {
                                VaultCrypto.bindActiveDekToHardwareIfPossible(context)
                                onAuthenticated()
                            } else {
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

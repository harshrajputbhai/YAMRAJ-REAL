package com.yamraj.real.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

@Composable
fun VaultPinDialog(
    isSetup: Boolean,
    titleOverride: String? = null,
    onDismiss: () -> Unit,
    onAuthenticated: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            securePolicy = SecureFlagPolicy.SecureOn
        )
    ) {
        YamrajAuthModal(
            isSetup = isSetup,
            titleOverride = titleOverride,
            showCancel = true,
            onDismiss = onDismiss,
            onAuthenticated = onAuthenticated
        )
    }
}

package com.yamraj.real.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.security.SafeBootState

@Composable
fun SafeModeScreen(
    state: SafeBootState,
    safeFontFamily: FontFamily,
    onDisableShadersAndContinue: () -> Unit,
    onResetThemeAndContinue: () -> Unit,
    onContinueUnchanged: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Color(0x33F59E0B), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(YamrajIcons.Warning, "Safe Mode", tint = Color(0xFFF59E0B), modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Safe Mode Recovery", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "YAMRAJ REAL detected ${state.crashCount} consecutive crashes. Your Notes, Vault secrets and Saved Themes are untouched.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFCBD5E1)
        )

        if (state.lastCrashTrace.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF111815).copy(alpha = 0.72f))
                    .padding(14.dp)
            ) {
                Text("Last Crash (${state.lastCrashTime})", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF59E0B))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.lastCrashTrace.take(900),
                    style = FontManager.tabular(MaterialTheme.typography.labelSmall, safeFontFamily),
                    color = Color(0xFFE2E8F0)
                )
            }
            Spacer(Modifier.height(10.dp))

            SafeModeActionButton(
                label = "Copy Full Trace to Clipboard",
                bg = Color(0xFF1E293B),
                fg = Color(0xFF38BDF8),
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("yamraj_crash", state.lastCrashTrace))
                }
            )
        }

        Spacer(Modifier.height(22.dp))
        SafeModeActionButton("Disable Custom AGSL & Use Lite GPU", Color(0xFF22C55E), Color(0xFF041208), onDisableShadersAndContinue)
        Spacer(Modifier.height(10.dp))
        SafeModeActionButton("Reset Theme to Cyber Kernel OLED", Color(0xFF2563EB), Color.White, onResetThemeAndContinue)
        Spacer(Modifier.height(10.dp))
        SafeModeActionButton("Continue Without Changes", Color(0xFF1F2937), Color(0xFFE2E8F0), onContinueUnchanged)
    }
}

@Composable
private fun SafeModeActionButton(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

package com.yamraj.real.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView

private object SharedGeckoRuntime {
    @Volatile
    private var runtime: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime {
        return runtime ?: synchronized(this) {
            runtime ?: run {
                val settings = GeckoRuntimeSettings.Builder()
                    .javaScriptEnabled(true)
                    .consoleOutput(false)
                    .build()
                GeckoRuntime.create(context.applicationContext, settings).also {
                    runtime = it
                }
            }
        }
    }
}

@Composable
fun GeckoBrowserScreen(
    initialUrl: String = "https://intelx.io/",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var desktopMode by remember { mutableStateOf(false) }

    val session = remember {
        val ss = GeckoSessionSettings.Builder()
            .usePrivateMode(false)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .build()
        GeckoSession(ss).apply {
            open(SharedGeckoRuntime.get(context))
            loadUri(initialUrl)
        }
    }

    LaunchedEffect(initialUrl) {
        if (initialUrl.isNotBlank()) {
            urlInput = initialUrl
            session.loadUri(initialUrl)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            session.close()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .navigationBarsPadding()
    ) {
        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0D1117))
                    .border(1.dp, Color(0xFF30363D), RoundedCornerShape(10.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("←", color = Color(0xFFE6EDF3), fontSize = 16.sp)
            }

            BasicTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 13.sp),
                cursorBrush = SolidColor(Color(0xFF00E5FF)),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0D1117))
                    .border(1.dp, Color(0xFF30363D), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF00E5FF).copy(alpha = 0.16f))
                    .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(10.dp))
                    .clickable {
                        val target = urlInput.trim().let {
                            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                        }
                        session.loadUri(target)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("GO", color = Color(0xFF00E5FF), style = MaterialTheme.typography.labelMedium)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0D1117))
                    .border(1.dp, Color(0xFF30363D), RoundedCornerShape(10.dp))
                    .clickable {
                        desktopMode = !desktopMode
                        session.settings.userAgentMode = if (desktopMode) {
                            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                        } else {
                            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                        }
                        session.reload()
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(if (desktopMode) "PC" else "MOB", color = Color(0xFFE6EDF3), fontSize = 11.sp)
            }
        }

        // GeckoView Hardware-Accelerated Surface
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                GeckoView(ctx).apply {
                    setSession(session)
                }
            }
        )

        // Bottom quick controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("◀ Back", color = Color(0xFFE6EDF3), modifier = Modifier.clickable { session.goBack() })
            Text("⟳ Reload", color = Color(0xFF00E5FF), modifier = Modifier.clickable { session.reload() })
            Text("Next ▶", color = Color(0xFFE6EDF3), modifier = Modifier.clickable { session.goForward() })
        }
    }
}

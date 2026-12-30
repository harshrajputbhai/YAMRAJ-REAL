package com.yamraj.real.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.net.URLEncoder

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

private fun normalizeBrowserUrl(raw: String): String {
    val input = raw.trim()
    if (input.isEmpty()) return "https://www.google.com/"
    if (input.startsWith("http://") || input.startsWith("https://")) return input
    if (input.contains(".") && !input.contains(" ")) return "https://$input"
    val q = URLEncoder.encode(input, "UTF-8")
    return "https://www.google.com/search?q=$q"
}

@Composable
fun GeckoBrowserScreen(
    initialUrl: String = "https://www.google.com/",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var desktopMode by remember { mutableStateOf(false) }

    val session = remember {
        val ss = GeckoSessionSettings.Builder()
            .usePrivateMode(false)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .build()
        GeckoSession(ss).apply {
            open(SharedGeckoRuntime.get(context))
            loadUri(normalizeBrowserUrl(initialUrl))
        }
    }

    LaunchedEffect(initialUrl) {
        val target = normalizeBrowserUrl(initialUrl)
        urlInput = target
        session.loadUri(target)
    }

    DisposableEffect(Unit) {
        onDispose { session.close() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .navigationBarsPadding()
    ) {
        // Top Firefox GeckoView Bar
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    val target = normalizeBrowserUrl(urlInput)
                    urlInput = target
                    session.loadUri(target)
                }),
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
                        val target = normalizeBrowserUrl(urlInput)
                        urlInput = target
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

        // Hardware-Accelerated Firefox Engine Surface
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                GeckoView(ctx).apply {
                    setSession(session)
                }
            }
        )

        // Bottom Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .padding(horizontal = 18.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("◀ Back", color = Color(0xFFE6EDF3), fontSize = 13.sp, modifier = Modifier.clickable { session.goBack() })
            Text("FIREFOX GECKO", color = Color(0xFF00E5FF), fontSize = 10.sp)
            Text("⟳ Reload", color = Color(0xFFE6EDF3), fontSize = 13.sp, modifier = Modifier.clickable { session.reload() })
            Text("Next ▶", color = Color(0xFFE6EDF3), fontSize = 13.sp, modifier = Modifier.clickable { session.goForward() })
        }
    }
}

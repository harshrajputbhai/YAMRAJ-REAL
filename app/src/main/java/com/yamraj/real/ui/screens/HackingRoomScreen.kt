package com.yamraj.real.ui.screens

import android.annotation.SuppressLint
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.yamraj.real.core.design.ModulePresetIO
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

private enum class RoomTab(val label: String) {
    BROWSER("Browser"),
    ENCODER("Hash / Encode"),
    CONSOLE("Console & Notes")
}

private data class RoomBookmark(val title: String, val url: String)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HackingRoomScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bg = Color(0xFF0D1117)
    val surface = Color(0xFF161B22)
    val border = Color(0xFF30363D)
    val accent = Color(0xFF00E5FF)
    val green = Color(0xFF3FB950)
    val textPrimary = Color(0xFFE6EDF3)
    val textMuted = Color(0xFF8B949E)

    var activeTab by remember { mutableStateOf(RoomTab.BROWSER) }
    var currentUrl by remember { mutableStateOf("https://duckduckgo.com") }
    var urlInput by remember { mutableStateOf(currentUrl) }
    var customUserAgent by remember { mutableStateOf("") }
    var privateMode by remember { mutableStateOf(true) }
    var bookmarks by remember {
        mutableStateOf(
            listOf(
                RoomBookmark("DuckDuckGo", "https://duckduckgo.com"),
                RoomBookmark("OWASP Top 10", "https://owasp.org/www-project-top-ten/"),
                RoomBookmark("MDN Docs", "https://developer.mozilla.org")
            )
        )
    }

    var consoleText by remember { mutableStateOf("# Hacking Room Console\n# Add notes, command references, or import a JSON config.\n") }
    var encodeInput by remember { mutableStateOf("") }
    var encodeOutput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("Ready • Zero-hardcode JSON mode") }

    fun buildConfigJson(): JSONObject {
        val arr = JSONArray()
        bookmarks.forEach { b ->
            arr.put(JSONObject().apply {
                put("title", b.title)
                put("url", b.url)
            })
        }
        return JSONObject().apply {
            put("_module", "hacking_room_config")
            put("_schema", 1)
            put("defaultUrl", currentUrl)
            put("userAgent", customUserAgent)
            put("privateMode", privateMode)
            put("consoleNotes", consoleText)
            put("bookmarks", arr)
        }
    }

    fun applyConfigJson(obj: JSONObject) {
        currentUrl = obj.optString("defaultUrl", currentUrl)
        urlInput = currentUrl
        customUserAgent = obj.optString("userAgent", customUserAgent)
        privateMode = obj.optBoolean("privateMode", privateMode)
        consoleText = obj.optString("consoleNotes", consoleText)
        val arr = obj.optJSONArray("bookmarks")
        if (arr != null) {
            val loaded = mutableListOf<RoomBookmark>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val t = item.optString("title")
                val u = item.optString("url")
                if (t.isNotBlank() && u.isNotBlank()) loaded.add(RoomBookmark(t, u))
            }
            if (loaded.isNotEmpty()) bookmarks = loaded
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.writeJson(context, uri, buildConfigJson())
                .onSuccess { statusMsg = "Exported hacking_room_config.json" }
                .onFailure { statusMsg = "Export failed: ${it.message}" }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ModulePresetIO.readJson(context, uri)
                .onSuccess { obj ->
                    applyConfigJson(obj)
                    statusMsg = "Imported hacking_room_config.json"
                }
                .onFailure { statusMsg = "Import failed: ${it.message}" }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .padding(12.dp)
    ) {
        // Header with visible Back button + JSON Import/Export
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(surface, RoundedCornerShape(12.dp))
                    .border(1.dp, border, RoundedCornerShape(12.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Hacking Room",
                    color = textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    statusMsg,
                    color = green,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            TextButton(onClick = { exportLauncher.launch("hacking_room_config.json") }) {
                Text("Export", color = accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            TextButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) {
                Text("Import", color = accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Tab switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoomTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (selected) accent.copy(alpha = 0.16f) else surface,
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (selected) accent else border,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { activeTab = tab }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        tab.label,
                        color = if (selected) accent else textMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            RoomTab.BROWSER -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        label = { Text("URL", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                    )
                    Button(onClick = {
                        currentUrl = if (urlInput.startsWith("http")) urlInput else "https://$urlInput"
                    }) {
                        Text("Go", fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bookmarks.forEach { b ->
                        Box(
                            modifier = Modifier
                                .background(surface, RoundedCornerShape(8.dp))
                                .border(1.dp, border, RoundedCornerShape(8.dp))
                                .clickable {
                                    urlInput = b.url
                                    currentUrl = b.url
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(b.title, color = textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(1.dp, border, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewClient = WebViewClient()
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = !privateMode
                                settings.cacheMode = if (privateMode) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
                                if (customUserAgent.isNotBlank()) {
                                    settings.userAgentString = customUserAgent
                                }
                                CookieManager.getInstance().setAcceptCookie(!privateMode)
                                loadUrl(currentUrl)
                            }
                        },
                        update = { wv ->
                            if (wv.url != currentUrl) {
                                wv.loadUrl(currentUrl)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            RoomTab.ENCODER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = encodeInput,
                        onValueChange = { encodeInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Input text", fontFamily = FontFamily.Monospace) },
                        minLines = 3
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(modifier = Modifier.weight(1f), onClick = {
                            encodeOutput = Base64.encodeToString(encodeInput.toByteArray(), Base64.NO_WRAP)
                        }) { Text("B64 Enc", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                        Button(modifier = Modifier.weight(1f), onClick = {
                            encodeOutput = runCatching { String(Base64.decode(encodeInput, Base64.DEFAULT)) }
                                .getOrElse { "Invalid Base64" }
                        }) { Text("B64 Dec", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                        Button(modifier = Modifier.weight(1f), onClick = {
                            encodeOutput = hashString(encodeInput, "SHA-256")
                        }) { Text("SHA-256", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(modifier = Modifier.weight(1f), onClick = {
                            encodeOutput = URLEncoder.encode(encodeInput, "UTF-8")
                        }) { Text("URL Enc", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                        Button(modifier = Modifier.weight(1f), onClick = {
                            encodeOutput = runCatching { URLDecoder.decode(encodeInput, "UTF-8") }
                                .getOrElse { "Invalid URL" }
                        }) { Text("URL Dec", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                        Button(modifier = Modifier.weight(1f), onClick = {
                            encodeOutput = hashString(encodeInput, "MD5")
                        }) { Text("MD5", fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                    }
                    OutlinedTextField(
                        value = encodeOutput,
                        onValueChange = { encodeOutput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Output", fontFamily = FontFamily.Monospace) },
                        minLines = 3
                    )
                }
            }

            RoomTab.CONSOLE -> {
                OutlinedTextField(
                    value = consoleText,
                    onValueChange = { consoleText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    label = { Text("Terminal Notes & Snippets", fontFamily = FontFamily.Monospace) }
                )
            }
        }
    }
}

private fun hashString(input: String, algo: String): String {
    val bytes = MessageDigest.getInstance(algo).digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

package com.yamraj.real.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OsintRoomScreen(
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(OsintRoomEngine.loadConfig(context)) }
    var activeTab by remember { mutableStateOf("intel") } // intel | web | vault | config | cases
    var query by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var detectedType by remember { mutableStateOf("IDLE") }
    var results by remember { mutableStateOf<List<ConnectorResult>>(emptyList()) }
    var summary by remember { mutableStateOf("") }
    var configDraft by remember(config) { mutableStateOf(config.toJson()) }
    var lastCaseId by remember { mutableStateOf("READY") }
    var caseList by remember { mutableStateOf(OsintRoomEngine.listCaseSummaries(context)) }

    val accent = Color(0xFF00E5FF)
    val bg = Color(0xFF0D1117)
    val card = Color(0xFF161B22)
    val border = Color(0xFF30363D)
    val okGreen = Color(0xFF3FB950)
    val errRed = Color(0xFFF85149)

    val triggerScan: () -> Unit = {
        val q = query.trim()
        if (q.isNotEmpty() && !isRunning) {
            isRunning = true
            detectedType = OsintRoomEngine.detectSelectorType(q, config).uppercase()
            scope.launch {
                val (t, res) = OsintRoomEngine.runQuery(context, q, config)
                detectedType = t.uppercase()
                results = res
                summary = OsintRoomEngine.synthesizeSummary(q, t, res)
                isRunning = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(card)
                    .border(1.dp, border, RoundedCornerShape(10.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("‹", color = Color(0xFFE6EDF3), fontSize = 18.sp)
            }
            Text(config.title, color = Color(0xFFE6EDF3), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent, RoundedCornerShape(10.dp))
                    .clickable { activeTab = if (activeTab == "vault") "intel" else "vault" }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(if (activeTab == "vault") "INTEL" else "VAULT", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Google-Style Single Search Bar + SCAN TARGET Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = query,
                onValueChange = {
                    query = it
                    detectedType = if (it.isBlank()) "IDLE" else OsintRoomEngine.detectSelectorType(it, config).uppercase()
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { triggerScan() }),
                textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 14.sp),
                cursorBrush = SolidColor(accent),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("target domain, IP, email, username...", color = Color(0xFF6E7681), fontSize = 13.sp)
                    inner()
                },
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(card)
                    .border(1.dp, border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent)
                    .clickable(enabled = !isRunning && query.isNotBlank()) { triggerScan() }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Text(
                    if (isRunning) "SCAN..." else "SCAN TARGET",
                    color = bg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Auto-Detect Pill + Mode Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("AUTO-DETECT: $detectedType", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            listOf("intel" to "HUD", "web" to "Web Fallback", "config" to "JSON", "cases" to "Cases").forEach { (id, label) ->
                val sel = activeTab == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) accent.copy(alpha = 0.2f) else card)
                        .border(1.dp, if (sel) accent else border, RoundedCornerShape(8.dp))
                        .clickable { activeTab = id }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(label, color = if (sel) accent else Color(0xFFE6EDF3), fontSize = 11.sp)
                }
            }
        }

        // Main Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
            .padding(bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                "intel" -> {
                    // AI Summary Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(card)
                            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("AI Summary", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (summary.isNotBlank()) summary
                                else "Type any domain, IP, email, URL, or username above and tap SCAN TARGET. All matching free JSON connectors run in parallel.",
                                color = Color(0xFFE6EDF3),
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }

                    // Entity Graph Card
                    val (nodes, edges) = remember(query, results) {
                        OsintRoomEngine.buildGraph(query.ifBlank { "target" }, results)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(card)
                            .border(1.dp, border, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text("ENTITY GRAPH", color = Color(0xFFE6EDF3), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val pos = mutableMapOf<String, Offset>()
                                val seed = nodes.firstOrNull()
                                if (seed != null) pos[seed.id] = Offset(cx, cy)

                                val outer = nodes.drop(1)
                                val radius = minOf(size.width, size.height) * 0.37f
                                outer.forEachIndexed { i, n ->
                                    val angle = (2.0 * Math.PI * i) / maxOf(1, outer.size)
                                    pos[n.id] = Offset(
                                        (cx + radius * cos(angle)).toFloat(),
                                        (cy + radius * sin(angle)).toFloat()
                                    )
                                }

                                edges.forEach { e ->
                                    val p1 = pos[e.fromId]
                                    val p2 = pos[e.toId]
                                    if (p1 != null && p2 != null) {
                                        drawLine(accent.copy(alpha = 0.35f), p1, p2, strokeWidth = 2.5f)
                                    }
                                }
                                nodes.forEach { n ->
                                    val p = pos[n.id] ?: return@forEach
                                    val col = when (n.kind) {
                                        "seed" -> accent
                                        "connector" -> Color(0xFF58A6FF)
                                        else -> okGreen
                                    }
                                    drawCircle(col.copy(alpha = 0.25f), radius = if (n.kind == "seed") 24f else 14f, center = p)
                                    drawCircle(col, radius = if (n.kind == "seed") 12f else 7f, center = p)
                                }
                            }
                        }
                    }

                    // Connector Status Pills
                    if (results.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            results.forEach { r ->
                                val isOk = r.error == null
                                val dotColor = if (isOk) okGreen else errRed
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(card)
                                        .border(1.dp, dotColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        "● ${r.connectorName}: ${if (isOk) "${r.extractedValues.size} FOUND" else "ERR"}",
                                        color = dotColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Action Bar: Web Fallback (Firefox) + Export Case
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(card)
                                .border(1.dp, border, RoundedCornerShape(10.dp))
                                .clickable { activeTab = "web" }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Web Fallback", color = Color(0xFFE6EDF3), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(card)
                                .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable {
                                    if (query.isNotBlank()) {
                                        val saved = OsintRoomEngine.saveCase(context, query, detectedType, summary, results)
                                        lastCaseId = saved.id
                                        caseList = OsintRoomEngine.listCaseSummaries(context)
                                        Toast.makeText(context, "Case saved: osint_case_${saved.id}.json", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Export Case (.json)", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        "CASE ID: OSINT-$lastCaseId",
                        color = Color(0xFF6E7681),
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    // Detailed Results
                    results.forEach { r ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${r.connectorName} (HTTP ${r.statusCode})", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    r.error ?: r.extractedValues.joinToString("\n").ifBlank { r.rawSnippet.take(300) },
                                    color = if (r.error != null) errRed else Color(0xFF8B949E),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                "web" -> {
                    Text("Opens pre-filled inside Firefox GeckoView engine:", color = Color(0xFF8B949E), fontSize = 12.sp)
                    config.webFallbacks.forEach { wf ->
                        val url = OsintRoomEngine.buildUrl(wf.urlTemplate, query.ifBlank { "example.com" })
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, border, RoundedCornerShape(12.dp))
                                .clickable { onOpenBrowser(url) }
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(wf.name, color = Color(0xFFE6EDF3), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(url, color = accent, fontSize = 11.sp)
                            }
                        }
                    }
                }

                "vault" -> {
                    var showAddApi by remember { mutableStateOf(false) }
                    var customSlot by remember { mutableStateOf("") }
                    var customKey by remember { mutableStateOf("") }
                    var customUrl by remember { mutableStateOf("") }
                    var customType by remember { mutableStateOf("domain") }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent, RoundedCornerShape(10.dp))
                            .clickable { showAddApi = !showAddApi }
                            .padding(12.dp)
                    ) {
                        Text(
                            if (showAddApi) "Close Custom API Form" else "+ Add Custom API Box",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (showAddApi) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, accent, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Custom API Connector", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                BasicTextField(
                                    value = customSlot,
                                    onValueChange = { customSlot = it.trim() },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 12.sp),
                                    cursorBrush = SolidColor(accent),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg).border(1.dp, border, RoundedCornerShape(8.dp)).padding(10.dp),
                                    decorationBox = { innerField -> if (customSlot.isEmpty()) Text("Slot ID (e.g. hunter_io)", color = Color(0xFF8B949E), fontSize = 12.sp); innerField() }
                                )
                                BasicTextField(
                                    value = customKey,
                                    onValueChange = { customKey = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 12.sp),
                                    cursorBrush = SolidColor(accent),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg).border(1.dp, border, RoundedCornerShape(8.dp)).padding(10.dp),
                                    decorationBox = { innerField -> if (customKey.isEmpty()) Text("Paste API Key", color = Color(0xFF8B949E), fontSize = 12.sp); innerField() }
                                )
                                BasicTextField(
                                    value = customType,
                                    onValueChange = { customType = it.trim().lowercase() },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 12.sp),
                                    cursorBrush = SolidColor(accent),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg).border(1.dp, border, RoundedCornerShape(8.dp)).padding(10.dp),
                                    decorationBox = { innerField -> if (customType.isEmpty()) Text("Target type: domain, email, username, phone, upi", color = Color(0xFF8B949E), fontSize = 12.sp); innerField() }
                                )
                                BasicTextField(
                                    value = customUrl,
                                    onValueChange = { customUrl = it.trim() },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 12.sp),
                                    cursorBrush = SolidColor(accent),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg).border(1.dp, border, RoundedCornerShape(8.dp)).padding(10.dp),
                                    decorationBox = { innerField -> if (customUrl.isEmpty()) Text("Optional URL: https://api.site.com?q={query}&key={apiKey}", color = Color(0xFF8B949E), fontSize = 11.sp); innerField() }
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.2f))
                                        .border(1.dp, accent, RoundedCornerShape(8.dp))
                                        .clickable {
                                            val sId = customSlot.trim()
                                            if (sId.isEmpty()) {
                                                Toast.makeText(context, "Enter Slot ID", Toast.LENGTH_SHORT).show()
                                            } else {
                                                OsintRoomEngine.saveApiKey(context, sId, customKey)
                                                if (customUrl.isNotBlank()) {
                                                    try {
                                                        val root = org.json.JSONObject(configDraft)
                                                        val arr = root.optJSONArray("connectors") ?: org.json.JSONArray()
                                                        val nc = org.json.JSONObject().apply {
                                                            put("id", "custom_" + sId.lowercase().replace(Regex("[^a-z0-9_]"), "_"))
                                                            put("name", "$sId (Custom API)")
                                                            put("matchTypes", org.json.JSONArray().put(if (customType.isBlank()) "domain" else customType))
                                                            put("urlTemplate", customUrl)
                                                            put("method", "GET")
                                                            put("authKeySlot", sId)
                                                            put("extractPaths", org.json.JSONArray())
                                                        }
                                                        arr.put(nc)
                                                        root.put("connectors", arr)
                                                        val updated = root.toString(2)
                                                        configDraft = updated
                                                        OsintRoomEngine.saveConfig(context, updated)
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "Key saved, JSON update failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                Toast.makeText(context, "Saved $sId! Re-open room to refresh.", Toast.LENGTH_SHORT).show()
                                                showAddApi = false
                                                customSlot = ""
                                                customKey = ""
                                                customUrl = ""
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text("SAVE CUSTOM API", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    val slots = remember(config) { config.connectors.map { it.authKeySlot }.filter { it.isNotBlank() }.distinct() }
                    slots.forEach { slot ->
                        var valInput by remember(slot) { mutableStateOf(OsintRoomEngine.getApiKey(context, slot)) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(slot, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                BasicTextField(
                                    value = valInput,
                                    onValueChange = { valInput = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 13.sp),
                                    cursorBrush = SolidColor(accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .border(1.dp, border, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.16f))
                                        .border(1.dp, accent, RoundedCornerShape(8.dp))
                                        .clickable {
                                            OsintRoomEngine.saveApiKey(context, slot, valInput)
                                            Toast.makeText(context, "Saved $slot", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("SAVE KEY", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                "config" -> {
                    Text("Hot-reload JSON config (add unlimited sites/APIs):", color = Color(0xFF8B949E), fontSize = 12.sp)
                    BasicTextField(
                        value = configDraft,
                        onValueChange = { configDraft = it },
                        textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 11.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(card)
                            .border(1.dp, border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent, RoundedCornerShape(10.dp))
                            .clickable {
                                OsintRoomEngine.saveConfig(context, configDraft)
                                    .onSuccess {
                                        config = it
                                        Toast.makeText(context, "JSON applied!", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure {
                                        Toast.makeText(context, "Invalid JSON: ${it.message}", Toast.LENGTH_LONG).show()
                                    }
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text("APPLY JSON CONFIG", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                "cases" -> {
                    if (caseList.isEmpty()) {
                        Text("No sealed cases yet.", color = Color(0xFF8B949E), fontSize = 13.sp)
                    }
                    caseList.forEach { line ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(line, color = Color(0xFFE6EDF3), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

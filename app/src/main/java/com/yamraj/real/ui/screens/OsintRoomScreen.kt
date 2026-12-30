package com.yamraj.real.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
    var activeTab by remember { mutableStateOf("intel") } // intel | graph | web | config | vault | cases
    var query by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var detectedType by remember { mutableStateOf("idle") }
    var results by remember { mutableStateOf<List<ConnectorResult>>(emptyList()) }
    var summary by remember { mutableStateOf("") }
    var configDraft by remember(config) { mutableStateOf(config.toJson()) }
    var statusMsg by remember { mutableStateOf("") }
    var caseList by remember { mutableStateOf(OsintRoomEngine.listCaseSummaries(context)) }

    val accent = Color(0xFF00E5FF)
    val bg = Color(0xFF0D1117)
    val card = Color(0xFF161B22)
    val border = Color(0xFF30363D)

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
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(card)
                    .border(1.dp, border, RoundedCornerShape(10.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("←", color = Color(0xFFE6EDF3), fontSize = 16.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(config.title, color = Color(0xFFE6EDF3), style = MaterialTheme.typography.titleMedium)
                Text("Zero-hardcode JSON • GeckoView Fallback", color = Color(0xFF8B949E), fontSize = 11.sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent, RoundedCornerShape(10.dp))
                    .clickable { onOpenBrowser("https://intelx.io/") }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("BROWSER", color = accent, fontSize = 11.sp)
            }
        }

        // Universal Query Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 14.sp),
                cursorBrush = SolidColor(accent),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("domain / IP / email / username / URL", color = Color(0xFF6E7681), fontSize = 13.sp)
                    inner()
                },
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(card)
                    .border(1.dp, border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent, RoundedCornerShape(12.dp))
                    .clickable(enabled = !isRunning && query.isNotBlank()) {
                        isRunning = true
                        statusMsg = "Running matching connectors…"
                        scope.launch {
                            val (t, res) = OsintRoomEngine.runQuery(context, query, config)
                            detectedType = t
                            results = res
                            summary = OsintRoomEngine.synthesizeSummary(query, t, res)
                            isRunning = false
                            statusMsg = "Done • ${res.size} connector(s) queried"
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(if (isRunning) "..." else "RUN", color = accent, style = MaterialTheme.typography.labelMedium)
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "intel" to "Intel",
                "graph" to "Graph",
                "web" to "Web Deck",
                "vault" to "API Keys",
                "config" to "JSON Config",
                "cases" to "Cases"
            ).forEach { (id, label) ->
                val selected = activeTab == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) accent.copy(alpha = 0.2f) else card)
                        .border(1.dp, if (selected) accent else border, RoundedCornerShape(10.dp))
                        .clickable { activeTab = id }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(label, color = if (selected) accent else Color(0xFFE6EDF3), fontSize = 12.sp)
                }
            }
        }

        if (statusMsg.isNotBlank()) {
            Text(statusMsg, color = accent, fontSize = 11.sp)
        }

        // Tab Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                "intel" -> {
                    if (summary.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(card)
                                .border(1.dp, accent, RoundedCornerShape(14.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("AI / Fused Answer", color = accent, style = MaterialTheme.typography.labelLarge)
                                Text(summary, color = Color(0xFFE6EDF3), fontSize = 13.sp)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent, RoundedCornerShape(8.dp))
                                        .clickable {
                                            OsintRoomEngine.saveCase(context, query, detectedType, summary, results)
                                            caseList = OsintRoomEngine.listCaseSummaries(context)
                                            statusMsg = "Case sealed with SHA-256 hash."
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("SAVE TO CASE LOCKER", color = accent, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    results.forEach { r ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, if (r.error == null) border else Color(0xFFF85149), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${r.connectorName}  (HTTP ${r.statusCode})", color = Color(0xFFE6EDF3), fontSize = 13.sp)
                                if (r.error != null) {
                                    Text("Error: ${r.error}", color = Color(0xFFF85149), fontSize = 12.sp)
                                } else {
                                    Text(
                                        r.extractedValues.joinToString("\n").ifBlank { r.rawSnippet.take(300) },
                                        color = Color(0xFF8B949E),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                "graph" -> {
                    val (nodes, edges) = remember(query, results) { OsintRoomEngine.buildGraph(query.ifBlank { "seed" }, results) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(card)
                            .border(1.dp, border, RoundedCornerShape(14.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val pos = mutableMapOf<String, Offset>()
                            val seed = nodes.firstOrNull()
                            if (seed != null) pos[seed.id] = Offset(cx, cy)

                            val outer = nodes.drop(1)
                            val radius = minOf(size.width, size.height) * 0.36f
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
                                    drawLine(Color(0xFF30363D), p1, p2, strokeWidth = 2f)
                                }
                            }
                            nodes.forEach { n ->
                                val p = pos[n.id] ?: return@forEach
                                val col = when (n.kind) {
                                    "seed" -> accent
                                    "connector" -> Color(0xFF58A6FF)
                                    else -> Color(0xFF3FB950)
                                }
                                drawCircle(col, radius = if (n.kind == "seed") 14f else 8f, center = p)
                            }
                        }
                    }
                    nodes.forEach { n ->
                        Text("• [${n.kind.uppercase()}] ${n.label}", color = Color(0xFF8B949E), fontSize = 11.sp)
                    }
                }

                "web" -> {
                    Text("Tap any site to open pre-filled in GeckoView:", color = Color(0xFF8B949E), fontSize = 12.sp)
                    config.webFallbacks.forEach { wf ->
                        val targetUrl = OsintRoomEngine.buildUrl(wf.urlTemplate, query.ifBlank { "example.com" })
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(card)
                                .border(1.dp, border, RoundedCornerShape(12.dp))
                                .clickable { onOpenBrowser(targetUrl) }
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(wf.name, color = Color(0xFFE6EDF3), fontSize = 14.sp)
                                Text(targetUrl, color = accent, fontSize = 11.sp)
                            }
                        }
                    }
                }

                "vault" -> {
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
                                Text(slot, color = accent, fontSize = 12.sp)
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
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent, RoundedCornerShape(8.dp))
                                        .clickable {
                                            OsintRoomEngine.saveApiKey(context, slot, valInput)
                                            statusMsg = "Saved $slot locally."
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text("SAVE KEY", color = accent, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                "config" -> {
                    Text("Edit JSON directly (add any API/tool with zero rebuild):", color = Color(0xFF8B949E), fontSize = 12.sp)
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
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent, RoundedCornerShape(10.dp))
                            .clickable {
                                OsintRoomEngine.saveConfig(context, configDraft)
                                    .onSuccess {
                                        config = it
                                        statusMsg = "JSON Config saved & hot-reloaded!"
                                    }
                                    .onFailure {
                                        statusMsg = "JSON Error: ${it.message}"
                                    }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("APPLY JSON CONFIG", color = accent, fontSize = 12.sp)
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

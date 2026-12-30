package com.yamraj.real.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import com.yamraj.real.ui.components.YamrajGlassBackButton
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.yamraj.real.ui.components.YamrajEyeIcon
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yamraj.real.core.jarvis.JarvisAgentState
import com.yamraj.real.core.jarvis.JarvisChatEntry
import com.yamraj.real.core.jarvis.JarvisConfigStore
import com.yamraj.real.core.jarvis.JarvisKeyVault
import com.yamraj.real.core.jarvis.JarvisMacroSpec
import com.yamraj.real.core.jarvis.JarvisMcpToolSpec
import com.yamraj.real.core.jarvis.JarvisPendingApproval
import com.yamraj.real.core.jarvis.JarvisRoomConfig
import com.yamraj.real.core.jarvis.JarvisRouterEngine
import com.yamraj.real.core.jarvis.JarvisSemanticRag
import com.yamraj.real.core.jarvis.JarvisSentinelAlert
import com.yamraj.real.core.jarvis.JarvisTelemetryCollector
import com.yamraj.real.core.jarvis.JarvisTelemetrySnapshot
import com.yamraj.real.core.jarvis.JarvisThemeTokens
import com.yamraj.real.core.jarvis.JarvisWebhookSpec
import com.yamraj.real.core.jarvis.nowTimestamp
import com.yamraj.real.core.jarvis.sha256Hex
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

@Composable
fun JarvisRoomScreen(
    onBack: () -> Unit = {},
    backLabel: String = "Labs",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Load 100% config-driven state (no hardcoded labels, tabs, colors, tools, or endpoints)
    var config by remember { mutableStateOf(JarvisConfigStore.loadConfig(context)) }
    var ledger by remember { mutableStateOf(JarvisConfigStore.loadLedger(context)) }
    val theme = remember(config) { config.theme }
    val tabs = remember(config) { config.tabs }
    var activeTabId by remember(tabs.firstOrNull()?.id) { mutableStateOf(tabs.firstOrNull()?.id ?: "agent") }

    var agentState by remember { mutableStateOf(JarvisAgentState.IDLE) }
    var activeBrainLabel by remember {
        mutableStateOf(config.providers.firstOrNull { it.enabled }?.name ?: "")
    }
    var commandInput by remember { mutableStateOf("") }
    var chatFeed by remember { mutableStateOf<List<JarvisChatEntry>>(emptyList()) }
    var attachedVisionB64 by remember { mutableStateOf<String?>(null) }
    var attachedVisionMime by remember { mutableStateOf("image/jpeg") }
    var attachedVisionLabel by remember { mutableStateOf("") }

    var telemetry by remember { mutableStateOf(JarvisTelemetryCollector.collect(context)) }
    var ramHistory by remember { mutableStateOf(listOf(telemetry.ramUsedPct.toFloat())) }
    var batHistory by remember { mutableStateOf(listOf(telemetry.batteryPct.toFloat())) }
    var latencyHistory by remember { mutableStateOf(listOf(0f)) }
    var sentinelAlerts by remember { mutableStateOf<List<JarvisSentinelAlert>>(emptyList()) }

    var mcpOutput by remember { mutableStateOf("") }
    var paramInputs by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var dryRunMode by remember { mutableStateOf(config.isSlotEnabled("shadow_sandbox", true)) }
    var macroLog by remember { mutableStateOf<List<String>>(emptyList()) }
    var commandCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var memoryQuery by remember { mutableStateOf("") }
    var newMemTitle by remember { mutableStateOf("") }
    var newMemBody by remember { mutableStateOf("") }
    var newMemTags by remember { mutableStateOf("") }

    var pendingApproval by remember { mutableStateOf<JarvisPendingApproval?>(null) }
    var pendingActionLambda by remember { mutableStateOf<(suspend () -> Unit)?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var showJsonModal by remember { mutableStateOf(false) }
    var rawJsonDraft by remember { mutableStateOf("") }
    var showVaultModal by remember { mutableStateOf(false) }
    var newPinDraft by remember { mutableStateOf("") }

    var pendingModuleExport by remember { mutableStateOf<String?>(null) }
    var pendingModuleImport by remember { mutableStateOf<String?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun copyText(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        toast("Copied $label")
    }

    fun pasteText(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        return cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }

    fun commitConfig(updated: JarvisRoomConfig, auditAction: String? = null) {
        config = updated
        JarvisConfigStore.saveConfig(context, updated)
            .onFailure { toast("Save error: ${it.message}") }
        if (auditAction != null) {
            ledger = JarvisConfigStore.appendLedger(context, ledger, auditAction, "LOW", "OK", "Config updated")
        }
    }

    // TextToSpeech lifecycle
    var ttsReady by remember { mutableStateOf(false) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
        ttsInstance = engine
        onDispose {
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
        }
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        runCatching {
            ttsInstance?.language = Locale.forLanguageTag(config.voiceLocale)
            ttsInstance?.setSpeechRate(config.voiceRate)
            ttsInstance?.setPitch(config.voicePitch)
            ttsInstance?.speak(text.take(450), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }
    }

    // Execute user prompt through Hybrid Multi-Brain Router + RAG + Optional Swarm Mode
    fun executePrompt(inputText: String) {
        val trimmed = inputText.trim()
        if (trimmed.isBlank()) return
        commandCounts = commandCounts.toMutableMap().apply { put(trimmed.lowercase(Locale.US), (get(trimmed.lowercase(Locale.US)) ?: 0) + 1) }
        val userEntry = JarvisChatEntry(UUID.randomUUID().toString(), nowTimestamp(), "user", "", trimmed)
        chatFeed = listOf(userEntry) + chatFeed
        commandInput = ""

        scope.launch {
            agentState = JarvisAgentState.PLANNING
            val ragHits = JarvisSemanticRag.rank(config.memory, trimmed, config.topMemoryHits)
            val ragBlock = ragHits.joinToString("\n") { (m, s) -> "- ${m.title} (${String.format(Locale.US, "%.2f", s)}): ${m.content}" }
            val sysPrompt = buildString {
                append(config.activePersona?.systemPrompt.orEmpty())
                if (ragBlock.isNotBlank()) {
                    append("\n\nRelevant Local Memory Context:\n")
                    append(ragBlock)
                }
            }

            val swarmOn = config.isSlotEnabled("multi_agent_swarm", false)
            val passPrompt = if (swarmOn) {
                val roles = config.slotParam("multi_agent_swarm", "roles", "Planner,Auditor,Verifier")
                "Execute multi-role analysis ($roles) with explicit PLAN, RISK CHECK, and VERIFY sections for:\n$trimmed"
            } else {
                trimmed
            }

            val res = JarvisRouterEngine.routePrompt(
                context = context,
                config = config,
                prompt = passPrompt,
                systemContext = sysPrompt,
                visionBase64 = attachedVisionB64,
                visionMime = attachedVisionMime,
                onFailover = { info ->
                    agentState = JarvisAgentState.FAILOVER
                    ledger = JarvisConfigStore.appendLedger(context, ledger, "AI_FAILOVER", "LOW", "WARN", info)
                }
            )
            agentState = JarvisAgentState.VERIFYING
            activeBrainLabel = res.providerName
            latencyHistory = (latencyHistory + res.latencyMs.toFloat()).takeLast(config.telemetryWindow)
            val replyText = if (res.failoverTrace.isNotEmpty()) {
                res.text + "\n\n[Failover Log: ${res.failoverTrace.joinToString(" -> ")}]"
            } else {
                res.text
            }
            val aiEntry = JarvisChatEntry(
                id = UUID.randomUUID().toString(),
                timestamp = nowTimestamp(),
                role = "jarvis",
                brainTag = "${res.providerName} • ${res.model}",
                text = replyText,
                latencyMs = res.latencyMs
            )
            chatFeed = listOf(aiEntry) + chatFeed
            ledger = JarvisConfigStore.appendLedger(
                context, ledger, "AGENT_RUN", "LOW", "VERIFIED",
                "${res.providerName} (${res.latencyMs}ms): ${trimmed.take(80)}"
            )
            if (config.voiceAutoSpeak) speak(res.text)
            attachedVisionB64 = null
            attachedVisionLabel = ""
            agentState = JarvisAgentState.DONE
            delay(1400)
            if (agentState == JarvisAgentState.DONE) agentState = JarvisAgentState.IDLE
        }
    }

    fun requestGuardedAction(
        title: String,
        summary: String,
        previewPayload: String,
        riskLevel: String,
        action: suspend () -> Unit
    ) {
        if (JarvisRouterEngine.evaluateRisk(config, riskLevel)) {
            pendingApproval = JarvisPendingApproval(UUID.randomUUID().toString(), title, summary, previewPayload, riskLevel, title)
            pendingActionLambda = action
            pinInput = ""
            ledger = JarvisConfigStore.appendLedger(context, ledger, "GATE_HOLD", riskLevel, "PENDING", title)
        } else {
            scope.launch { action() }
        }
    }

    // ALL ActivityResult launchers declared unconditionally at top level
    val moduleExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val mod = pendingModuleExport
        pendingModuleExport = null
        if (uri != null && mod != null) {
            val payload = if (mod == "all") config.raw else config.extractModule(mod)
            JarvisConfigStore.writeJsonUri(context, uri, payload)
                .onSuccess {
                    toast("Exported $mod JSON")
                    ledger = JarvisConfigStore.appendLedger(context, ledger, "EXPORT_JSON", "LOW", "OK", mod)
                }
                .onFailure { toast("Export failed: ${it.message}") }
        }
    }

    val moduleImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val mod = pendingModuleImport
        pendingModuleImport = null
        if (uri != null && mod != null) {
            JarvisConfigStore.readJsonUri(context, uri)
                .onSuccess { incoming ->
                    val updated = if (mod == "all") JarvisRoomConfig(incoming) else config.mergeModule(mod, incoming)
                    commitConfig(updated, "IMPORT_JSON:$mod")
                    toast("Imported $mod JSON")
                }
                .onFailure { toast("Import failed: ${it.message}") }
        }
    }

    val packExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            JarvisConfigStore.exportPackZip(context, uri, config, ledger)
                .onSuccess { n -> toast("Exported .jarvispack.zip ($n files)") }
                .onFailure { toast("ZIP export failed: ${it.message}") }
        }
    }

    val packImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            JarvisConfigStore.importPackZip(context, uri)
                .onSuccess { (cfg, n) ->
                    config = cfg
                    ledger = JarvisConfigStore.loadLedger(context)
                    toast("Imported .jarvispack.zip ($n files)")
                }
                .onFailure { toast("ZIP import failed: ${it.message}") }
        }
    }

    val sttLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                commandInput = spoken
                if (config.voiceAutoSend) executePrompt(spoken)
            }
        }
        agentState = JarvisAgentState.IDLE
    }

    val visionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                if (bytes.size > config.maxVisionBytes) {
                    toast("Image too large (${bytes.size / 1024} KB > limit)")
                } else {
                    attachedVisionMime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    attachedVisionB64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    attachedVisionLabel = "${bytes.size / 1024} KB"
                    toast("Vision frame attached")
                }
            }.onFailure { toast("Vision load failed: ${it.message}") }
        }
    }

    // Live Telemetry polling + Sentinel evaluation
    LaunchedEffect(config.telemetryAutoPoll, config.telemetryPollMs, config.sentinelRules.size) {
        while (isActive) {
            val snap = JarvisTelemetryCollector.collect(context)
            telemetry = snap
            ramHistory = (ramHistory + snap.ramUsedPct.toFloat()).takeLast(config.telemetryWindow)
            batHistory = (batHistory + snap.batteryPct.toFloat()).takeLast(config.telemetryWindow)
            if (config.raw.optJSONObject("sentinel")?.optBoolean("autoCheckOnTelemetry", true) == true) {
                sentinelAlerts = JarvisTelemetryCollector.evaluateSentinel(config, snap)
            }
            if (!config.telemetryAutoPoll) break
            delay(config.telemetryPollMs)
        }
    }

    fun launchVoice() {
        agentState = JarvisAgentState.LISTENING
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, config.voiceLocale)
            putExtra(RecognizerIntent.EXTRA_PROMPT, config.voicePromptHint)
        }
        runCatching { sttLauncher.launch(intent) }
            .onFailure {
                agentState = JarvisAgentState.IDLE
                toast("Speech recognizer unavailable on device")
            }
    }

    fun exportModule(key: String) {
        pendingModuleExport = key
        moduleExportLauncher.launch("jarvis_${key}.json")
    }

    fun importModule(key: String) {
        pendingModuleImport = key
        moduleImportLauncher.launch(arrayOf("application/json", "*/*"))
    }

    fun runMacro(macro: JarvisMacroSpec) {
        val logLines = mutableListOf("[${nowTimestamp()}] Start macro: ${macro.name}")
        scope.launch {
            agentState = JarvisAgentState.EXECUTING
            for (step in macro.steps) {
                when (step.type.uppercase(Locale.US)) {
                    "TELEMETRY_CHECK" -> {
                        val s = JarvisTelemetryCollector.collect(context)
                        telemetry = s
                        logLines.add("• Telemetry: RAM ${String.format(Locale.US, "%.0f", s.ramUsedPct)}% | Bat ${String.format(Locale.US, "%.0f", s.batteryPct)}% ${String.format(Locale.US, "%.1f", s.batteryTempC)}°C")
                    }
                    "SENTINEL_EVAL" -> {
                        val al = JarvisTelemetryCollector.evaluateSentinel(config, telemetry)
                        sentinelAlerts = al
                        logLines.add("• Sentinel: ${al.size} active alert(s)")
                    }
                    "MEMORY_SEARCH" -> {
                        val hits = JarvisSemanticRag.rank(config.memory, step.value, 2)
                        logLines.add("• RAG '${step.value}': ${hits.joinToString { it.first.title }}")
                    }
                    "SPEAK" -> {
                        speak(step.value)
                        logLines.add("• Speak: ${step.value}")
                    }
                    "MCP_TOOL" -> {
                        val tool = config.mcpTools.firstOrNull { it.id == step.value }
                        if (tool != null) {
                            val map = tool.params.associate { it.key to (paramInputs["${tool.id}:${it.key}"] ?: it.defaultValue) }
                            val url = JarvisRouterEngine.applyTemplate(tool.endpoint, map)
                            val body = if (tool.protocol == "jsonrpc") {
                                JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call")
                                    .put("params", JSONObject().put("name", tool.toolName).put("arguments", JSONObject(map))).toString()
                            } else ""
                            val r = JarvisRouterEngine.executeHttp(
                                context, tool.method, url, body, tool.authKeySlot, tool.authHeader, tool.authPrefix, emptyMap(), dryRunMode
                            )
                            logLines.add("• MCP ${tool.name}: HTTP ${r.code} (${r.latencyMs}ms)")
                            mcpOutput = r.body
                        }
                    }
                    "DELAY_MS" -> {
                        val ms = step.value.toLongOrNull()?.coerceIn(100L, 5000L) ?: 300L
                        delay(ms)
                    }
                    "AI_PROMPT" -> {
                        executePrompt(step.value)
                        logLines.add("• Queued AI prompt")
                    }
                    else -> logLines.add("• Log: ${step.value}")
                }
            }
            macroLog = (logLines.reversed() + macroLog).take(30)
            ledger = JarvisConfigStore.appendLedger(context, ledger, "MACRO_RUN", macro.riskLevel, "OK", macro.name)
            agentState = JarvisAgentState.IDLE
        }
    }

    // Main pitch-dark edge-to-edge layout
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.bgCanvas)
            .statusBarsPadding()
    ) {
        Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 128.dp)
    ) {
            // Top Bar with clickable Back Arrow + Active Brain + Quick Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = theme.screenPaddingDp.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                YamrajGlassBackButton(label = backLabel, onClick = onBack)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = config.label("screenTitle", "JARVIS ROOM"),
                        color = theme.textPrimary,
                        fontSize = theme.titleSp.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${config.label("screenSubtitle", "Command Core")} • $activeBrainLabel",
                        color = theme.textSecondary,
                        fontSize = theme.subtitleSp.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                JarvisMiniChip(config.label("vaultKeysLabel", "Keys"), theme.accentWarning, theme) { showVaultModal = true }
                Spacer(Modifier.width(6.dp))
                JarvisMiniChip(config.label("jsonEditorLabel", "JSON"), theme.accentPrimary, theme) {
                    rawJsonDraft = config.raw.toString(2)
                    showJsonModal = true
                }
            }

            // Master Bundle Row (.zip & full .json)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = theme.screenPaddingDp.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JarvisMiniChip(config.label("exportBundleLabel", "Export .zip"), theme.accentSuccess, theme) {
                    packExportLauncher.launch("yamraj_jarvis_pack.jarvispack.zip")
                }
                JarvisMiniChip(config.label("importBundleLabel", "Import .zip"), theme.accentSecondary, theme) {
                    packImportLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                }
                JarvisMiniChip("All JSON ↑", theme.accentPrimary, theme) { exportModule("all") }
                JarvisMiniChip("All JSON ↓", theme.accentFailover, theme) { importModule("all") }
                JarvisMiniChip(
                    text = if (dryRunMode) config.label("dryRunLabel", "Dry-Run") else config.label("liveRunLabel", "Live"),
                    tint = if (dryRunMode) theme.accentWarning else theme.accentDanger,
                    theme = theme
                ) { dryRunMode = !dryRunMode }
            }

            Spacer(Modifier.height(8.dp))

            // Dynamic Config-Driven Tab Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = theme.screenPaddingDp.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == activeTabId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) theme.accentPrimary.copy(alpha = 0.16f) else theme.bgSurface)
                            .border(
                                1.dp,
                                if (selected) theme.accentPrimary else theme.borderSubtle,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { activeTabId = tab.id }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "${tab.glyph} ${tab.title}",
                            color = if (selected) theme.accentPrimary else theme.textSecondary,
                            fontSize = theme.chipSp.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(theme.borderSubtle))

            // Active Tab Body
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(theme.screenPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTabId) {
                    "agent" -> {
                        item {
                            ArcReactorOrbHeader(config = config, state = agentState, telemetry = telemetry, theme = theme)
                        }
                        item {
                            JarvisCard(theme) {
                                Text(config.label("agentLoopLabel", "Plan → Act → Verify"), color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                JarvisTextField(
                                    value = commandInput,
                                    onValueChange = { commandInput = it },
                                    placeholder = config.label("commandPlaceholder", "Goal or prompt..."),
                                    theme = theme,
                                    singleLine = false
                                )
                                if (attachedVisionLabel.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Vision frame: $attachedVisionLabel", color = theme.accentSecondary, fontSize = theme.chipSp.sp, modifier = Modifier.weight(1f))
                                        Text(config.label("clearLabel", "Clear"), color = theme.accentDanger, fontSize = theme.chipSp.sp, modifier = Modifier.clickable {
                                            attachedVisionB64 = null; attachedVisionLabel = ""
                                        })
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    JarvisActionBtn(config.label("runLabel", "Execute"), theme.accentPrimary, theme, Modifier.weight(1f)) {
                                        executePrompt(commandInput)
                                    }
                                    JarvisActionBtn(config.label("voiceLabel", "Voice"), theme.accentSuccess, theme) { launchVoice() }
                                    JarvisActionBtn(config.label("visionLabel", "Vision"), theme.accentSecondary, theme) {
                                        visionLauncher.launch(arrayOf("image/*"))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    config.personas.forEach { persona ->
                                        val isAct = persona.id == config.activePersona?.id
                                        JarvisMiniChip(
                                            text = "${persona.badge} • ${persona.name}",
                                            tint = if (isAct) theme.accentPrimary else theme.textSecondary,
                                            theme = theme
                                        ) {
                                            commitConfig(config.mutate { root ->
                                                val s = root.optJSONObject("agentSettings") ?: JSONObject().also { root.put("agentSettings", it) }
                                                s.put("activePersonaId", persona.id)
                                            })
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(config.label("hybridRouteLabel", "Hybrid Local-First"), color = theme.textSecondary, fontSize = theme.chipSp.sp, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = config.hybridLocalFirst,
                                        onCheckedChange = { checked ->
                                            commitConfig(config.mutate { root ->
                                                val s = root.optJSONObject("agentSettings") ?: JSONObject().also { root.put("agentSettings", it) }
                                                s.put("hybridLocalFirst", checked)
                                            })
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = theme.bgCanvas, checkedTrackColor = theme.accentPrimary)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(config.label("autoSpeakLabel", "Auto-Speak"), color = theme.textSecondary, fontSize = theme.chipSp.sp, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = config.voiceAutoSpeak,
                                        onCheckedChange = { checked ->
                                            commitConfig(config.mutate { root ->
                                                val v = root.optJSONObject("voice") ?: JSONObject().also { root.put("voice", it) }
                                                v.put("autoSpeakReply", checked)
                                            })
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = theme.bgCanvas, checkedTrackColor = theme.accentSuccess)
                                    )
                                }
                            }
                        }
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Multi-Brain Failover Chain",
                                    theme = theme,
                                    onExport = { exportModule("providers") },
                                    onImport = { importModule("providers") }
                                )
                                Spacer(Modifier.height(8.dp))
                                config.providers.forEach { p ->
                                    val hasKey = p.apiKeySlot.isBlank() || JarvisKeyVault.getSecret(context, p.apiKeySlot).isNotBlank()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(theme.bgElevated)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${p.priority}. ${p.name} [${p.tier.uppercase(Locale.US)}]", color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${p.model} • ${if (hasKey) "Key Ready" else "Key Missing"}",
                                                color = if (hasKey) theme.accentSuccess else theme.accentWarning,
                                                fontSize = theme.chipSp.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        Switch(
                                            checked = p.enabled,
                                            onCheckedChange = { en ->
                                                commitConfig(config.mutate { root ->
                                                    val arr = root.optJSONArray("providers") ?: return@mutate
                                                    for (i in 0 until arr.length()) {
                                                        val o = arr.optJSONObject(i)
                                                        if (o?.optString("id") == p.id) o.put("enabled", en)
                                                    }
                                                })
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = theme.bgCanvas, checkedTrackColor = theme.accentPrimary)
                                        )
                                    }
                                }
                            }
                        }
                        items(chatFeed) { entry ->
                            val isUser = entry.role == "user"
                            JarvisCard(theme, borderColor = if (isUser) theme.borderSubtle else theme.accentPrimary.copy(alpha = 0.5f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (isUser) "YOU • ${entry.timestamp}" else "${entry.brainTag} • ${entry.latencyMs}ms",
                                        color = if (isUser) theme.textSecondary else theme.accentPrimary,
                                        fontSize = theme.chipSp.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!isUser) {
                                        Text(config.label("speakLabel", "Speak"), color = theme.accentSuccess, fontSize = theme.chipSp.sp, modifier = Modifier.clickable { speak(entry.text) })
                                        Spacer(Modifier.width(10.dp))
                                        Text(config.label("copyLabel", "Copy"), color = theme.accentSecondary, fontSize = theme.chipSp.sp, modifier = Modifier.clickable { copyText("JARVIS", entry.text) })
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(entry.text, color = theme.textPrimary, fontSize = theme.bodySp.sp, fontFamily = if (isUser) FontFamily.Default else FontFamily.Monospace)
                            }
                        }
                    }

                    "telemetry" -> {
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Stark HUD Telemetry",
                                    theme = theme,
                                    onExport = { exportModule("telemetry") },
                                    onImport = { importModule("telemetry") }
                                )
                                Spacer(Modifier.height(8.dp))
                                TelemetryRow("RAM Load", "${telemetry.ramUsedMb} / ${telemetry.ramTotalMb} MB (${String.format(Locale.US, "%.1f", telemetry.ramUsedPct)}%)", telemetry.ramUsedPct / 100.0, theme.accentPrimary, theme)
                                Spacer(Modifier.height(8.dp))
                                TelemetryRow("Battery", "${String.format(Locale.US, "%.0f", telemetry.batteryPct)}% • ${String.format(Locale.US, "%.1f", telemetry.batteryTempC)}°C • ${if (telemetry.isCharging) "CHG" else "BAT"}", telemetry.batteryPct / 100.0, theme.accentSuccess, theme)
                                Spacer(Modifier.height(8.dp))
                                TelemetryRow("Storage", "${String.format(Locale.US, "%.1f", telemetry.storageFreeGb)} GB free / ${String.format(Locale.US, "%.1f", telemetry.storageTotalGb)} GB", (telemetry.storageUsedGb / telemetry.storageTotalGb.coerceAtLeast(1.0)), theme.accentWarning, theme)
                                Spacer(Modifier.height(10.dp))
                                Text("Network: ${telemetry.networkLabel} (↓${telemetry.downKbps} / ↑${telemetry.upKbps} Kbps) • Uptime: ${telemetry.uptimeLabel}", color = theme.textSecondary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                                Spacer(Modifier.height(10.dp))
                                JarvisActionBtn("Refresh & Trim Cache Hint", theme.accentPrimary, theme, Modifier.fillMaxWidth()) {
                                    System.gc()
                                    telemetry = JarvisTelemetryCollector.collect(context)
                                    toast("HUD refreshed (${telemetry.timestamp})")
                                }
                            }
                        }
                        item {
                            JarvisCard(theme) {
                                Text("RAM Sparkline", color = theme.accentPrimary, fontSize = theme.chipSp.sp, fontFamily = FontFamily.Monospace)
                                Spacer(Modifier.height(6.dp))
                                SparklineCanvas(ramHistory, 0f, 100f, theme.accentPrimary, theme.borderSubtle)
                                Spacer(Modifier.height(12.dp))
                                Text("Battery Sparkline", color = theme.accentSuccess, fontSize = theme.chipSp.sp, fontFamily = FontFamily.Monospace)
                                Spacer(Modifier.height(6.dp))
                                SparklineCanvas(batHistory, 0f, 100f, theme.accentSuccess, theme.borderSubtle)
                                Spacer(Modifier.height(12.dp))
                                Text("AI Latency Sparkline (ms)", color = theme.accentFailover, fontSize = theme.chipSp.sp, fontFamily = FontFamily.Monospace)
                                Spacer(Modifier.height(6.dp))
                                SparklineCanvas(latencyHistory, 0f, (latencyHistory.maxOrNull() ?: 100f).coerceAtLeast(100f), theme.accentFailover, theme.borderSubtle)
                            }
                        }
                    }

                    "mcp" -> {
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "MCP Tool Hub",
                                    theme = theme,
                                    onExport = { exportModule("mcp") },
                                    onImport = { importModule("mcp") }
                                )
                                Spacer(Modifier.height(8.dp))
                                config.mcpTools.forEach { tool ->
                                    McpToolCard(
                                        tool = tool,
                                        theme = theme,
                                        dryRun = dryRunMode,
                                        paramInputs = paramInputs,
                                        onParamChange = { k, v -> paramInputs = paramInputs + (k to v) },
                                        onRun = {
                                            val vals = tool.params.associate { it.key to (paramInputs["${tool.id}:${it.key}"] ?: it.defaultValue) }
                                            val url = JarvisRouterEngine.applyTemplate(tool.endpoint, vals)
                                            val body = if (tool.protocol == "jsonrpc") {
                                                JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call")
                                                    .put("params", JSONObject().put("name", tool.toolName).put("arguments", JSONObject(vals))).toString(2)
                                            } else ""
                                            requestGuardedAction(
                                                title = "MCP: ${tool.name}",
                                                summary = "${tool.method} $url",
                                                previewPayload = body.ifBlank { url },
                                                riskLevel = tool.riskLevel
                                            ) {
                                                agentState = JarvisAgentState.EXECUTING
                                                val res = JarvisRouterEngine.executeHttp(
                                                    context, tool.method, url, body, tool.authKeySlot, tool.authHeader, tool.authPrefix, emptyMap(), dryRunMode
                                                )
                                                mcpOutput = "HTTP ${res.code} (${res.latencyMs}ms)\n\n${res.body}"
                                                ledger = JarvisConfigStore.appendLedger(context, ledger, "MCP_CALL", tool.riskLevel, if (res.ok) "OK" else "FAIL", "${tool.name} -> ${res.code}")
                                                agentState = JarvisAgentState.IDLE
                                            }
                                        }
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Webhook Control Deck",
                                    theme = theme,
                                    onExport = { exportModule("webhooks") },
                                    onImport = { importModule("webhooks") }
                                )
                                Spacer(Modifier.height(8.dp))
                                config.webhooks.forEach { hook ->
                                    WebhookCard(hook = hook, theme = theme, dryRun = dryRunMode) {
                                        val gOwner = config.slotParam("self_healing_autopilot", "owner", "")
                                        val gRepo = config.slotParam("self_healing_autopilot", "repo", "YAMRAJ-REAL")
                                        val url = JarvisRouterEngine.applyTemplate(hook.url, mapOf("owner" to gOwner, "repo" to gRepo))
                                        requestGuardedAction(
                                            title = "Webhook: ${hook.name}",
                                            summary = "${hook.method} $url",
                                            previewPayload = hook.bodyTemplate.ifBlank { url },
                                            riskLevel = hook.riskLevel
                                        ) {
                                            agentState = JarvisAgentState.EXECUTING
                                            val res = JarvisRouterEngine.executeHttp(
                                                context, hook.method, url, hook.bodyTemplate, hook.authKeySlot, hook.authHeader, hook.authPrefix, hook.headers, dryRunMode
                                            )
                                            mcpOutput = "HTTP ${res.code} (${res.latencyMs}ms)\n\n${res.body}"
                                            ledger = JarvisConfigStore.appendLedger(context, ledger, "WEBHOOK", hook.riskLevel, if (res.ok) "OK" else "FAIL", "${hook.name} -> ${res.code}")
                                            agentState = JarvisAgentState.IDLE
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                        if (mcpOutput.isNotBlank()) {
                            item {
                                JarvisCard(theme, borderColor = theme.accentSecondary) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Live Response / Sandbox", color = theme.accentSecondary, fontSize = theme.chipSp.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Text(config.label("copyLabel", "Copy"), color = theme.accentPrimary, fontSize = theme.chipSp.sp, modifier = Modifier.clickable { copyText("Response", mcpOutput) })
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(mcpOutput, color = theme.textPrimary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }

                    "macros" -> {
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Automation Pipelines",
                                    theme = theme,
                                    onExport = { exportModule("macros") },
                                    onImport = { importModule("macros") }
                                )
                                Spacer(Modifier.height(8.dp))
                                config.macros.forEach { macro ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(theme.bgElevated)
                                            .border(1.dp, theme.borderSubtle, RoundedCornerShape(12.dp))
                                            .padding(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(macro.name, color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
                                                Text("Trigger: '${macro.trigger}' • ${macro.steps.size} steps • ${macro.riskLevel}", color = theme.textSecondary, fontSize = theme.chipSp.sp)
                                            }
                                            JarvisActionBtn(config.label("runLabel", "Run"), theme.accentPrimary, theme) {
                                                requestGuardedAction(macro.name, macro.description, macro.steps.joinToString("\n") { "${it.type}: ${it.value}" }, macro.riskLevel) {
                                                    runMacro(macro)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(macro.description, color = theme.textMuted, fontSize = theme.chipSp.sp)
                                    }
                                }
                            }
                        }
                        if (config.isSlotEnabled("auto_skill_synthesizer", true)) {
                            val thresh = config.slotParam("auto_skill_synthesizer", "repeatThreshold", "2").toIntOrNull() ?: 2
                            val candidates = commandCounts.filter { it.value >= thresh }
                            if (candidates.isNotEmpty()) {
                                item {
                                    JarvisCard(theme, borderColor = theme.accentSuccess) {
                                        Text("Auto-Skill Synthesizer Candidates", color = theme.accentSuccess, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(6.dp))
                                        candidates.forEach { (cmd, cnt) ->
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                                                Text("'$cmd' (${cnt}x)", color = theme.textPrimary, fontSize = theme.chipSp.sp, modifier = Modifier.weight(1f))
                                                JarvisMiniChip("Promote → Macro", theme.accentSuccess, theme) {
                                                    commitConfig(config.mutate { root ->
                                                        val arr = root.optJSONArray("macros") ?: JSONArray().also { root.put("macros", it) }
                                                        arr.put(
                                                            JSONObject()
                                                                .put("id", "synth_" + UUID.randomUUID().toString().take(6))
                                                                .put("name", "Auto: ${cmd.take(18)}")
                                                                .put("trigger", cmd)
                                                                .put("riskLevel", "LOW")
                                                                .put("description", "Synthesized from repeated session usage ($cnt times).")
                                                                .put("steps", JSONArray().put(JSONObject().put("type", "AI_PROMPT").put("value", cmd)))
                                                                .put("enabled", true)
                                                        )
                                                    }, "SYNTH_MACRO:$cmd")
                                                    toast("Saved as reusable JSON macro")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (macroLog.isNotEmpty()) {
                            item {
                                JarvisCard(theme) {
                                    Text("Pipeline Execution Log", color = theme.accentPrimary, fontSize = theme.chipSp.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(6.dp))
                                    macroLog.forEach { ln ->
                                        Text(ln, color = theme.textSecondary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }

                    "memory" -> {
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Semantic Memory (Mini RAG)",
                                    theme = theme,
                                    onExport = { exportModule("memory") },
                                    onImport = { importModule("memory") }
                                )
                                Spacer(Modifier.height(8.dp))
                                JarvisTextField(
                                    value = memoryQuery,
                                    onValueChange = { memoryQuery = it },
                                    placeholder = config.label("searchPlaceholder", "Search memory..."),
                                    theme = theme
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("Add Memory Entry", color = theme.textSecondary, fontSize = theme.chipSp.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                JarvisTextField(newMemTitle, { newMemTitle = it }, "Title", theme)
                                Spacer(Modifier.height(6.dp))
                                JarvisTextField(newMemBody, { newMemBody = it }, "Fact / rule / context...", theme, singleLine = false)
                                Spacer(Modifier.height(6.dp))
                                JarvisTextField(newMemTags, { newMemTags = it }, "Tags (comma separated)", theme)
                                Spacer(Modifier.height(8.dp))
                                JarvisActionBtn(config.label("addLabel", "+ Add"), theme.accentSuccess, theme, Modifier.fillMaxWidth()) {
                                    if (newMemTitle.isNotBlank() && newMemBody.isNotBlank()) {
                                        val tags = newMemTags.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                        commitConfig(config.mutate { root ->
                                            val arr = root.optJSONArray("memory") ?: JSONArray().also { root.put("memory", it) }
                                            arr.put(
                                                JSONObject()
                                                    .put("id", "mem_" + UUID.randomUUID().toString().take(8))
                                                    .put("title", newMemTitle.trim())
                                                    .put("content", newMemBody.trim())
                                                    .put("tags", JSONArray(tags))
                                                    .put("pinned", false)
                                            )
                                        }, "MEMORY_ADD:$newMemTitle")
                                        newMemTitle = ""; newMemBody = ""; newMemTags = ""
                                    }
                                }
                            }
                        }
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Personas Library",
                                    theme = theme,
                                    onExport = { exportModule("personas") },
                                    onImport = { importModule("personas") }
                                )
                                Spacer(Modifier.height(6.dp))
                                config.personas.forEach { p ->
                                    Column(Modifier.padding(vertical = 4.dp)) {
                                        Text("${p.name} [${p.badge}]", color = theme.accentPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.SemiBold)
                                        Text(p.systemPrompt, color = theme.textSecondary, fontSize = theme.chipSp.sp)
                                    }
                                }
                            }
                        }
                        val ranked = JarvisSemanticRag.rank(config.memory, memoryQuery, 50)
                        items(ranked) { (mem, score) ->
                            JarvisCard(theme, borderColor = if (mem.pinned) theme.accentPrimary.copy(alpha = 0.6f) else theme.borderSubtle) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${if (mem.pinned) "★ " else ""}${mem.title}", color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(String.format(Locale.US, "score %.2f", score), color = theme.accentSecondary, fontSize = theme.chipSp.sp, fontFamily = FontFamily.Monospace)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(mem.content, color = theme.textSecondary, fontSize = theme.bodySp.sp)
                                if (mem.tags.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(mem.tags.joinToString(" • ") { "#$it" }, color = theme.textMuted, fontSize = theme.chipSp.sp)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        if (mem.pinned) config.label("unpinLabel", "Unpin") else config.label("pinLabel", "Pin"),
                                        color = theme.accentWarning, fontSize = theme.chipSp.sp,
                                        modifier = Modifier.clickable {
                                            commitConfig(config.mutate { root ->
                                                val arr = root.optJSONArray("memory") ?: return@mutate
                                                for (i in 0 until arr.length()) {
                                                    val o = arr.optJSONObject(i)
                                                    if (o?.optString("id") == mem.id) o.put("pinned", !mem.pinned)
                                                }
                                            })
                                        }
                                    )
                                    Text(
                                        config.label("deleteLabel", "Delete"),
                                        color = theme.accentDanger, fontSize = theme.chipSp.sp,
                                        modifier = Modifier.clickable {
                                            commitConfig(config.mutate { root ->
                                                val arr = root.optJSONArray("memory") ?: return@mutate
                                                val next = JSONArray()
                                                for (i in 0 until arr.length()) {
                                                    val o = arr.optJSONObject(i)
                                                    if (o != null && o.optString("id") != mem.id) next.put(o)
                                                }
                                                root.put("memory", next)
                                            }, "MEMORY_DEL:${mem.title}")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    "sentinel" -> {
                        item {
                            JarvisCard(theme, borderColor = if (sentinelAlerts.isEmpty()) theme.accentSuccess else theme.accentDanger) {
                                JarvisModuleHeader(
                                    title = "Proactive Event Sentinel",
                                    theme = theme,
                                    onExport = { exportModule("sentinel") },
                                    onImport = { importModule("sentinel") }
                                )
                                Spacer(Modifier.height(6.dp))
                                if (sentinelAlerts.isEmpty()) {
                                    Text("All thresholds nominal.", color = theme.accentSuccess, fontSize = theme.bodySp.sp)
                                } else {
                                    sentinelAlerts.forEach { al ->
                                        Text("△ [${al.severity}] ${al.name}: ${al.detail}", color = theme.accentDanger, fontSize = theme.bodySp.sp)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                config.sentinelRules.forEach { rule ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text("${rule.name} (${rule.metric} ${rule.op} ${rule.threshold})", color = theme.textSecondary, fontSize = theme.chipSp.sp, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = rule.enabled,
                                            onCheckedChange = { en ->
                                                commitConfig(config.mutate { root ->
                                                    val arr = root.optJSONObject("sentinel")?.optJSONArray("rules") ?: return@mutate
                                                    for (i in 0 until arr.length()) {
                                                        val o = arr.optJSONObject(i)
                                                        if (o?.optString("id") == rule.id) o.put("enabled", en)
                                                    }
                                                })
                                            },
                                            colors = SwitchDefaults.colors(checkedThumbColor = theme.bgCanvas, checkedTrackColor = theme.accentPrimary)
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            JarvisCard(theme) {
                                JarvisModuleHeader(
                                    title = "Phase 2 Orchestration Slots",
                                    theme = theme,
                                    onExport = { exportModule("phase2Slots") },
                                    onImport = { importModule("phase2Slots") }
                                )
                                Spacer(Modifier.height(6.dp))
                                config.phase2Slots.forEach { slot ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(theme.bgElevated)
                                            .padding(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${slot.name} [${slot.badge}]", color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.SemiBold)
                                                Text("Risk: ${slot.riskLevel}", color = theme.textMuted, fontSize = theme.chipSp.sp)
                                            }
                                            Switch(
                                                checked = slot.enabled,
                                                onCheckedChange = { en ->
                                                    commitConfig(config.mutate { root ->
                                                        val arr = root.optJSONArray("phase2Slots") ?: return@mutate
                                                        for (i in 0 until arr.length()) {
                                                            val o = arr.optJSONObject(i)
                                                            if (o?.optString("id") == slot.id) o.put("enabled", en)
                                                        }
                                                    }, "SLOT_TOGGLE:${slot.id}=$en")
                                                },
                                                colors = SwitchDefaults.colors(checkedThumbColor = theme.bgCanvas, checkedTrackColor = theme.accentPrimary)
                                            )
                                        }
                                        Text(slot.description, color = theme.textSecondary, fontSize = theme.chipSp.sp)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Zero-Trust Gate PIN (SHA-256 hashed)", color = theme.textSecondary, fontSize = theme.chipSp.sp)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) {
                                        JarvisTextField(newPinDraft, { newPinDraft = it }, "Set new PIN (blank clears)", theme, isSecret = true)
                                    }
                                    JarvisActionBtn(config.label("saveLabel", "Save"), theme.accentWarning, theme) {
                                        commitConfig(config.mutate { root ->
                                            val arr = root.optJSONArray("phase2Slots") ?: return@mutate
                                            for (i in 0 until arr.length()) {
                                                val o = arr.optJSONObject(i)
                                                if (o?.optString("id") == "zero_trust_gate") {
                                                    val p = o.optJSONObject("params") ?: JSONObject().also { o.put("params", it) }
                                                    p.put("pinHash", if (newPinDraft.isBlank()) "" else sha256Hex(newPinDraft.trim()))
                                                }
                                            }
                                        }, "PIN_UPDATED")
                                        newPinDraft = ""
                                        toast("Zero-Trust PIN updated")
                                    }
                                }
                            }
                        }
                        item {
                            JarvisCard(theme) {
                                Text("Hash-Chained Audit Ledger (${ledger.size})", color = theme.accentPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                ledger.take(20).forEach { e ->
                                    Text(
                                        "[${e.timestamp}] ${e.action} (${e.risk}/${e.status}) #${e.hash.take(8)} — ${e.detail}",
                                        color = theme.textSecondary,
                                        fontSize = theme.monoSp.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Zero-Trust Approval Overlay
        val pending = pendingApproval
        if (pending != null) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                JarvisCard(theme, borderColor = theme.accentDanger) {
                    Text("${config.label("pinPromptTitle", "Zero-Trust Gate")} • ${pending.riskLevel}", color = theme.accentDanger, fontSize = theme.titleSp.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(pending.title, color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.SemiBold)
                    Text(pending.summary, color = theme.textSecondary, fontSize = theme.chipSp.sp)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(10.dp))
                            .background(theme.bgInput).padding(10.dp).verticalScroll(rememberScrollState())
                    ) {
                        Text(pending.previewPayload, color = theme.textPrimary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (JarvisRouterEngine.isPinRequired(config)) {
                        Spacer(Modifier.height(8.dp))
                        JarvisTextField(pinInput, { pinInput = it }, config.label("pinPromptHint", "Enter PIN"), theme, isSecret = true)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        JarvisActionBtn(config.label("rejectLabel", "Reject"), theme.textSecondary, theme, Modifier.weight(1f)) {
                            ledger = JarvisConfigStore.appendLedger(context, ledger, "GATE_REJECT", pending.riskLevel, "DENIED", pending.title)
                            pendingApproval = null; pendingActionLambda = null; pinInput = ""
                        }
                        JarvisActionBtn(config.label("approveLabel", "Approve"), theme.accentDanger, theme, Modifier.weight(1f)) {
                            if (!JarvisRouterEngine.verifyPin(config, pinInput)) {
                                toast("Invalid PIN")
                            } else {
                                val runBlock = pendingActionLambda
                                pendingApproval = null; pendingActionLambda = null; pinInput = ""
                                ledger = JarvisConfigStore.appendLedger(context, ledger, "GATE_APPROVE", pending.riskLevel, "ALLOWED", pending.title)
                                if (runBlock != null) scope.launch { runBlock() }
                            }
                        }
                    }
                }
            }
        }

        // Raw Live JSON Config Editor Overlay (Zero-rebuild hot-reload)
        if (showJsonModal) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                JarvisCard(theme, borderColor = theme.accentPrimary) {
                    Text("Live jarvis_room_config.json", color = theme.accentPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JarvisMiniChip(config.label("copyLabel", "Copy"), theme.accentSecondary, theme) { copyText("Config JSON", rawJsonDraft) }
                        JarvisMiniChip(config.label("pasteLabel", "Paste"), theme.accentPrimary, theme) { rawJsonDraft = pasteText() }
                        JarvisMiniChip(config.label("resetLabel", "Reset"), theme.accentDanger, theme) {
                            val seeded = JarvisConfigStore.resetToSeed(context)
                            config = seeded
                            rawJsonDraft = seeded.raw.toString(2)
                            toast("Reset to default seed JSON")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(10.dp))
                            .background(theme.bgInput).border(1.dp, theme.borderSubtle, RoundedCornerShape(10.dp))
                            .padding(10.dp).verticalScroll(rememberScrollState())
                    ) {
                        BasicTextField(
                            value = rawJsonDraft,
                            onValueChange = { rawJsonDraft = it },
                            textStyle = TextStyle(color = theme.textPrimary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace),
                            cursorBrush = SolidColor(theme.accentPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        JarvisActionBtn(config.label("closeLabel", "Close"), theme.textSecondary, theme, Modifier.weight(1f)) { showJsonModal = false }
                        JarvisActionBtn(config.label("saveLabel", "Save"), theme.accentSuccess, theme, Modifier.weight(1f)) {
                            runCatching { JSONObject(rawJsonDraft) }
                                .onSuccess { parsed ->
                                    commitConfig(JarvisRoomConfig(parsed), "RAW_JSON_SAVE")
                                    showJsonModal = false
                                    toast("Config hot-reloaded")
                                }
                                .onFailure { toast("Invalid JSON: ${it.message}") }
                        }
                    }
                }
            }
        }

        // Hardware-Backed Keystore API Keys Modal (never written to exported JSON)
        if (showVaultModal) {
            val slots = config.knownApiKeySlots()
            var drafts by remember(showVaultModal) {
                mutableStateOf(slots.associateWith { JarvisKeyVault.getSecret(context, it) })
            }
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                JarvisCard(theme, borderColor = theme.accentWarning) {
                    Text("Encrypted Keystore API Vault", color = theme.accentWarning, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
                    Text("Stored via Android Keystore AES-256-GCM (excluded from JSON exports).", color = theme.textMuted, fontSize = theme.chipSp.sp)
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        slots.forEach { slot ->
                            Column {
                                Text(slot, color = theme.textSecondary, fontSize = theme.chipSp.sp, fontFamily = FontFamily.Monospace)
                                JarvisTextField(
                                    value = drafts[slot].orEmpty(),
                                    onValueChange = { drafts = drafts + (slot to it) },
                                    placeholder = "Paste key for $slot",
                                    theme = theme,
                                    isSecret = true
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        JarvisActionBtn(config.label("closeLabel", "Close"), theme.textSecondary, theme, Modifier.weight(1f)) { showVaultModal = false }
                        JarvisActionBtn(config.label("saveLabel", "Save"), theme.accentSuccess, theme, Modifier.weight(1f)) {
                            drafts.forEach { (slot, value) -> JarvisKeyVault.putSecret(context, slot, value.trim()) }
                            ledger = JarvisConfigStore.appendLedger(context, ledger, "VAULT_KEYS", "MEDIUM", "OK", "Updated ${drafts.size} slot(s)")
                            showVaultModal = false
                            toast("Keys sealed in Keystore")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArcReactorOrbHeader(
    config: JarvisRoomConfig,
    state: JarvisAgentState,
    telemetry: JarvisTelemetrySnapshot,
    theme: JarvisThemeTokens
) {
    val coreColor = when (state) {
        JarvisAgentState.IDLE -> theme.orbCoreIdle
        JarvisAgentState.LISTENING -> theme.orbCoreListening
        JarvisAgentState.PLANNING -> theme.orbCorePlanning
        JarvisAgentState.EXECUTING -> theme.orbCoreExecuting
        JarvisAgentState.VERIFYING, JarvisAgentState.DONE -> theme.orbCoreVerifying
        JarvisAgentState.FAILOVER -> theme.orbCoreFailover
        JarvisAgentState.ERROR -> theme.orbCoreError
    }
    val stateLabel = when (state) {
        JarvisAgentState.IDLE -> config.label("stateIdle", "IDLE")
        JarvisAgentState.LISTENING -> config.label("stateListening", "LISTENING")
        JarvisAgentState.PLANNING -> config.label("statePlanning", "PLANNING")
        JarvisAgentState.EXECUTING -> config.label("stateExecuting", "EXECUTING")
        JarvisAgentState.VERIFYING -> config.label("stateVerifying", "VERIFYING")
        JarvisAgentState.FAILOVER -> config.label("stateFailover", "FAILOVER")
        JarvisAgentState.ERROR -> config.label("stateError", "ERROR")
        JarvisAgentState.DONE -> config.label("stateDone", "VERIFIED")
    }
    val inf = rememberInfiniteTransition(label = "jarvis_orb")
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(theme.orbRotationMs, easing = LinearEasing), RepeatMode.Restart),
        label = "orb_rot"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orb_pulse"
    )

    JarvisCard(theme, borderColor = coreColor.copy(alpha = 0.55f)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.size(theme.orbSizeDp.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(coreColor.copy(alpha = 0.10f), radius = r * 0.92f * pulse, center = center)
                    rotate(rot, pivot = center) {
                        for (i in 0 until 3) {
                            drawArc(
                                color = coreColor.copy(alpha = 0.9f),
                                startAngle = i * 120f,
                                sweepAngle = 68f,
                                useCenter = false,
                                topLeft = Offset(center.x - r * 0.82f, center.y - r * 0.82f),
                                size = Size(r * 1.64f, r * 1.64f),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                    rotate(-rot * 1.5f, pivot = center) {
                        for (i in 0 until 6) {
                            drawArc(
                                color = coreColor.copy(alpha = 0.55f),
                                startAngle = i * 60f,
                                sweepAngle = 28f,
                                useCenter = false,
                                topLeft = Offset(center.x - r * 0.58f, center.y - r * 0.58f),
                                size = Size(r * 1.16f, r * 1.16f),
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                    drawCircle(coreColor.copy(alpha = 0.25f), radius = r * 0.36f * pulse, center = center)
                    drawCircle(coreColor, radius = r * 0.20f, center = center)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CORE: $stateLabel", color = coreColor, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text("RAM: ${String.format(Locale.US, "%.0f", telemetry.ramUsedPct)}% (${telemetry.ramUsedMb}MB)", color = theme.textPrimary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                Text("BAT: ${String.format(Locale.US, "%.0f", telemetry.batteryPct)}% • ${String.format(Locale.US, "%.1f", telemetry.batteryTempC)}°C", color = theme.textSecondary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                Text("NET: ${telemetry.networkLabel}", color = if (telemetry.networkOnline) theme.accentSuccess else theme.accentDanger, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
                Text("DISK: ${String.format(Locale.US, "%.1f", telemetry.storageFreeGb)} GB free", color = theme.textSecondary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun McpToolCard(
    tool: JarvisMcpToolSpec,
    theme: JarvisThemeTokens,
    dryRun: Boolean,
    paramInputs: Map<String, String>,
    onParamChange: (String, String) -> Unit,
    onRun: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(theme.bgElevated)
            .border(1.dp, theme.borderSubtle, RoundedCornerShape(12.dp)).padding(10.dp)
    ) {
        Text("${tool.name} [${tool.protocol.uppercase(Locale.US)} • ${tool.riskLevel}]", color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold)
        Text(tool.description, color = theme.textSecondary, fontSize = theme.chipSp.sp)
        tool.params.forEach { p ->
            val key = "${tool.id}:${p.key}"
            Spacer(Modifier.height(6.dp))
            Text(p.label, color = theme.textMuted, fontSize = theme.chipSp.sp)
            JarvisTextField(paramInputs[key] ?: p.defaultValue, { onParamChange(key, it) }, p.label, theme)
        }
        Spacer(Modifier.height(8.dp))
        JarvisActionBtn(if (dryRun) "Dry-Run ${tool.toolName}" else "Call ${tool.toolName}", if (dryRun) theme.accentWarning else theme.accentPrimary, theme, Modifier.fillMaxWidth(), onRun)
    }
}

@Composable
private fun WebhookCard(
    hook: JarvisWebhookSpec,
    theme: JarvisThemeTokens,
    dryRun: Boolean,
    onRun: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(theme.bgElevated)
            .border(1.dp, theme.borderSubtle, RoundedCornerShape(12.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("${hook.name} [${hook.method} • ${hook.riskLevel}]", color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.SemiBold)
            Text(hook.description, color = theme.textSecondary, fontSize = theme.chipSp.sp)
        }
        JarvisActionBtn(if (dryRun) "Preview" else "Fire", if (dryRun) theme.accentWarning else theme.accentDanger, theme, onClick = onRun)
    }
}

@Composable
private fun TelemetryRow(label: String, value: String, frac: Double, tint: Color, theme: JarvisThemeTokens) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = theme.textSecondary, fontSize = theme.chipSp.sp, modifier = Modifier.weight(1f))
            Text(value, color = theme.textPrimary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)).background(theme.bgInput)) {
            Box(Modifier.fillMaxWidth(frac.toFloat().coerceIn(0.02f, 1f)).height(6.dp).clip(RoundedCornerShape(999.dp)).background(tint))
        }
    }
}

@Composable
private fun SparklineCanvas(values: List<Float>, minVal: Float, maxVal: Float, lineColor: Color, gridColor: Color) {
    Canvas(Modifier.fillMaxWidth().height(54.dp)) {
        val w = size.width
        val h = size.height
        drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = 1f)
        if (values.size < 2) return@Canvas
        val span = (maxVal - minVal).coerceAtLeast(1f)
        val stepX = w / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minVal) / span).coerceIn(0f, 1f)
            val y = h - (norm * (h - 6f)) - 3f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun JarvisCard(
    theme: JarvisThemeTokens,
    borderColor: Color = theme.borderSubtle,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
            .background(theme.bgSurface)
            .border(1.dp, borderColor, RoundedCornerShape(theme.cornerRadiusDp.dp))
            .padding(theme.cardPaddingDp.dp)
    ) {
        content()
    }
}

@Composable
private fun JarvisModuleHeader(
    title: String,
    theme: JarvisThemeTokens,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title, color = theme.textPrimary, fontSize = theme.bodySp.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        JarvisMiniChip("↑ JSON", theme.accentPrimary, theme, onExport)
        Spacer(Modifier.width(6.dp))
        JarvisMiniChip("↓ JSON", theme.accentSecondary, theme, onImport)
    }
}

@Composable
private fun JarvisMiniChip(text: String, tint: Color, theme: JarvisThemeTokens, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, color = tint, fontSize = theme.chipSp.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun JarvisActionBtn(
    text: String,
    tint: Color,
    theme: JarvisThemeTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = tint.copy(alpha = 0.2f), contentColor = tint),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text(text, fontSize = theme.chipSp.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun JarvisTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    theme: JarvisThemeTokens,
    singleLine: Boolean = true,
    isSecret: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.bgInput)
            .border(1.dp, theme.borderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = theme.textMuted, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace)
        }
        var secretVisible by remember { mutableStateOf(false) }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    visualTransformation = if (isSecret && !secretVisible) PasswordVisualTransformation() else VisualTransformation.None,
                    textStyle = TextStyle(color = theme.textPrimary, fontSize = theme.monoSp.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(theme.accentPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (isSecret) {
                Box(
                    modifier = Modifier.size(26.dp).clickable { secretVisible = !secretVisible },
                    contentAlignment = Alignment.Center
                ) {
                    YamrajEyeIcon(isVisible = secretVisible, tint = if (secretVisible) theme.accentPrimary else theme.textMuted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}


package com.yamraj.real.core.jarvis

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class JarvisTelemetrySnapshot(
    val timestamp: String,
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val ramUsedPct: Double,
    val batteryPct: Double,
    val batteryTempC: Double,
    val batteryVoltageMv: Int,
    val isCharging: Boolean,
    val storageUsedGb: Double,
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val networkLabel: String,
    val networkOnline: Boolean,
    val downKbps: Int,
    val upKbps: Int,
    val uptimeLabel: String
)

data class JarvisBrainResult(
    val ok: Boolean,
    val providerId: String,
    val providerName: String,
    val model: String,
    val text: String,
    val latencyMs: Long,
    val failoverTrace: List<String>
)

data class JarvisHttpResult(
    val ok: Boolean,
    val code: Int,
    val latencyMs: Long,
    val body: String,
    val redactedPreview: String
)

data class JarvisSentinelAlert(
    val ruleId: String,
    val name: String,
    val severity: String,
    val detail: String,
    val speak: Boolean
)

object JarvisTelemetryCollector {
    @SuppressLint("MissingPermission")
    fun collect(context: Context): JarvisTelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(mi) }
        val totalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availRamMb = (mi.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)
        val ramPct = (usedRamMb.toDouble() / totalRamMb.toDouble()) * 100.0

        val bIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = bIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batPct = if (level >= 0) (level.toDouble() / scale.toDouble()) * 100.0 else 0.0
        val tempTenths = bIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltMv = bIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val status = bIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalBytes = stat?.totalBytes?.toDouble() ?: 1.0
        val availBytes = stat?.availableBytes?.toDouble() ?: 0.0
        val gb = 1024.0 * 1024.0 * 1024.0
        val totalGb = totalBytes / gb
        val freeGb = availBytes / gb
        val usedGb = (totalGb - freeGb).coerceAtLeast(0.0)

        var netLabel = "Offline"
        var netOnline = false
        var downKbps = 0
        var upKbps = 0
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val active = cm.activeNetwork
                val caps = cm.getNetworkCapabilities(active)
                if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    netOnline = true
                    downKbps = caps.linkDownstreamBandwidthKbps
                    upKbps = caps.linkUpstreamBandwidthKbps
                    netLabel = when {
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular / 5G"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                        else -> "Connected"
                    }
                }
            }
        }

        val upSec = SystemClock.elapsedRealtime() / 1000L
        val upHrs = upSec / 3600L
        val upMin = (upSec % 3600L) / 60L

        return JarvisTelemetrySnapshot(
            timestamp = nowTimestamp(),
            ramUsedMb = usedRamMb,
            ramTotalMb = totalRamMb,
            ramUsedPct = ramPct,
            batteryPct = batPct,
            batteryTempC = tempTenths / 10.0,
            batteryVoltageMv = voltMv,
            isCharging = charging,
            storageUsedGb = usedGb,
            storageFreeGb = freeGb,
            storageTotalGb = totalGb,
            networkLabel = netLabel,
            networkOnline = netOnline,
            downKbps = downKbps,
            upKbps = upKbps,
            uptimeLabel = "${upHrs}h ${upMin}m"
        )
    }

    fun evaluateSentinel(config: JarvisRoomConfig, snap: JarvisTelemetrySnapshot): List<JarvisSentinelAlert> {
        return config.sentinelRules.filter { it.enabled }.mapNotNull { rule ->
            val current = when (rule.metric) {
                "batteryPct" -> snap.batteryPct
                "batteryTempC" -> snap.batteryTempC
                "ramUsedPct" -> snap.ramUsedPct
                "storageFreeGb" -> snap.storageFreeGb
                "networkOnline" -> if (snap.networkOnline) 1.0 else 0.0
                else -> return@mapNotNull null
            }
            val triggered = when (rule.op) {
                "<" -> current < rule.threshold
                "<=" -> current <= rule.threshold
                ">" -> current > rule.threshold
                ">=" -> current >= rule.threshold
                "==" -> kotlin.math.abs(current - rule.threshold) < 0.001
                else -> false
            }
            if (!triggered) null
            else JarvisSentinelAlert(
                ruleId = rule.id,
                name = rule.name,
                severity = rule.severity,
                detail = "${rule.metric} = ${String.format(Locale.US, "%.1f", current)} (${rule.op} ${rule.threshold})",
                speak = rule.speak
            )
        }
    }
}

object JarvisRouterEngine {

    private fun isSensitivePrompt(prompt: String, config: JarvisRoomConfig): Boolean {
        val low = prompt.lowercase(Locale.US)
        return config.sensitiveKeywords.any { low.contains(it) }
    }

    private fun orderedProviders(
        config: JarvisRoomConfig,
        prompt: String,
        needsVision: Boolean
    ): List<JarvisProviderSpec> {
        var list = config.providers.filter { it.enabled }
        if (needsVision) {
            val vis = list.filter { it.supportsVision || it.format == "local_offline" }
            if (vis.isNotEmpty()) list = vis
        }
        val preferLocal = config.hybridLocalFirst && isSensitivePrompt(prompt, config)
        return if (preferLocal) {
            list.sortedWith(compareBy<JarvisProviderSpec> { if (it.tier == "local") 0 else 1 }.thenBy { it.priority })
        } else {
            list.sortedBy { it.priority }
        }
    }

    suspend fun routePrompt(
        context: Context,
        config: JarvisRoomConfig,
        prompt: String,
        systemContext: String,
        visionBase64: String? = null,
        visionMime: String = "image/jpeg",
        onFailover: suspend (String) -> Unit = {}
    ): JarvisBrainResult = withContext(Dispatchers.IO) {
        val trace = mutableListOf<String>()
        val candidates = orderedProviders(config, prompt, !visionBase64.isNullOrBlank())
        val limit = config.maxFailoverRetries.coerceAtLeast(1)

        for ((idx, provider) in candidates.take(limit).withIndex()) {
            val t0 = SystemClock.elapsedRealtime()
            if (provider.format == "local_offline") {
                val reply = buildOfflineReply(prompt, systemContext, config)
                return@withContext JarvisBrainResult(
                    ok = true,
                    providerId = provider.id,
                    providerName = provider.name,
                    model = provider.model,
                    text = reply,
                    latencyMs = SystemClock.elapsedRealtime() - t0,
                    failoverTrace = trace
                )
            }
            val apiKey = JarvisKeyVault.getSecret(context, provider.apiKeySlot)
            val needsKey = provider.tier == "cloud" && provider.apiKeySlot.isNotBlank()
            if (needsKey && apiKey.isBlank()) {
                val msg = "${provider.name}: skipped (key missing in slot '${provider.apiKeySlot}')"
                trace.add(msg)
                withContext(Dispatchers.Main) { onFailover(msg) }
                continue
            }
            val call = runCatching {
                when (provider.format) {
                    "gemini_rest" -> callGeminiRest(provider, apiKey, prompt, systemContext, config, visionBase64, visionMime)
                    else -> callOpenAiCompat(provider, apiKey, prompt, systemContext, config, visionBase64, visionMime)
                }
            }
            val elapsed = SystemClock.elapsedRealtime() - t0
            if (call.isSuccess) {
                val text = call.getOrDefault("").trim()
                if (text.isNotBlank()) {
                    return@withContext JarvisBrainResult(
                        ok = true,
                        providerId = provider.id,
                        providerName = provider.name,
                        model = provider.model,
                        text = text,
                        latencyMs = elapsed,
                        failoverTrace = trace
                    )
                }
            }
            val errMsg = "${provider.name} failed (${call.exceptionOrNull()?.message ?: "empty"})"
            trace.add(errMsg)
            if (idx < candidates.size - 1) withContext(Dispatchers.Main) { onFailover(errMsg) }
        }

        val fallbackReply = buildOfflineReply(prompt, systemContext, config)
        JarvisBrainResult(
            ok = true,
            providerId = "offline_fallback",
            providerName = "Offline Engine",
            model = "local-deterministic-v1",
            text = fallbackReply,
            latencyMs = 1L,
            failoverTrace = trace
        )
    }

    private fun callGeminiRest(
        p: JarvisProviderSpec,
        apiKey: String,
        prompt: String,
        systemContext: String,
        config: JarvisRoomConfig,
        visionBase64: String?,
        visionMime: String
    ): String {
        val urlStr = p.urlTemplate.replace("{model}", p.model)
        val parts = JSONArray()
        parts.put(JSONObject().put("text", prompt))
        if (!visionBase64.isNullOrBlank()) {
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", visionMime).put("data", visionBase64)
                )
            )
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put("generationConfig", JSONObject().put("temperature", config.temperature).put("maxOutputTokens", config.maxTokens))
        if (systemContext.isNotBlank()) {
            body.put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemContext))))
        }
        val conn = (URL(urlStr).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = p.timeoutMs
            conn.readTimeout = p.timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            if (p.authHeader.isNotBlank() && apiKey.isNotBlank()) {
                conn.setRequestProperty(p.authHeader, p.authPrefix + apiKey)
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (code !in 200..299) error("HTTP $code: ${raw.take(180)}")
            val j = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
            val cand = j.optJSONArray("candidates")?.optJSONObject(0)
            val outParts = cand?.optJSONObject("content")?.optJSONArray("parts")
            return buildString {
                if (outParts != null) {
                    for (i in 0 until outParts.length()) {
                        append(outParts.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun callOpenAiCompat(
        p: JarvisProviderSpec,
        apiKey: String,
        prompt: String,
        systemContext: String,
        config: JarvisRoomConfig,
        visionBase64: String?,
        visionMime: String
    ): String {
        val messages = JSONArray()
        if (systemContext.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemContext))
        }
        if (!visionBase64.isNullOrBlank()) {
            val contentArr = JSONArray()
                .put(JSONObject().put("type", "text").put("text", prompt))
                .put(
                    JSONObject().put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:$visionMime;base64,$visionBase64"))
                )
            messages.put(JSONObject().put("role", "user").put("content", contentArr))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", prompt))
        }
        val body = JSONObject()
            .put("model", p.model)
            .put("messages", messages)
            .put("temperature", config.temperature)
            .put("max_tokens", config.maxTokens)

        val conn = (URL(p.urlTemplate).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = p.timeoutMs
            conn.readTimeout = p.timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            if (p.authHeader.isNotBlank() && apiKey.isNotBlank()) {
                conn.setRequestProperty(p.authHeader, p.authPrefix + apiKey)
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (code !in 200..299) error("HTTP $code: ${raw.take(180)}")
            val j = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
            return j.optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content", "").orEmpty()
        } finally {
            conn.disconnect()
        }
    }

    private fun buildOfflineReply(prompt: String, systemContext: String, config: JarvisRoomConfig): String {
        val ragHits = JarvisSemanticRag.rank(config.memory, prompt, config.topMemoryHits)
            .filter { it.second > 0.08 }
        val macroMatch = config.macros.firstOrNull {
            it.enabled && it.trigger.isNotBlank() && prompt.lowercase(Locale.US).contains(it.trigger.lowercase(Locale.US))
        }
        return buildString {
            append("[OFFLINE LOCAL ENGINE]\n")
            append("1. PLAN: Analyzed goal locally (add cloud/Ollama API keys in 'API Keys' to enable cloud or local AI models).\n")
            if (macroMatch != null) {
                append("2. MATCHED MACRO: ${macroMatch.name} (${macroMatch.steps.size} steps, risk=${macroMatch.riskLevel})\n")
            } else {
                append("2. ROUTING: ${if (isSensitivePrompt(prompt, config)) "Sensitive prompt -> Local-First lock" else "No active cloud key -> Offline Core"}\n")
            }
            if (ragHits.isNotEmpty()) {
                append("3. RAG CONTEXT MATCHES:\n")
                ragHits.forEach { (m, score) ->
                    append("   • ${m.title} (${String.format(Locale.US, "%.2f", score)}): ${m.content.take(110)}\n")
                }
            } else if (systemContext.isNotBlank()) {
                append("3. PERSONA ACTIVE: ${config.activePersona?.name ?: "Default"}\n")
            }
            append("4. VERIFY: Local pass complete. Configure Gemini / Groq / OpenRouter / Ollama key to run remote reasoning.")
        }.trim()
    }

    suspend fun discoverTopModel(
        provider: JarvisProviderSpec,
        apiKey: String
    ): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val rawUrl = provider.urlTemplate.trim()
        if (rawUrl.isBlank()) return@withContext null
        val isGemini = provider.format == "gemini_rest"
        val modelsUrl = when {
            isGemini -> {
                val base = rawUrl.substringBefore("/models/")
                "$base/models"
            }
            rawUrl.contains("/chat/completions") -> rawUrl.substringBefore("/chat/completions") + "/models"
            rawUrl.contains("/completions") -> rawUrl.substringBefore("/completions") + "/models"
            else -> rawUrl.trimEnd('/') + "/models"
        }
        val finalUrl = if (isGemini && provider.authHeader.isBlank() && apiKey.isNotBlank()) {
            val sep = if (modelsUrl.contains("?")) "&" else "?"
            "${modelsUrl}${sep}key=${apiKey.trim()}"
        } else {
            modelsUrl
        }
        runCatching {
            val conn = (java.net.URL(finalUrl).openConnection() as java.net.HttpURLConnection)
            try {
                conn.requestMethod = "GET"
                conn.connectTimeout = provider.timeoutMs.coerceIn(2000, 30000)
                conn.readTimeout = provider.timeoutMs.coerceIn(2000, 30000)
                conn.setRequestProperty("Accept", "application/json")
                if (provider.authHeader.isNotBlank() && apiKey.isNotBlank()) {
                    conn.setRequestProperty(provider.authHeader, provider.authPrefix + apiKey.trim())
                }
                val code = conn.responseCode
                if (code !in 200..299) return@withContext null
                val raw = conn.inputStream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
                val json = org.json.JSONObject(raw)
                val candidates = mutableListOf<String>()
                if (isGemini) {
                    val arr = json.optJSONArray("models")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val m = arr.optJSONObject(i) ?: continue
                            val methods = m.optJSONArray("supportedGenerationMethods")
                            var supportsGen = false
                            if (methods != null) {
                                for (j in 0 until methods.length()) {
                                    if (methods.optString(j) == "generateContent") {
                                        supportsGen = true
                                        break
                                    }
                                }
                            }
                            if (supportsGen) {
                                val name = m.optString("name").removePrefix("models/").trim()
                                if (name.isNotEmpty()) candidates.add(name)
                            }
                        }
                    }
                } else {
                    val arr = json.optJSONArray("data")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val m = arr.optJSONObject(i) ?: continue
                            val id = m.optString("id").trim()
                            if (id.isNotEmpty()) candidates.add(id)
                        }
                    }
                }
                val skip = listOf("embed", "whisper", "tts", "dall-e", "imagen", "moderation", "audio", "veo")
                val filtered = candidates.filter { c ->
                    val lc = c.lowercase()
                    skip.none { lc.contains(it) }
                }
                filtered.maxByOrNull { name ->
                    val n = name.lowercase()
                    var s = 0
                    if (n.contains("gemini")) {
                        if (n.contains("pro")) s += 30
                        if (n.contains("flash")) s += 20
                        if (n.contains("lite")) s -= 5
                    }
                    if (n.contains(":free")) s += 25
                    if (n.contains("70b") || n.contains("405b") || n.contains("72b")) s += 20
                    else if (n.contains("32b") || n.contains("27b")) s += 10
                    if (n.contains("instruct") || n.contains("versatile") || n.contains("chat")) s += 5
                    s
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun applyTemplate(template: String, params: Map<String, String>): String {
        var out = template
        params.forEach { (k, v) -> out = out.replace("{$k}", v) }
        return out
    }

    suspend fun executeHttp(
        context: Context,
        method: String,
        urlStr: String,
        body: String,
        authKeySlot: String,
        authHeader: String,
        authPrefix: String,
        headers: Map<String, String>,
        dryRun: Boolean,
        timeoutMs: Int = 15000
    ): JarvisHttpResult = withContext(Dispatchers.IO) {
        val redactedHeader = if (authHeader.isNotBlank() && authKeySlot.isNotBlank()) {
            "$authHeader: ${authPrefix}[REDACTED:$authKeySlot]"
        } else {
            "(no auth header)"
        }
        val preview = buildString {
            append("$method $urlStr\n")
            append("Header: $redactedHeader\n")
            headers.forEach { (k, v) -> append("$k: $v\n") }
            if (body.isNotBlank()) append("Body:\n$body")
        }.trim()

        if (dryRun) {
            return@withContext JarvisHttpResult(
                ok = true,
                code = 0,
                latencyMs = 0L,
                body = "SHADOW SANDBOX DRY-RUN — request blocked from network.\n\n$preview",
                redactedPreview = preview
            )
        }

        val t0 = SystemClock.elapsedRealtime()
        runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection)
            try {
                conn.requestMethod = method.uppercase(Locale.US)
                conn.connectTimeout = timeoutMs
                conn.readTimeout = timeoutMs
                headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                val secret = JarvisKeyVault.getSecret(context, authKeySlot)
                if (authHeader.isNotBlank() && secret.isNotBlank()) {
                    conn.setRequestProperty(authHeader, authPrefix + secret)
                }
                if (body.isNotBlank() && method.uppercase(Locale.US) in setOf("POST", "PUT", "PATCH")) {
                    conn.doOutput = true
                    if (!headers.keys.any { it.equals("Content-Type", ignoreCase = true) }) {
                        conn.setRequestProperty("Content-Type", "application/json")
                    }
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
                JarvisHttpResult(
                    ok = code in 200..299,
                    code = code,
                    latencyMs = SystemClock.elapsedRealtime() - t0,
                    body = raw.take(4000),
                    redactedPreview = preview
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            JarvisHttpResult(
                ok = false,
                code = -1,
                latencyMs = SystemClock.elapsedRealtime() - t0,
                body = "Request error: ${err.message}",
                redactedPreview = preview
            )
        }
    }

    fun evaluateRisk(config: JarvisRoomConfig, actionRisk: String): Boolean {
        if (!config.isSlotEnabled("zero_trust_gate", true)) return false
        val threshold = config.slotParam("zero_trust_gate", "requireApprovalAt", "HIGH").uppercase(Locale.US)
        val order = mapOf("LOW" to 1, "MEDIUM" to 2, "HIGH" to 3)
        return (order[actionRisk.uppercase(Locale.US)] ?: 1) >= (order[threshold] ?: 3)
    }

    fun isPinRequired(config: JarvisRoomConfig): Boolean {
        val hash = config.slotParam("zero_trust_gate", "pinHash", "")
        return config.isSlotEnabled("zero_trust_gate", true) && hash.isNotBlank()
    }

    fun verifyPin(config: JarvisRoomConfig, enteredPin: String): Boolean {
        val expected = config.slotParam("zero_trust_gate", "pinHash", "")
        return expected.isNotBlank() && verifyJarvisPin(enteredPin.trim(), expected)
    }
}

private const val JARVIS_PIN_PREFIX = "pbkdf2$"
private const val JARVIS_PIN_ITERS = 210_000
private const val JARVIS_PIN_SALT_BYTES = 16
private const val JARVIS_PIN_KEY_BITS = 256

fun hashJarvisPin(rawPin: String): String {
    val chars = rawPin.trim().toCharArray()
    val salt = ByteArray(JARVIS_PIN_SALT_BYTES)
    java.security.SecureRandom().nextBytes(salt)
    return try {
        val spec = javax.crypto.spec.PBEKeySpec(chars, salt, JARVIS_PIN_ITERS, JARVIS_PIN_KEY_BITS)
        val key = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        val saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)
        val keyB64 = android.util.Base64.encodeToString(key, android.util.Base64.NO_WRAP)
        "$JARVIS_PIN_PREFIX$JARVIS_PIN_ITERS\$$saltB64\$$keyB64"
    } finally {
        chars.fill('\u0000')
    }
}

fun verifyJarvisPin(enteredPin: String, stored: String): Boolean {
    val cleanStored = stored.trim()
    val cleanEntered = enteredPin.trim()
    if (cleanStored.isEmpty() || cleanEntered.isEmpty()) return false
    if (cleanStored.startsWith(JARVIS_PIN_PREFIX)) {
        val parts = cleanStored.split('$')
        if (parts.size != 4) return false
        val iters = parts[1].toIntOrNull()?.coerceIn(10_000, 500_000) ?: return false
        val salt = runCatching { android.util.Base64.decode(parts[2], android.util.Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { android.util.Base64.decode(parts[3], android.util.Base64.NO_WRAP) }.getOrNull() ?: return false
        val chars = cleanEntered.toCharArray()
        return try {
            val spec = javax.crypto.spec.PBEKeySpec(chars, salt, iters, expected.size * 8)
            val actual = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            spec.clearPassword()
            java.security.MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        } finally {
            chars.fill('\u0000')
        }
    }
    val legacyActual = sha256Hex(cleanEntered).toByteArray(Charsets.UTF_8)
    val legacyExpected = cleanStored.toByteArray(Charsets.UTF_8)
    return java.security.MessageDigest.isEqual(legacyActual, legacyExpected)
}

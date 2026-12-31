package com.yamraj.real.core.jarvis

import android.content.Context
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.sqrt

fun JSONObject.safeStr(key: String, fallback: String = ""): String =
    if (!has(key) || isNull(key)) fallback else optString(key, fallback)

fun parseHexColor(hex: String, fallback: Color = Color(0xFF0D1117)): Color =
    runCatching {
        val clean = if (hex.startsWith("#")) hex else "#$hex"
        Color(android.graphics.Color.parseColor(clean))
    }.getOrDefault(fallback)

fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(Locale.US, it) }
}

fun nowTimestamp(): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

data class JarvisThemeTokens(
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val bgInput: Color,
    val borderSubtle: Color,
    val borderAccent: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentSuccess: Color,
    val accentWarning: Color,
    val accentDanger: Color,
    val accentFailover: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val orbCoreIdle: Color,
    val orbCoreListening: Color,
    val orbCorePlanning: Color,
    val orbCoreExecuting: Color,
    val orbCoreVerifying: Color,
    val orbCoreFailover: Color,
    val orbCoreError: Color,
    val cornerRadiusDp: Int,
    val cardPaddingDp: Int,
    val screenPaddingDp: Int,
    val orbSizeDp: Int,
    val orbRotationMs: Int,
    val titleSp: Int,
    val subtitleSp: Int,
    val bodySp: Int,
    val monoSp: Int,
    val chipSp: Int
) {
    companion object {
        fun fromJson(o: JSONObject?): JarvisThemeTokens {
            val j = o ?: JSONObject()
            return JarvisThemeTokens(
                bgCanvas = parseHexColor(j.safeStr("bgCanvas", "#0D1117")),
                bgSurface = parseHexColor(j.safeStr("bgSurface", "#131922"), Color(0xFF131922)),
                bgElevated = parseHexColor(j.safeStr("bgElevated", "#1A2230"), Color(0xFF1A2230)),
                bgInput = parseHexColor(j.safeStr("bgInput", "#0B0F14"), Color(0xFF0B0F14)),
                borderSubtle = parseHexColor(j.safeStr("borderSubtle", "#233042"), Color(0xFF233042)),
                borderAccent = parseHexColor(j.safeStr("borderAccent", "#00D4FF"), Color(0xFF00D4FF)),
                accentPrimary = parseHexColor(j.safeStr("accentPrimary", "#00D4FF"), Color(0xFF00D4FF)),
                accentSecondary = parseHexColor(j.safeStr("accentSecondary", "#38BDF8"), Color(0xFF38BDF8)),
                accentSuccess = parseHexColor(j.safeStr("accentSuccess", "#22C55E"), Color(0xFF22C55E)),
                accentWarning = parseHexColor(j.safeStr("accentWarning", "#F59E0B"), Color(0xFFF59E0B)),
                accentDanger = parseHexColor(j.safeStr("accentDanger", "#EF4444"), Color(0xFFEF4444)),
                accentFailover = parseHexColor(j.safeStr("accentFailover", "#A855F7"), Color(0xFFA855F7)),
                textPrimary = parseHexColor(j.safeStr("textPrimary", "#E6EDF3"), Color(0xFFE6EDF3)),
                textSecondary = parseHexColor(j.safeStr("textSecondary", "#8B949E"), Color(0xFF8B949E)),
                textMuted = parseHexColor(j.safeStr("textMuted", "#5A6577"), Color(0xFF5A6577)),
                orbCoreIdle = parseHexColor(j.safeStr("orbCoreIdle", "#00D4FF"), Color(0xFF00D4FF)),
                orbCoreListening = parseHexColor(j.safeStr("orbCoreListening", "#22C55E"), Color(0xFF22C55E)),
                orbCorePlanning = parseHexColor(j.safeStr("orbCorePlanning", "#38BDF8"), Color(0xFF38BDF8)),
                orbCoreExecuting = parseHexColor(j.safeStr("orbCoreExecuting", "#F59E0B"), Color(0xFFF59E0B)),
                orbCoreVerifying = parseHexColor(j.safeStr("orbCoreVerifying", "#10B981"), Color(0xFF10B981)),
                orbCoreFailover = parseHexColor(j.safeStr("orbCoreFailover", "#A855F7"), Color(0xFFA855F7)),
                orbCoreError = parseHexColor(j.safeStr("orbCoreError", "#EF4444"), Color(0xFFEF4444)),
                cornerRadiusDp = j.optInt("cornerRadiusDp", 16).coerceIn(6, 32),
                cardPaddingDp = j.optInt("cardPaddingDp", 14).coerceIn(6, 28),
                screenPaddingDp = j.optInt("screenPaddingDp", 14).coerceIn(6, 28),
                orbSizeDp = j.optInt("orbSizeDp", 132).coerceIn(84, 220),
                orbRotationMs = j.optInt("orbRotationMs", 6400).coerceIn(1500, 18000),
                titleSp = j.optInt("titleSp", 20).coerceIn(14, 30),
                subtitleSp = j.optInt("subtitleSp", 12).coerceIn(9, 18),
                bodySp = j.optInt("bodySp", 13).coerceIn(10, 20),
                monoSp = j.optInt("monoSp", 12).coerceIn(9, 18),
                chipSp = j.optInt("chipSp", 11).coerceIn(8, 16)
            )
        }
    }
}

data class JarvisTabSpec(
    val id: String,
    val title: String,
    val glyph: String,
    val enabled: Boolean
)

data class JarvisProviderSpec(
    val id: String,
    val name: String,
    val tier: String,
    val format: String,
    val urlTemplate: String,
    val authHeader: String,
    val authPrefix: String,
    val model: String,
    val apiKeySlot: String,
    val timeoutMs: Int,
    val priority: Int,
    val supportsVision: Boolean,
    val enabled: Boolean
)

data class JarvisPersonaSpec(
    val id: String,
    val name: String,
    val badge: String,
    val systemPrompt: String
)

data class JarvisParamSpec(
    val key: String,
    val label: String,
    val defaultValue: String
)

data class JarvisMcpToolSpec(
    val id: String,
    val name: String,
    val protocol: String,
    val endpoint: String,
    val method: String,
    val toolName: String,
    val authKeySlot: String,
    val authHeader: String,
    val authPrefix: String,
    val riskLevel: String,
    val description: String,
    val params: List<JarvisParamSpec>,
    val enabled: Boolean
)

data class JarvisWebhookSpec(
    val id: String,
    val name: String,
    val method: String,
    val url: String,
    val bodyTemplate: String,
    val authKeySlot: String,
    val authHeader: String,
    val authPrefix: String,
    val riskLevel: String,
    val description: String,
    val headers: Map<String, String>,
    val enabled: Boolean
)

data class JarvisMacroStep(
    val type: String,
    val value: String
)

data class JarvisMacroSpec(
    val id: String,
    val name: String,
    val trigger: String,
    val riskLevel: String,
    val description: String,
    val steps: List<JarvisMacroStep>,
    val enabled: Boolean
)

data class JarvisMemoryEntry(
    val id: String,
    val title: String,
    val content: String,
    val tags: List<String>,
    val pinned: Boolean
)

data class JarvisSentinelRule(
    val id: String,
    val name: String,
    val metric: String,
    val op: String,
    val threshold: Double,
    val severity: String,
    val speak: Boolean,
    val enabled: Boolean
)

data class JarvisPhase2Slot(
    val id: String,
    val name: String,
    val badge: String,
    val description: String,
    val riskLevel: String,
    val enabled: Boolean,
    val params: Map<String, String>
)

data class JarvisAuditEntry(
    val id: String,
    val timestamp: String,
    val action: String,
    val risk: String,
    val status: String,
    val detail: String,
    val prevHash: String,
    val hash: String
)

data class JarvisChatEntry(
    val id: String,
    val timestamp: String,
    val role: String,
    val brainTag: String,
    val text: String,
    val latencyMs: Long = 0L,
    val riskTag: String = ""
)

data class JarvisPendingApproval(
    val id: String,
    val title: String,
    val summary: String,
    val previewPayload: String,
    val riskLevel: String,
    val onApproveKey: String
)

enum class JarvisAgentState {
    IDLE, LISTENING, PLANNING, EXECUTING, VERIFYING, FAILOVER, ERROR, DONE
}

data class JarvisRoomConfig(
    val raw: JSONObject
) {
    val theme: JarvisThemeTokens get() = JarvisThemeTokens.fromJson(raw.optJSONObject("theme"))

    fun label(key: String, fallback: String = key): String =
        raw.optJSONObject("labels")?.safeStr(key, fallback) ?: fallback

    val tabs: List<JarvisTabSpec>
        get() {
            val arr = raw.optJSONArray("tabs") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                JarvisTabSpec(
                    id = o.safeStr("id"),
                    title = o.safeStr("title"),
                    glyph = o.safeStr("glyph", "•"),
                    enabled = o.optBoolean("enabled", true)
                )
            }.filter { it.enabled && it.id.isNotBlank() }
        }

    val voiceLocale: String get() = raw.optJSONObject("voice")?.safeStr("localeTag", "en-IN") ?: "en-IN"
    val voiceRate: Float get() = (raw.optJSONObject("voice")?.optDouble("speechRate", 1.0) ?: 1.0).toFloat()
    val voicePitch: Float get() = (raw.optJSONObject("voice")?.optDouble("pitch", 1.0) ?: 1.0).toFloat()
    val voiceAutoSend: Boolean get() = raw.optJSONObject("voice")?.optBoolean("autoSendTranscript", false) ?: false
    val voiceAutoSpeak: Boolean get() = raw.optJSONObject("voice")?.optBoolean("autoSpeakReply", false) ?: false
    val voicePromptHint: String get() = raw.optJSONObject("voice")?.safeStr("promptHint", "") ?: ""

    val hybridLocalFirst: Boolean get() = raw.optJSONObject("agentSettings")?.optBoolean("hybridLocalFirst", true) ?: true
    val maxFailoverRetries: Int get() = raw.optJSONObject("agentSettings")?.optInt("maxFailoverRetries", 4) ?: 4
    val temperature: Double get() = raw.optJSONObject("agentSettings")?.optDouble("temperature", 0.35) ?: 0.35
    val maxTokens: Int get() = raw.optJSONObject("agentSettings")?.optInt("maxTokens", 900) ?: 900
    val maxVisionBytes: Int get() = raw.optJSONObject("agentSettings")?.optInt("maxVisionBytes", 1200000) ?: 1200000
    val topMemoryHits: Int get() = raw.optJSONObject("agentSettings")?.optInt("topMemoryHits", 4) ?: 4
    val activePersonaId: String get() = raw.optJSONObject("agentSettings")?.safeStr("activePersonaId", "") ?: ""
    val sensitiveKeywords: List<String>
        get() {
            val arr = raw.optJSONObject("agentSettings")?.optJSONArray("sensitiveKeywords") ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it).lowercase(Locale.US) }.filter { it.isNotBlank() }
        }

    val providers: List<JarvisProviderSpec>
        get() {
            val arr = raw.optJSONArray("providers") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                JarvisProviderSpec(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    tier = o.safeStr("tier", "cloud"),
                    format = o.safeStr("format", "openai_compat"),
                    urlTemplate = o.safeStr("urlTemplate"),
                    authHeader = o.safeStr("authHeader"),
                    authPrefix = o.safeStr("authPrefix"),
                    model = o.safeStr("model"),
                    apiKeySlot = o.safeStr("apiKeySlot"),
                    timeoutMs = o.optInt("timeoutMs", 15000).coerceIn(1500, 60000),
                    priority = o.optInt("priority", 10),
                    supportsVision = o.optBoolean("supportsVision", false),
                    enabled = o.optBoolean("enabled", true)
                )
            }.sortedBy { it.priority }
        }

    val personas: List<JarvisPersonaSpec>
        get() {
            val arr = raw.optJSONArray("personas") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                JarvisPersonaSpec(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    badge = o.safeStr("badge"),
                    systemPrompt = o.safeStr("systemPrompt")
                )
            }
        }

    val activePersona: JarvisPersonaSpec?
        get() = personas.firstOrNull { it.id == activePersonaId } ?: personas.firstOrNull()

    val telemetryPollMs: Long get() = (raw.optJSONObject("telemetry")?.optLong("pollIntervalMs", 2500L) ?: 2500L).coerceIn(1000L, 15000L)
    val telemetryWindow: Int get() = (raw.optJSONObject("telemetry")?.optInt("sparklineWindow", 28) ?: 28).coerceIn(8, 80)
    val telemetryAutoPoll: Boolean get() = raw.optJSONObject("telemetry")?.optBoolean("autoPoll", true) ?: true

    val mcpTools: List<JarvisMcpToolSpec>
        get() {
            val arr = raw.optJSONArray("mcp") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val pArr = o.optJSONArray("params") ?: JSONArray()
                val params = (0 until pArr.length()).mapNotNull { j ->
                    val po = pArr.optJSONObject(j) ?: return@mapNotNull null
                    JarvisParamSpec(po.safeStr("key"), po.safeStr("label"), po.safeStr("defaultValue"))
                }
                JarvisMcpToolSpec(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    protocol = o.safeStr("protocol", "rest"),
                    endpoint = o.safeStr("endpoint"),
                    method = o.safeStr("method", "GET"),
                    toolName = o.safeStr("toolName"),
                    authKeySlot = o.safeStr("authKeySlot"),
                    authHeader = o.safeStr("authHeader"),
                    authPrefix = o.safeStr("authPrefix"),
                    riskLevel = o.safeStr("riskLevel", "LOW").uppercase(Locale.US),
                    description = o.safeStr("description"),
                    params = params,
                    enabled = o.optBoolean("enabled", true)
                )
            }
        }

    val webhooks: List<JarvisWebhookSpec>
        get() {
            val arr = raw.optJSONArray("webhooks") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val ho = o.optJSONObject("headers") ?: JSONObject()
                val hMap = mutableMapOf<String, String>()
                val keys = ho.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    hMap[k] = ho.safeStr(k)
                }
                JarvisWebhookSpec(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    method = o.safeStr("method", "GET").uppercase(Locale.US),
                    url = o.safeStr("url"),
                    bodyTemplate = o.safeStr("bodyTemplate"),
                    authKeySlot = o.safeStr("authKeySlot"),
                    authHeader = o.safeStr("authHeader"),
                    authPrefix = o.safeStr("authPrefix"),
                    riskLevel = o.safeStr("riskLevel", "LOW").uppercase(Locale.US),
                    description = o.safeStr("description"),
                    headers = hMap,
                    enabled = o.optBoolean("enabled", true)
                )
            }
        }

    val macros: List<JarvisMacroSpec>
        get() {
            val arr = raw.optJSONArray("macros") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val sArr = o.optJSONArray("steps") ?: JSONArray()
                val steps = (0 until sArr.length()).mapNotNull { j ->
                    val so = sArr.optJSONObject(j) ?: return@mapNotNull null
                    JarvisMacroStep(so.safeStr("type"), so.safeStr("value"))
                }
                JarvisMacroSpec(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    trigger = o.safeStr("trigger"),
                    riskLevel = o.safeStr("riskLevel", "LOW").uppercase(Locale.US),
                    description = o.safeStr("description"),
                    steps = steps,
                    enabled = o.optBoolean("enabled", true)
                )
            }
        }

    val memory: List<JarvisMemoryEntry>
        get() {
            val arr = raw.optJSONArray("memory") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val tArr = o.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tArr.length()).map { tArr.optString(it) }.filter { it.isNotBlank() }
                JarvisMemoryEntry(
                    id = o.safeStr("id", UUID.randomUUID().toString()),
                    title = o.safeStr("title"),
                    content = o.safeStr("content"),
                    tags = tags,
                    pinned = o.optBoolean("pinned", false)
                )
            }
        }

    val sentinelRules: List<JarvisSentinelRule>
        get() {
            val arr = raw.optJSONObject("sentinel")?.optJSONArray("rules") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                JarvisSentinelRule(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    metric = o.safeStr("metric"),
                    op = o.safeStr("op", ">"),
                    threshold = o.optDouble("threshold", 0.0),
                    severity = o.safeStr("severity", "MEDIUM").uppercase(Locale.US),
                    speak = o.optBoolean("speak", false),
                    enabled = o.optBoolean("enabled", true)
                )
            }
        }

    val phase2Slots: List<JarvisPhase2Slot>
        get() {
            val arr = raw.optJSONArray("phase2Slots") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val po = o.optJSONObject("params") ?: JSONObject()
                val pMap = mutableMapOf<String, String>()
                val keys = po.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    pMap[k] = po.safeStr(k)
                }
                JarvisPhase2Slot(
                    id = o.safeStr("id"),
                    name = o.safeStr("name"),
                    badge = o.safeStr("badge"),
                    description = o.safeStr("description"),
                    riskLevel = o.safeStr("riskLevel", "LOW").uppercase(Locale.US),
                    enabled = o.optBoolean("enabled", false),
                    params = pMap
                )
            }
        }

    fun isSlotEnabled(slotId: String, fallback: Boolean = false): Boolean =
        phase2Slots.firstOrNull { it.id == slotId }?.enabled ?: fallback

    fun slotParam(slotId: String, key: String, fallback: String = ""): String =
        phase2Slots.firstOrNull { it.id == slotId }?.params?.get(key) ?: fallback

    fun mutate(block: (JSONObject) -> Unit): JarvisRoomConfig {
        val copy = runCatching { JSONObject(raw.toString()) }.getOrElse { JSONObject() }
        block(copy)
        return JarvisRoomConfig(copy)
    }

    fun extractModule(moduleKey: String): JSONObject {
        val out = JSONObject()
        out.put("_schema", "yamraj.jarvis_module.v1")
        out.put("_module", moduleKey)
        if (raw.has(moduleKey)) {
            out.put("data", raw.get(moduleKey))
        }
        return out
    }

    fun mergeModule(moduleKey: String, incoming: JSONObject): JarvisRoomConfig {
        val copy = runCatching { JSONObject(raw.toString()) }.getOrElse { JSONObject() }
        val payload = if (incoming.has("data")) incoming.get("data") else incoming
        copy.put(moduleKey, payload)
        return JarvisRoomConfig(copy)
    }

    fun knownApiKeySlots(): List<String> {
        val set = linkedSetOf<String>()
        providers.mapNotNullTo(set) { it.apiKeySlot.takeIf { s -> s.isNotBlank() } }
        mcpTools.mapNotNullTo(set) { it.authKeySlot.takeIf { s -> s.isNotBlank() } }
        webhooks.mapNotNullTo(set) { it.authKeySlot.takeIf { s -> s.isNotBlank() } }
        raw.optJSONObject("sentinel")?.optJSONObject("githubWatch")?.safeStr("apiKeySlot")
            ?.takeIf { it.isNotBlank() }?.let { set.add(it) }
        return set.toList()
    }
}

object JarvisKeyVault {
    private const val PREFS = "jarvis_key_vault_prefs"
    private const val KEY_ALIAS = "yamraj_jarvis_aes_key"

    private fun getOrCreateKey(): SecretKey? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        return runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            gen.init(spec)
            gen.generateKey()
        }.getOrNull()
    }

    fun putSecret(context: Context, slot: String, value: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (value.isBlank()) {
            prefs.edit().remove(slot).apply()
            return
        }
        val key = getOrCreateKey()
        val stored = if (key != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
                val ct = Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
                "enc:$iv:$ct"
            }.getOrElse { "plain:" + Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) }
        } else {
            "plain:" + Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
        prefs.edit().putString(slot, stored).apply()
    }

    fun getSecret(context: Context, slot: String): String {
        if (slot.isBlank()) return ""
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(slot, "") ?: ""
        if (raw.isBlank()) return ""
        if (raw.startsWith("plain:")) {
            return runCatching {
                String(Base64.decode(raw.removePrefix("plain:"), Base64.NO_WRAP), Charsets.UTF_8)
            }.getOrDefault("")
        }
        if (raw.startsWith("enc:")) {
            val parts = raw.split(":")
            if (parts.size != 3) return ""
            val key = getOrCreateKey() ?: return ""
            return runCatching {
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val ct = Base64.decode(parts[2], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(ct), Charsets.UTF_8)
            }.getOrDefault("")
        }
        return ""
    }
}

object JarvisConfigStore {
    private const val DIR_NAME = "jarvis_room"
    private const val CONFIG_FILE = "jarvis_room_config.json"
    private const val LEDGER_FILE = "audit_ledger.json"

    private fun baseDir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }
    private fun configFile(context: Context): File = File(baseDir(context), CONFIG_FILE)
    private fun ledgerFile(context: Context): File = File(baseDir(context), LEDGER_FILE)

    fun loadAssetSeed(context: Context): JSONObject = runCatching {
        val text = context.assets.open(CONFIG_FILE).bufferedReader(Charsets.UTF_8).readText()
        JSONObject(text)
    }.getOrElse { JSONObject() }

    fun loadConfig(context: Context): JarvisRoomConfig {
        val f = configFile(context)
        if (!f.exists() || f.length() == 0L) {
            val seed = loadAssetSeed(context)
            runCatching { f.writeText(seed.toString(2), Charsets.UTF_8) }
            return JarvisRoomConfig(seed)
        }
        return runCatching {
            val parsed = JSONObject(f.readText(Charsets.UTF_8))
            val migrated = migrateIfNeeded(context, parsed)
            if (migrated) {
                runCatching { f.writeText(parsed.toString(2), Charsets.UTF_8) }
            }
            JarvisRoomConfig(parsed)
        }.getOrElse {
            JarvisRoomConfig(loadAssetSeed(context))
        }
    }


    private fun migrateIfNeeded(context: Context, root: JSONObject): Boolean {
        val targetVer = "1.2.0"
        if (root.optString("_version", "1.0.0") == targetVer) return false
        val seed = loadAssetSeed(context)
        val seedLabels = seed.optJSONObject("labels")
        if (seedLabels != null) {
            val curLabels = root.optJSONObject("labels") ?: JSONObject().also { root.put("labels", it) }
            val keys = seedLabels.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                curLabels.put(k, seedLabels.optString(k))
            }
        }
        val tabNames = mapOf(
            "agent" to "Chat",
            "telemetry" to "Telemetry",
            "mcp" to "Tools & Hooks",
            "macros" to "Workflows",
            "memory" to "Memory",
            "sentinel" to "Monitors"
        )
        root.optJSONArray("tabs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                tabNames[o.optString("id")]?.let { o.put("title", it) }
            }
        }
        val providerNames = mapOf(
            "Gemini Frontier" to "Gemini",
            "Groq Fast Cloud" to "Groq",
            "OpenRouter Router" to "OpenRouter",
            "Local Ollama Bridge" to "Ollama (Local)",
            "Offline Tactical Engine" to "Offline Engine"
        )
        val staleDefaults = setOf(
            "gemini-3.5-flash-lite",
            "llama-3.3-70b-versatile",
            "meta-llama/llama-3.3-70b-instruct:free",
            "qwen2.5:3b"
        )
        root.optJSONArray("providers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val nm = o.optString("name")
                providerNames[nm]?.let { o.put("name", it) }
                val slot = o.optString("apiKeySlot")
                val hasKey = slot.isNotBlank() && JarvisKeyVault.getSecret(context, slot).isNotBlank()
                if (!hasKey && o.optString("model") in staleDefaults) {
                    o.put("model", "")
                }
            }
        }
        root.optJSONArray("personas")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("id") == "stark_tactical" && o.optString("name") == "Stark Tactical") {
                    o.put("name", "General Assistant")
                    o.put("badge", "AI")
                }
            }
        }
        root.optJSONArray("webhooks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("id") == "hook_health_ping" && o.optString("url").contains("httpbin.org")) {
                    o.put("name", "Custom Health Check")
                    o.put("url", "")
                    o.put("enabled", false)
                }
            }
        }
        val slotUpdates = mapOf(
            "multi_agent_swarm" to ("Multi-Agent Mode" to "Beta"),
            "self_healing_autopilot" to ("Build Patch Assistant" to "Beta"),
            "shadow_sandbox" to ("Dry-Run Preview" to "Active"),
            "auto_skill_synthesizer" to ("Workflow Suggestions" to "Active"),
            "zero_trust_gate" to ("Action Approval Gate" to "Active")
        )
        root.optJSONArray("phase2Slots")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                slotUpdates[o.optString("id")]?.let { (nm, badge) ->
                    o.put("name", nm)
                    o.put("badge", badge)
                }
            }
        }
        root.put("_version", targetVer)
        return true
    }

    fun saveConfig(context: Context, config: JarvisRoomConfig): Result<Unit> = runCatching {
        configFile(context).writeText(config.raw.toString(2), Charsets.UTF_8)
    }

    fun resetToSeed(context: Context): JarvisRoomConfig {
        val seed = loadAssetSeed(context)
        runCatching { configFile(context).writeText(seed.toString(2), Charsets.UTF_8) }
        return JarvisRoomConfig(seed)
    }

    fun loadLedger(context: Context): List<JarvisAuditEntry> = runCatching {
        val f = ledgerFile(context)
        if (!f.exists()) return emptyList()
        val arr = JSONArray(f.readText(Charsets.UTF_8))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            JarvisAuditEntry(
                id = o.safeStr("id"),
                timestamp = o.safeStr("timestamp"),
                action = o.safeStr("action"),
                risk = o.safeStr("risk"),
                status = o.safeStr("status"),
                detail = o.safeStr("detail"),
                prevHash = o.safeStr("prevHash"),
                hash = o.safeStr("hash")
            )
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun appendLedger(
        context: Context,
        current: List<JarvisAuditEntry>,
        action: String,
        risk: String,
        status: String,
        detail: String
    ): List<JarvisAuditEntry> {
        val prev = current.firstOrNull()?.hash ?: "GENESIS"
        val ts = nowTimestamp()
        val id = UUID.randomUUID().toString().take(8)
        val digest = sha256Hex("$prev|$ts|$action|$risk|$status|$detail").take(16)
        val entry = JarvisAuditEntry(id, ts, action, risk, status, detail.take(260), prev, digest)
        val updated = (listOf(entry) + current).take(120)
        runCatching {
            val arr = JSONArray()
            updated.forEach { e ->
                arr.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("timestamp", e.timestamp)
                        .put("action", e.action)
                        .put("risk", e.risk)
                        .put("status", e.status)
                        .put("detail", e.detail)
                        .put("prevHash", e.prevHash)
                        .put("hash", e.hash)
                )
            }
            ledgerFile(context).writeText(arr.toString(2), Charsets.UTF_8)
        }
        return updated
    }

    fun writeJsonUri(context: Context, uri: Uri, json: JSONObject): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open output stream")
    }

    fun readJsonUri(context: Context, uri: Uri): Result<JSONObject> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { inp ->
            inp.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Cannot open input stream")
        JSONObject(text)
    }

    fun exportPackZip(context: Context, uri: Uri, config: JarvisRoomConfig, ledger: List<JarvisAuditEntry>): Result<Int> =
        runCatching {
            var count = 0
            context.contentResolver.openOutputStream(uri)?.use { raw ->
                ZipOutputStream(raw).use { zos ->
                    fun putEntry(name: String, content: String) {
                        zos.putNextEntry(ZipEntry(name))
                        zos.write(content.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                        count++
                    }
                    putEntry("jarvis_room/jarvis_room_config.json", config.raw.toString(2))
                    listOf("providers", "personas", "mcp", "webhooks", "macros", "memory", "sentinel", "phase2Slots", "theme")
                        .forEach { key ->
                            putEntry("jarvis_room/modules/$key.json", config.extractModule(key).toString(2))
                        }
                    val ledgerArr = JSONArray()
                    ledger.forEach { e ->
                        ledgerArr.put(
                            JSONObject()
                                .put("id", e.id).put("timestamp", e.timestamp)
                                .put("action", e.action).put("risk", e.risk)
                                .put("status", e.status).put("detail", e.detail)
                                .put("prevHash", e.prevHash).put("hash", e.hash)
                        )
                    }
                    putEntry("jarvis_room/audit_ledger.json", ledgerArr.toString(2))
                }
            } ?: error("Cannot open zip output stream")
            count
        }

    fun importPackZip(context: Context, uri: Uri): Result<Pair<JarvisRoomConfig, Int>> = runCatching {
        var configJson: JSONObject? = null
        var importedEntries = 0
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".json")) {
                        val baos = ByteArrayOutputStream()
                        zis.copyTo(baos)
                        val text = baos.toString("UTF-8")
                        if (entry.name.endsWith("jarvis_room_config.json")) {
                            configJson = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
                            importedEntries++
                        } else if (entry.name.endsWith("audit_ledger.json")) {
                            runCatching { ledgerFile(context).writeText(text, Charsets.UTF_8) }
                            importedEntries++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Cannot open zip input stream")
        val finalJson = configJson ?: error("jarvis_room_config.json missing in archive")
        val cfg = JarvisRoomConfig(finalJson)
        saveConfig(context, cfg)
        cfg to importedEntries
    }
}

object JarvisSemanticRag {
    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "have",
        "has", "you", "your", "can", "not", "but", "into", "about", "what", "how",
        "hai", "ko", "ke", "ki", "ka", "se", "me", "mein", "par", "aur", "ye", "wo"
    )

    private fun tokenize(text: String): List<String> =
        text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_#]+"), " ")
            .split(" ")
            .filter { it.length >= 2 && it !in stopWords }

    fun rank(entries: List<JarvisMemoryEntry>, query: String, topK: Int): List<Pair<JarvisMemoryEntry, Double>> {
        if (entries.isEmpty()) return emptyList()
        val qTokens = tokenize(query)
        if (qTokens.isEmpty()) {
            return entries.sortedByDescending { it.pinned }.take(topK).map { it to if (it.pinned) 1.0 else 0.1 }
        }
        val qFreq = qTokens.groupingBy { it }.eachCount().mapValues { it.value.toDouble() }
        val qNorm = sqrt(qFreq.values.sumOf { it * it }).coerceAtLeast(1e-6)

        return entries.map { item ->
            val docText = "${item.title} ${item.content} ${item.tags.joinToString(" ")}"
            val dTokens = tokenize(docText)
            val dFreq = dTokens.groupingBy { it }.eachCount().mapValues { it.value.toDouble() }
            val dNorm = sqrt(dFreq.values.sumOf { it * it }).coerceAtLeast(1e-6)
            var dot = 0.0
            qFreq.forEach { (tok, w) -> dot += w * (dFreq[tok] ?: 0.0) }
            val cosine = dot / (qNorm * dNorm)
            val pinBoost = if (item.pinned) 0.15 else 0.0
            item to (cosine + pinBoost).coerceIn(0.0, 1.0)
        }.sortedByDescending { it.second }.take(topK)
    }
}


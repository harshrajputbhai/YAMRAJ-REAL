package com.yamraj.real.ui.screens

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object OsintRoomEngine {

    private const val PREF_NAME = "osint_room_prefs"
    private const val KEY_CONFIG = "osint_room_config_json"
    private const val KEY_CASES = "osint_room_cases_json"
    private const val KEY_PREFIX_API = "osint_vault_key_"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun loadConfig(context: Context): OsintRoomConfig {
        val saved = prefs(context).getString(KEY_CONFIG, null)
        val raw = if (!saved.isNullOrBlank()) {
            saved
        } else {
            context.assets.open("osint_room_config.json").bufferedReader().use { it.readText() }
        }
        return runCatching { OsintRoomConfig.fromJson(raw) }
            .getOrElse {
                val fallback = context.assets.open("osint_room_config.json").bufferedReader().use { it.readText() }
                OsintRoomConfig.fromJson(fallback)
            }
    }

    fun saveConfig(context: Context, jsonRaw: String): Result<OsintRoomConfig> {
        return runCatching {
            val parsed = OsintRoomConfig.fromJson(jsonRaw)
            prefs(context).edit().putString(KEY_CONFIG, parsed.toJson()).apply()
            parsed
        }
    }

    fun saveApiKey(context: Context, slot: String, value: String) {
        prefs(context).edit().putString(KEY_PREFIX_API + slot.trim(), value.trim()).apply()
    }

    fun getApiKey(context: Context, slot: String): String =
        if (slot.isBlank()) "" else (prefs(context).getString(KEY_PREFIX_API + slot.trim(), "") ?: "")

    fun detectSelectorType(query: String, config: OsintRoomConfig): String {
        val q = query.trim()
        for (rule in config.selectors) {
            val matched = runCatching { Regex(rule.regex, RegexOption.IGNORE_CASE).matches(q) }.getOrDefault(false)
            if (matched) return rule.type
        }
        return "general"
    }

    fun buildUrl(template: String, query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return template.replace("{query}", encoded)
    }

    suspend fun runQuery(
        context: Context,
        query: String,
        config: OsintRoomConfig
    ): Pair<String, List<ConnectorResult>> = withContext(Dispatchers.IO) {
        val q = query.trim()
        val type = detectSelectorType(q, config)
        val targets = config.connectors.filter { it.enabled && (it.matchTypes.contains(type) || it.matchTypes.contains("*")) }

        val results = targets.map { connector ->
            async {
                executeConnector(context, connector, q)
            }
        }.awaitAll()

        Pair(type, results)
    }

    private fun executeConnector(
        context: Context,
        connector: OsintConnector,
        query: String
    ): ConnectorResult {
        val urlStr = buildUrl(connector.urlTemplate, query)
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = connector.method.ifBlank { "GET" }
                connectTimeout = 10000
                readTimeout = 12000
                setRequestProperty("User-Agent", "YAMRAJ-OSINT/1.0")
                setRequestProperty("Accept", "application/json, text/plain, */*")
                if (connector.authKeySlot.isNotBlank() && connector.authHeader.isNotBlank()) {
                    val key = getApiKey(context, connector.authKeySlot)
                    if (key.isNotBlank()) {
                        setRequestProperty(connector.authHeader, key)
                    }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } } ?: ""
            conn.disconnect()

            val extracted = extractValues(body, connector.extractPaths)
            ConnectorResult(
                connectorId = connector.id,
                connectorName = connector.name,
                url = urlStr,
                statusCode = code,
                extractedValues = extracted.distinct().take(40),
                rawSnippet = body.take(1500),
                error = if (code in 200..299) null else "HTTP $code"
            )
        } catch (e: Exception) {
            ConnectorResult(
                connectorId = connector.id,
                connectorName = connector.name,
                url = urlStr,
                statusCode = -1,
                extractedValues = emptyList(),
                rawSnippet = "",
                error = e.message ?: "Request failed"
            )
        }
    }

    private fun extractValues(body: String, paths: List<String>): List<String> {
        val out = mutableListOf<String>()
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return out

        val root: Any = try {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        } catch (_: Exception) {
            return listOf(trimmed.take(240))
        }

        if (paths.isEmpty()) {
            out.add(trimmed.take(240))
            return out
        }

        for (p in paths) {
            walkPath(root, p.split(".").filter { it.isNotBlank() }, out)
        }
        return out
    }

    private fun walkPath(current: Any?, parts: List<String>, out: MutableList<String>) {
        if (current == null || out.size >= 40) return
        if (parts.isEmpty()) {
            when (current) {
                is JSONArray -> for (i in 0 until minOf(current.length(), 15)) {
                    val v = current.opt(i)
                    if (v != null && v != JSONObject.NULL) out.add(v.toString())
                }
                else -> out.add(current.toString())
            }
            return
        }

        val head = parts.first()
        val rest = parts.drop(1)

        when {
            head == "[]" && current is JSONArray -> {
                for (i in 0 until minOf(current.length(), 20)) {
                    walkPath(current.opt(i), rest, out)
                }
            }
            head.endsWith("[]") && current is JSONObject -> {
                val key = head.removeSuffix("[]")
                val arr = current.optJSONArray(key) ?: return
                for (i in 0 until minOf(arr.length(), 20)) {
                    walkPath(arr.opt(i), rest, out)
                }
            }
            current is JSONObject -> {
                walkPath(current.opt(head), rest, out)
            }
            current is JSONArray -> {
                val idx = head.removePrefix("[").removeSuffix("]").toIntOrNull()
                if (idx != null && idx in 0 until current.length()) {
                    walkPath(current.opt(idx), rest, out)
                }
            }
        }
    }

    fun buildGraph(query: String, results: List<ConnectorResult>): Pair<List<GraphNode>, List<GraphEdge>> {
        val nodes = mutableListOf<GraphNode>()
        val edges = mutableListOf<GraphEdge>()
        val seedId = "seed:$query"
        nodes.add(GraphNode(seedId, query, "seed"))

        for (r in results) {
            val cid = "con:${r.connectorId}"
            nodes.add(GraphNode(cid, r.connectorName, "connector"))
            edges.add(GraphEdge(seedId, cid))

            r.extractedValues.take(6).forEachIndexed { idx, value ->
                val shortVal = value.take(28).replace("\n", " ")
                val fid = "find:${r.connectorId}:$idx"
                nodes.add(GraphNode(fid, shortVal, "finding"))
                edges.add(GraphEdge(cid, fid))
            }
        }
        return Pair(nodes, edges)
    }

    fun synthesizeSummary(query: String, type: String, results: List<ConnectorResult>): String {
        val ok = results.filter { it.error == null && it.extractedValues.isNotEmpty() }
        val failed = results.filter { it.error != null }
        val sb = StringBuilder()
        sb.appendLine("Target: $query  [type: ${type.uppercase()}]")
        sb.appendLine("Sources succeeded: ${ok.size}/${results.size} | Errors: ${failed.size}")
        if (ok.isNotEmpty()) {
            sb.appendLine("\nKey Findings:")
            ok.forEach { r ->
                val preview = r.extractedValues.take(5).joinToString(", ") { it.replace("\n", " ").take(48) }
                sb.appendLine("• ${r.connectorName}: $preview")
            }
        }
        if (failed.isNotEmpty()) {
            sb.appendLine("\nFallback Needed / Errors:")
            failed.forEach { r ->
                sb.appendLine("• ${r.connectorName}: ${r.error}")
            }
        }
        return sb.toString().trim()
    }

    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun saveCase(context: Context, query: String, type: String, summary: String, results: List<ConnectorResult>): OsintCase {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val iso = sdf.format(Date())
        val hash = sha256("$query|$type|$iso|$summary")
        val c = OsintCase(
            id = UUID.randomUUID().toString().take(8),
            query = query,
            detectedType = type,
            createdAtIso = iso,
            aiSummary = summary,
            sha256 = hash,
            results = results
        )
        val arr = JSONArray(prefs(context).getString(KEY_CASES, "[]") ?: "[]")
        val obj = JSONObject()
            .put("id", c.id)
            .put("query", c.query)
            .put("type", c.detectedType)
            .put("createdAt", c.createdAtIso)
            .put("summary", c.aiSummary)
            .put("sha256", c.sha256)
        arr.put(obj)
        prefs(context).edit().putString(KEY_CASES, arr.toString()).apply()

        // Also write standalone export JSON in app filesDir
        val outFile = File(context.filesDir, "osint_case_${c.id}.json")
        outFile.writeText(obj.toString(2))
        return c
    }

    fun listCaseSummaries(context: Context): List<String> {
        val arr = JSONArray(prefs(context).getString(KEY_CASES, "[]") ?: "[]")
        val list = mutableListOf<String>()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.optJSONObject(i) ?: continue
            list.add("[${o.optString("id")}] ${o.optString("query")} (${o.optString("type")}) • ${o.optString("createdAt")}\nSHA-256: ${o.optString("sha256").take(16)}…")
        }
        return list
    }
}

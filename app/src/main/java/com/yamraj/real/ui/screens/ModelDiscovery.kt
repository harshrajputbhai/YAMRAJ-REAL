package com.yamraj.real.ui.screens

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ModelDiscovery {

    private fun httpGet(
        urlStr: String,
        bearerKey: String? = null,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 6000
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                if (!bearerKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerKey")
                }
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun pickBestGeminiModel(apiKey: String, fallback: String = ""): String {
        if (apiKey.isBlank()) return ""
        val body = httpGet(
            "https://generativelanguage.googleapis.com/v1beta/models",
            headers = mapOf("x-goog-api-key" to apiKey)
        ) ?: return ""
        return try {
            val arr = JSONObject(body).optJSONArray("models") ?: return ""
            val available = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val methods = obj.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                var supportsGen = false
                for (m in 0 until methods.length()) {
                    if (methods.optString(m) == "generateContent") supportsGen = true
                }
                if (supportsGen) {
                    val name = obj.optString("name").removePrefix("models/")
                    if (name.isNotBlank()) available.add(name)
                }
            }
            val prefs = listOf("gemini-2.5-pro", "gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash", "gemini-1.5-pro", "gemini-1.5-flash")
            prefs.firstOrNull { p -> available.any { it.contains(p) } }?.let { p ->
                available.first { it.contains(p) }
            } ?: available.firstOrNull { it.contains("pro") } ?: available.firstOrNull { it.contains("flash") } ?: available.firstOrNull() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    fun pickBestOpenAiStyleModel(baseUrl: String, apiKey: String?, fallback: String = ""): String {
        val cleanBase = baseUrl.trimEnd('/')
        val isLocal = cleanBase.contains("11434")
        if (!isLocal && apiKey.isNullOrBlank()) return ""
        val url = if (isLocal) "$cleanBase/api/tags" else "$cleanBase/models"
        val body = httpGet(url, if (isLocal) null else apiKey) ?: return ""
        return try {
            val root = JSONObject(body)
            val available = mutableListOf<String>()
            val data = root.optJSONArray("data")
            val models = root.optJSONArray("models")
            if (data != null) {
                for (i in 0 until data.length()) available.add(data.getJSONObject(i).optString("id"))
            } else if (models != null) {
                for (i in 0 until models.length()) available.add(models.getJSONObject(i).optString("name"))
            }
            val clean = available.filter { it.isNotBlank() }
            val prefs = listOf("70b", "72b", "32b", "deepseek-r1", "deepseek", "llama-3.3", "llama-3.1", "qwen2.5", "free", "llama", "qwen")
            prefs.firstOrNull { p -> clean.any { it.contains(p, ignoreCase = true) } }?.let { p ->
                clean.first { it.contains(p, ignoreCase = true) }
            } ?: clean.firstOrNull() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    fun resolveBestModel(providerId: String, urlTemplate: String, apiKey: String, currentModel: String): String {
        return when {
            providerId.contains("gemini", ignoreCase = true) || urlTemplate.contains("generativelanguage.googleapis") ->
                pickBestGeminiModel(apiKey, currentModel)
            urlTemplate.contains("api.groq.com") ->
                pickBestOpenAiStyleModel("https://api.groq.com/openai/v1", apiKey, currentModel)
            urlTemplate.contains("openrouter.ai") ->
                pickBestOpenAiStyleModel("https://openrouter.ai/api/v1", apiKey, currentModel)
            urlTemplate.contains("11434") ->
                pickBestOpenAiStyleModel("http://127.0.0.1:11434", null, currentModel)
            else -> ""
        }
    }
}

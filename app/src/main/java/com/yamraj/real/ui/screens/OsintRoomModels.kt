package com.yamraj.real.ui.screens

import org.json.JSONArray
import org.json.JSONObject

data class SelectorRule(
    val type: String,
    val regex: String
)

data class OsintConnector(
    val id: String,
    val name: String,
    val matchTypes: List<String>,
    val method: String = "GET",
    val urlTemplate: String,
    val authKeySlot: String = "",
    val authHeader: String = "",
    val extractPaths: List<String> = emptyList(),
    val enabled: Boolean = true
)

data class OsintWebFallback(
    val id: String,
    val name: String,
    val matchTypes: List<String>,
    val urlTemplate: String
)

data class OsintRoomConfig(
    val version: String = "1.0.0",
    val title: String = "OSINT Intel Room",
    val themeAccent: String = "#00E5FF",
    val selectors: List<SelectorRule> = emptyList(),
    val connectors: List<OsintConnector> = emptyList(),
    val webFallbacks: List<OsintWebFallback> = emptyList()
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("version", version)
        root.put("title", title)
        root.put("themeAccent", themeAccent)

        val selArr = JSONArray()
        selectors.forEach {
            selArr.put(JSONObject().put("type", it.type).put("regex", it.regex))
        }
        root.put("selectors", selArr)

        val conArr = JSONArray()
        connectors.forEach {
            val mt = JSONArray(); it.matchTypes.forEach { t -> mt.put(t) }
            val ep = JSONArray(); it.extractPaths.forEach { p -> ep.put(p) }
            conArr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("matchTypes", mt)
                    .put("method", it.method)
                    .put("urlTemplate", it.urlTemplate)
                    .put("authKeySlot", it.authKeySlot)
                    .put("authHeader", it.authHeader)
                    .put("extractPaths", ep)
                    .put("enabled", it.enabled)
            )
        }
        root.put("connectors", conArr)

        val wfArr = JSONArray()
        webFallbacks.forEach {
            val mt = JSONArray(); it.matchTypes.forEach { t -> mt.put(t) }
            wfArr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("matchTypes", mt)
                    .put("urlTemplate", it.urlTemplate)
            )
        }
        root.put("webFallbacks", wfArr)
        return root.toString(2)
    }

    companion object {
        fun fromJson(raw: String): OsintRoomConfig {
            val root = JSONObject(raw)
            val selectors = mutableListOf<SelectorRule>()
            val selArr = root.optJSONArray("selectors") ?: JSONArray()
            for (i in 0 until selArr.length()) {
                val o = selArr.getJSONObject(i)
                selectors.add(SelectorRule(o.optString("type"), o.optString("regex")))
            }

            val connectors = mutableListOf<OsintConnector>()
            val conArr = root.optJSONArray("connectors") ?: JSONArray()
            for (i in 0 until conArr.length()) {
                val o = conArr.getJSONObject(i)
                val mt = mutableListOf<String>()
                o.optJSONArray("matchTypes")?.let { arr ->
                    for (j in 0 until arr.length()) mt.add(arr.optString(j))
                }
                val ep = mutableListOf<String>()
                o.optJSONArray("extractPaths")?.let { arr ->
                    for (j in 0 until arr.length()) ep.add(arr.optString(j))
                }
                connectors.add(
                    OsintConnector(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        matchTypes = mt,
                        method = o.optString("method", "GET"),
                        urlTemplate = o.optString("urlTemplate"),
                        authKeySlot = o.optString("authKeySlot", ""),
                        authHeader = o.optString("authHeader", ""),
                        extractPaths = ep,
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }

            val fallbacks = mutableListOf<OsintWebFallback>()
            val wfArr = root.optJSONArray("webFallbacks") ?: JSONArray()
            for (i in 0 until wfArr.length()) {
                val o = wfArr.getJSONObject(i)
                val mt = mutableListOf<String>()
                o.optJSONArray("matchTypes")?.let { arr ->
                    for (j in 0 until arr.length()) mt.add(arr.optString(j))
                }
                fallbacks.add(
                    OsintWebFallback(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        matchTypes = mt,
                        urlTemplate = o.optString("urlTemplate")
                    )
                )
            }

            return OsintRoomConfig(
                version = root.optString("version", "1.0.0"),
                title = root.optString("title", "OSINT Intel Room"),
                themeAccent = root.optString("themeAccent", "#00E5FF"),
                selectors = selectors,
                connectors = connectors,
                webFallbacks = fallbacks
            )
        }
    }
}

data class ConnectorResult(
    val connectorId: String,
    val connectorName: String,
    val url: String,
    val statusCode: Int,
    val extractedValues: List<String>,
    val rawSnippet: String,
    val error: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class GraphNode(
    val id: String,
    val label: String,
    val kind: String // "seed", "connector", "finding"
)

data class GraphEdge(
    val fromId: String,
    val toId: String
)

data class OsintCase(
    val id: String,
    val query: String,
    val detectedType: String,
    val createdAtIso: String,
    val aiSummary: String,
    val sha256: String,
    val results: List<ConnectorResult>
)

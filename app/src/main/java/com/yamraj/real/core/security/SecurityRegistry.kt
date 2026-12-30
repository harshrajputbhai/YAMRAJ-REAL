package com.yamraj.real.core.security

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ProtectedArea(
    val id: String,
    val title: String,
    val subtitle: String,
    val locked: Boolean,
    val isManual: Boolean = false
)

object SecurityRegistry {
    private const val PREFS_NAME = "yamraj_security_privacy_registry"
    private const val KEY_AREAS_JSON = "protected_areas_json"
    private const val KEY_ALLOW_SCREENSHOTS = "allow_screenshots"

    private val _areas = MutableStateFlow<List<ProtectedArea>>(defaultAreas())
    val areas: StateFlow<List<ProtectedArea>> = _areas.asStateFlow()

    private val _allowScreenshots = MutableStateFlow(true)
    val allowScreenshots: StateFlow<Boolean> = _allowScreenshots.asStateFlow()

    @Volatile
    private var initialized = false

    private fun defaultAreas(): List<ProtectedArea> = listOf(
        ProtectedArea(
            id = "vault",
            title = "Vault",
            subtitle = "Encrypted credentials & notes",
            locked = true
        ),
        ProtectedArea(
            id = "labs",
            title = "Labs",
            subtitle = "Experimental tools & testing",
            locked = true
        ),
        ProtectedArea(
            id = "jarvis_room",
            title = "Jarvis Room",
            subtitle = "API keystore & secure workspace",
            locked = false
        )
    )

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _allowScreenshots.value = prefs.getBoolean(KEY_ALLOW_SCREENSHOTS, true)
            val raw = prefs.getString(KEY_AREAS_JSON, null)
            if (!raw.isNullOrBlank()) {
                val parsed = runCatching {
                    val arr = JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val id = o.optString("id").trim()
                            if (id.isEmpty()) continue
                            add(
                                ProtectedArea(
                                    id = id,
                                    title = o.optString("title", id),
                                    subtitle = o.optString("subtitle", "Protected area"),
                                    locked = o.optBoolean("locked", false),
                                    isManual = o.optBoolean("isManual", false)
                                )
                            )
                        }
                    }
                }.getOrNull()
                if (!parsed.isNullOrEmpty()) {
                    _areas.value = parsed
                }
            }
            initialized = true
        }
    }

    private fun persistAreas(context: Context, list: List<ProtectedArea>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("subtitle", a.subtitle)
                    put("locked", a.locked)
                    put("isManual", a.isManual)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_AREAS_JSON, arr.toString())
            .apply()
    }

    fun registerIfMissing(
        context: Context,
        id: String,
        title: String,
        subtitle: String,
        defaultLocked: Boolean = false
    ) {
        ensureLoaded(context)
        val cleanId = id.trim().lowercase().replace(" ", "_")
        if (cleanId.isEmpty()) return
        val current = _areas.value
        if (current.any { it.id == cleanId }) return
        val next = current + ProtectedArea(cleanId, title.trim(), subtitle.trim(), defaultLocked)
        _areas.value = next
        persistAreas(context, next)
    }

    fun addManualTarget(context: Context, title: String, subtitle: String = "Manual protected target") {
        ensureLoaded(context)
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val cleanId = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        if (cleanId.isEmpty()) return
        val current = _areas.value
        if (current.any { it.id == cleanId }) return
        val next = current + ProtectedArea(
            id = cleanId,
            title = cleanTitle,
            subtitle = subtitle.trim().ifEmpty { "Manual protected target" },
            locked = true,
            isManual = true
        )
        _areas.value = next
        persistAreas(context, next)
    }

    fun removeManualTarget(context: Context, id: String) {
        ensureLoaded(context)
        val next = _areas.value.filterNot { it.id == id && it.isManual }
        _areas.value = next
        persistAreas(context, next)
    }

    fun setAreaLocked(context: Context, id: String, locked: Boolean) {
        ensureLoaded(context)
        val next = _areas.value.map { if (it.id == id) it.copy(locked = locked) else it }
        _areas.value = next
        persistAreas(context, next)
    }

    fun isAreaLocked(context: Context, id: String): Boolean {
        ensureLoaded(context)
        return _areas.value.firstOrNull { it.id == id }?.locked == true
    }

    fun setAllowScreenshots(context: Context, allow: Boolean) {
        ensureLoaded(context)
        _allowScreenshots.value = allow
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ALLOW_SCREENSHOTS, allow)
            .apply()
    }
}

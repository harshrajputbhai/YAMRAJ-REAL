package com.yamraj.real.core.design

import android.content.Context
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import org.json.JSONObject

enum class DockTabId(val defaultLabel: String) {
    HOME("Home"),
    LABS("Labs"),
    SETTINGS("Settings")
}

data class ElementFontOverride(
    val fontSource: FontSourceType = FontSourceType.BUNDLED_INTER,
    val importedFontPath: String = "",
    val importedFontName: String = "",
    val scale: Float = 1.0f,
    val letterSpacingSp: Float = 0.1f
) {
    fun sanitized(): ElementFontOverride = copy(
        scale = scale.coerceIn(0.75f, 1.50f),
        letterSpacingSp = letterSpacingSp.coerceIn(-0.4f, 2.0f)
    )

    fun toJson(includeLocalPaths: Boolean = true): JSONObject = JSONObject().apply {
        put("fontSource", fontSource.name)
        put("importedFontPath", if (includeLocalPaths) importedFontPath else "")
        put("importedFontName", if (includeLocalPaths) importedFontName else "")
        put("scale", scale.toDouble())
        put("letterSpacingSp", letterSpacingSp.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): ElementFontOverride {
            if (obj == null) return ElementFontOverride()
            val src = runCatching {
                FontSourceType.valueOf(obj.optString("fontSource", FontSourceType.BUNDLED_INTER.name))
            }.getOrDefault(FontSourceType.BUNDLED_INTER)
            return ElementFontOverride(
                fontSource = src,
                importedFontPath = obj.optString("importedFontPath", ""),
                importedFontName = obj.optString("importedFontName", ""),
                scale = obj.optDouble("scale", 1.0).toFloat(),
                letterSpacingSp = obj.optDouble("letterSpacingSp", 0.1).toFloat()
            ).sanitized()
        }
    }
}

data class BrandConfig(
    val homeTitle: String = "YAMRAJ REAL",
    val titleFont: ElementFontOverride = ElementFontOverride(scale = 1.0f, letterSpacingSp = 0.2f),
    val dockLabels: Map<DockTabId, String> = mapOf(
        DockTabId.HOME to "Home",
        DockTabId.LABS to "Labs",
        DockTabId.SETTINGS to "Settings"
    ),
    val dockFonts: Map<DockTabId, ElementFontOverride> = mapOf(
        DockTabId.HOME to ElementFontOverride(scale = 0.95f),
        DockTabId.LABS to ElementFontOverride(scale = 0.95f),
        DockTabId.SETTINGS to ElementFontOverride(scale = 0.95f)
    ),
    val hideHomeStatusBar: Boolean = true,
    val labsLockEnabled: Boolean = true
) {
    fun labelFor(tab: DockTabId): String =
        dockLabels[tab]?.trim()?.take(16)?.ifBlank { tab.defaultLabel } ?: tab.defaultLabel

    fun fontFor(tab: DockTabId): ElementFontOverride =
        dockFonts[tab]?.sanitized() ?: ElementFontOverride(scale = 0.95f)

    fun sanitized(): BrandConfig = copy(
        homeTitle = homeTitle.trim().take(32).ifBlank { "YAMRAJ REAL" },
        titleFont = titleFont.sanitized(),
        dockLabels = DockTabId.entries.associateWith { labelFor(it) },
        dockFonts = DockTabId.entries.associateWith { fontFor(it) }
    )

    fun toJson(includeLocalPaths: Boolean = true): JSONObject = JSONObject().apply {
        put("schemaVersion", 7)
        put("homeTitle", homeTitle)
        put("titleFont", titleFont.toJson(includeLocalPaths))
        put("hideHomeStatusBar", hideHomeStatusBar)
        put("labsLockEnabled", labsLockEnabled)
        val labelsObj = JSONObject()
        val fontsObj = JSONObject()
        DockTabId.entries.forEach { tab ->
            labelsObj.put(tab.name, labelFor(tab))
            fontsObj.put(tab.name, fontFor(tab).toJson(includeLocalPaths))
        }
        put("dockLabels", labelsObj)
        put("dockFonts", fontsObj)
    }

    companion object {
        fun fromJson(obj: JSONObject?): BrandConfig {
            if (obj == null) return BrandConfig()
            val labelsObj = obj.optJSONObject("dockLabels")
            val fontsObj = obj.optJSONObject("dockFonts")
            return BrandConfig(
                homeTitle = obj.optString("homeTitle", "YAMRAJ REAL"),
                titleFont = ElementFontOverride.fromJson(obj.optJSONObject("titleFont")),
                dockLabels = DockTabId.entries.associateWith { tab ->
                    labelsObj?.optString(tab.name, tab.defaultLabel) ?: tab.defaultLabel
                },
                dockFonts = DockTabId.entries.associateWith { tab ->
                    ElementFontOverride.fromJson(fontsObj?.optJSONObject(tab.name))
                },
                hideHomeStatusBar = obj.optBoolean("hideHomeStatusBar", true),
                labsLockEnabled = obj.optBoolean("labsLockEnabled", true)
            ).sanitized()
        }
    }
}

object BrandStore {
    private const val PREFS_BRAND = "yamraj_real_brand_v7"
    private const val KEY_BRAND_JSON = "brand_config_json"

    fun load(context: Context): BrandConfig {
        val raw = context.getSharedPreferences(PREFS_BRAND, Context.MODE_PRIVATE)
            .getString(KEY_BRAND_JSON, null) ?: return BrandConfig()
        return runCatching { BrandConfig.fromJson(JSONObject(raw)) }
            .getOrDefault(BrandConfig())
    }

    fun save(context: Context, config: BrandConfig) {
        val safe = config.sanitized()
        context.getSharedPreferences(PREFS_BRAND, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BRAND_JSON, safe.toJson(includeLocalPaths = true).toString())
            .apply()
    }

    fun exportJson(config: BrandConfig): String =
        config.sanitized().toJson(includeLocalPaths = false).toString(2)

    fun importJson(raw: String): BrandConfig? = runCatching {
        BrandConfig.fromJson(JSONObject(raw))
    }.getOrNull()
}

object ElementFontResolver {
    /**
     * Resolves a font override strictly for ONE element (e.g. Home Title or a single Dock Tab)
     * without mutating the global MaterialTheme typography.
     */
    fun resolveStyle(
        context: Context,
        themeConfig: ThemeConfig,
        baseStyle: TextStyle,
        override: ElementFontOverride
    ): TextStyle {
        val clean = override.sanitized()
        val scopedConfig = themeConfig.copy(
            fontSource = clean.fontSource,
            importedFontPath = clean.importedFontPath,
            importedFontName = clean.importedFontName
        )
        val family: FontFamily = FontManager.resolveFamily(context, scopedConfig)
        val baseSize = baseStyle.fontSize.value.takeIf { it > 0f } ?: 16f
        return baseStyle.copy(
            fontFamily = family,
            fontSize = (baseSize * clean.scale).sp,
            letterSpacing = clean.letterSpacingSp.sp
        )
    }
}

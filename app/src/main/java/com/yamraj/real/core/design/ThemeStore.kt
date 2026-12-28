package com.yamraj.real.core.design

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ThemeStore {
    private const val PREFS_NAME = "yamraj_theme_store"
    private const val KEY_CONFIG = "active_config_json"

    fun toJsonString(config: ThemeConfig): String {
        val recent = JSONArray().apply { config.recentColors.take(12).forEach { put(it) } }
        val motion = JSONObject().apply {
            put("preset", config.motion.preset.name)
            put("durationMs", config.motion.durationMs)
            put("dampingRatio", config.motion.dampingRatio.toDouble())
            put("stiffness", config.motion.stiffness.toDouble())
            put("pressScale", config.motion.pressScale.toDouble())
            put("staggerMs", config.motion.staggerMs)
            put("speedMultiplier", config.motion.speedMultiplier.toDouble())
            put("transitionStyle", config.motion.transitionStyle.name)
            put("hapticsEnabled", config.motion.hapticsEnabled)
            put("hapticStrength", config.motion.hapticStrength.name)
            put("reduceMotion", config.motion.reduceMotion)
        }
        val root = JSONObject().apply {
            put("schema", 3)
            put("presetName", config.presetName)
            put("bgColor", config.bgColor or 0xFF000000L)
            put("surfaceColor", config.surfaceColor)
            put("accentColor", config.accentColor)
            put("secondaryAccent", config.secondaryAccent)
            put("borderColor", config.borderColor)
            put("textPrimary", config.textPrimary)
            put("textMuted", config.textMuted)
            put("glowColor", config.glowColor)
            put("surfaceMode", config.surfaceMode.name)
            put("surfaceAlpha", config.surfaceAlpha.toDouble())
            put("borderWidthDp", config.borderWidthDp.toDouble())
            put("borderAlpha", config.borderAlpha.toDouble())
            put("rimHighlightAlpha", config.rimHighlightAlpha.toDouble())
            put("glowIntensity", config.glowIntensity.toDouble())
            put("cornerRadiusDp", config.cornerRadiusDp.toDouble())
            put("tileCornerRadiusDp", config.tileCornerRadiusDp.toDouble())
            put("dockCornerRadiusDp", config.dockCornerRadiusDp.toDouble())
            put("outerPaddingDp", config.outerPaddingDp.toDouble())
            put("gridGapDp", config.gridGapDp.toDouble())
            put("cardPaddingDp", config.cardPaddingDp.toDouble())
            put("gridColumns", config.gridColumns)
            put("tileHeightDp", config.tileHeightDp.toDouble())
            put("fontSource", config.fontSource.name)
            put("customFontName", config.customFontName)
            put("followSystemFontScale", config.followSystemFontScale)
            put("fontScale", config.fontScale.toDouble())
            put("letterSpacingSp", config.letterSpacingSp.toDouble())
            put("layoutPreset", config.layoutPreset.name)
            put("dockStyle", config.dockStyle.name)
            put("showHeader", config.showHeader)
            put("showStatusPill", config.showStatusPill)
            put("recentColors", recent)
            put("motion", motion)
        }
        return root.toString(2)
    }

    fun fromJsonString(raw: String): ThemeConfig {
        val d = ThemeConfig()
        val dm = MotionConfig()
        return runCatching {
            val root = JSONObject(raw)
            val m = root.optJSONObject("motion")
            val recentJson = root.optJSONArray("recentColors")
            val recentList = if (recentJson != null && recentJson.length() > 0) {
                List(recentJson.length()) { i -> recentJson.optLong(i, d.accentColor) and 0xFFFFFFFFL }
                    .distinct().take(12)
            } else d.recentColors
            val motion = if (m != null) {
                MotionConfig(
                    preset = enumOrDefault(m.optString("preset"), dm.preset),
                    durationMs = m.optInt("durationMs", dm.durationMs).coerceIn(0, 1000),
                    dampingRatio = m.optDouble("dampingRatio", dm.dampingRatio.toDouble()).toFloat().coerceIn(0.35f, 1.0f),
                    stiffness = m.optDouble("stiffness", dm.stiffness.toDouble()).toFloat().coerceIn(60f, 1800f),
                    pressScale = m.optDouble("pressScale", dm.pressScale.toDouble()).toFloat().coerceIn(0.85f, 1.0f),
                    staggerMs = m.optInt("staggerMs", dm.staggerMs).coerceIn(0, 120),
                    speedMultiplier = m.optDouble("speedMultiplier", dm.speedMultiplier.toDouble()).toFloat().coerceIn(0.4f, 2.5f),
                    transitionStyle = enumOrDefault(m.optString("transitionStyle"), dm.transitionStyle),
                    hapticsEnabled = m.optBoolean("hapticsEnabled", dm.hapticsEnabled),
                    hapticStrength = enumOrDefault(m.optString("hapticStrength"), dm.hapticStrength),
                    reduceMotion = m.optBoolean("reduceMotion", dm.reduceMotion)
                )
            } else dm

            ThemeConfig(
                presetName = root.optString("presetName", d.presetName),
                bgColor = (root.optLong("bgColor", d.bgColor) and 0xFFFFFFFFL) or 0xFF000000L,
                surfaceColor = root.optLong("surfaceColor", d.surfaceColor) and 0xFFFFFFFFL,
                accentColor = root.optLong("accentColor", d.accentColor) and 0xFFFFFFFFL,
                secondaryAccent = root.optLong("secondaryAccent", d.secondaryAccent) and 0xFFFFFFFFL,
                borderColor = root.optLong("borderColor", d.borderColor) and 0xFFFFFFFFL,
                textPrimary = root.optLong("textPrimary", d.textPrimary) and 0xFFFFFFFFL,
                textMuted = root.optLong("textMuted", d.textMuted) and 0xFFFFFFFFL,
                glowColor = root.optLong("glowColor", d.glowColor) and 0xFFFFFFFFL,
                surfaceMode = enumOrDefault(root.optString("surfaceMode"), d.surfaceMode),
                surfaceAlpha = root.optDouble("surfaceAlpha", d.surfaceAlpha.toDouble()).toFloat().coerceIn(0.25f, 1.0f),
                borderWidthDp = root.optDouble("borderWidthDp", d.borderWidthDp.toDouble()).toFloat().coerceIn(0f, 3.0f),
                borderAlpha = root.optDouble("borderAlpha", d.borderAlpha.toDouble()).toFloat().coerceIn(0f, 1.0f),
                rimHighlightAlpha = root.optDouble("rimHighlightAlpha", d.rimHighlightAlpha.toDouble()).toFloat().coerceIn(0f, 0.85f),
                glowIntensity = root.optDouble("glowIntensity", d.glowIntensity.toDouble()).toFloat().coerceIn(0f, 1.0f),
                cornerRadiusDp = root.optDouble("cornerRadiusDp", d.cornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 36f),
                tileCornerRadiusDp = root.optDouble("tileCornerRadiusDp", d.tileCornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 32f),
                dockCornerRadiusDp = root.optDouble("dockCornerRadiusDp", d.dockCornerRadiusDp.toDouble()).toFloat().coerceIn(10f, 40f),
                outerPaddingDp = root.optDouble("outerPaddingDp", d.outerPaddingDp.toDouble()).toFloat().coerceIn(8f, 28f),
                gridGapDp = root.optDouble("gridGapDp", d.gridGapDp.toDouble()).toFloat().coerceIn(6f, 24f),
                cardPaddingDp = root.optDouble("cardPaddingDp", d.cardPaddingDp.toDouble()).toFloat().coerceIn(8f, 24f),
                gridColumns = root.optInt("gridColumns", d.gridColumns).coerceIn(3, 5),
                tileHeightDp = root.optDouble("tileHeightDp", d.tileHeightDp.toDouble()).toFloat().coerceIn(68f, 128f),
                fontSource = enumOrDefault(root.optString("fontSource"), d.fontSource),
                customFontName = root.optString("customFontName", d.customFontName),
                followSystemFontScale = root.optBoolean("followSystemFontScale", d.followSystemFontScale),
                fontScale = root.optDouble("fontScale", d.fontScale.toDouble()).toFloat().coerceIn(0.8f, 1.4f),
                letterSpacingSp = root.optDouble("letterSpacingSp", d.letterSpacingSp.toDouble()).toFloat().coerceIn(-0.4f, 2.0f),
                layoutPreset = enumOrDefault(root.optString("layoutPreset"), d.layoutPreset),
                dockStyle = enumOrDefault(root.optString("dockStyle"), d.dockStyle),
                showHeader = root.optBoolean("showHeader", d.showHeader),
                showStatusPill = root.optBoolean("showStatusPill", d.showStatusPill),
                recentColors = recentList,
                motion = motion
            )
        }.getOrElse { d }
    }

    fun save(context: Context, config: ThemeConfig) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CONFIG, toJsonString(config))
                .apply()
        }
    }

    fun load(context: Context): ThemeConfig {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CONFIG, null) ?: return ThemeConfig()
        return fromJsonString(raw)
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}

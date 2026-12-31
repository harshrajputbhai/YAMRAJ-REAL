package com.yamraj.real.core.design

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class SurfaceMode(val label: String, val subtitle: String) {
    OLED_SOLID("OLED", "Pure black matte"),
    SOFT_GLASS("Soft Glass", "Tinted + specular rim"),
    FROSTED_GLASS("Frosted", "Deep contrast glass"),
    OUTLINE_ONLY("Wire", "Hairline minimal"),
    MATERIAL_3("Material 3", "Tonal elevation")
}

enum class BgMode(val label: String) {
    SOLID("Solid"),
    GRADIENT_LINEAR("Linear"),
    GRADIENT_RADIAL("Radial"),
    WALLPAPER("Wallpaper")
}

enum class GpuTier(val label: String, val subtitle: String) {
    LITE("Lite", "Battery saver (M35 5G)"),
    BALANCED("Balanced", "Mesh blur + crisp sheen"),
    ULTRA("Ultra", "Full shader and animated rim")
}

enum class ClickSoundStyle(val label: String) {
    CRISP("Crisp"),
    SOFT("Soft"),
    MECHANICAL("Mech"),
    GLASS("Glass")
}

enum class HeroAnimPreset(val label: String) {
    NONE("Off"),
    LIQUID_ORB("Liquid Orb"),
    PULSE_RADAR("Radar"),
    NEURAL_GRID("Neural"),
    ORBIT_RING("Orbit"),
    WAVEFORM("Wave"),
    LOTTIE_ASSET("Lottie JSON")
}

enum class MotionPreset(
    val label: String,
    val stiffness: Float,
    val dampingRatio: Float,
    val durationScale: Float,
    val staggerMs: Int,
    val pressScale: Float
) {
    SNAPPY("Snappy", 620f, 0.78f, 0.75f, 24, 0.96f),
    BALANCED("Balanced", 420f, 0.80f, 1.00f, 36, 0.95f),
    IOS_FLUID("Fluid Spring", 340f, 0.86f, 1.08f, 42, 0.95f),
    BOUNCY("Bouncy", 280f, 0.58f, 1.15f, 48, 0.92f),
    REDUCED("Reduced", 900f, 1.00f, 0.25f, 0, 0.985f)
}

enum class HapticStrength(val label: String, val scale: Float) {
    OFF("Off", 0f),
    LIGHT("Light", 0.45f),
    CRISP("Crisp", 0.75f),
    STRONG("Strong", 1.0f)
}

enum class FontSourceType(val label: String) {
    SYSTEM_SANS("System Sans"),
    SYSTEM_MONO("Mono"),
    BUNDLED_INTER("Bundled"),
    BUNDLED_MONO("Bundled Mono"),
    IMPORTED("Imported")
}

enum class HeaderWeightOption(val label: String, val weightValue: Int) {
    REGULAR("Regular", 400),
    MEDIUM("Medium", 500),
    SEMIBOLD("SemiBold", 600),
    BOLD("Bold", 700)
}


enum class DockTabId(val defaultLabel: String) {
    HOME("Home"),
    LABS("Labs"),
    SETTINGS("Settings")
}

enum class HomeTitleAlignment(val label: String) {
    TOP_LEFT("Top Left"),
    TOP_CENTER("Top Center"),
    CENTER("Center")
}

data class ElementFontOverride(
    val useGlobalFont: Boolean = true,
    val fontSource: FontSourceType = FontSourceType.BUNDLED_INTER,
    val importedFontPath: String = "",
    val importedFontName: String = "",
    val scale: Float = 1.0f,
    val letterSpacingSp: Float = 0.0f,
    val hasCustomLetterSpacing: Boolean = false,
    val weight: HeaderWeightOption? = null,
    val colorArgb: Int? = null
) {
    fun sanitized(): ElementFontOverride {
        val safeSrc = if (fontSource == FontSourceType.IMPORTED && importedFontPath.isBlank()) {
            FontSourceType.BUNDLED_INTER
        } else fontSource
        return copy(
            fontSource = safeSrc,
            scale = scale.coerceIn(0.65f, 1.80f),
            letterSpacingSp = letterSpacingSp.coerceIn(-0.6f, 4.0f),
            importedFontName = importedFontName.trim().take(40)
        )
    }

    

    fun toJson(includeLocalPaths: Boolean = true): JSONObject = JSONObject().apply {
        val outSrc = if (!includeLocalPaths && fontSource == FontSourceType.IMPORTED) {
            FontSourceType.BUNDLED_INTER
        } else fontSource
        val outUseGlobal = if (!includeLocalPaths && fontSource == FontSourceType.IMPORTED) {
            true
        } else useGlobalFont
        put("useGlobalFont", outUseGlobal)
        put("fontSource", outSrc.name)
        put("importedFontPath", if (includeLocalPaths) importedFontPath else "")
        put("importedFontName", if (includeLocalPaths) importedFontName else "")
        put("scale", scale.toDouble())
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("hasCustomLetterSpacing", hasCustomLetterSpacing)
        if (weight != null) put("weight", weight.name)
        if (colorArgb != null) put("colorArgb", colorArgb)
    }

    companion object {
        fun fromJson(obj: JSONObject?): ElementFontOverride {
            if (obj == null) return ElementFontOverride()
            val src = runCatching {
                runCatching { FontSourceType.valueOf(obj.optString("fontSource", FontSourceType.BUNDLED_INTER.name)) }.getOrDefault(FontSourceType.BUNDLED_INTER)
            }.getOrDefault(FontSourceType.BUNDLED_INTER)
            val w = if (obj.has("weight")) {
                runCatching { HeaderWeightOption.valueOf(obj.optString("weight")) }.getOrNull()
            } else null
            val col = if (obj.has("colorArgb")) obj.optInt("colorArgb") else null
            val rawPath = obj.optString("importedFontPath", "")
            val rawUseGlobal = obj.optBoolean("useGlobalFont", true)
            val safeUseGlobal = if (!rawUseGlobal && src == FontSourceType.IMPORTED && rawPath.isBlank()) true else rawUseGlobal
            return ElementFontOverride(
                useGlobalFont = safeUseGlobal,
                fontSource = src,
                importedFontPath = rawPath,
                importedFontName = obj.optString("importedFontName", ""),
                scale = obj.optDouble("scale", 1.0).toFloat(),
                letterSpacingSp = obj.optDouble("letterSpacingSp", 0.0).toFloat(),
                hasCustomLetterSpacing = obj.optBoolean("hasCustomLetterSpacing", false),
                weight = w,
                colorArgb = col
            ).sanitized()
        }
    }
}

data class BrandConfig(
    val homeTitle: String = "YAMRAJ REAL",
    val homeTitleAlignment: HomeTitleAlignment = HomeTitleAlignment.TOP_CENTER,
    val homeTitleTopOffsetDp: Float = 28f,
    val titleFont: ElementFontOverride = ElementFontOverride(scale = 1.0f),
    val dockLabels: Map<DockTabId, String> = mapOf(
        DockTabId.HOME to DockTabId.HOME.defaultLabel,
        DockTabId.LABS to DockTabId.LABS.defaultLabel,
        DockTabId.SETTINGS to DockTabId.SETTINGS.defaultLabel
    ),
    val dockFonts: Map<DockTabId, ElementFontOverride> = mapOf(
        DockTabId.HOME to ElementFontOverride(),
        DockTabId.LABS to ElementFontOverride(),
        DockTabId.SETTINGS to ElementFontOverride()
    ),
    val hideHomeStatusBar: Boolean = true,
    val hideStatusBarEverywhere: Boolean = false,
    val labsLockEnabled: Boolean = false
) {
    fun labelFor(tab: DockTabId): String =
        dockLabels[tab]?.trim()?.take(18)?.ifBlank { tab.defaultLabel } ?: tab.defaultLabel

    fun fontFor(tab: DockTabId): ElementFontOverride =
        dockFonts[tab]?.sanitized() ?: ElementFontOverride()

    fun withDockLabel(tab: DockTabId, raw: String): BrandConfig {
        val next = dockLabels.toMutableMap()
        next[tab] = raw.take(18)
        return copy(dockLabels = next)
    }

    fun withDockFont(tab: DockTabId, override: ElementFontOverride): BrandConfig {
        val next = dockFonts.toMutableMap()
        next[tab] = override.sanitized()
        return copy(dockFonts = next)
    }

    fun sanitized(): BrandConfig = copy(
        homeTitle = homeTitle.take(36),
        homeTitleTopOffsetDp = homeTitleTopOffsetDp.coerceIn(8f, 220f),
        titleFont = titleFont.sanitized(),
        dockLabels = DockTabId.entries.associateWith { tab ->
            (dockLabels[tab] ?: tab.defaultLabel).trim().take(18).ifBlank { tab.defaultLabel }
        },
        dockFonts = DockTabId.entries.associateWith { tab ->
            (dockFonts[tab] ?: ElementFontOverride()).sanitized()
        }
    )

    fun toJson(includeLocalPaths: Boolean = true): JSONObject = JSONObject().apply {
        put("homeTitle", homeTitle.trim().ifBlank { "YAMRAJ REAL" })
        put("homeTitleAlignment", homeTitleAlignment.name)
        put("homeTitleTopOffsetDp", homeTitleTopOffsetDp.toDouble())
        put("titleFont", titleFont.toJson(includeLocalPaths))
        val labelsObj = JSONObject()
        val fontsObj = JSONObject()
        DockTabId.entries.forEach { tab ->
            labelsObj.put(tab.name, labelFor(tab))
            fontsObj.put(tab.name, fontFor(tab).toJson(includeLocalPaths))
        }
        put("dockLabels", labelsObj)
        put("dockFonts", fontsObj)
        put("hideHomeStatusBar", hideHomeStatusBar)
        put("hideStatusBarEverywhere", hideStatusBarEverywhere)
        put("labsLockEnabled", labsLockEnabled)
    }

    companion object {
        fun fromJson(obj: JSONObject?): BrandConfig {
            if (obj == null) return BrandConfig()
            val align = runCatching {
                runCatching { HomeTitleAlignment.valueOf(obj.optString("homeTitleAlignment", HomeTitleAlignment.TOP_CENTER.name)) }.getOrDefault(HomeTitleAlignment.TOP_CENTER)
            }.getOrDefault(HomeTitleAlignment.TOP_CENTER)
            val labelsObj = obj.optJSONObject("dockLabels")
            val fontsObj = obj.optJSONObject("dockFonts")
            return BrandConfig(
                homeTitle = obj.optString("homeTitle", "YAMRAJ REAL").ifBlank { "YAMRAJ REAL" },
                homeTitleAlignment = align,
                homeTitleTopOffsetDp = obj.optDouble("homeTitleTopOffsetDp", 28.0).toFloat(),
                titleFont = ElementFontOverride.fromJson(obj.optJSONObject("titleFont")),
                dockLabels = DockTabId.entries.associateWith { tab ->
                    labelsObj?.optString(tab.name, tab.defaultLabel)?.ifBlank { tab.defaultLabel } ?: tab.defaultLabel
                },
                dockFonts = DockTabId.entries.associateWith { tab ->
                    ElementFontOverride.fromJson(fontsObj?.optJSONObject(tab.name))
                },
                hideHomeStatusBar = obj.optBoolean("hideHomeStatusBar", true),
                hideStatusBarEverywhere = obj.optBoolean("hideStatusBarEverywhere", false),
                labsLockEnabled = obj.optBoolean("labsLockEnabled", false)
            ).sanitized()
        }
    }
}

data class TileOverride(
    val accentArgb: Int? = null,
    val radiusDp: Float? = null,
    val customLabel: String? = null,
    val customSubtitle: String? = null,
    val surfaceMode: SurfaceMode? = null
) {
    fun isEmpty(): Boolean =
        accentArgb == null &&
            radiusDp == null &&
            customLabel.isNullOrBlank() &&
            customSubtitle.isNullOrBlank() &&
            surfaceMode == null

    fun sanitized(): TileOverride = copy(
        radiusDp = radiusDp?.coerceIn(6f, 36f),
        customLabel = customLabel?.trim()?.take(18)?.ifBlank { null },
        customSubtitle = customSubtitle?.trim()?.take(18)?.ifBlank { null }
    )

    fun toJson(): JSONObject = JSONObject().apply {
        if (accentArgb != null) put("accentArgb", accentArgb)
        if (radiusDp != null) put("radiusDp", radiusDp.toDouble())
        if (!customLabel.isNullOrBlank()) put("customLabel", customLabel)
        if (!customSubtitle.isNullOrBlank()) put("customSubtitle", customSubtitle)
        if (surfaceMode != null) put("surfaceMode", surfaceMode.name)
    }

    companion object {
        fun fromJson(obj: JSONObject?): TileOverride {
            if (obj == null) return TileOverride()
            val accent = if (obj.has("accentArgb")) obj.optInt("accentArgb") else null
            val radius = if (obj.has("radiusDp")) obj.optDouble("radiusDp", 20.0).toFloat() else null
            val label = if (obj.has("customLabel")) obj.optString("customLabel").ifBlank { null } else null
            val sub = if (obj.has("customSubtitle")) obj.optString("customSubtitle").ifBlank { null } else null
            val sMode = if (obj.has("surfaceMode")) {
                runCatching { SurfaceMode.valueOf(obj.optString("surfaceMode")) }.getOrNull()
            } else null
            return TileOverride(accent, radius, label, sub, sMode).sanitized()
        }
    }
}

data class GlassConfig(
    val gpuTier: GpuTier = GpuTier.BALANCED,
    val backdropBlurDp: Float = 18f,
    val dockOpacity: Float = 0.94f,
    val agslShaderEnabled: Boolean = true,
    val customAgslEnabled: Boolean = false,
    val customAgslCode: String = "",
    val shaderIntensity: Float = 0.28f,
    val shaderSpeed: Float = 0.75f,
    val iridescence: Float = 0.35f,
    val grainOpacity: Float = 0.03f,
    val cardEdgeShimmer: Boolean = true,
    val animatedRimSweep: Boolean = true,
    val touchRippleShine: Boolean = true,
    val cardOpacity: Float = 0.55f
) {
    fun sanitized(): GlassConfig = copy(
        backdropBlurDp = backdropBlurDp.coerceIn(0f, 42f),
        dockOpacity = dockOpacity.coerceIn(0.05f, 1f),
        cardOpacity = cardOpacity.coerceIn(0.05f, 1f),
        shaderIntensity = shaderIntensity.coerceIn(0f, 0.85f),
        shaderSpeed = shaderSpeed.coerceIn(0.1f, 2.2f),
        iridescence = iridescence.coerceIn(0f, 1f),
        grainOpacity = grainOpacity.coerceIn(0f, 0.14f),
        customAgslCode = customAgslCode.take(16_000)
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("gpuTier", gpuTier.name)
        put("backdropBlurDp", backdropBlurDp.toDouble())
        put("dockOpacity", dockOpacity.toDouble())
        put("cardOpacity", cardOpacity.toDouble())
        put("agslShaderEnabled", agslShaderEnabled)
        put("customAgslEnabled", customAgslEnabled)
        put("customAgslCode", customAgslCode)
        put("shaderIntensity", shaderIntensity.toDouble())
        put("shaderSpeed", shaderSpeed.toDouble())
        put("iridescence", iridescence.toDouble())
        put("grainOpacity", grainOpacity.toDouble())
        put("cardEdgeShimmer", cardEdgeShimmer)
        put("animatedRimSweep", animatedRimSweep)
        put("touchRippleShine", touchRippleShine)
    }

    companion object {
        fun fromJson(obj: JSONObject?): GlassConfig {
            if (obj == null) return GlassConfig()
            val tier = runCatching {
                GpuTier.valueOf(obj.optString("gpuTier", GpuTier.BALANCED.name))
            }.getOrDefault(GpuTier.BALANCED)
            return GlassConfig(
                gpuTier = tier,
                backdropBlurDp = obj.optDouble("backdropBlurDp", 18.0).toFloat(),
                dockOpacity = obj.optDouble("dockOpacity", 0.94).toFloat(),
                cardOpacity = obj.optDouble("cardOpacity", 0.55).toFloat(),
                agslShaderEnabled = obj.optBoolean("agslShaderEnabled", true),
                customAgslEnabled = obj.optBoolean("customAgslEnabled", false),
                customAgslCode = obj.optString("customAgslCode", ""),
                shaderIntensity = obj.optDouble("shaderIntensity", 0.28).toFloat(),
                shaderSpeed = obj.optDouble("shaderSpeed", 0.75).toFloat(),
                iridescence = obj.optDouble("iridescence", 0.35).toFloat(),
                grainOpacity = obj.optDouble("grainOpacity", 0.03).toFloat(),
                cardEdgeShimmer = obj.optBoolean("cardEdgeShimmer", true),
                animatedRimSweep = obj.optBoolean("animatedRimSweep", true),
                touchRippleShine = obj.optBoolean("touchRippleShine", true)
            ).sanitized()
        }
    }
}

data class SoundConfig(
    val enabled: Boolean = true,
    val masterVolume: Float = 0.42f,
    val respectRingerMode: Boolean = true,
    val clickStyle: ClickSoundStyle = ClickSoundStyle.CRISP,
    val playOnDock: Boolean = true,
    val playOnButtons: Boolean = true,
    val playOnSliderTick: Boolean = false,
    val playOnVault: Boolean = true,
    val customClickPath: String = "",
    val customClickName: String = ""
) {
    fun sanitized(): SoundConfig = copy(
        masterVolume = masterVolume.coerceIn(0f, 1f)
    )

    fun toJson(includeLocalPaths: Boolean = true): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("masterVolume", masterVolume.toDouble())
        put("respectRingerMode", respectRingerMode)
        put("clickStyle", clickStyle.name)
        put("playOnDock", playOnDock)
        put("playOnButtons", playOnButtons)
        put("playOnSliderTick", playOnSliderTick)
        put("playOnVault", playOnVault)
        put("customClickPath", if (includeLocalPaths) customClickPath else "")
        put("customClickName", if (includeLocalPaths) customClickName else "")
    }

    companion object {
        fun fromJson(obj: JSONObject?): SoundConfig {
            if (obj == null) return SoundConfig()
            val style = runCatching {
                ClickSoundStyle.valueOf(obj.optString("clickStyle", ClickSoundStyle.CRISP.name))
            }.getOrDefault(ClickSoundStyle.CRISP)
            return SoundConfig(
                enabled = obj.optBoolean("enabled", true),
                masterVolume = obj.optDouble("masterVolume", 0.42).toFloat(),
                respectRingerMode = obj.optBoolean("respectRingerMode", true),
                clickStyle = style,
                playOnDock = obj.optBoolean("playOnDock", true),
                playOnButtons = obj.optBoolean("playOnButtons", true),
                playOnSliderTick = obj.optBoolean("playOnSliderTick", false),
                playOnVault = obj.optBoolean("playOnVault", true),
                customClickPath = obj.optString("customClickPath", ""),
                customClickName = obj.optString("customClickName", "")
            ).sanitized()
        }
    }
}

data class AnimConfig(
    val heroPreset: HeroAnimPreset = HeroAnimPreset.LIQUID_ORB,
    val speed: Float = 1.0f,
    val paused: Boolean = false,
    val staggerEntrance: Boolean = true,
    val gyroParallax: Boolean = true,
    val activeAssetId: Long = -1L,
    val activeAssetFileName: String = "",
    val overlayTarget: String = "OFF",
    val overlayPosX: Float = 0.5f,
    val overlayPosY: Float = 0.25f,
    val overlaySizeDp: Float = 220f,
    val overlayHeightDp: Float = 220f,
    val overlayOpacity: Float = 0.45f
) {
    fun sanitized(): AnimConfig = copy(
        speed = speed.coerceIn(0.25f, 2.5f),
        activeAssetFileName = activeAssetFileName.trim().take(64),
        overlayTarget = overlayTarget.uppercase().takeIf { it in setOf("OFF", "HOME", "ALL") } ?: "OFF",
        overlayPosX = overlayPosX.coerceIn(0f, 1f),
        overlayPosY = overlayPosY.coerceIn(0f, 1f),
        overlaySizeDp = overlaySizeDp.coerceIn(24f, 800f),
            overlayHeightDp = overlayHeightDp.coerceIn(24f, 1000f),
        overlayOpacity = overlayOpacity.coerceIn(0.05f, 1f)
    )

    fun toJson(overrideAssetFileName: String? = null): JSONObject = JSONObject().apply {
        put("heroPreset", heroPreset.name)
        put("speed", speed.toDouble())
        put("paused", paused)
        put("staggerEntrance", staggerEntrance)
        put("gyroParallax", gyroParallax)
        put("activeAssetId", activeAssetId)
        put("activeAssetFileName", overrideAssetFileName ?: activeAssetFileName)
        put("overlayTarget", overlayTarget)
        put("overlayPosX", overlayPosX.toDouble())
        put("overlayPosY", overlayPosY.toDouble())
        put("overlaySizeDp", overlaySizeDp.toDouble())
            put("overlayHeightDp", overlayHeightDp.toDouble())
        put("overlayOpacity", overlayOpacity.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): AnimConfig {
            if (obj == null) return AnimConfig()
            val preset = runCatching {
                HeroAnimPreset.valueOf(obj.optString("heroPreset", HeroAnimPreset.LIQUID_ORB.name))
            }.getOrDefault(HeroAnimPreset.LIQUID_ORB)
            return AnimConfig(
                heroPreset = preset,
                speed = obj.optDouble("speed", 1.0).toFloat(),
                paused = obj.optBoolean("paused", false),
                staggerEntrance = obj.optBoolean("staggerEntrance", true),
                gyroParallax = obj.optBoolean("gyroParallax", true),
                activeAssetId = obj.optLong("activeAssetId", -1L),
                activeAssetFileName = obj.optString("activeAssetFileName", ""),
                overlayTarget = obj.optString("overlayTarget", "OFF"),
                overlayPosX = obj.optDouble("overlayPosX", 0.5).toFloat(),
                overlayPosY = obj.optDouble("overlayPosY", 0.25).toFloat(),
                overlaySizeDp = obj.optDouble("overlaySizeDp", 220.0).toFloat(),
                    overlayHeightDp = obj.optDouble("overlayHeightDp", obj.optDouble("overlaySizeDp", 220.0)).toFloat(),
                overlayOpacity = obj.optDouble("overlayOpacity", 0.45).toFloat()
            ).sanitized()
        }
    }
}

data class MotionConfig(
    val preset: MotionPreset = MotionPreset.IOS_FLUID,
    val stiffness: Float = MotionPreset.IOS_FLUID.stiffness,
    val dampingRatio: Float = MotionPreset.IOS_FLUID.dampingRatio,
    val durationScale: Float = MotionPreset.IOS_FLUID.durationScale,
    val staggerMs: Int = MotionPreset.IOS_FLUID.staggerMs,
    val pressScale: Float = MotionPreset.IOS_FLUID.pressScale,
    val reduceMotion: Boolean = false,
    val enable3DTilt: Boolean = true,
    val hapticStrength: HapticStrength = HapticStrength.CRISP,
    val hapticOnScrollTicks: Boolean = true
) {
    fun effectiveDuration(baseMs: Int): Int {
        if (reduceMotion) return max(40, (baseMs * 0.22f).toInt())
        return max(60, (baseMs * durationScale).toInt())
    }

    fun sanitized(): MotionConfig = copy(
        stiffness = stiffness.coerceIn(120f, 1200f),
        dampingRatio = dampingRatio.coerceIn(0.35f, 1.0f),
        durationScale = durationScale.coerceIn(0.2f, 2.2f),
        staggerMs = staggerMs.coerceIn(0, 120),
        pressScale = pressScale.coerceIn(0.88f, 0.99f)
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("preset", preset.name)
        put("stiffness", stiffness.toDouble())
        put("dampingRatio", dampingRatio.toDouble())
        put("durationScale", durationScale.toDouble())
        put("staggerMs", staggerMs)
        put("pressScale", pressScale.toDouble())
        put("reduceMotion", reduceMotion)
        put("enable3DTilt", enable3DTilt)
        put("hapticStrength", hapticStrength.name)
        put("hapticOnScrollTicks", hapticOnScrollTicks)
    }

    companion object {
        fun fromJson(obj: JSONObject?): MotionConfig {
            if (obj == null) return MotionConfig()
            val preset = runCatching {
                MotionPreset.valueOf(obj.optString("preset", MotionPreset.IOS_FLUID.name))
            }.getOrDefault(MotionPreset.IOS_FLUID)
            val haptic = runCatching {
                HapticStrength.valueOf(obj.optString("hapticStrength", HapticStrength.CRISP.name))
            }.getOrDefault(HapticStrength.CRISP)
            return MotionConfig(
                preset = preset,
                stiffness = obj.optDouble("stiffness", preset.stiffness.toDouble()).toFloat(),
                dampingRatio = obj.optDouble("dampingRatio", preset.dampingRatio.toDouble()).toFloat(),
                durationScale = obj.optDouble("durationScale", preset.durationScale.toDouble()).toFloat(),
                staggerMs = obj.optInt("staggerMs", preset.staggerMs),
                pressScale = obj.optDouble("pressScale", preset.pressScale.toDouble()).toFloat(),
                reduceMotion = obj.optBoolean("reduceMotion", false),
                enable3DTilt = obj.optBoolean("enable3DTilt", true),
                hapticStrength = haptic,
                hapticOnScrollTicks = obj.optBoolean("hapticOnScrollTicks", true)
            ).sanitized()
        }
    }
}

data class LayoutConfig(
    val proModeEnabled: Boolean = false,
    val gridColumns: Int = 4,
    val tileGapDp: Float = 12f,
    val cardPaddingDp: Float = 16f,
    val iconSizeDp: Float = 24f,
    val borderWidthDp: Float = 1.0f,
    val dockBottomOffsetDp: Float = 10f,
    val showTileLabels: Boolean = true,
    val compactHeader: Boolean = false,
    val moduleOrder: List<String> = DEFAULT_MODULE_ORDER,
    val hiddenModules: List<String> = emptyList(),
    val tileOverrides: Map<String, TileOverride> = emptyMap()
) {
    fun withTileOverride(key: String, override: TileOverride): LayoutConfig {
        val next = tileOverrides.toMutableMap()
        val clean = override.sanitized()
        if (clean.isEmpty()) next.remove(key) else next[key] = clean
        return copy(tileOverrides = next)
    }

    fun sanitized(): LayoutConfig {
        val valid = DEFAULT_MODULE_ORDER.toSet()
        val ordered = moduleOrder.filter { it in valid }.distinct().toMutableList()
        DEFAULT_MODULE_ORDER.forEach { if (it !in ordered) ordered.add(it) }
        val hidden = hiddenModules.filter { it in valid && it != "STUDIO" }.distinct()
        val cleanOverrides = tileOverrides
            .filterKeys { it in valid }
            .mapValues { (_, v) -> v.sanitized() }
            .filterValues { !it.isEmpty() }
        return copy(
            gridColumns = gridColumns.coerceIn(3, 5),
            tileGapDp = tileGapDp.coerceIn(6f, 22f),
            cardPaddingDp = cardPaddingDp.coerceIn(10f, 24f),
            iconSizeDp = iconSizeDp.coerceIn(18f, 34f),
            borderWidthDp = borderWidthDp.coerceIn(0.5f, 2.5f),
            dockBottomOffsetDp = dockBottomOffsetDp.coerceIn(2f, 28f),
            moduleOrder = ordered,
            hiddenModules = hidden,
            tileOverrides = cleanOverrides
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("proModeEnabled", proModeEnabled)
        put("gridColumns", gridColumns)
        put("tileGapDp", tileGapDp.toDouble())
        put("cardPaddingDp", cardPaddingDp.toDouble())
        put("iconSizeDp", iconSizeDp.toDouble())
        put("borderWidthDp", borderWidthDp.toDouble())
        put("dockBottomOffsetDp", dockBottomOffsetDp.toDouble())
        put("showTileLabels", showTileLabels)
        put("compactHeader", compactHeader)
        put("moduleOrder", JSONArray().apply { moduleOrder.forEach { put(it) } })
        put("hiddenModules", JSONArray().apply { hiddenModules.forEach { put(it) } })
        val ovObj = JSONObject()
        tileOverrides.forEach { (k, v) -> ovObj.put(k, v.toJson()) }
        put("tileOverrides", ovObj)
    }

    companion object {
        val DEFAULT_MODULE_ORDER = listOf(
            "NOTES", "VAULT", "TORCH", "BATTERY", "NETWORK", "TOOLS", "STUDIO", "LABS"
        )

        fun fromJson(obj: JSONObject?): LayoutConfig {
            if (obj == null) return LayoutConfig()
            val ordArr = obj.optJSONArray("moduleOrder")
            val order = if (ordArr != null && ordArr.length() > 0) {
                buildList { for (i in 0 until ordArr.length()) add(ordArr.optString(i)) }
            } else DEFAULT_MODULE_ORDER
            val hidArr = obj.optJSONArray("hiddenModules")
            val hidden = if (hidArr != null) {
                buildList { for (i in 0 until hidArr.length()) add(hidArr.optString(i)) }
            } else emptyList()

            val ovObj = obj.optJSONObject("tileOverrides")
            val overrides = mutableMapOf<String, TileOverride>()
            if (ovObj != null) {
                val keys = ovObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val parsed = TileOverride.fromJson(ovObj.optJSONObject(k))
                    if (!parsed.isEmpty()) overrides[k] = parsed
                }
            }

            return LayoutConfig(
                proModeEnabled = obj.optBoolean("proModeEnabled", false),
                gridColumns = obj.optInt("gridColumns", 4),
                tileGapDp = obj.optDouble("tileGapDp", 12.0).toFloat(),
                cardPaddingDp = obj.optDouble("cardPaddingDp", 16.0).toFloat(),
                iconSizeDp = obj.optDouble("iconSizeDp", 24.0).toFloat(),
                borderWidthDp = obj.optDouble("borderWidthDp", 1.0).toFloat(),
                dockBottomOffsetDp = obj.optDouble("dockBottomOffsetDp", 10.0).toFloat(),
                showTileLabels = obj.optBoolean("showTileLabels", true),
                compactHeader = obj.optBoolean("compactHeader", false),
                moduleOrder = order,
                hiddenModules = hidden,
                tileOverrides = overrides
            ).sanitized()
        }
    }
}

data class ThemeConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: String = "cyber_kernel",
    val name: String = "Cyber Kernel",
    val isDark: Boolean = true,
    val surfaceMode: SurfaceMode = SurfaceMode.SOFT_GLASS,
    val bgMode: BgMode = BgMode.GRADIENT_RADIAL,
    val bgColor: Int = 0xFF050806.toInt(),
    val bgGradientEnd: Int = 0xFF08140C.toInt(),
    val bgGradientAngle: Float = 145f,
    val wallpaperPath: String = "",
    val wallpaperDim: Float = 0.62f,
    val wallpaperBlurDp: Float = 0f,
    val wallpaperFit: String = "crop",
    val wallpaperTint: Float = 0f,
    val screenWallpapers: Map<String, String> = emptyMap(),
    val screenWallpaperDims: Map<String, Float> = emptyMap(),
    val screenWallpaperBlurs: Map<String, Float> = emptyMap(),
    val surfaceColor: Int = 0xEA0D1410.toInt(),
    val surfaceElevated: Int = 0xF5141E18.toInt(),
    val accentColor: Int = 0xFF22C55E.toInt(),
    val accentSecondary: Int = 0xFF2563EB.toInt(),
    val glowColor: Int = 0xFF16A34A.toInt(),
    val glowIntensity: Float = 0.28f,
    val rimOpacity: Float = 0.22f,
    val borderColor: Int = 0x3834D399.toInt(),
    val textPrimary: Int = 0xFFF8FAFC.toInt(),
    val textSecondary: Int = 0xFFB8CEC1.toInt(),
    val textMuted: Int = 0xFF839B8D.toInt(),
    val successColor: Int = 0xFF22C55E.toInt(),
    val warningColor: Int = 0xFFF59E0B.toInt(),
    val dangerColor: Int = 0xFFEF4444.toInt(),
    val tileRadiusDp: Float = 20f,
    val cardRadiusDp: Float = 22f,
    val dockRadiusDp: Float = 30f,
    val buttonRadiusDp: Float = 16f,
    val useIosControls: Boolean = true,
    val fontSource: FontSourceType = FontSourceType.SYSTEM_SANS,
    val useSystemMonoForNumbers: Boolean = false,
    val importedFontPath: String = "",
    val importedFontName: String = "",
    val followSystemFontScale: Boolean = false,
    val appFontScale: Float = 1.0f,
    val letterSpacingSp: Float = 0.1f,
    val lineHeightMultiplier: Float = 1.32f,
    val headerWeight: HeaderWeightOption = HeaderWeightOption.SEMIBOLD,
    val glass: GlassConfig = GlassConfig(),
    val sound: SoundConfig = SoundConfig(),
    val anim: AnimConfig = AnimConfig(),
    val layout: LayoutConfig = LayoutConfig(),
    val motion: MotionConfig = MotionConfig(),
    val brand: BrandConfig = BrandConfig(),
    val recentColors: List<Int> = DEFAULT_RECENT_COLORS
) {
    /**
     * Applies a visual style preset while preserving the user's fonts, layout, per-tile overrides,
     * custom SFX, custom AGSL code draft, and active Lottie asset selection.
     */
    fun applyVisualPreset(
        preset: ThemeConfig,
        preserveUserLayoutAndAssets: Boolean = true
    ): ThemeConfig {
        if (!preserveUserLayoutAndAssets) {
            return preset.copy(
                recentColors = recentColors,
                fontSource = fontSource,
                importedFontPath = importedFontPath,
                importedFontName = importedFontName,
                useSystemMonoForNumbers = useSystemMonoForNumbers,
                brand = brand
            ).sanitized()
        }
        return preset.copy(
            recentColors = recentColors,
            fontSource = fontSource,
            useSystemMonoForNumbers = useSystemMonoForNumbers,
            importedFontPath = importedFontPath,
            importedFontName = importedFontName,
            followSystemFontScale = followSystemFontScale,
            appFontScale = appFontScale,
            letterSpacingSp = letterSpacingSp,
            lineHeightMultiplier = lineHeightMultiplier,
            headerWeight = headerWeight,
            wallpaperPath = if (bgMode == BgMode.WALLPAPER && wallpaperPath.isNotBlank()) wallpaperPath else "",
            bgMode = if (bgMode == BgMode.WALLPAPER && (wallpaperPath.isNotBlank() || screenWallpapers.isNotEmpty())) BgMode.WALLPAPER else preset.bgMode,
            wallpaperDim = wallpaperDim,
            wallpaperBlurDp = wallpaperBlurDp,
            wallpaperFit = wallpaperFit,
            wallpaperTint = wallpaperTint,
            screenWallpapers = screenWallpapers,
            screenWallpaperDims = screenWallpaperDims,
            screenWallpaperBlurs = screenWallpaperBlurs,
            glass = preset.glass.copy(
                customAgslEnabled = false,
                customAgslCode = glass.customAgslCode,
                touchRippleShine = glass.touchRippleShine
            ),
            sound = sound.copy(
                clickStyle = preset.sound.clickStyle
            ),
            anim = anim.copy(
                heroPreset = if (anim.heroPreset == HeroAnimPreset.LOTTIE_ASSET && anim.activeAssetId > 0L) {
                    HeroAnimPreset.LOTTIE_ASSET
                } else preset.anim.heroPreset
            ),
            layout = layout,
            brand = brand,
            motion = motion.copy(
                preset = preset.motion.preset,
                stiffness = preset.motion.stiffness,
                dampingRatio = preset.motion.dampingRatio,
                durationScale = preset.motion.durationScale,
                pressScale = preset.motion.pressScale
            )
        ).sanitized()
    }

    fun markCustomEdited(): ThemeConfig =
        if (id == "custom") this else copy(id = "custom")

    fun sanitized(): ThemeConfig = copy(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        name = name.trim().take(40).ifEmpty { "Custom Theme" },
        bgColor = enforceOpaque(bgColor),
        bgGradientEnd = enforceOpaque(bgGradientEnd),
        bgGradientAngle = ((bgGradientAngle % 360f) + 360f) % 360f,
        wallpaperDim = wallpaperDim.coerceIn(0f, 0.94f),
        wallpaperBlurDp = wallpaperBlurDp.coerceIn(0f, 40f),
        wallpaperFit = wallpaperFit.lowercase().takeIf { it in listOf("crop", "fit", "stretch") } ?: "crop",
        wallpaperTint = wallpaperTint.coerceIn(0f, 0.6f),
        glowIntensity = glowIntensity.coerceIn(0f, 0.85f),
        rimOpacity = rimOpacity.coerceIn(0f, 0.60f),
        tileRadiusDp = tileRadiusDp.coerceIn(6f, 36f),
        cardRadiusDp = cardRadiusDp.coerceIn(6f, 36f),
        dockRadiusDp = dockRadiusDp.coerceIn(10f, 40f),
        buttonRadiusDp = buttonRadiusDp.coerceIn(6f, 32f),
        appFontScale = appFontScale.coerceIn(0.78f, 1.38f),
        letterSpacingSp = letterSpacingSp.coerceIn(-0.4f, 2.0f),
        lineHeightMultiplier = lineHeightMultiplier.coerceIn(0.95f, 2.20f),
        glass = glass.sanitized(),
        sound = sound.sanitized(),
        anim = anim.sanitized(),
        layout = layout.sanitized(),
        motion = motion.sanitized(),
        brand = brand.sanitized(),
        recentColors = recentColors.distinct().take(12)
    )

    fun withRecentColor(argb: Int): ThemeConfig {
        val next = listOf(argb) + recentColors.filterNot { it == argb }
        return copy(recentColors = next.take(12))
    }

    
    fun resolveWallpaperPath(screenKey: String): String {
        val k = screenKey.lowercase()
        val dedicated = if (k != "all") screenWallpapers[k].orEmpty() else ""
        return dedicated.ifBlank { wallpaperPath }
    }

    fun resolveWallpaperDim(screenKey: String): Float {
        val k = screenKey.lowercase()
        return (if (k != "all") screenWallpaperDims[k] else null)?.coerceIn(0f, 0.94f)
            ?: wallpaperDim.coerceIn(0f, 0.94f)
    }

    fun resolveWallpaperBlur(screenKey: String): Float {
        val k = screenKey.lowercase()
        return (if (k != "all") screenWallpaperBlurs[k] else null)?.coerceIn(0f, 40f)
            ?: wallpaperBlurDp.coerceIn(0f, 40f)
    }


    fun toJson(
        includeLocalPaths: Boolean = true,
        overrideAssetFileName: String? = null
    ): JSONObject = JSONObject().apply {
        val safeBgMode = if (!includeLocalPaths && bgMode == BgMode.WALLPAPER) BgMode.GRADIENT_RADIAL else bgMode
        val safeFontSource = if (!includeLocalPaths && fontSource == FontSourceType.IMPORTED) FontSourceType.BUNDLED_INTER else fontSource
        put("format", "ymtheme")
        put("schemaVersion", CURRENT_SCHEMA_VERSION)
        put("id", id)
        put("name", name)
        put("isDark", isDark)
        put("surfaceMode", surfaceMode.name)
        put("bgMode", safeBgMode.name)
        put("bgColor", enforceOpaque(bgColor))
        put("bgGradientEnd", enforceOpaque(bgGradientEnd))
        put("bgGradientAngle", bgGradientAngle.toDouble())
        put("wallpaperPath", if (includeLocalPaths) wallpaperPath else "")
        put("wallpaperDim", wallpaperDim.toDouble())
        put("wallpaperBlurDp", wallpaperBlurDp.toDouble())
        put("wallpaperFit", wallpaperFit)
        put("wallpaperTint", wallpaperTint.toDouble())
        if (includeLocalPaths) {
            put("screenWallpapers", JSONObject().apply {
                screenWallpapers.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            })
        put("screenWallpaperDims", JSONObject().apply {
            screenWallpaperDims.forEach { (k, v) -> put(k, v.toDouble()) }
        })
        put("screenWallpaperBlurs", JSONObject().apply {
            screenWallpaperBlurs.forEach { (k, v) -> put(k, v.toDouble()) }
        })
        }
        put("surfaceColor", surfaceColor)
        put("surfaceElevated", surfaceElevated)
        put("accentColor", accentColor)
        put("accentSecondary", accentSecondary)
        put("glowColor", glowColor)
        put("glowIntensity", glowIntensity.toDouble())
        put("rimOpacity", rimOpacity.toDouble())
        put("borderColor", borderColor)
        put("textPrimary", textPrimary)
        put("textSecondary", textSecondary)
        put("textMuted", textMuted)
        put("successColor", successColor)
        put("warningColor", warningColor)
        put("dangerColor", dangerColor)
        put("tileRadiusDp", tileRadiusDp.toDouble())
        put("cardRadiusDp", cardRadiusDp.toDouble())
        put("dockRadiusDp", dockRadiusDp.toDouble())
        put("buttonRadiusDp", buttonRadiusDp.toDouble())
        put("useIosControls", useIosControls)
        put("fontSource", safeFontSource.name)
        put("useSystemMonoForNumbers", useSystemMonoForNumbers)
        put("importedFontPath", if (includeLocalPaths) importedFontPath else "")
        put("importedFontName", if (includeLocalPaths) importedFontName else "")
        put("followSystemFontScale", followSystemFontScale)
        put("appFontScale", appFontScale.toDouble())
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("lineHeightMultiplier", lineHeightMultiplier.toDouble())
        put("headerWeight", headerWeight.name)
        put("glass", glass.toJson())
        put("sound", sound.toJson(includeLocalPaths))
        put("anim", anim.toJson(overrideAssetFileName))
        put("layout", layout.toJson())
        put("motion", motion.toJson())
        put("brand", brand.toJson(includeLocalPaths))
        put("recentColors", JSONArray().apply { recentColors.forEach { put(it) } })
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 7

        val DEFAULT_RECENT_COLORS = listOf(
            0xFF22C55E.toInt(),
            0xFF2563EB.toInt(),
            0xFF0A84FF.toInt(),
            0xFF38BDF8.toInt(),
            0xFFEF4444.toInt(),
            0xFFF59E0B.toInt(),
            0xFFA855F7.toInt(),
            0xFF14B8A6.toInt()
        )

        fun enforceOpaque(argb: Int): Int = (0xFF shl 24) or (argb and 0x00FFFFFF)

        fun fromJson(obj: JSONObject, fallback: ThemeConfig = YamrajPresets.CyberKernel): ThemeConfig {
            val sMode = runCatching {
                SurfaceMode.valueOf(obj.optString("surfaceMode", fallback.surfaceMode.name))
            }.getOrDefault(fallback.surfaceMode)
            val bMode = runCatching {
                BgMode.valueOf(obj.optString("bgMode", fallback.bgMode.name))
            }.getOrDefault(fallback.bgMode)
            val fSrc = runCatching {
                FontSourceType.valueOf(obj.optString("fontSource", fallback.fontSource.name))
            }.getOrDefault(fallback.fontSource)
            val hWeight = runCatching {
                HeaderWeightOption.valueOf(obj.optString("headerWeight", fallback.headerWeight.name))
            }.getOrDefault(fallback.headerWeight)

            val recentArr = obj.optJSONArray("recentColors")
            val recents = if (recentArr != null && recentArr.length() > 0) {
                buildList {
                    for (i in 0 until min(recentArr.length(), 12)) add(recentArr.optInt(i))
                }
            } else fallback.recentColors

            val legacyRadius = if (obj.has("globalRadiusDp")) {
                obj.optDouble("globalRadiusDp", fallback.cardRadiusDp.toDouble()).toFloat()
            } else null

            val rawWpPath = obj.optString("wallpaperPath", "")
            val rawFontPath = obj.optString("importedFontPath", "")
            val hasScreenWp = obj.optJSONObject("screenWallpapers")?.let { it.length() > 0 } == true
            val safeBgMode = if (bMode == BgMode.WALLPAPER && rawWpPath.isBlank() && !hasScreenWp) BgMode.GRADIENT_RADIAL else bMode
            val safeFontSource = if (fSrc == FontSourceType.IMPORTED && rawFontPath.isBlank()) fallback.fontSource else fSrc

            return ThemeConfig(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                id = obj.optString("id", fallback.id).ifBlank { fallback.id },
                name = obj.optString("name", fallback.name),
                isDark = obj.optBoolean("isDark", fallback.isDark),
                surfaceMode = sMode,
                bgMode = safeBgMode,
                bgColor = obj.optInt("bgColor", fallback.bgColor),
                bgGradientEnd = obj.optInt("bgGradientEnd", fallback.bgGradientEnd),
                bgGradientAngle = obj.optDouble("bgGradientAngle", fallback.bgGradientAngle.toDouble()).toFloat(),
                wallpaperPath = rawWpPath,
                wallpaperDim = obj.optDouble("wallpaperDim", fallback.wallpaperDim.toDouble()).toFloat(),
                wallpaperBlurDp = obj.optDouble("wallpaperBlurDp", fallback.wallpaperBlurDp.toDouble()).toFloat(),
                wallpaperFit = obj.optString("wallpaperFit", fallback.wallpaperFit),
                wallpaperTint = obj.optDouble("wallpaperTint", fallback.wallpaperTint.toDouble()).toFloat(),
                screenWallpapers = buildMap {
                    val sw = obj.optJSONObject("screenWallpapers")
                    if (sw != null) {
                        val keys = sw.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = sw.optString(k, "")
                            if (v.isNotBlank()) put(k.lowercase(), v)
                        }
                    }
                },
                screenWallpaperDims = buildMap {
                    val sd = obj.optJSONObject("screenWallpaperDims")
                    if (sd != null) {
                        val ks = sd.keys()
                        while (ks.hasNext()) {
                            val k = ks.next().lowercase()
                            put(k, sd.optDouble(k, fallback.wallpaperDim.toDouble()).toFloat().coerceIn(0f, 0.94f))
                        }
                    }
                },
                screenWallpaperBlurs = buildMap {
                    val sb = obj.optJSONObject("screenWallpaperBlurs")
                    if (sb != null) {
                        val ks = sb.keys()
                        while (ks.hasNext()) {
                            val k = ks.next().lowercase()
                            put(k, sb.optDouble(k, fallback.wallpaperBlurDp.toDouble()).toFloat().coerceIn(0f, 40f))
                        }
                    }
                },
                surfaceColor = obj.optInt("surfaceColor", fallback.surfaceColor),
                surfaceElevated = obj.optInt("surfaceElevated", fallback.surfaceElevated),
                accentColor = obj.optInt("accentColor", fallback.accentColor),
                accentSecondary = obj.optInt("accentSecondary", fallback.accentSecondary),
                glowColor = obj.optInt("glowColor", fallback.glowColor),
                glowIntensity = obj.optDouble("glowIntensity", fallback.glowIntensity.toDouble()).toFloat(),
                rimOpacity = obj.optDouble("rimOpacity", fallback.rimOpacity.toDouble()).toFloat(),
                borderColor = obj.optInt("borderColor", fallback.borderColor),
                textPrimary = obj.optInt("textPrimary", fallback.textPrimary),
                textSecondary = obj.optInt("textSecondary", fallback.textSecondary),
                textMuted = obj.optInt("textMuted", fallback.textMuted),
                successColor = obj.optInt("successColor", fallback.successColor),
                warningColor = obj.optInt("warningColor", fallback.warningColor),
                dangerColor = obj.optInt("dangerColor", fallback.dangerColor),
                tileRadiusDp = obj.optDouble("tileRadiusDp", (legacyRadius ?: fallback.tileRadiusDp).toDouble()).toFloat(),
                cardRadiusDp = obj.optDouble("cardRadiusDp", (legacyRadius ?: fallback.cardRadiusDp).toDouble()).toFloat(),
                dockRadiusDp = obj.optDouble("dockRadiusDp", ((legacyRadius ?: 22f) + 8f).toDouble()).toFloat(),
                buttonRadiusDp = obj.optDouble("buttonRadiusDp", (legacyRadius ?: fallback.buttonRadiusDp).toDouble()).toFloat(),
                useIosControls = obj.optBoolean("useIosControls", fallback.useIosControls),
                fontSource = safeFontSource,
                useSystemMonoForNumbers = obj.optBoolean("useSystemMonoForNumbers", false),
                importedFontPath = rawFontPath,
                importedFontName = obj.optString("importedFontName", ""),
                followSystemFontScale = obj.optBoolean("followSystemFontScale", fallback.followSystemFontScale),
                appFontScale = obj.optDouble("appFontScale", fallback.appFontScale.toDouble()).toFloat(),
                letterSpacingSp = obj.optDouble("letterSpacingSp", fallback.letterSpacingSp.toDouble()).toFloat(),
                lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", fallback.lineHeightMultiplier.toDouble()).toFloat(),
                headerWeight = hWeight,
                glass = GlassConfig.fromJson(obj.optJSONObject("glass")),
                sound = SoundConfig.fromJson(obj.optJSONObject("sound")),
                anim = AnimConfig.fromJson(obj.optJSONObject("anim")),
                layout = LayoutConfig.fromJson(obj.optJSONObject("layout")),
                motion = MotionConfig.fromJson(obj.optJSONObject("motion")),
                brand = BrandConfig.fromJson(obj.optJSONObject("brand")),
                recentColors = recents
            ).sanitized()
        }
    }
}

object YamrajPresets {
    val CyberKernel = ThemeConfig(
        id = "cyber_kernel",
        name = "Dark OLED",
        isDark = true,
        surfaceMode = SurfaceMode.SOFT_GLASS,
        bgMode = BgMode.GRADIENT_RADIAL,
        bgColor = 0xFF040705.toInt(),
        bgGradientEnd = 0xFF09160E.toInt(),
        bgGradientAngle = 145f,
        surfaceColor = 0xEB0C130F.toInt(),
        surfaceElevated = 0xF5121D17.toInt(),
        accentColor = 0xFF22C55E.toInt(),
        accentSecondary = 0xFF10B981.toInt(),
        glowColor = 0xFF16A34A.toInt(),
        glowIntensity = 0.28f,
        rimOpacity = 0.24f,
        borderColor = 0x3834D399.toInt(),
        textPrimary = 0xFFF8FAFC.toInt(),
        textSecondary = 0xFFB8CEC1.toInt(),
        textMuted = 0xFF839B8D.toInt(),
        tileRadiusDp = 20f,
        cardRadiusDp = 22f,
        dockRadiusDp = 30f,
        buttonRadiusDp = 16f,
        useIosControls = true,
        glass = GlassConfig(gpuTier = GpuTier.BALANCED, backdropBlurDp = 16f, dockOpacity = 0.94f, shaderIntensity = 0.24f),
        anim = AnimConfig(heroPreset = HeroAnimPreset.PULSE_RADAR)
    )

    val LiquidAurora = ThemeConfig(
        id = "liquid_aurora",
        name = "Liquid Aurora",
        isDark = true,
        surfaceMode = SurfaceMode.FROSTED_GLASS,
        bgMode = BgMode.GRADIENT_RADIAL,
        bgColor = 0xFF050712.toInt(),
        bgGradientEnd = 0xFF121A3A.toInt(),
        bgGradientAngle = 135f,
        surfaceColor = 0xC80E1426.toInt(),
        surfaceElevated = 0xE6141C33.toInt(),
        accentColor = 0xFF38BDF8.toInt(),
        accentSecondary = 0xFFA855F7.toInt(),
        glowColor = 0xFF0EA5E9.toInt(),
        glowIntensity = 0.36f,
        rimOpacity = 0.36f,
        borderColor = 0x50BAE6FD.toInt(),
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xFFDCE5F2.toInt(),
        textMuted = 0xFFA3B3CA.toInt(),
        tileRadiusDp = 24f,
        cardRadiusDp = 26f,
        dockRadiusDp = 34f,
        buttonRadiusDp = 20f,
        useIosControls = true,
        glass = GlassConfig(
            gpuTier = GpuTier.ULTRA,
            backdropBlurDp = 24f,
            dockOpacity = 0.94f,
            agslShaderEnabled = true,
            shaderIntensity = 0.40f,
            shaderSpeed = 0.85f,
            iridescence = 0.62f,
            grainOpacity = 0.035f,
            cardEdgeShimmer = true,
            animatedRimSweep = true,
            touchRippleShine = true
        ),
        sound = SoundConfig(clickStyle = ClickSoundStyle.GLASS),
        anim = AnimConfig(heroPreset = HeroAnimPreset.LIQUID_ORB)
    )

    val OledBlue = ThemeConfig(
        id = "oled_blue",
        name = "OLED Blue",
        isDark = true,
        surfaceMode = SurfaceMode.OLED_SOLID,
        bgMode = BgMode.SOLID,
        bgColor = 0xFF000000.toInt(),
        bgGradientEnd = 0xFF0A1020.toInt(),
        surfaceColor = 0xFF0D1117.toInt(),
        surfaceElevated = 0xFF161B22.toInt(),
        accentColor = 0xFF2563EB.toInt(),
        accentSecondary = 0xFF38BDF8.toInt(),
        glowColor = 0xFF2563EB.toInt(),
        glowIntensity = 0.16f,
        rimOpacity = 0.18f,
        borderColor = 0xFF263042.toInt(),
        textPrimary = 0xFFF8FAFC.toInt(),
        textSecondary = 0xFFB5C4D8.toInt(),
        textMuted = 0xFF8393A8.toInt(),
        tileRadiusDp = 18f,
        cardRadiusDp = 20f,
        dockRadiusDp = 28f,
        buttonRadiusDp = 14f,
        useIosControls = true,
        glass = GlassConfig(gpuTier = GpuTier.LITE, backdropBlurDp = 0f, dockOpacity = 0.96f, agslShaderEnabled = false, grainOpacity = 0f),
        anim = AnimConfig(heroPreset = HeroAnimPreset.NEURAL_GRID)
    )

    val IosMidnight = ThemeConfig(
        id = "ios_midnight",
        name = "Midnight Glass",
        isDark = true,
        surfaceMode = SurfaceMode.SOFT_GLASS,
        bgMode = BgMode.GRADIENT_LINEAR,
        bgColor = 0xFF05060A.toInt(),
        bgGradientEnd = 0xFF0E1320.toInt(),
        bgGradientAngle = 180f,
        surfaceColor = 0xE2121620.toInt(),
        surfaceElevated = 0xF21B2030.toInt(),
        accentColor = 0xFF0A84FF.toInt(),
        accentSecondary = 0xFF5E5CE6.toInt(),
        glowColor = 0xFF0A84FF.toInt(),
        glowIntensity = 0.22f,
        rimOpacity = 0.28f,
        borderColor = 0x33FFFFFF,
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xFFC5CDDD.toInt(),
        textMuted = 0xFF8E98AD.toInt(),
        tileRadiusDp = 22f,
        cardRadiusDp = 24f,
        dockRadiusDp = 34f,
        buttonRadiusDp = 18f,
        useIosControls = true,
        glass = GlassConfig(gpuTier = GpuTier.BALANCED, dockOpacity = 0.94f),
        sound = SoundConfig(clickStyle = ClickSoundStyle.SOFT),
        motion = MotionConfig(preset = MotionPreset.IOS_FLUID),
        anim = AnimConfig(heroPreset = HeroAnimPreset.ORBIT_RING)
    )

    val FrostedGlass = ThemeConfig(
        id = "frosted_glass",
        name = "Frosted Glass",
        isDark = true,
        surfaceMode = SurfaceMode.FROSTED_GLASS,
        bgMode = BgMode.GRADIENT_RADIAL,
        bgColor = 0xFF060913.toInt(),
        bgGradientEnd = 0xFF131D36.toInt(),
        surfaceColor = 0xCC11192B.toInt(),
        surfaceElevated = 0xE818223A.toInt(),
        accentColor = 0xFF38BDF8.toInt(),
        accentSecondary = 0xFFA78BFA.toInt(),
        glowColor = 0xFF38BDF8.toInt(),
        glowIntensity = 0.34f,
        rimOpacity = 0.34f,
        borderColor = 0x48BAE6FD.toInt(),
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xFFD6E1F0.toInt(),
        textMuted = 0xFFA0B0C8.toInt(),
        tileRadiusDp = 24f,
        cardRadiusDp = 26f,
        dockRadiusDp = 34f,
        buttonRadiusDp = 20f,
        useIosControls = true,
        glass = GlassConfig(gpuTier = GpuTier.BALANCED, backdropBlurDp = 20f, dockOpacity = 0.94f, shaderIntensity = 0.28f)
    )

    val MaterialTonal = ThemeConfig(
        id = "material_tonal",
        name = "Material Tonal",
        isDark = true,
        surfaceMode = SurfaceMode.MATERIAL_3,
        bgMode = BgMode.SOLID,
        bgColor = 0xFF0F1218.toInt(),
        bgGradientEnd = 0xFF161B24.toInt(),
        surfaceColor = 0xFF1A1F29.toInt(),
        surfaceElevated = 0xFF252C3A.toInt(),
        accentColor = 0xFF8AB4F8.toInt(),
        accentSecondary = 0xFFA8DAB5.toInt(),
        glowColor = 0xFF8AB4F8.toInt(),
        glowIntensity = 0.10f,
        rimOpacity = 0.08f,
        borderColor = 0xFF2F384A.toInt(),
        textPrimary = 0xFFEBF0F6.toInt(),
        textSecondary = 0xFFB8C2D2.toInt(),
        textMuted = 0xFF8994A6.toInt(),
        tileRadiusDp = 20f,
        cardRadiusDp = 24f,
        dockRadiusDp = 26f,
        buttonRadiusDp = 24f,
        useIosControls = false,
        glass = GlassConfig(gpuTier = GpuTier.LITE, dockOpacity = 0.96f, agslShaderEnabled = false, grainOpacity = 0f),
        motion = MotionConfig(preset = MotionPreset.BALANCED),
        anim = AnimConfig(heroPreset = HeroAnimPreset.WAVEFORM)
    )

    val CrimsonObsidian = ThemeConfig(
        id = "crimson_obsidian",
        name = "Crimson Core",
        isDark = true,
        surfaceMode = SurfaceMode.SOFT_GLASS,
        bgMode = BgMode.GRADIENT_RADIAL,
        bgColor = 0xFF070405.toInt(),
        bgGradientEnd = 0xFF1A090C.toInt(),
        surfaceColor = 0xEB140C0E.toInt(),
        surfaceElevated = 0xF5221216.toInt(),
        accentColor = 0xFFF43F5E.toInt(),
        accentSecondary = 0xFFFB923C.toInt(),
        glowColor = 0xFFE11D48.toInt(),
        glowIntensity = 0.28f,
        rimOpacity = 0.24f,
        borderColor = 0x38FB7185.toInt(),
        textPrimary = 0xFFFFF1F2.toInt(),
        textSecondary = 0xFFD9BCC2.toInt(),
        textMuted = 0xFFA7868D.toInt(),
        tileRadiusDp = 20f,
        cardRadiusDp = 22f,
        dockRadiusDp = 30f,
        buttonRadiusDp = 16f,
        useIosControls = true,
        sound = SoundConfig(clickStyle = ClickSoundStyle.MECHANICAL)
    )

    // PaperLight textMuted darkened to #4B5563 (~6.8:1 WCAG AA/AAA pass on white/light surface!)
    val PaperLight = ThemeConfig(
        id = "paper_light",
        name = "Paper Light",
        isDark = false,
        surfaceMode = SurfaceMode.MATERIAL_3,
        bgMode = BgMode.GRADIENT_LINEAR,
        bgColor = 0xFFF4F6FA.toInt(),
        bgGradientEnd = 0xFFE8EEF8.toInt(),
        surfaceColor = 0xFFFFFFFF.toInt(),
        surfaceElevated = 0xFFF0F4FC.toInt(),
        accentColor = 0xFF2563EB.toInt(),
        accentSecondary = 0xFF0EA5E9.toInt(),
        glowColor = 0xFF3B82F6.toInt(),
        glowIntensity = 0.12f,
        rimOpacity = 0.35f,
        borderColor = 0xFFD0D9E8.toInt(),
        textPrimary = 0xFF0F172A.toInt(),
        textSecondary = 0xFF334155.toInt(),
        textMuted = 0xFF4B5563.toInt(),
        tileRadiusDp = 20f,
        cardRadiusDp = 22f,
        dockRadiusDp = 30f,
        buttonRadiusDp = 16f,
        useIosControls = true,
        glass = GlassConfig(gpuTier = GpuTier.LITE, dockOpacity = 0.96f, agslShaderEnabled = false, grainOpacity = 0.015f)
    )

    val all: List<ThemeConfig> = listOf(
        CyberKernel,
        LiquidAurora,
        OledBlue,
        IosMidnight,
        FrostedGlass,
        MaterialTonal,
        CrimsonObsidian,
        PaperLight
    )
}

object ColorMath {
    fun toHex(argb: Int, includeAlpha: Boolean = true): String {
        return if (includeAlpha) {
            String.format(Locale.US, "#%08X", argb)
        } else {
            String.format(Locale.US, "#%06X", argb and 0x00FFFFFF)
        }
    }

    fun isValidHex(raw: String): Boolean {
        val cleaned = raw.trim().removePrefix("#")
        return cleaned.length in listOf(6, 8) && cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun parseHex(raw: String, fallback: Int): Int {
        val cleaned = raw.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() } ?: fallback
            8 -> cleaned.toLongOrNull(16)?.toInt() ?: fallback
            else -> fallback
        }
    }

    fun relativeLuminance(argb: Int): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun bestOnColor(
        bgArgb: Int,
        darkFg: Int = 0xFF041008.toInt(),
        lightFg: Int = 0xFFFFFFFF.toInt()
    ): Int {
        return if (contrastRatio(darkFg, bgArgb) >= contrastRatio(lightFg, bgArgb)) darkFg else lightFg
    }

    fun isLightColor(argb: Int): Boolean = bestOnColor(argb) != 0xFFFFFFFF.toInt()
}

package com.yamraj.real.core.design

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface as NativeTypeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class BundledFontStatus(
    val hasBundledPrimary: Boolean,
    val hasBundledMono: Boolean,
    val primaryCount: Int,
    val primaryLabel: String
)

data class ImportedFontItem(
    val name: String,
    val path: String,
    val sizeBytes: Long
)

object FontManager {
    private val familyCache = ConcurrentHashMap<String, FontFamily>()

    private val nunitoNames = listOf(
        "nunito_regular" to FontWeight.Normal,
        "nunito_medium" to FontWeight.Medium,
        "nunito_semibold" to FontWeight.SemiBold,
        "nunito_bold" to FontWeight.Bold
    )

    private val interNames = listOf(
        "inter_regular" to FontWeight.Normal,
        "inter_medium" to FontWeight.Medium,
        "inter_semibold" to FontWeight.SemiBold,
        "inter_bold" to FontWeight.Bold
    )

    @SuppressLint("DiscouragedApi")
    fun checkBundledStatus(context: Context): BundledFontStatus {
        val pkg = context.packageName
        val res = context.resources
        val nunitoCount = nunitoNames.count { res.getIdentifier(it.first, "font", pkg) != 0 }
        val interCount = interNames.count { res.getIdentifier(it.first, "font", pkg) != 0 }
        val monoFound = res.getIdentifier("jetbrains_mono_regular", "font", pkg) != 0
        return when {
            nunitoCount > 0 -> BundledFontStatus(true, monoFound, nunitoCount, "Nunito ($nunitoCount/4)")
            interCount > 0 -> BundledFontStatus(true, monoFound, interCount, "Bundled ($interCount/4)")
            else -> BundledFontStatus(false, monoFound, 0, "Not Bundled")
        }
    }

    fun listImportedFonts(context: Context): List<ImportedFontItem> {
        val dir = File(context.filesDir, "yamraj_fonts")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                ImportedFontItem(
                    name = it.nameWithoutExtension.replace('_', ' '),
                    path = it.absolutePath,
                    sizeBytes = it.length()
                )
            } ?: emptyList()
    }

    fun deleteImportedFont(path: String): Boolean {
        return runCatching {
            val f = File(path)
            if (f.exists()) f.delete() else false
        }.getOrDefault(false)
    }


    /**
     * Scoped per-element typography resolver (v1.2):
     * Applies font family, imported .ttf/.otf, scale, weight & letter spacing to ONLY the single
     * target element (Home title or an individual dock tab) without mutating global MaterialTheme.
     */
    fun resolveElementTextStyle(
        context: Context,
        config: ThemeConfig,
        baseStyle: TextStyle,
        override: ElementFontOverride
    ): TextStyle {
        val clean = override.sanitized()
        val family = if (clean.useGlobalFont) {
            resolveFamily(context, config)
        } else {
            val scopedKey = "elem|${clean.fontSource.name}|${clean.importedFontPath}"
            familyCache[scopedKey] ?: run {
                val resolved = when (clean.fontSource) {
                    FontSourceType.SYSTEM_SANS -> FontFamily.SansSerif
                    FontSourceType.SYSTEM_MONO -> FontFamily.Monospace
                    FontSourceType.BUNDLED_INTER -> loadBundledPrimary(context) ?: FontFamily.SansSerif
                    FontSourceType.BUNDLED_MONO -> loadBundledMono(context) ?: FontFamily.Monospace
                    FontSourceType.IMPORTED -> loadImportedFont(clean.importedFontPath) ?: resolveFamily(context, config)
                }
                familyCache[scopedKey] = resolved
                resolved
            }
        }
        val baseSize = baseStyle.fontSize.value.takeIf { it > 0f } ?: 14f
        val nextWeight = clean.weight?.let { FontWeight(it.weightValue) } ?: baseStyle.fontWeight
        val nextTracking = if (clean.hasCustomLetterSpacing) clean.letterSpacingSp.sp else baseStyle.letterSpacing
        return baseStyle.copy(
            fontFamily = family,
            fontWeight = nextWeight,
            fontSize = (baseSize * clean.scale).sp,
            lineHeight = (baseSize * clean.scale * config.lineHeightMultiplier).sp,
            letterSpacing = nextTracking
        )
    }

    fun deleteElementFontsForSlot(context: Context, slotKey: String) {
        runCatching {
            val dir = File(context.filesDir, "yamraj_fonts/elements")
            if (dir.exists()) {
                dir.listFiles()?.filter { it.name.startsWith("${slotKey.lowercase()}_") }?.forEach { it.delete() }
            }
        }
    }

    fun clearCache() {
        familyCache.clear()
    }

    fun resolveFamily(context: Context, config: ThemeConfig): FontFamily {
        val cacheKey = "${config.fontSource.name}|${config.importedFontPath}"
        familyCache[cacheKey]?.let { return it }

        val family = when (config.fontSource) {
            FontSourceType.SYSTEM_SANS -> FontFamily.SansSerif
            FontSourceType.SYSTEM_MONO -> FontFamily.Monospace
            FontSourceType.BUNDLED_INTER -> loadBundledPrimary(context) ?: FontFamily.SansSerif
            FontSourceType.BUNDLED_MONO -> loadBundledMono(context) ?: FontFamily.Monospace
            FontSourceType.IMPORTED -> loadImportedFont(config.importedFontPath) ?: loadBundledPrimary(context) ?: FontFamily.SansSerif
        }
        familyCache[cacheKey] = family
        return family
    }

    fun resolveNumericFamily(context: Context, config: ThemeConfig, primaryFamily: FontFamily): FontFamily {
        if (config.useSystemMonoForNumbers) return FontFamily.Monospace
        return loadBundledMono(context) ?: primaryFamily
    }

    fun resolveSafeFallbackFamily(context: Context): FontFamily {
        return loadBundledMono(context) ?: loadBundledPrimary(context) ?: FontFamily.SansSerif
    }

    fun tabular(style: TextStyle, numericFamily: FontFamily): TextStyle {
        return style.copy(
            fontFamily = numericFamily,
            fontFeatureSettings = "tnum"
        )
    }

    @SuppressLint("DiscouragedApi")
    private fun loadBundledPrimary(context: Context): FontFamily? {
        val key = "__bundled_primary__"
        familyCache[key]?.let { return it }
        val res = context.resources
        val pkg = context.packageName
        val nunitoFonts = nunitoNames.mapNotNull { (resName, w) ->
            val id = res.getIdentifier(resName, "font", pkg)
            if (id != 0) Font(resId = id, weight = w) else null
        }
        if (nunitoFonts.isNotEmpty()) {
            return FontFamily(nunitoFonts).also { familyCache[key] = it }
        }
        val interFonts = interNames.mapNotNull { (resName, w) ->
            val id = res.getIdentifier(resName, "font", pkg)
            if (id != 0) Font(resId = id, weight = w) else null
        }
        return if (interFonts.isNotEmpty()) {
            FontFamily(interFonts).also { familyCache[key] = it }
        } else null
    }

    @SuppressLint("DiscouragedApi")
    private fun loadBundledMono(context: Context): FontFamily? {
        val key = "__bundled_mono__"
        familyCache[key]?.let { return it }
        val id = context.resources.getIdentifier("jetbrains_mono_regular", "font", context.packageName)
        val built = if (id != 0) FontFamily(Font(resId = id, weight = FontWeight.Normal)) else null
        if (built != null) familyCache[key] = built
        return built
    }

    private fun loadImportedFont(path: String): FontFamily? {
        if (path.isBlank()) return null
        return runCatching {
            val file = File(path)
            if (!file.exists() || file.length() < 64) return null
            val tf = NativeTypeface.createFromFile(file)
            FontFamily(ComposeTypeface(tf))
        }.getOrNull()
    }

    /**
     * IMPORTANT (P0-04 Fix):
     * Scaling is applied ONCE via LocalDensity.fontScale in YamrajRealTheme!
     * Do NOT multiply size.sp by systemFontScale or appFontScale here (avoids quadratic s^2 inflation).
     */
    fun buildTypography(
        fontFamily: FontFamily,
        config: ThemeConfig
    ): Typography {
        val ls = config.letterSpacingSp
        val lh = config.lineHeightMultiplier
        val headerW = FontWeight(config.headerWeight.weightValue)

        fun ts(size: Float, weight: FontWeight, extraTracking: Float = 0f): TextStyle {
            return TextStyle(
                fontFamily = fontFamily,
                fontWeight = weight,
                fontSize = size.sp,
                lineHeight = (size * lh).sp,
                letterSpacing = (ls + extraTracking).sp
            )
        }

        return Typography(
            displayLarge = ts(30f, headerW, -0.3f),
            headlineLarge = ts(26f, headerW, -0.2f),
            headlineMedium = ts(22f, headerW, -0.1f),
            titleLarge = ts(19f, headerW, 0f),
            titleMedium = ts(16f, FontWeight.SemiBold, 0f),
            titleSmall = ts(14f, FontWeight.Medium, 0.05f),
            bodyLarge = ts(15f, FontWeight.Normal, 0f),
            bodyMedium = ts(13.5f, FontWeight.Normal, 0.05f),
            bodySmall = ts(12f, FontWeight.Normal, 0.08f),
            labelLarge = ts(13.5f, FontWeight.SemiBold, 0.1f),
            labelMedium = ts(12f, FontWeight.Medium, 0.12f),
            labelSmall = ts(10.5f, FontWeight.Medium, 0.15f)
        )
    }

    fun computeTargetFontScale(config: ThemeConfig, systemFontScale: Float): Float {
        return if (config.followSystemFontScale) {
            (config.appFontScale * systemFontScale).coerceIn(0.75f, 1.50f)
        } else {
            config.appFontScale.coerceIn(0.78f, 1.38f)
        }
    }
}

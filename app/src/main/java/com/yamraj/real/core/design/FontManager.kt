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
            FontSourceType.IMPORTED -> loadImportedFont(config.importedFontPath) ?: FontFamily.SansSerif
        }
        familyCache[cacheKey] = family
        return family
    }

    /**
     * Prevents Samsung One UI cursive system fonts from leaking into numbers & spec readouts.
     * Uses bundled JetBrains Mono if available, else active clean primary font with tabular numerals ("tnum").
     */
    fun resolveNumericFamily(context: Context, config: ThemeConfig, primaryFamily: FontFamily): FontFamily {
        if (config.useSystemMonoForNumbers) return FontFamily.Monospace
        val bundledMono = loadBundledMono(context)
        return bundledMono ?: primaryFamily
    }

    fun tabular(style: TextStyle, numericFamily: FontFamily): TextStyle {
        return style.copy(
            fontFamily = numericFamily,
            fontFeatureSettings = "tnum"
        )
    }

    @SuppressLint("DiscouragedApi")
    private fun loadBundledPrimary(context: Context): FontFamily? {
        val res = context.resources
        val pkg = context.packageName
        val nunitoFonts = nunitoNames.mapNotNull { (resName, w) ->
            val id = res.getIdentifier(resName, "font", pkg)
            if (id != 0) Font(resId = id, weight = w) else null
        }
        if (nunitoFonts.isNotEmpty()) return FontFamily(nunitoFonts)

        val interFonts = interNames.mapNotNull { (resName, w) ->
            val id = res.getIdentifier(resName, "font", pkg)
            if (id != 0) Font(resId = id, weight = w) else null
        }
        return if (interFonts.isNotEmpty()) FontFamily(interFonts) else null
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

    fun buildTypography(
        fontFamily: FontFamily,
        config: ThemeConfig,
        systemFontScale: Float
    ): Typography {
        val effectiveScale = if (config.followSystemFontScale) {
            (config.appFontScale * systemFontScale).coerceIn(0.75f, 1.50f)
        } else {
            config.appFontScale.coerceIn(0.78f, 1.38f)
        }
        val ls = config.letterSpacingSp
        val lh = config.lineHeightMultiplier
        val headerW = FontWeight(config.headerWeight.weightValue)

        fun ts(size: Float, weight: FontWeight, extraTracking: Float = 0f): TextStyle {
            val scaled = size * effectiveScale
            return TextStyle(
                fontFamily = fontFamily,
                fontWeight = weight,
                fontSize = scaled.sp,
                lineHeight = (scaled * lh).sp,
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
}

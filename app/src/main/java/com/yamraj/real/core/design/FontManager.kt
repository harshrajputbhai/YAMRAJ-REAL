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
    val hasBundledInter: Boolean,
    val hasBundledMono: Boolean,
    val interCount: Int
)

data class ImportedFontItem(
    val name: String,
    val path: String,
    val sizeBytes: Long
)

object FontManager {
    private val familyCache = ConcurrentHashMap<String, FontFamily>()

    @SuppressLint("DiscouragedApi")
    fun checkBundledStatus(context: Context): BundledFontStatus {
        val pkg = context.packageName
        val res = context.resources
        val names = listOf("inter_regular", "inter_medium", "inter_semibold", "inter_bold")
        val found = names.count { res.getIdentifier(it, "font", pkg) != 0 }
        val monoFound = res.getIdentifier("jetbrains_mono_regular", "font", pkg) != 0
        return BundledFontStatus(
            hasBundledInter = found > 0,
            hasBundledMono = monoFound,
            interCount = found
        )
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

    @SuppressLint("DiscouragedApi")
    fun resolveFamily(context: Context, config: ThemeConfig): FontFamily {
        val cacheKey = "${config.fontSource.name}|${config.importedFontPath}"
        familyCache[cacheKey]?.let { return it }

        val family = when (config.fontSource) {
            FontSourceType.SYSTEM_SANS -> FontFamily.SansSerif
            FontSourceType.SYSTEM_MONO -> FontFamily.Monospace
            FontSourceType.BUNDLED_INTER -> loadBundledInter(context) ?: FontFamily.SansSerif
            FontSourceType.BUNDLED_MONO -> loadBundledMono(context) ?: FontFamily.Monospace
            FontSourceType.IMPORTED -> loadImportedFont(config.importedFontPath) ?: FontFamily.SansSerif
        }
        familyCache[cacheKey] = family
        return family
    }

    @SuppressLint("DiscouragedApi")
    private fun loadBundledInter(context: Context): FontFamily? {
        val res = context.resources
        val pkg = context.packageName
        val weights = listOf(
            "inter_regular" to FontWeight.Normal,
            "inter_medium" to FontWeight.Medium,
            "inter_semibold" to FontWeight.SemiBold,
            "inter_bold" to FontWeight.Bold
        )
        val fonts = weights.mapNotNull { (resName, w) ->
            val id = res.getIdentifier(resName, "font", pkg)
            if (id != 0) Font(resId = id, weight = w) else null
        }
        return if (fonts.isNotEmpty()) FontFamily(fonts) else null
    }

    @SuppressLint("DiscouragedApi")
    private fun loadBundledMono(context: Context): FontFamily? {
        val id = context.resources.getIdentifier("jetbrains_mono_regular", "font", context.packageName)
        return if (id != 0) FontFamily(Font(resId = id, weight = FontWeight.Normal)) else null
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

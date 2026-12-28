package com.yamraj.real.core.design

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface as NativeTypeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.Locale

object FontManager {
    private const val MAX_FONT_BYTES = 15L * 1024L * 1024L

    fun fontsDir(context: Context): File {
        return File(context.filesDir, "fonts").apply {
            if (!exists()) mkdirs()
        }
    }

    fun listImportedFonts(context: Context): List<String> {
        return fontsDir(context)
            .listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
            ?.map { it.name }
            ?.sorted()
            ?: emptyList()
    }

    @SuppressLint("DiscouragedApi")
    fun hasBundledInter(context: Context): Boolean {
        return context.resources.getIdentifier("inter_regular", "font", context.packageName) != 0
    }

    fun importFont(context: Context, uri: Uri): Result<String> {
        return runCatching {
            val rawName = queryDisplayName(context, uri) ?: "custom_font_${System.currentTimeMillis()}.ttf"
            val ext = when {
                rawName.endsWith(".otf", true) -> ".otf"
                else -> ".ttf"
            }
            val base = rawName.substringBeforeLast('.')
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "font_${System.currentTimeMillis()}" }
                .take(40)
            val dest = File(fontsDir(context), "$base$ext")

            var totalBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FONT_BYTES) {
                            dest.delete()
                            error("Font file 15 MB se badi hai")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: error("File open nahi ho payi")

            if (totalBytes < 128L) {
                dest.delete()
                error("File khali ya corrupt lag rahi hai")
            }

            val parsed = NativeTypeface.createFromFile(dest)
            if (parsed == null) {
                dest.delete()
                error("Valid .ttf / .otf font nahi hai")
            }
            dest.name
        }
    }

    fun deleteImportedFont(context: Context, fileName: String): Boolean {
        val safeName = File(fileName).name
        val target = File(fontsDir(context), safeName)
        return target.exists() && target.delete()
    }

    @SuppressLint("DiscouragedApi")
    fun resolveFontFamily(context: Context, source: FontSource, customFontName: String): FontFamily {
        return when (source) {
            FontSource.SYSTEM_SANS -> FontFamily.SansSerif
            FontSource.SYSTEM_MONO -> FontFamily.Monospace
            FontSource.BUNDLED_INTER -> {
                val res = context.resources
                val pkg = context.packageName
                val reg = res.getIdentifier("inter_regular", "font", pkg)
                val med = res.getIdentifier("inter_medium", "font", pkg)
                val semi = res.getIdentifier("inter_semibold", "font", pkg)
                val bold = res.getIdentifier("inter_bold", "font", pkg)
                val list = buildList {
                    if (reg != 0) add(Font(resId = reg, weight = FontWeight.Normal))
                    if (med != 0) add(Font(resId = med, weight = FontWeight.Medium))
                    if (semi != 0) add(Font(resId = semi, weight = FontWeight.SemiBold))
                    if (bold != 0) add(Font(resId = bold, weight = FontWeight.Bold))
                }
                if (list.isNotEmpty()) FontFamily(list) else FontFamily.SansSerif
            }
            FontSource.CUSTOM_IMPORT -> {
                if (customFontName.isBlank()) return FontFamily.SansSerif
                val file = File(fontsDir(context), File(customFontName).name)
                if (!file.exists() || file.length() < 128L) return FontFamily.SansSerif
                runCatching {
                    val native = NativeTypeface.createFromFile(file)
                    FontFamily(androidx.compose.ui.text.font.Typeface(native))
                }.getOrElse { FontFamily.SansSerif }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    fun buildTypography(family: FontFamily, letterSpacingSp: Float): Typography {
        val ls = letterSpacingSp.sp
        return Typography(
            displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = ls),
            displayMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = ls),
            headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = ls),
            headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = ls),
            titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = ls),
            titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = ls),
            titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = ls),
            bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = ls),
            bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = ls),
            bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = ls),
            labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = ls),
            labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = ls),
            labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = ls)
        )
    }
}

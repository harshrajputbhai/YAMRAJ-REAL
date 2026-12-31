package com.yamraj.real.core.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

sealed class ImportResult<out T> {
    data class Ok<T>(val value: T) : ImportResult<T>()
    data class Error(val message: String) : ImportResult<Nothing>()
}

object ThemeStore {
    private const val PREFS_NAME_V7 = "yamraj_real_theme_store_v7"
    private const val PREFS_NAME_V6 = "yamraj_real_theme_store_v6"
    private const val PREFS_NAME_V5_LEGACY = "yamraj_real_theme_store_v5"
    private const val PREFS_NAME_V4_LEGACY = "yamraj_real_theme_store_v4"
    private const val KEY_ACTIVE_CONFIG = "active_theme_json"
    private const val MAX_JSON_BYTES = 2 * 1024 * 1024
    private const val MAX_FONT_BYTES = 16 * 1024 * 1024

    fun loadActive(context: Context): ThemeConfig {
        val defaultFallback = defaultForDevice(context)
        val v7 = context.getSharedPreferences(PREFS_NAME_V7, Context.MODE_PRIVATE)
        val raw7 = v7.getString(KEY_ACTIVE_CONFIG, null)
        if (!raw7.isNullOrBlank()) {
            return runCatching {
                ThemeConfig.fromJson(JSONObject(raw7), fallback = defaultFallback)
            }.getOrDefault(defaultFallback)
        }

        for (legacyName in listOf(PREFS_NAME_V6, PREFS_NAME_V5_LEGACY, PREFS_NAME_V4_LEGACY)) {
            val legacy = context.getSharedPreferences(legacyName, Context.MODE_PRIVATE)
            val raw = legacy.getString(KEY_ACTIVE_CONFIG, null)
            if (!raw.isNullOrBlank()) {
                val migrated = runCatching {
                    val base = ThemeConfig.fromJson(JSONObject(raw), fallback = defaultFallback)
                    if (base.id == "liquid_aurora" && base.surfaceColor == 0xA6151C32.toInt()) {
                        base.copy(
                            surfaceColor = YamrajPresets.LiquidAurora.surfaceColor,
                            surfaceElevated = YamrajPresets.LiquidAurora.surfaceElevated,
                            textPrimary = YamrajPresets.LiquidAurora.textPrimary,
                            textSecondary = YamrajPresets.LiquidAurora.textSecondary,
                            textMuted = YamrajPresets.LiquidAurora.textMuted
                        )
                    } else base
                }.getOrDefault(defaultFallback)
                saveActive(context, migrated)
                return migrated
            }
        }
        return defaultFallback
    }

    private fun defaultForDevice(context: Context): ThemeConfig {
        val hasBundled = FontManager.checkBundledStatus(context).hasBundledPrimary
        // v1.2: Default fresh installs to clean iOS Midnight glass aesthetic!
        return if (hasBundled) {
            YamrajPresets.IosMidnight.copy(fontSource = FontSourceType.BUNDLED_INTER)
        } else {
            YamrajPresets.IosMidnight
        }
    }

    fun saveActive(context: Context, config: ThemeConfig) {
        val safe = config.sanitized()
        val prefs = context.getSharedPreferences(PREFS_NAME_V7, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ACTIVE_CONFIG, safe.toJson(includeLocalPaths = true).toString()).apply()
            pruneUnusedLiveWallpapers(context, config)
    }

    /**
     * Deletes orphaned wallpaper_live_* files that are no longer referenced
     * by the global wallpaperPath or any per-screen override.
     */
    private fun pruneUnusedLiveWallpapers(context: Context, config: ThemeConfig) {
        val activePaths = buildSet {
            if (config.wallpaperPath.isNotBlank()) add(File(config.wallpaperPath).canonicalPath)
            config.screenWallpapers.values.forEach { path ->
                if (path.isNotBlank()) add(File(path).canonicalPath)
            }
        }
        context.filesDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith("wallpaper_live_")) {
                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                if (canonical !in activePaths) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    fun exportYmThemeJson(config: ThemeConfig): String {
        return config.sanitized().toJson(includeLocalPaths = false).toString(2)
    }

    fun importYmThemeJson(raw: String): ImportResult<ThemeConfig> {
        if (raw.isBlank()) return ImportResult.Error("Empty .ymtheme content")
        if (raw.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
            return ImportResult.Error("File too large (max 2 MB)")
        }
        return runCatching {
            val obj = JSONObject(raw)
            ImportResult.Ok(ThemeConfig.fromJson(obj, fallback = YamrajPresets.CyberKernel))
        }.getOrElse {
            ImportResult.Error("Invalid JSON format: ${it.localizedMessage ?: "parse failed"}")
        }
    }

    fun importFontFromUri(context: Context, uri: Uri): ImportResult<ImportedFontItem> {
        return runCatching {
            val rawName = queryDisplayName(context, uri) ?: "imported_font_${System.currentTimeMillis()}.ttf"
            val ext = if (rawName.endsWith(".otf", true)) ".otf" else ".ttf"
            val safeBase = rawName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(36)
                .ifBlank { "font_${System.currentTimeMillis()}" }

            val dir = File(context.filesDir, "yamraj_fonts").apply { mkdirs() }
            val outFile = File(dir, "$safeBase$ext")

            val input = context.contentResolver.openInputStream(uri)
                ?: return ImportResult.Error("Cannot open selected font")

            var totalBytes = 0L
            input.use { stream ->
                FileOutputStream(outFile).use { out ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FONT_BYTES) {
                            outFile.delete()
                            return ImportResult.Error("Font file exceeds 16 MB limit")
                        }
                        out.write(buf, 0, read)
                    }
                }
            }

            if (!isValidFontHeader(outFile)) {
                outFile.delete()
                return ImportResult.Error("File is not a valid .ttf or .otf font")
            }

            FontManager.clearCache()
            ImportResult.Ok(
                ImportedFontItem(
                    name = safeBase.replace('_', ' '),
                    path = outFile.absolutePath,
                    sizeBytes = outFile.length()
                )
            )
        }.getOrElse {
            ImportResult.Error("Font import failed: ${it.localizedMessage ?: "unknown error"}")
        }
    }


    /**
     * Imports a dedicated .ttf/.otf font scoped strictly to one UI slot ("title", "home", "labs", "settings").
     * Stored in yamraj_fonts/elements/ so separate slots never collide or pollute the global font list.
     */
    fun importElementFontFromUri(context: Context, uri: Uri, slotKey: String): ImportResult<ImportedFontItem> {
        return runCatching {
            val cleanSlot = slotKey.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "elem" }
            val rawName = queryDisplayName(context, uri) ?: "${cleanSlot}_font.ttf"
            val ext = if (rawName.endsWith(".otf", true)) ".otf" else ".ttf"
            val safeBase = rawName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(28)
                .ifBlank { "font_${System.currentTimeMillis()}" }

            val dir = File(context.filesDir, "yamraj_fonts/elements").apply { mkdirs() }
            val tempFile = File(dir, ".stage_${cleanSlot}_${safeBase}$ext")

            val input = context.contentResolver.openInputStream(uri)
                ?: return ImportResult.Error("Cannot open selected font")

            var totalBytes = 0L
            input.use { stream ->
                FileOutputStream(tempFile).use { out ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FONT_BYTES) {
                            tempFile.delete()
                            return ImportResult.Error("Font file exceeds 16 MB limit")
                        }
                        out.write(buf, 0, read)
                    }
                }
            }

            if (!isValidFontHeader(tempFile)) {
                tempFile.delete()
                return ImportResult.Error("File is not a valid .ttf or .otf font")
            }

            dir.listFiles()?.filter { it != tempFile && it.name.startsWith("${cleanSlot}_") }?.forEach { it.delete() }
            val outFile = File(dir, "${cleanSlot}_${safeBase}$ext")
            tempFile.copyTo(outFile, overwrite = true)
            tempFile.delete()
            FontManager.clearCache()
            ImportResult.Ok(
                ImportedFontItem(
                    name = safeBase.replace('_', ' '),
                    path = outFile.absolutePath,
                    sizeBytes = outFile.length()
                )
            )
        }.getOrElse {
            ImportResult.Error("Font import failed: ${it.localizedMessage ?: "unknown error"}")
        }
    }

    fun isValidFontHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 64) return false
        return runCatching {
            val header = ByteArray(4)
            file.inputStream().use { if (it.read(header) < 4) return false }
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val b3 = header[3].toInt() and 0xFF
            val isTtf = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00)
            val tag = String(header, Charsets.US_ASCII)
            isTtf || tag == "OTTO" || tag == "true" || tag == "ttcf"
        }.getOrDefault(false)
    }

    fun importWallpaperFromUri(context: Context, uri: Uri): ImportResult<String> {
        return runCatching {
        val tmpFile = File.createTempFile("wp_pick_", ".tmp", context.cacheDir)
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            tmpFile.outputStream().use { output -> input.copyTo(output) }
            true
        } ?: false
        if (!copied || tmpFile.length() == 0L) {
            tmpFile.delete()
            return ImportResult.Error("Cannot open selected image")
        }

        val mime = context.contentResolver.getType(uri)?.lowercase() ?: ""
        val liveExt = when {
            mime == "video/webm" -> "webm"
            mime == "video/mp4" -> "mp4"
            mime == "video/x-matroska" -> "mkv"
            mime == "video/quicktime" -> "mov"
            mime.startsWith("video/") -> "mp4"
            mime == "image/gif" -> "gif"
            mime == "image/webp" && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P -> {
                val isAnim = runCatching {
                    val d = android.graphics.ImageDecoder.decodeDrawable(
                        android.graphics.ImageDecoder.createSource(tmpFile)
                    )
                    d is android.graphics.drawable.AnimatedImageDrawable
                }.getOrDefault(false)
                if (isAnim) "webp" else null
            }
            else -> null
        }
        if (liveExt != null) {
            // Save with a unique filename so multiple screens can use different live wallpapers
            val dest = File(context.filesDir, "wallpaper_live_${System.currentTimeMillis()}.$liveExt")
            tmpFile.copyTo(dest, overwrite = true)
            tmpFile.delete()
            return ImportResult.Ok(dest.absolutePath)
        }

        val bitmap: android.graphics.Bitmap = try {
            val decodedModern = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                runCatching {
                    val src = android.graphics.ImageDecoder.createSource(tmpFile)
                    android.graphics.ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                        decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxSide = max(info.size.width, info.size.height)
                        if (maxSide > 1600) {
                            val scale = 1600f / maxSide.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * scale).toInt().coerceAtLeast(1),
                                (info.size.height * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                }.getOrNull()
            } else null

            if (decodedModern != null) {
                decodedModern
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tmpFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return ImportResult.Error("Invalid or unsupported image format")
                }
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 1600) sample *= 2
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val rawBitmap = BitmapFactory.decodeFile(tmpFile.absolutePath, decodeOpts)
                    ?: return ImportResult.Error("Failed to decode wallpaper")
                val orientation = runCatching {
                    ExifInterface(tmpFile.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> rotateBitmap(rawBitmap, 90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> rotateBitmap(rawBitmap, 180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> rotateBitmap(rawBitmap, 270f)
                    else -> rawBitmap
                }
            }
        } finally {
            tmpFile.delete()
        }

            val dir = File(context.filesDir, "yamraj_wallpapers").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val outFile = File(dir, "bg_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out) }
            bitmap.recycle()
            ImportResult.Ok(outFile.absolutePath)
        }.getOrElse {
            ImportResult.Error("Wallpaper import failed: ${it.localizedMessage ?: "error"}")
        }
    }

    fun readTextFromUri(context: Context, uri: Uri): ImportResult<String> {
        return runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > MAX_JSON_BYTES) return ImportResult.Error("File exceeds 2 MB limit")
                String(bytes, Charsets.UTF_8)
            } ?: return ImportResult.Error("Cannot read selected file")
            ImportResult.Ok(text)
        }.getOrElse {
            ImportResult.Error("Read failed: ${it.localizedMessage ?: "error"}")
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): ImportResult<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return ImportResult.Error("Cannot write to selected location")
            ImportResult.Ok(Unit)
        }.getOrElse {
            ImportResult.Error("Export failed: ${it.localizedMessage ?: "error"}")
        }
    }

    private fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        return runCatching {
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (rotated !== src) src.recycle()
            rotated
        }.getOrDefault(src)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}

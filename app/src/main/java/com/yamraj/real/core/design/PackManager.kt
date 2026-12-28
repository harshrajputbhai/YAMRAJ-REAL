package com.yamraj.real.core.design

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class PackImportSummary(
    val config: ThemeConfig,
    val restoredFont: Boolean,
    val restoredWallpaper: Boolean,
    val restoredSfx: Boolean,
    val restoredAssetCount: Int
)

object PackManager {
    private const val MAX_ENTRIES = 48
    private const val MAX_ENTRY_BYTES = 18 * 1024 * 1024L
    private const val MAX_TOTAL_BYTES = 40 * 1024 * 1024L

    fun exportYmPackZip(context: Context, uri: Uri, config: ThemeConfig): ImportResult<Int> {
        return runCatching {
            var count = 0
            val out = context.contentResolver.openOutputStream(uri)
                ?: return ImportResult.Error("Cannot open export destination")

            ZipOutputStream(out.buffered()).use { zos ->
                // 1. theme.json (paths stripped for cross-device S26 Ultra portability)
                val themeBytes = config.sanitized().toJson(includeLocalPaths = false).toString(2).toByteArray(Charsets.UTF_8)
                writeEntry(zos, "theme.json", themeBytes)
                count++

                // 2. Active imported font
                if (config.importedFontPath.isNotBlank()) {
                    val f = File(config.importedFontPath)
                    if (f.exists() && f.isFile && f.length() <= MAX_ENTRY_BYTES) {
                        val safeName = sanitizeFilename(f.name, "font.ttf")
                        writeFileEntry(zos, "font/$safeName", f)
                        count++
                    }
                }

                // 3. Active wallpaper
                if (config.wallpaperPath.isNotBlank()) {
                    val wp = File(config.wallpaperPath)
                    if (wp.exists() && wp.isFile && wp.length() <= MAX_ENTRY_BYTES) {
                        writeFileEntry(zos, "wallpaper/bg.jpg", wp)
                        count++
                    }
                }

                // 4. Custom click SFX
                if (config.sound.customClickPath.isNotBlank()) {
                    val sfx = File(config.sound.customClickPath)
                    if (sfx.exists() && sfx.isFile && sfx.length() <= 2 * 1024 * 1024L) {
                        val safeSfx = sanitizeFilename(sfx.name, "click.wav")
                        writeFileEntry(zos, "sfx/$safeSfx", sfx)
                        count++
                    }
                }

                // 5. Stored motion JSON/AGSL assets (up to 10 files)
                val assetsDir = File(context.filesDir, "yamraj_assets")
                if (assetsDir.exists()) {
                    assetsDir.listFiles()
                        ?.filter { it.isFile && it.length() <= 8 * 1024 * 1024L }
                        ?.take(10)
                        ?.forEach { af ->
                            writeFileEntry(zos, "assets/${sanitizeFilename(af.name, "asset.json")}", af)
                            count++
                        }
                }
            }
            ImportResult.Ok(count)
        }.getOrElse {
            ImportResult.Error("Pack export failed: ${it.localizedMessage ?: "error"}")
        }
    }

    fun importYmPackZip(context: Context, uri: Uri): ImportResult<PackImportSummary> {
        return runCatching {
            val ins = context.contentResolver.openInputStream(uri)
                ?: return ImportResult.Error("Cannot open selected pack")

            var parsedConfig: ThemeConfig? = null
            var restoredFontPath = ""
            var restoredFontName = ""
            var restoredWallpaperPath = ""
            var restoredSfxPath = ""
            var restoredSfxName = ""
            var assetCount = 0

            val stagingRoot = File(context.cacheDir, "ympack_stage_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                var entries = 0
                var totalBytes = 0L

                ZipInputStream(ins.buffered()).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        entries++
                        if (entries > MAX_ENTRIES) {
                            return ImportResult.Error("Pack has too many entries (max $MAX_ENTRIES)")
                        }
                        if (entry.isDirectory) {
                            zis.closeEntry()
                            continue
                        }
                        val rawName = entry.name.replace('\\', '/')
                        if (rawName.isBlank() || rawName.startsWith("/") || rawName.contains("..") || rawName.contains(":")) {
                            return ImportResult.Error("Unsafe path blocked in archive")
                        }

                        // Canonical path Zip-Slip guard
                        val targetFile = File(stagingRoot, rawName)
                        val canonRoot = stagingRoot.canonicalPath + File.separator
                        val canonTarget = targetFile.canonicalPath
                        if (!canonTarget.startsWith(canonRoot)) {
                            return ImportResult.Error("Archive path traversal blocked")
                        }
                        targetFile.parentFile?.mkdirs()

                        var entryBytes = 0L
                        val buf = ByteArray(8192)
                        FileOutputStream(targetFile).use { fos ->
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                entryBytes += read
                                totalBytes += read
                                if (entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                    return ImportResult.Error("Archive exceeds safe unzip size limit")
                                }
                                fos.write(buf, 0, read)
                            }
                        }
                        zis.closeEntry()

                        when {
                            rawName == "theme.json" -> {
                                val text = targetFile.readText(Charsets.UTF_8)
                                parsedConfig = ThemeConfig.fromJson(JSONObject(text))
                            }
                            rawName.startsWith("font/") -> {
                                if (ThemeStore.isValidFontHeader(targetFile)) {
                                    val destDir = File(context.filesDir, "yamraj_fonts").apply { mkdirs() }
                                    val safe = sanitizeFilename(targetFile.name, "pack_font.ttf")
                                    val dest = File(destDir, safe)
                                    targetFile.copyTo(dest, overwrite = true)
                                    restoredFontPath = dest.absolutePath
                                    restoredFontName = safe.substringBeforeLast('.').replace('_', ' ')
                                    FontManager.clearCache()
                                }
                            }
                            rawName.startsWith("wallpaper/") -> {
                                val ext = targetFile.extension.lowercase()
                                if (ext in listOf("jpg", "jpeg", "png", "webp")) {
                                    val destDir = File(context.filesDir, "yamraj_wallpapers").apply { mkdirs() }
                                    destDir.listFiles()?.forEach { it.delete() }
                                    val dest = File(destDir, "pack_bg_${System.currentTimeMillis()}.$ext")
                                    targetFile.copyTo(dest, overwrite = true)
                                    restoredWallpaperPath = dest.absolutePath
                                }
                            }
                            rawName.startsWith("sfx/") -> {
                                val ext = targetFile.extension.lowercase()
                                if (ext in listOf("wav", "ogg", "mp3") && targetFile.length() <= 1024 * 1024L) {
                                    val destDir = File(context.filesDir, "yamraj_custom_sfx").apply { mkdirs() }
                                    destDir.listFiles()?.forEach { it.delete() }
                                    val safe = sanitizeFilename(targetFile.name, "click.$ext")
                                    val dest = File(destDir, safe)
                                    targetFile.copyTo(dest, overwrite = true)
                                    restoredSfxPath = dest.absolutePath
                                    restoredSfxName = safe.substringBeforeLast('.').replace('_', ' ')
                                }
                            }
                            rawName.startsWith("assets/") -> {
                                val ext = targetFile.extension.lowercase()
                                if (ext in listOf("json", "riv", "agsl")) {
                                    val destDir = File(context.filesDir, "yamraj_assets").apply { mkdirs() }
                                    val safe = sanitizeFilename(targetFile.name, "asset.$ext")
                                    val dest = File(destDir, safe)
                                    targetFile.copyTo(dest, overwrite = true)
                                    assetCount++
                                }
                            }
                        }
                    }
                }

                val baseConfig = parsedConfig
                    ?: return ImportResult.Error("Archive is missing theme.json")

                val finalConfig = baseConfig.copy(
                    importedFontPath = if (restoredFontPath.isNotBlank()) restoredFontPath else baseConfig.importedFontPath,
                    importedFontName = if (restoredFontName.isNotBlank()) restoredFontName else baseConfig.importedFontName,
                    fontSource = if (restoredFontPath.isNotBlank()) FontSourceType.IMPORTED else baseConfig.fontSource,
                    wallpaperPath = if (restoredWallpaperPath.isNotBlank()) restoredWallpaperPath else "",
                    bgMode = if (restoredWallpaperPath.isNotBlank()) BgMode.WALLPAPER else if (baseConfig.bgMode == BgMode.WALLPAPER) BgMode.GRADIENT_RADIAL else baseConfig.bgMode,
                    sound = if (restoredSfxPath.isNotBlank()) {
                        baseConfig.sound.copy(customClickPath = restoredSfxPath, customClickName = restoredSfxName)
                    } else baseConfig.sound
                ).sanitized()

                ImportResult.Ok(
                    PackImportSummary(
                        config = finalConfig,
                        restoredFont = restoredFontPath.isNotBlank(),
                        restoredWallpaper = restoredWallpaperPath.isNotBlank(),
                        restoredSfx = restoredSfxPath.isNotBlank(),
                        restoredAssetCount = assetCount
                    )
                )
            } finally {
                runCatching { stagingRoot.deleteRecursively() }
            }
        }.getOrElse {
            ImportResult.Error("Pack import failed: ${it.localizedMessage ?: "invalid archive"}")
        }
    }

    private fun writeEntry(zos: ZipOutputStream, entryName: String, data: ByteArray) {
        val entry = ZipEntry(entryName)
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun writeFileEntry(zos: ZipOutputStream, entryName: String, file: File) {
        val entry = ZipEntry(entryName)
        zos.putNextEntry(entry)
        FileInputStream(file).use { fis ->
            val buf = ByteArray(8192)
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                zos.write(buf, 0, n)
            }
        }
        zos.closeEntry()
    }

    private fun sanitizeFilename(raw: String, fallback: String): String {
        val clean = raw.replace(Regex("[^A-Za-z0-9_.-]"), "_").trim('.')
        return clean.take(48).ifBlank { fallback }
    }
}

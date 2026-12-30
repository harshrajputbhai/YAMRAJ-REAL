package com.yamraj.real.core.design

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.yamraj.real.core.db.YamrajDb
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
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

    fun exportYmPackZip(
        context: Context,
        uri: Uri,
        config: ThemeConfig,
        db: YamrajDb
    ): ImportResult<Int> {
        return runCatching {
            var count = 0
            val out = context.contentResolver.openOutputStream(uri)
                ?: return ImportResult.Error("Cannot open export destination")

            val activeAssetFileName = if (config.anim.activeAssetId > 0L) {
                db.getMotionAssetById(config.anim.activeAssetId)?.filePath?.let { File(it).name }
                    ?: config.anim.activeAssetFileName
            } else config.anim.activeAssetFileName

            ZipOutputStream(out.buffered()).use { zos ->
                val themeBytes = config.sanitized()
                    .toJson(includeLocalPaths = false, overrideAssetFileName = activeAssetFileName)
                    .toString(2)
                    .toByteArray(Charsets.UTF_8)
                writeEntry(zos, "theme.json", themeBytes)
                count++

                if (config.importedFontPath.isNotBlank()) {
                    val f = File(config.importedFontPath)
                    if (f.exists() && f.isFile && f.length() <= MAX_ENTRY_BYTES) {
                        writeFileEntry(zos, "font/${sanitizeFilename(f.name, "font.ttf")}", f)
                        count++
                    }
                }

                // Export dedicated per-element fonts (title + 3 dock tabs)
                val elemEntries = buildList {
                    if (config.brand.titleFont.importedFontPath.isNotBlank()) add("title" to config.brand.titleFont.importedFontPath)
                    DockTabId.entries.forEach { tab ->
                        val p = config.brand.fontFor(tab).importedFontPath
                        if (p.isNotBlank()) add(tab.name.lowercase(Locale.US) to p)
                    }
                }
                for ((slot, fp) in elemEntries) {
                    val ef = File(fp)
                    if (ef.exists() && ef.isFile && ef.length() <= MAX_ENTRY_BYTES) {
                        val base = sanitizeFilename(ef.name, "font.ttf")
                        val entryName = if (base.startsWith("${slot}_")) base else "${slot}_$base"
                        writeFileEntry(zos, "fonts/elements/$entryName", ef)
                        count++
                    }
                }

                // Preserve real wallpaper extension (.jpg / .png / .webp)!
                if (config.wallpaperPath.isNotBlank()) {
                    val wp = File(config.wallpaperPath)
                    if (wp.exists() && wp.isFile && wp.length() <= MAX_ENTRY_BYTES) {
                        val ext = wp.extension.lowercase(Locale.US).takeIf { it in listOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
                        writeFileEntry(zos, "wallpaper/bg.$ext", wp)
                        count++
                    }
                }

                if (config.sound.customClickPath.isNotBlank()) {
                    val sfx = File(config.sound.customClickPath)
                    if (sfx.exists() && sfx.isFile && sfx.length() <= 1024 * 1024L) {
                        writeFileEntry(zos, "sfx/${sanitizeFilename(sfx.name, "click.wav")}", sfx)
                        count++
                    }
                }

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

    /**
     * Two-phase atomic restore:
     * 1. Extracts & validates the ENTIRE archive inside cacheDir staging (never deletes existing data!).
     * 2. Only AFTER complete validation succeeds, commits files, upserts motion_assets in SQLite,
     *    remaps activeAssetId from activeAssetFileName, and invalidates SoundEngine cache.
     */
    fun importYmPackZip(
        context: Context,
        uri: Uri,
        db: YamrajDb,
        soundEngine: SoundEngine
    ): ImportResult<PackImportSummary> {
        return runCatching {
            val ins = context.contentResolver.openInputStream(uri)
                ?: return ImportResult.Error("Cannot open selected pack")

            val stagingRoot = File(context.cacheDir, "ympack_stage_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                var parsedConfig: ThemeConfig? = null
                var stagedFont: File? = null
                val stagedElementFonts = HashMap<String, File>()
                var stagedWallpaper: File? = null
                var stagedSfx: File? = null
                val stagedAssets = ArrayList<File>()

                var entries = 0
                var totalBytes = 0L

                ZipInputStream(ins.buffered()).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        entries++
                        if (entries > MAX_ENTRIES) {
                            return ImportResult.Error("Pack has too many entries (max $MAX_ENTRIES)")
                        }
                        if (entry.isDirectory) { zis.closeEntry(); continue }
                        val rawName = entry.name.replace('\\', '/')
                        if (rawName.isBlank() || rawName.startsWith("/") || rawName.contains("..") || rawName.contains(":")) {
                            return ImportResult.Error("Unsafe path blocked in archive")
                        }

                        val targetFile = File(stagingRoot, rawName)
                        val canonRoot = stagingRoot.canonicalPath + File.separator
                        if (!targetFile.canonicalPath.startsWith(canonRoot)) {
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
                                parsedConfig = runCatching { ThemeConfig.fromJson(JSONObject(targetFile.readText(Charsets.UTF_8))) }.getOrElse { return ImportResult.Error("Archive contains an invalid theme.json") }
                            }
                            rawName.startsWith("font/") -> {
                                if (!ThemeStore.isValidFontHeader(targetFile)) {
                                    return ImportResult.Error("Archive contains an invalid font file")
                                }
                                stagedFont = targetFile
                            }
                            rawName.startsWith("fonts/elements/") -> {
                                if (!ThemeStore.isValidFontHeader(targetFile)) {
                                    return ImportResult.Error("Archive contains an invalid element font file")
                                }
                                val fname = targetFile.name.lowercase(Locale.US)
                                val slot = listOf("title", "home", "labs", "settings").firstOrNull { fname.startsWith("${it}_") }
                                if (slot != null) stagedElementFonts[slot] = targetFile
                            }
                            rawName.startsWith("wallpaper/") -> {
                                val ext = targetFile.extension.lowercase(Locale.US)
                                if (ext in listOf("jpg", "jpeg", "png", "webp")) {
                                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(targetFile.absolutePath, opts)
                                    if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                                        return ImportResult.Error("Archive contains a corrupted wallpaper")
                                    }
                                    stagedWallpaper = targetFile
                                }
                            }
                            rawName.startsWith("sfx/") -> {
                                val ext = targetFile.extension.lowercase(Locale.US)
                                if (ext in listOf("wav", "ogg", "mp3") && targetFile.length() <= 1024 * 1024L) {
                                    stagedSfx = targetFile
                                }
                            }
                            rawName.startsWith("assets/") -> {
                                val ext = targetFile.extension.lowercase(Locale.US)
                                if (ext in listOf("json", "riv", "agsl") && targetFile.length() <= 8 * 1024 * 1024L) {
                                    stagedAssets.add(targetFile)
                                }
                            }
                        }
                    }
                }

                // VALIDATION GATE: abort cleanly BEFORE touching existing user files!
                val baseConfig = parsedConfig ?: return ImportResult.Error("Archive is missing theme.json")

                var restoredFontPath = ""
                var restoredFontName = ""
                stagedFont?.let { sf ->
                    val destDir = File(context.filesDir, "yamraj_fonts").apply { mkdirs() }
                    val safe = sanitizeFilename(sf.name, "pack_font.ttf")
                    val dest = File(destDir, safe)
                    sf.copyTo(dest, overwrite = true)
                    restoredFontPath = dest.absolutePath
                    restoredFontName = safe.substringBeforeLast('.').replace('_', ' ')
                    FontManager.clearCache()
                }

                var restoredBrand = baseConfig.brand
                if (stagedElementFonts.isNotEmpty()) {
                    val elemDir = File(context.filesDir, "yamraj_fonts/elements").apply { mkdirs() }
                    for ((slot, ef) in stagedElementFonts) {
                        val safe = sanitizeFilename(ef.name, "${slot}_font.ttf")
                        val dest = File(elemDir, safe)
                        ef.copyTo(dest, overwrite = true)
                        val niceName = safe.removePrefix("${slot}_").substringBeforeLast('.').replace('_', ' ')
                        restoredBrand = if (slot == "title") {
                            restoredBrand.copy(
                                titleFont = restoredBrand.titleFont.copy(
                                    useGlobalFont = false,
                                    fontSource = FontSourceType.IMPORTED,
                                    importedFontPath = dest.absolutePath,
                                    importedFontName = niceName
                                )
                            )
                        } else {
                            val tab = runCatching { DockTabId.valueOf(slot.uppercase(Locale.US)) }.getOrNull()
                            if (tab != null) {
                                restoredBrand.withDockFont(
                                    tab,
                                    restoredBrand.fontFor(tab).copy(
                                        useGlobalFont = false,
                                        fontSource = FontSourceType.IMPORTED,
                                        importedFontPath = dest.absolutePath,
                                        importedFontName = niceName
                                    )
                                )
                            } else restoredBrand
                        }
                    }
                    FontManager.clearCache()
                }

                var restoredWallpaperPath = ""
                stagedWallpaper?.let { sw ->
                    val ext = sw.extension.lowercase(Locale.US).ifBlank { "jpg" }
                    val destDir = File(context.filesDir, "yamraj_wallpapers").apply { mkdirs() }
                    destDir.listFiles()?.forEach { it.delete() }
                    val dest = File(destDir, "pack_bg_${System.currentTimeMillis()}.$ext")
                    sw.copyTo(dest, overwrite = true)
                    restoredWallpaperPath = dest.absolutePath
                }

                var restoredSfxPath = ""
                var restoredSfxName = ""
                stagedSfx?.let { ss ->
                    val destDir = File(context.filesDir, "yamraj_custom_sfx").apply { mkdirs() }
                    destDir.listFiles()?.forEach { it.delete() }
                    val safe = sanitizeFilename(ss.name, "click.${ss.extension.lowercase(Locale.US).ifBlank { "wav" }}")
                    val dest = File(destDir, safe)
                    ss.copyTo(dest, overwrite = true)
                    restoredSfxPath = dest.absolutePath
                    restoredSfxName = safe.substringBeforeLast('.').replace('_', ' ')
                    soundEngine.invalidateCustomCache()
                }

                // Upsert EVERY restored motion asset into SQLite motion_assets & remap activeAssetId!
                val assetsDir = File(context.filesDir, "yamraj_assets").apply { mkdirs() }
                var assetCount = 0
                var remappedAssetId = -1L
                var remappedFileName = baseConfig.anim.activeAssetFileName
                val wantedName = baseConfig.anim.activeAssetFileName
                for (sa in stagedAssets) {
                    val ext = sa.extension.lowercase(Locale.US)
                    val safe = sanitizeFilename(sa.name, "asset.$ext")
                    val dest = File(assetsDir, safe)
                    sa.copyTo(dest, overwrite = true)
                    val meta = MotionAssetEngine.inspectLocalAsset(dest)
                    val rowId = db.upsertMotionAssetByPath(
                        name = meta.name,
                        format = meta.format,
                        filePath = meta.filePath,
                        summary = meta.summary,
                        sizeBytes = meta.fileSizeBytes
                    )
                    if (wantedName.isNotBlank() && safe.equals(wantedName, ignoreCase = true)) {
                        remappedAssetId = rowId
                        remappedFileName = safe
                    }
                    assetCount++
                }

                val finalConfig = baseConfig.copy(
                    brand = restoredBrand,
                    importedFontPath = if (restoredFontPath.isNotBlank()) restoredFontPath else baseConfig.importedFontPath,
                    importedFontName = if (restoredFontName.isNotBlank()) restoredFontName else baseConfig.importedFontName,
                    fontSource = if (restoredFontPath.isNotBlank()) FontSourceType.IMPORTED else baseConfig.fontSource,
                    wallpaperPath = if (restoredWallpaperPath.isNotBlank()) restoredWallpaperPath else "",
                    bgMode = if (restoredWallpaperPath.isNotBlank()) BgMode.WALLPAPER else if (baseConfig.bgMode == BgMode.WALLPAPER) BgMode.GRADIENT_RADIAL else baseConfig.bgMode,
                    sound = if (restoredSfxPath.isNotBlank()) {
                        baseConfig.sound.copy(customClickPath = restoredSfxPath, customClickName = restoredSfxName)
                    } else baseConfig.sound,
                    anim = baseConfig.anim.copy(
                        activeAssetId = remappedAssetId,
                        activeAssetFileName = if (remappedAssetId > 0L) remappedFileName else "",
                        heroPreset = if (baseConfig.anim.heroPreset == HeroAnimPreset.LOTTIE_ASSET && remappedAssetId <= 0L) {
                            HeroAnimPreset.LIQUID_ORB
                        } else baseConfig.anim.heroPreset
                    )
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
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(data)
        zos.closeEntry()
    }

    private fun writeFileEntry(zos: ZipOutputStream, entryName: String, file: File) {
        zos.putNextEntry(ZipEntry(entryName))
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

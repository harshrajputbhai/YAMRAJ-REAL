package com.yamraj.real.core.design

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Handles:
 * 1) Per-module JSON export/import (Motion Physics, SoundPool SFX, Apple Taptic Haptics)
 * 2) All-in-One .zip / .ymtheme bundle export/import (config.json + custom fonts + custom SFX)
 */
object ThemeBundleManager {

    private const val BUNDLE_CONFIG_ENTRY = "config.json"
    private const val FONTS_DIR = "fonts"
    private const val SFX_DIR = "sfx"

    enum class ModuleType(val key: String, val label: String) {
        MOTION("motion_physics", "Motion Physics"),
        SFX("soundpool_sfx", "Micro-Click SFX"),
        HAPTICS("taptic_haptics", "Taptic Haptics")
    }

    fun exportModuleJson(module: ModuleType, payload: JSONObject): String {
        return JSONObject().apply {
            put("module", module.key)
            put("version", 1)
            put("data", payload)
        }.toString(2)
    }

    fun importModuleJson(expected: ModuleType, rawJson: String): Result<JSONObject> {
        return runCatching {
            val root = JSONObject(rawJson)
            val moduleKey = root.optString("module", "")
            require(moduleKey == expected.key) {
                "Invalid module file: expected ${expected.key}, got $moduleKey"
            }
            root.getJSONObject("data")
        }
    }

    fun exportAllInOneBundle(
        context: Context,
        destUri: Uri,
        fullConfigJson: String,
        fontFiles: List<File>,
        sfxFiles: List<File>
    ): Result<Unit> {
        return runCatching {
            val out = context.contentResolver.openOutputStream(destUri)
                ?: error("Unable to open output stream for bundle")
            ZipOutputStream(BufferedOutputStream(out)).use { zip ->
                // 1. config.json
                zip.putNextEntry(ZipEntry(BUNDLE_CONFIG_ENTRY))
                zip.write(fullConfigJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                // 2. fonts/
                fontFiles.filter { it.exists() && it.isFile }.forEach { f ->
                    zip.putNextEntry(ZipEntry("$FONTS_DIR/${f.name}"))
                    FileInputStream(f).use { it.copyTo(zip) }
                    zip.closeEntry()
                }

                // 3. sfx/
                sfxFiles.filter { it.exists() && it.isFile }.forEach { f ->
                    zip.putNextEntry(ZipEntry("$SFX_DIR/${f.name}"))
                    FileInputStream(f).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    data class ImportedBundle(
        val configJson: String,
        val restoredFonts: List<File>,
        val restoredSfx: List<File>
    )

    fun importAllInOneBundle(
        context: Context,
        sourceUri: Uri,
        fontsTargetDir: File,
        sfxTargetDir: File
    ): Result<ImportedBundle> {
        return runCatching {
            fontsTargetDir.mkdirs()
            sfxTargetDir.mkdirs()
            var configJson = ""
            val restoredFonts = mutableListOf<File>()
            val restoredSfx = mutableListOf<File>()

            val inp = context.contentResolver.openInputStream(sourceUri)
                ?: error("Unable to open input stream for bundle")
            ZipInputStream(BufferedInputStream(inp)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    // Zip-slip protection
                    require(!name.contains("..")) { "Unsafe zip entry: $name" }
                    when {
                        name == BUNDLE_CONFIG_ENTRY -> {
                            configJson = runCatching { zip.bufferedReader(Charsets.UTF_8).readText() }.getOrDefault("")
                        }
                        name.startsWith("$FONTS_DIR/") && !entry.isDirectory -> {
                            val fileName = File(name).name
                            val dest = File(fontsTargetDir, fileName)
                            FileOutputStream(dest).use { zip.copyTo(it) }
                            restoredFonts.add(dest)
                        }
                        name.startsWith("$SFX_DIR/") && !entry.isDirectory -> {
                            val fileName = File(name).name
                            val dest = File(sfxTargetDir, fileName)
                            FileOutputStream(dest).use { zip.copyTo(it) }
                            restoredSfx.add(dest)
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            require(configJson.isNotBlank()) { "Bundle missing config.json" }
            ImportedBundle(configJson, restoredFonts, restoredSfx)
        }
    }
}

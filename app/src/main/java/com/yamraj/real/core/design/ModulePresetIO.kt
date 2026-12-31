package com.yamraj.real.core.design

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ModulePresetIO {

    fun writeJson(context: Context, uri: Uri, json: JSONObject): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open output stream")
    }

    fun readJson(context: Context, uri: Uri): Result<JSONObject> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { inp ->
            inp.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Cannot open input stream")
        JSONObject(text)
    }

    fun extractModuleJson(fullConfig: JSONObject, module: String): JSONObject {
        val keys = when (module) {
            "motion" -> listOf("motion", "duration", "bounce", "tilt", "reducemotion", "spring", "anim")
            "sfx" -> listOf("sfx", "sound", "click", "volume", "silent", "vibrate", "docktab")
            "haptics" -> listOf("haptic", "taptic", "detent", "motor", "pulse")
            "glass" -> listOf("glass", "blur", "shader", "agsl", "iridescence", "grain", "gputier", "dockopacity", "shimmer", "rim", "ripple")
            "surface" -> listOf("surface", "surfacemode", "material", "oled", "frosted", "wire")
            "background" -> listOf("bgmode", "gradientangle", "wallpaper", "darkmode", "dim")
            "palette" -> listOf("color", "hex", "accent", "danger", "textprimary", "textsecondary", "border", "gradientend", "cardsurface", "elevated")
            "layout" -> listOf("radius", "corner", "padding", "stroke", "dockfloat", "compact", "switch", "spacing")
            "glow" -> listOf("glow", "ambient", "specular", "rim")
            else -> emptyList()
        }
        val out = JSONObject()
        out.put("_yamraj_module", module)
        out.put("_schema", 1)
        val data = JSONObject()
        val it = fullConfig.keys()
        while (it.hasNext()) {
            val k = it.next()
            val kl = k.lowercase()
            if (keys.isEmpty() || keys.any { kl.contains(it) }) {
                data.put(k, fullConfig.get(k))
            }
        }
        out.put("data", data)
        return out
    }

    fun mergeModuleJson(fullConfig: JSONObject, incoming: JSONObject): JSONObject {
        val payload = incoming.optJSONObject("data") ?: incoming
        val it = payload.keys()
        while (it.hasNext()) {
            val k = it.next()
            if (!k.startsWith("_")) {
                fullConfig.put(k, payload.get(k))
            }
        }
        return fullConfig
    }

    fun exportFullBundleZip(context: Context, uri: Uri, fullConfigJson: String): Result<Int> = runCatching {
        var assetCount = 0
        context.contentResolver.openOutputStream(uri)?.use { raw ->
            ZipOutputStream(raw).use { zos ->
                // 1. Write full JSON config
                zos.putNextEntry(ZipEntry("theme_config.json"))
                zos.write(fullConfigJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // 2. Pack any imported fonts & SFX inside app filesDir
                val dirs = listOf(
                    File(context.filesDir, "fonts") to "fonts/",
                    File(context.filesDir, "sfx") to "sfx/",
                    File(context.filesDir, "custom_fonts") to "fonts/",
                    File(context.filesDir, "custom_sfx") to "sfx/"
                )
                val seen = mutableSetOf<String>()
                for ((dir, prefix) in dirs) {
                    if (dir.exists() && dir.isDirectory) {
                        dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                            val entryName = prefix + f.name
                            if (seen.add(entryName)) {
                                zos.putNextEntry(ZipEntry(entryName))
                                f.inputStream().use { it.copyTo(zos) }
                                zos.closeEntry()
                                assetCount++
                            }
                        }
                    }
                }
            }
        } ?: error("Cannot open output stream for .ymtheme bundle")
        assetCount
    }

    fun importFullBundleZip(context: Context, uri: Uri): Result<Pair<String, Int>> = runCatching {
        var configJson: String? = null
        var assetCount = 0
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        when {
                            name == "theme_config.json" || name.endsWith(".json") && configJson == null -> {
                                val baos = ByteArrayOutputStream()
                                zis.copyTo(baos)
                                configJson = baos.toString("UTF-8")
                            }
                            name.startsWith("fonts/") || name.startsWith("sfx/") -> {
                                val safeName = File(name).name
                                val folder = if (name.startsWith("fonts/")) "fonts" else "sfx"
                                val targetDir = File(context.filesDir, folder).apply { mkdirs() }
                                File(targetDir, safeName).outputStream().use { zis.copyTo(it) }
                                assetCount++
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Cannot open input stream for .ymtheme bundle")
        val finalJson = configJson ?: error("theme_config.json missing in bundle")
        finalJson to assetCount
    }
}

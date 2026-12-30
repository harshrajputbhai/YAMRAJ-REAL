package com.yamraj.real.core.design

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ImportedMotionMeta(
    val name: String,
    val format: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val summary: String
)

object MotionAssetEngine {
    private const val MAX_ASSET_BYTES = 8 * 1024 * 1024L

    fun importMotionAsset(context: Context, uri: Uri): ImportResult<ImportedMotionMeta> {
        return runCatching {
            val rawName = queryDisplayName(context, uri) ?: "motion_asset.json"
            val lower = rawName.lowercase()
            val format = when {
                lower.endsWith(".riv") -> "RIV"
                lower.endsWith(".json") || lower.endsWith(".lottie") -> "JSON"
                lower.endsWith(".agsl") || lower.endsWith(".sksl") -> "AGSL"
                else -> return ImportResult.Error("Pick a .json/.lottie (Lottie), .riv (Rive), or .agsl/.sksl shader file")
            }

            val safeBase = rawName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(36)
                .ifBlank { "asset_${System.currentTimeMillis()}" }
            val ext = "." + format.lowercase()

            val dir = File(context.filesDir, "yamraj_assets").apply { mkdirs() }
            val outFile = File(dir, "$safeBase$ext")

            val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
                ?: return ImportResult.Error("Cannot open selected file")

            var total = 0L
            input.use { stream ->
                FileOutputStream(outFile).use { fos ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_ASSET_BYTES) {
                            outFile.delete()
                            return ImportResult.Error("Asset exceeds 8 MB safety limit")
                        }
                        fos.write(buf, 0, n)
                    }
                }
            }

            ImportResult.Ok(inspectLocalAsset(outFile, safeBase.replace('_', ' '), format))
        }.getOrElse {
            ImportResult.Error("Asset import failed: ${it.localizedMessage ?: "error"}")
        }
    }

    fun inspectLocalAsset(file: File, displayName: String? = null, formatOverride: String? = null): ImportedMotionMeta {
        val ext = file.extension.uppercase()
        val format = formatOverride ?: when (ext) {
            "RIV" -> "RIV"
            "AGSL" -> "AGSL"
            else -> "JSON"
        }
        val summary = when (format) {
            "JSON" -> inspectJsonAsset(file)
            "RIV" -> "Rive binary stored (optional v1.1+ native player)"
            else -> {
                val res = runCatching {
                    LiquidGlassEngine.validateAndCompileCustomAgsl(file.readText(Charsets.UTF_8))
                }.getOrElse { AgslCompileResult.Error("Read failed") }
                when (res) {
                    is AgslCompileResult.Ok -> "AGSL ready • ${res.summary}"
                    is AgslCompileResult.Error -> "AGSL saved • ${res.message}"
                }
            }
        }
        return ImportedMotionMeta(
            name = (displayName ?: file.nameWithoutExtension.replace('_', ' ')).take(40),
            format = format,
            filePath = file.absolutePath,
            fileSizeBytes = file.length(),
            summary = summary
        )
    }

    private fun inspectJsonAsset(file: File): String {
        val loaded = LottieJsonParser.loadFromFile(file.absolutePath)
        if (loaded is LottieLoadResult.Ok) return loaded.comp.summary
        return runCatching {
            val txt = file.readText(Charsets.UTF_8)
            val obj = JSONObject(txt)
            if (obj.has("layers") && obj.has("w") && obj.has("h")) {
                (loaded as LottieLoadResult.Error).message
            } else {
                "JSON asset stored (${file.length() / 1024} KB)"
            }
        }.getOrDefault("Stored file (invalid JSON syntax)")
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}

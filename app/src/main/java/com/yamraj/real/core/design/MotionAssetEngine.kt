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
    private const val MAX_ASSET_BYTES = 8 * 1024 * 1024L // 8 MB guard

    fun importMotionAsset(context: Context, uri: Uri): ImportResult<ImportedMotionMeta> {
        return runCatching {
            val rawName = queryDisplayName(context, uri) ?: "motion_asset.json"
            val lower = rawName.lowercase()
            val format = when {
                lower.endsWith(".riv") -> "RIV"
                lower.endsWith(".json") -> "JSON"
                lower.endsWith(".agsl") -> "AGSL"
                else -> return ImportResult.Error("Pick a .json (Lottie/spec), .riv (Rive) or .agsl file")
            }

            val safeBase = rawName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(36)
                .ifBlank { "asset_${System.currentTimeMillis()}" }
            val ext = "." + format.lowercase()

            val dir = File(context.filesDir, "yamraj_assets").apply { mkdirs() }
            val outFile = File(dir, "$safeBase$ext")

            val input = context.contentResolver.openInputStream(uri)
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

            val summary = when (format) {
                "JSON" -> inspectJsonAsset(outFile)
                "RIV" -> "Rive binary stored (native Rive runtime plugin optional)"
                else -> "AGSL shader source saved (${outFile.length() / 1024} KB)"
            }

            ImportResult.Ok(
                ImportedMotionMeta(
                    name = safeBase.replace('_', ' '),
                    format = format,
                    filePath = outFile.absolutePath,
                    fileSizeBytes = outFile.length(),
                    summary = summary
                )
            )
        }.getOrElse {
            ImportResult.Error("Asset import failed: ${it.localizedMessage ?: "error"}")
        }
    }

    private fun inspectJsonAsset(file: File): String {
        return runCatching {
            val txt = file.readText(Charsets.UTF_8)
            val obj = JSONObject(txt)
            if (obj.has("layers") && obj.has("fr") && obj.has("w") && obj.has("h")) {
                val w = obj.optInt("w")
                val h = obj.optInt("h")
                val fr = obj.optInt("fr", 30)
                val layers = obj.optJSONArray("layers")?.length() ?: 0
                "Lottie JSON ${w}×${h} • ${fr}fps • $layers layers (slot stored)"
            } else if (obj.has("heroPreset")) {
                "YAMRAJ Motion Spec • ${obj.optString("heroPreset")}"
            } else {
                "Valid JSON asset (${file.length() / 1024} KB)"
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

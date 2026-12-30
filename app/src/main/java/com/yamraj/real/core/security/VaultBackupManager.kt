package com.yamraj.real.core.security

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.yamraj.real.core.db.VaultItemRecord
import com.yamraj.real.core.design.ImportResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class PortableVaultEntry(
    val title: String,
    val category: String,
    val secret: String
)

data class BackupExportReport(
    val envelopeJson: String,
    val exportedCount: Int,
    val failedTitles: List<String>
)

object VaultBackupManager {
    private const val MAGIC = "YAMRAJ_YMVAULT_V1"
    private const val PBKDF2_ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val MAX_FILE_BYTES = 4 * 1024 * 1024
    private const val TEMP_EXPORT_FILE = "ymvault_pending_export.tmp"

    fun encryptBackupJson(
        items: List<VaultItemRecord>,
        passphrase: String
    ): ImportResult<BackupExportReport> {
        if (passphrase.length < 8) {
            return ImportResult.Error("Passphrase must be at least 8 characters")
        }
        val arr = JSONArray()
        val failedTitles = ArrayList<String>()
        var exportedCount = 0

        for (item in items) {
            val dec = VaultCrypto.decryptVaultEnvelope(
                fallbackTitle = item.title,
                fallbackCategory = item.category,
                ciphertextB64 = item.ciphertextB64,
                ivB64 = item.ivB64
            )
            when (dec) {
                is CryptoResult.Ok -> {
                    arr.put(
                        JSONObject().apply {
                            put("title", dec.value.title)
                            put("category", dec.value.category)
                            put("secret", dec.value.secret)
                        }
                    )
                    exportedCount++
                }
                is CryptoResult.Error -> {
                    failedTitles.add("${item.title} (#${item.id})")
                }
            }
        }

        if (exportedCount == 0 && items.isNotEmpty()) {
            return ImportResult.Error("Could not decrypt any vault entry to export")
        }

        val plainObj = JSONObject().apply {
            put("magic", MAGIC)
            put("exportedAt", System.currentTimeMillis())
            put("items", arr)
        }
        val plainBytes = plainObj.toString().toByteArray(Charsets.UTF_8)
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val chars = passphrase.toCharArray()

        return try {
            val key = deriveAesKey(chars, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(MAGIC.toByteArray(Charsets.UTF_8))
            val ciphertext = cipher.doFinal(plainBytes)

            val envelope = JSONObject().apply {
                put("format", "ymvault")
                put("version", 1)
                put("kdf", "PBKDF2WithHmacSHA256")
                put("iterations", PBKDF2_ITERATIONS)
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            }
            ImportResult.Ok(BackupExportReport(envelope.toString(2), exportedCount, failedTitles))
        } catch (e: Exception) {
            ImportResult.Error("Backup encryption failed: ${e.localizedMessage ?: "error"}")
        } finally {
            Arrays.fill(chars, '\u0000')
            Arrays.fill(plainBytes, 0.toByte())
        }
    }

    fun decryptBackupJson(
        rawEnvelope: String,
        passphrase: String
    ): ImportResult<List<PortableVaultEntry>> {
        if (passphrase.isEmpty()) return ImportResult.Error("Enter backup passphrase")
        if (rawEnvelope.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) {
            return ImportResult.Error("Backup file exceeds 4 MB limit")
        }
        val chars = passphrase.toCharArray()
        return try {
            val env = JSONObject(rawEnvelope)
            if (env.optString("format") != "ymvault") {
                return ImportResult.Error("Not a valid .ymvault backup file")
            }
            val iters = env.optInt("iterations", PBKDF2_ITERATIONS).coerceIn(10_000, 500_000)
            val salt = Base64.decode(env.getString("salt"), Base64.NO_WRAP)
            val iv = Base64.decode(env.getString("iv"), Base64.NO_WRAP)
            val ct = Base64.decode(env.getString("ciphertext"), Base64.NO_WRAP)

            val key = deriveAesKey(chars, salt, iters)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(MAGIC.toByteArray(Charsets.UTF_8))
            val plainBytes = cipher.doFinal(ct)
            val plain = String(plainBytes, Charsets.UTF_8)
            Arrays.fill(plainBytes, 0.toByte())

            val obj = runCatching { JSONObject(plain) }.getOrElse { return ImportResult.Error("Corrupted backup data") }
            if (obj.optString("magic") != MAGIC) {
                return ImportResult.Error("Invalid backup header")
            }
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val out = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    val cat = o.optString("category", "Private Note").trim()
                    val secret = o.optString("secret")
                    if (title.isNotEmpty() && secret.isNotEmpty()) {
                        add(PortableVaultEntry(title, cat, secret))
                    }
                }
            }
            ImportResult.Ok(out)
        } catch (_: AEADBadTagException) {
            ImportResult.Error("Wrong passphrase or tampered .ymvault file")
        } catch (e: Exception) {
            ImportResult.Error("Restore failed: ${e.localizedMessage ?: "invalid file"}")
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    /**
     * Stages the ALREADY-ENCRYPTED .ymvault envelope to private cacheDir so SAF picker
     * activity recreation can never silently drop an in-flight export!
     */
    fun savePendingEncryptedExport(context: Context, encryptedEnvelopeJson: String) {
        runCatching {
            File(context.cacheDir, TEMP_EXPORT_FILE).writeText(encryptedEnvelopeJson, Charsets.UTF_8)
        }
    }

    fun consumePendingEncryptedExport(context: Context): String? {
        val f = File(context.cacheDir, TEMP_EXPORT_FILE)
        if (!f.exists()) return null
        return try {
            f.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            runCatching {
                if (f.exists()) {
                    val zeros = ByteArray(f.length().toInt().coerceAtMost(65536))
                    f.writeBytes(zeros)
                    f.delete()
                }
            }
        }
    }

    fun clearPendingExport(context: Context) {
        runCatching { File(context.cacheDir, TEMP_EXPORT_FILE).delete() }
    }

    fun writeBackupToUri(context: Context, uri: Uri, payload: String): ImportResult<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return ImportResult.Error("Cannot open destination file")
            ImportResult.Ok(Unit)
        }.getOrElse {
            ImportResult.Error("Write failed: ${it.localizedMessage ?: "error"}")
        }
    }

    fun readBackupFromUri(context: Context, uri: Uri): ImportResult<String> {
        return runCatching {
            val txt = context.contentResolver.openInputStream(uri)?.use { ins ->
                val bytes = ins.readBytes()
                if (bytes.size > MAX_FILE_BYTES) return ImportResult.Error("File exceeds 4 MB limit")
                String(bytes, Charsets.UTF_8)
            } ?: return ImportResult.Error("Cannot read selected file")
            ImportResult.Ok(txt)
        }.getOrElse {
            ImportResult.Error("Read failed: ${it.localizedMessage ?: "error"}")
        }
    }

    private fun deriveAesKey(chars: CharArray, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return try {
            SecretKeySpec(keyBytes, "AES")
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }
}

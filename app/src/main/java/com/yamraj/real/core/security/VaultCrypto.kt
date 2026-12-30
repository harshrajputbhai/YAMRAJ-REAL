package com.yamraj.real.core.security

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ln

data class EncryptedPayload(
    val ciphertextB64: String,
    val ivB64: String
)

data class DecryptedVaultEnvelope(
    val title: String,
    val category: String,
    val secret: String,
    val isLegacyV1: Boolean
)

sealed class CryptoResult<out T> {
    data class Ok<T>(val value: T) : CryptoResult<T>()
    data class Error(val message: String, val keyInvalidated: Boolean = false) : CryptoResult<Nothing>()
}

enum class BiometricStatus(val label: String, val canPrompt: Boolean) {
    AVAILABLE("Fingerprint ready (app-only fallback)", true),
    DEVICE_CREDENTIAL_ONLY("Use dedicated App Lock", false),
    API_LEGACY("Use dedicated App Lock (Android 8)", false),
    NOT_SET_UP("Fingerprint not enrolled — use App Lock", false)
}

enum class AppLockMode(val id: String, val label: String) {
    PIN("PIN", "PIN"),
    PATTERN("PATTERN", "Pattern"),
    PASSWORD("PASSWORD", "Password");

    companion object {
        fun fromId(raw: String?): AppLockMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: PIN
    }
}

object PasswordGenerator {
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+?"
    private val rng = SecureRandom()

    fun generate(length: Int = 18, includeUpper: Boolean = true, includeDigits: Boolean = true, includeSymbols: Boolean = true): String {
        val safeLen = length.coerceIn(8, 32)
        val pool = buildString {
            append(LOWER)
            if (includeUpper) append(UPPER)
            if (includeDigits) append(DIGITS)
            if (includeSymbols) append(SYMBOLS)
        }
        val chars = CharArray(safeLen) { pool[rng.nextInt(pool.length)] }
        return try {
            String(chars)
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    fun entropyBits(length: Int, includeUpper: Boolean, includeDigits: Boolean, includeSymbols: Boolean): Int {
        var alphabet = LOWER.length
        if (includeUpper) alphabet += UPPER.length
        if (includeDigits) alphabet += DIGITS.length
        if (includeSymbols) alphabet += SYMBOLS.length
        return (length * (ln(alphabet.toDouble()) / ln(2.0))).toInt()
    }
}

/**
 * Dual-Wrapped DEK Envelope Architecture (P0-05 / OWASP MASVS-AUTH-2 Hardened):
 * - A random 256-bit AES DEK encrypts vault rows ("v2:" prefixed JSON envelope containing title, category & secret).
 * - DEK Copy A is wrapped by an auth-bound AndroidKeyStore KEK (timed 60s window for BIOMETRIC_STRONG | DEVICE_CREDENTIAL,
 *   avoiding API 30+ CryptoObject timeout=0 IllegalArgumentException).
 * - DEK Copy B is wrapped by a PBKDF2-HMAC-SHA256 (210k rounds) key derived from the user's Vault PIN.
 * - Unwrapped DEK lives in RAM ONLY while unlocked and is zero-filled immediately on lock / ON_STOP / onDispose.
 * - Backward-compatible decrypt fallback reads legacy v1 rows transparently for zero-data-loss migration.
 */
object VaultCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val LEGACY_KEY_ALIAS_V1 = "yamraj_real_vault_aes256_v1"
    private const val HW_KEK_ALIAS_V2 = "yamraj_vault_kek_hw_v2"
    private const val HW_KEK_ALIAS_V3 = "yamraj_vault_kek_hw_v3"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val V2_PREFIX = "v2:"

    private const val PREFS_PIN = "yamraj_vault_security_prefs"
    private const val KEY_PIN_HASH = "pin_hash_b64"
    private const val KEY_PIN_SALT = "pin_salt_b64"
    private const val KEY_FAIL_COUNT = "pin_fail_count"
    private const val KEY_LOCKOUT_TIER = "pin_lockout_tier"
    private const val KEY_LOCKOUT_ELAPSED = "pin_lockout_elapsed_ms"
    private const val KEY_LOCKOUT_BOOT = "pin_lockout_boot_count"

    private const val KEY_DEK_HW_CT = "dek_hw_ct_b64"
    private const val KEY_DEK_HW_IV = "dek_hw_iv_b64"
    private const val KEY_DEK_PIN_CT = "dek_pin_ct_b64"
    private const val KEY_DEK_PIN_IV = "dek_pin_iv_b64"
    private const val KEY_DEK_PIN_SALT = "dek_pin_salt_b64"

    private const val PBKDF2_ITERATIONS = 210_000
    private const val LEGACY_PBKDF2_ITERATIONS = 120_000
    private const val MAX_ATTEMPTS = 5
    private const val KEY_PIN_ITERS = "pin_iters"
    private const val KEY_LOCK_MODE = "app_lock_mode"
    private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
    private const val KEY_APP_LOCK_TIMEOUT_MS = "app_lock_timeout_ms"
    private const val KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"
    private const val KEY_HW_KEK_VERSION = "hw_kek_version"

    private val dekLock = Any()
    @Volatile
    private var activeDek: ByteArray? = null

    fun isSessionUnlocked(): Boolean = synchronized(dekLock) { activeDek != null }

    fun lockSession() {
        synchronized(dekLock) {
            activeDek?.let { Arrays.fill(it, 0.toByte()) }
            activeDek = null
        }
    }

    private fun setActiveDek(bytes: ByteArray) {
        synchronized(dekLock) {
            activeDek?.let { Arrays.fill(it, 0.toByte()) }
            activeDek = bytes.copyOf()
        }
    }

    private fun getOrCreateLegacyKeyV1(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(LEGACY_KEY_ALIAS_V1, null) as? SecretKey
        }.getOrNull()
    }

    private fun isDeviceSecure(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isDeviceSecure == true
    }

    private fun getOrCreateHwKekV2(context: Context): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(HW_KEK_ALIAS_V3, null) as? SecretKey
        if (existing != null) return existing

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            HW_KEK_ALIAS_V3,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        // Cryptographically bind to biometric / device lock where supported!
        if (isDeviceSecure(context)) {
            builder.setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    60,
                    KeyProperties.AUTH_BIOMETRIC_STRONG
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setUserAuthenticationValidityDurationSeconds(60)
            }
        }
        gen.init(builder.build())
        return gen.generateKey()
    }

    /**
     * Unwraps (or creates on first setup) the DEK using the authenticated hardware KEK.
     * MUST be called right after BiometricPrompt authentication succeeds!
     */
    fun hasHardwareWrappedDek(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_DEK_HW_CT, null).isNullOrBlank() &&
            !prefs.getString(KEY_DEK_HW_IV, null).isNullOrBlank()
    }

    fun hasPinWrappedDek(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_DEK_PIN_CT, null).isNullOrBlank() &&
            !prefs.getString(KEY_DEK_PIN_IV, null).isNullOrBlank()
    }

    /**
     * Binds an already-unlocked active DEK to the hardware KEK (call right after Biometric/PIN unlock
     * when the AndroidKeyStore 60-second authentication window is active).
     */
    fun bindActiveDekToHardwareIfPossible(context: Context) {
        if (!isDeviceSecure(context) || hasHardwareWrappedDek(context)) return
        val dek = synchronized(dekLock) { activeDek?.copyOf() } ?: return
        try {
            val kek = getOrCreateHwKekV2(context)
            wrapAndStoreDekWithHwKek(context, dek, kek)
        } catch (_: Exception) {
            // Silently defer until next Biometric auth window (e.g. if unlocked solely via app PIN)
        } finally {
            Arrays.fill(dek, 0.toByte())
        }
    }

    fun unlockOrInitWithHardwareAuth(context: Context): CryptoResult<Unit> {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        val hwCtB64 = prefs.getString(KEY_DEK_HW_CT, null)
        val hwIvB64 = prefs.getString(KEY_DEK_HW_IV, null)
        return try {
            val kek = getOrCreateHwKekV2(context)
            if (!hwCtB64.isNullOrBlank() && !hwIvB64.isNullOrBlank()) {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, Base64.decode(hwIvB64, Base64.NO_WRAP)))
                val dek = cipher.doFinal(Base64.decode(hwCtB64, Base64.NO_WRAP))
                setActiveDek(dek)
                Arrays.fill(dek, 0.toByte())
            } else if (hasPinWrappedDek(context)) {
                // Prevent minting a second conflicting DEK when Vault PIN already owns the DEK!
                val current = synchronized(dekLock) { activeDek?.copyOf() }
                if (current != null) {
                    try {
                        wrapAndStoreDekWithHwKek(context, current, kek)
                    } finally {
                        Arrays.fill(current, 0.toByte())
                    }
                } else {
                    return CryptoResult.Error("Unlock once with your Vault PIN to link Biometrics to your existing keys")
                }
            } else {
                val dek = ByteArray(32).also { SecureRandom().nextBytes(it) }
                try {
                    wrapAndStoreDekWithHwKek(context, dek, kek)
                    setActiveDek(dek)
                } finally {
                    Arrays.fill(dek, 0.toByte())
                }
            }
            CryptoResult.Ok(Unit)
        } catch (_: UserNotAuthenticatedException) {
            CryptoResult.Error("Re-authenticate to unlock hardware vault key")
        } catch (_: KeyPermanentlyInvalidatedException) {
            CryptoResult.Error("Biometric key invalidated after lock change. Use Vault PIN or reset.", keyInvalidated = true)
        } catch (_: UnrecoverableKeyException) {
            CryptoResult.Error("Hardware vault key unavailable", keyInvalidated = true)
        } catch (e: Exception) {
            CryptoResult.Error("Hardware unlock failed: ${e.localizedMessage ?: "error"}")
        }
    }

    private fun wrapAndStoreDekWithHwKek(context: Context, dek: ByteArray, kek: SecretKey) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, kek)
        val ct = cipher.doFinal(dek)
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
            .putString(KEY_DEK_HW_CT, Base64.encodeToString(ct, Base64.NO_WRAP))
            .putString(KEY_DEK_HW_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    private fun wrapAndStoreDekWithPin(context: Context, dek: ByteArray, pinChars: CharArray) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val keyBytes = pbkdf2(pinChars, salt, PBKDF2_ITERATIONS)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
            val ct = cipher.doFinal(dek)
            context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
                .putString(KEY_DEK_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_DEK_PIN_CT, Base64.encodeToString(ct, Base64.NO_WRAP))
                .putString(KEY_DEK_PIN_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .apply()
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    private fun unwrapDekWithPin(context: Context, pinChars: CharArray): ByteArray? {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_DEK_PIN_SALT, null) ?: return null
        val ctB64 = prefs.getString(KEY_DEK_PIN_CT, null) ?: return null
        val ivB64 = prefs.getString(KEY_DEK_PIN_IV, null) ?: return null
        val keyBytes = pbkdf2(pinChars, Base64.decode(saltB64, Base64.NO_WRAP), PBKDF2_ITERATIONS)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP)))
            cipher.doFinal(Base64.decode(ctB64, Base64.NO_WRAP))
        } catch (_: Exception) {
            null
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    fun resetKeyStoreKey(context: Context? = null) {
        lockSession()
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(HW_KEK_ALIAS_V3)) ks.deleteEntry(HW_KEK_ALIAS_V3)
            if (ks.containsAlias(HW_KEK_ALIAS_V2)) ks.deleteEntry(HW_KEK_ALIAS_V2)
            if (ks.containsAlias(LEGACY_KEY_ALIAS_V1)) ks.deleteEntry(LEGACY_KEY_ALIAS_V1)
        }
        context?.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)?.edit()
            ?.remove(KEY_DEK_HW_CT)?.remove(KEY_DEK_HW_IV)
            ?.remove(KEY_DEK_PIN_CT)?.remove(KEY_DEK_PIN_IV)?.remove(KEY_DEK_PIN_SALT)
            ?.apply()
    }

    /**
     * Encrypts (title, category, secret) inside a single authenticated v2 DEK envelope!
     */
    fun encryptVaultEnvelope(title: String, category: String, secret: String): CryptoResult<EncryptedPayload> {
        val dek = synchronized(dekLock) { activeDek?.copyOf() }
            ?: return CryptoResult.Error("Vault session is locked. Unlock first.")
        return try {
            val json = JSONObject().apply {
                put("t", title.trim().take(80).ifEmpty { "Secret Entry" })
                put("c", category.trim().take(24).ifEmpty { "Private Note" })
                put("s", secret)
            }.toString()
            val plainBytes = json.toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"))
            val ct = cipher.doFinal(plainBytes)
            Arrays.fill(plainBytes, 0.toByte())
            CryptoResult.Ok(
                EncryptedPayload(
                    ciphertextB64 = V2_PREFIX + Base64.encodeToString(ct, Base64.NO_WRAP),
                    ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
                )
            )
        } catch (e: Exception) {
            CryptoResult.Error("Encryption failed: ${e.localizedMessage ?: "error"}")
        } finally {
            Arrays.fill(dek, 0.toByte())
        }
    }

    fun decryptVaultEnvelope(
        fallbackTitle: String,
        fallbackCategory: String,
        ciphertextB64: String,
        ivB64: String
    ): CryptoResult<DecryptedVaultEnvelope> {
        if (ciphertextB64.startsWith(V2_PREFIX)) {
            val dek = synchronized(dekLock) { activeDek?.copyOf() }
                ?: return CryptoResult.Error("Vault session is locked")
            return try {
                val rawCt = Base64.decode(ciphertextB64.removePrefix(V2_PREFIX), Base64.NO_WRAP)
                val iv = Base64.decode(ivB64, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                val plainBytes = cipher.doFinal(rawCt)
                val obj = JSONObject(String(plainBytes, Charsets.UTF_8))
                Arrays.fill(plainBytes, 0.toByte())
                CryptoResult.Ok(
                    DecryptedVaultEnvelope(
                        title = obj.optString("t", fallbackTitle),
                        category = obj.optString("c", fallbackCategory),
                        secret = obj.optString("s", ""),
                        isLegacyV1 = false
                    )
                )
            } catch (_: AEADBadTagException) {
                CryptoResult.Error("Integrity check failed (tampered or wrong key)", keyInvalidated = true)
            } catch (e: Exception) {
                CryptoResult.Error("Decryption failed: ${e.localizedMessage ?: "error"}")
            } finally {
                Arrays.fill(dek, 0.toByte())
            }
        }

        // Backward-compatible legacy v1 row decryption
        return try {
            val key = getOrCreateLegacyKeyV1()
                ?: return CryptoResult.Error("Legacy Vault key unavailable", keyInvalidated = true)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val ct = Base64.decode(ciphertextB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = String(cipher.doFinal(ct), Charsets.UTF_8)
            CryptoResult.Ok(
                DecryptedVaultEnvelope(
                    title = fallbackTitle,
                    category = fallbackCategory,
                    secret = plain,
                    isLegacyV1 = true
                )
            )
        } catch (_: AEADBadTagException) {
            CryptoResult.Error("Legacy integrity check failed", keyInvalidated = true)
        } catch (_: KeyPermanentlyInvalidatedException) {
            CryptoResult.Error("Legacy key invalidated after lock change", keyInvalidated = true)
        } catch (e: Exception) {
            CryptoResult.Error("Legacy decryption failed: ${e.localizedMessage ?: "error"}")
        }
    }

    fun hasVaultPin(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank()
    }

    fun setVaultPin(context: Context, pin: String): Boolean {
        if (pin.length !in 4..8 || !pin.all { it.isDigit() }) return false
        val chars = pin.toCharArray()
        return try {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = pbkdf2(chars, salt, PBKDF2_ITERATIONS)
            context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
                .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .putInt(KEY_PIN_ITERS, PBKDF2_ITERATIONS)
                .putInt(KEY_FAIL_COUNT, 0)
                .putInt(KEY_LOCKOUT_TIER, 0)
                .putLong(KEY_LOCKOUT_ELAPSED, 0L)
                .apply()

            // Dual-wrap existing active DEK (or mint fresh 256-bit DEK)
            val dek = synchronized(dekLock) { activeDek?.copyOf() }
                ?: ByteArray(32).also { SecureRandom().nextBytes(it) }
            try {
                wrapAndStoreDekWithPin(context, dek, chars)
                setActiveDek(dek)
            } finally {
                Arrays.fill(dek, 0.toByte())
            }
            true
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    private fun readBootCount(context: Context): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun lockoutDurationMs(tier: Int): Long = when (tier) {
        0 -> 30_000L
        1 -> 60_000L
        else -> 300_000L
    }

    /**
     * Monotonic lockout check (P0-05 Fix): immune to wall-clock date/time tampering!
     */
    fun remainingLockoutSeconds(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        val deadline = prefs.getLong(KEY_LOCKOUT_ELAPSED, 0L)
        if (deadline <= 0L) return 0

        val savedBoot = prefs.getInt(KEY_LOCKOUT_BOOT, -1)
        val currentBoot = readBootCount(context)
        val now = SystemClock.elapsedRealtime()

        // If device rebooted during active lockout, re-arm a 30s lockout rather than allowing reboot bypass
        if (savedBoot >= 0 && currentBoot >= 0 && savedBoot != currentBoot) {
            val newDeadline = now + 30_000L
            prefs.edit()
                .putLong(KEY_LOCKOUT_ELAPSED, newDeadline)
                .putInt(KEY_LOCKOUT_BOOT, currentBoot)
                .apply()
            return 30
        }

        val diff = deadline - now
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    fun verifyAndUnlockWithPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        if (remainingLockoutSeconds(context) > 0) return false
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val iters = prefs.getInt(KEY_PIN_ITERS, LEGACY_PBKDF2_ITERATIONS)
        val chars = pin.toCharArray()
        return try {
            val candidate = pbkdf2(chars, Base64.decode(saltB64, Base64.NO_WRAP), iters)
            val matched = MessageDigest.isEqual(Base64.decode(hashB64, Base64.NO_WRAP), candidate)
            if (matched) {
                prefs.edit()
                    .putInt(KEY_FAIL_COUNT, 0)
                    .putInt(KEY_LOCKOUT_TIER, 0)
                    .putLong(KEY_LOCKOUT_ELAPSED, 0L)
                    .apply()
                // Skip redundant 2nd PBKDF2 if DEK is already active in memory
                if (!isSessionUnlocked()) {
                // Unwrap existing PIN-wrapped DEK, or mint/migrate seamlessly from v1 PIN
                val unwrapped = unwrapDekWithPin(context, chars)
                if (unwrapped != null) {
                    setActiveDek(unwrapped)
                    Arrays.fill(unwrapped, 0.toByte())
                } else {
                    val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    try {
                        wrapAndStoreDekWithPin(context, fresh, chars)
                        setActiveDek(fresh)
                    } finally {
                        Arrays.fill(fresh, 0.toByte())
                    }
                }
                }
            } else {
                val fails = prefs.getInt(KEY_FAIL_COUNT, 0) + 1
                val ed = prefs.edit().putInt(KEY_FAIL_COUNT, fails)
                if (fails >= MAX_ATTEMPTS) {
                    val tier = prefs.getInt(KEY_LOCKOUT_TIER, 0)
                    ed.putLong(KEY_LOCKOUT_ELAPSED, SystemClock.elapsedRealtime() + lockoutDurationMs(tier))
                    ed.putInt(KEY_LOCKOUT_BOOT, readBootCount(context))
                    ed.putInt(KEY_LOCKOUT_TIER, (tier + 1).coerceAtMost(4))
                    ed.putInt(KEY_FAIL_COUNT, 0)
                }
                ed.apply()
            }
            matched
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(chars, salt, iterations, 256)).encoded

    fun checkBiometricStatus(context: Context): BiometricStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return BiometricStatus.API_LEGACY
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            if (bm != null) {
                val res = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                return if (res == BiometricManager.BIOMETRIC_SUCCESS) BiometricStatus.AVAILABLE
                else BiometricStatus.NOT_SET_UP
            }
        }
        return if (isDeviceSecure(context)) BiometricStatus.AVAILABLE else BiometricStatus.NOT_SET_UP
    }

    @Suppress("DEPRECATION")
    fun authenticateWithBiometrics(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFallbackPin: () -> Unit,
        onError: (String) -> Unit
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) { onFallbackPin(); return null }
        return runCatching {
            val cancelSignal = CancellationSignal()
            val builder = BiometricPrompt.Builder(context).setTitle(title).setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            }
            builder.setNegativeButton("Use App Lock", context.mainExecutor) { _, _ -> onFallbackPin() }
            val cb = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT
                    ) onFallbackPin()
                    else if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) onError(errString?.toString() ?: "Authentication error ($errorCode)")
                }
                override fun onAuthenticationFailed() = Unit
            }
            builder.build().authenticate(cancelSignal, context.mainExecutor, cb)
            cancelSignal
        }.getOrElse { onError(it.localizedMessage ?: "Biometric prompt unavailable"); null }
    }

    // ---------------------------------------------------------
    // Dedicated App-Only Lock (Pattern / PIN / Password) & App Lock Gate
    // ---------------------------------------------------------
    fun getLockMode(context: Context): AppLockMode {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return AppLockMode.fromId(prefs.getString(KEY_LOCK_MODE, AppLockMode.PIN.id))
    }

    fun isAppLockEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_APP_LOCK_ENABLED, false) && hasVaultPin(context)
    }

    fun setAppLockEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, enabled)
            .apply()
    }

    fun getAppLockTimeoutMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_APP_LOCK_TIMEOUT_MS, 0L)
    }

    fun setAppLockTimeoutMs(context: Context, timeoutMs: Long) {
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
            .putLong(KEY_APP_LOCK_TIMEOUT_MS, timeoutMs.coerceAtLeast(0L))
            .apply()
    }

    fun isValidCredential(mode: AppLockMode, raw: String): Boolean = when (mode) {
        AppLockMode.PIN -> raw.length in 4..8 && raw.all(Char::isDigit)
        AppLockMode.PATTERN -> {
            val nodes = raw.split("-").mapNotNull { it.toIntOrNull() }
            nodes.size >= 4 && nodes.all { it in 0..8 } && nodes.distinct().size == nodes.size
        }
        AppLockMode.PASSWORD -> raw.length in 4..64
    }

    fun setAppCredential(context: Context, mode: AppLockMode, secret: String): Boolean {
        if (!isValidCredential(mode, secret)) return false
        val chars = secret.toCharArray()
        return try {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = pbkdf2(chars, salt, PBKDF2_ITERATIONS)
            context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
                .putString(KEY_LOCK_MODE, mode.id)
                .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .putInt(KEY_PIN_ITERS, PBKDF2_ITERATIONS)
                .putInt(KEY_FAIL_COUNT, 0)
                .putInt(KEY_LOCKOUT_TIER, 0)
                .putLong(KEY_LOCKOUT_ELAPSED, 0L)
                .apply()

            val dek = synchronized(dekLock) { activeDek?.copyOf() }
                ?: ByteArray(32).also { SecureRandom().nextBytes(it) }
            try {
                wrapAndStoreDekWithPin(context, dek, chars)
                setActiveDek(dek)
            } finally {
                Arrays.fill(dek, 0.toByte())
            }
            true
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    fun verifyAndUnlockWithCredential(context: Context, secret: String): Boolean =
        verifyAndUnlockWithPin(context, secret)

    fun isFingerprintEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_FINGERPRINT_ENABLED, true) && checkBiometricStatus(context).canPrompt
    }

    fun setFingerprintEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_FINGERPRINT_ENABLED, enabled)
            .apply()
    }

    /**
     * Turns off App Lock and removes the credential verifier while KEEPING the Vault DEK
     * wrapped safely (encrypted data stays intact).
     */
    fun removeAppLockCredential(context: Context) {
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, false)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_ITERS)
            .putInt(KEY_FAIL_COUNT, 0)
            .putInt(KEY_LOCKOUT_TIER, 0)
            .putLong(KEY_LOCKOUT_ELAPSED, 0L)
            .apply()
    }
}

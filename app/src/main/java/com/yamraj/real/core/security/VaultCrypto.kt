package com.yamraj.real.core.security

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import kotlin.math.ln

data class EncryptedPayload(
    val ciphertextB64: String,
    val ivB64: String
)

sealed class CryptoResult<out T> {
    data class Ok<T>(val value: T) : CryptoResult<T>()
    data class Error(val message: String, val keyInvalidated: Boolean = false) : CryptoResult<Nothing>()
}

enum class BiometricStatus(val label: String, val canPrompt: Boolean) {
    AVAILABLE("Biometric / Device Lock ready", true),
    DEVICE_CREDENTIAL_ONLY("Device PIN / Pattern ready", true),
    API_LEGACY("Use in-app Vault PIN (Android 8)", false),
    NOT_SET_UP("No screen lock configured", false)
}

object PasswordGenerator {
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+?"
    private val rng = SecureRandom()

    fun generate(
        length: Int = 18,
        includeUpper: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true
    ): String {
        val safeLen = length.coerceIn(8, 32)
        val pool = buildString {
            append(LOWER)
            if (includeUpper) append(UPPER)
            if (includeDigits) append(DIGITS)
            if (includeSymbols) append(SYMBOLS)
        }
        val chars = CharArray(safeLen)
        for (i in 0 until safeLen) {
            chars[i] = pool[rng.nextInt(pool.length)]
        }
        return String(chars)
    }

    fun entropyBits(
        length: Int,
        includeUpper: Boolean,
        includeDigits: Boolean,
        includeSymbols: Boolean
    ): Int {
        var alphabet = LOWER.length
        if (includeUpper) alphabet += UPPER.length
        if (includeDigits) alphabet += DIGITS.length
        if (includeSymbols) alphabet += SYMBOLS.length
        return (length * (ln(alphabet.toDouble()) / ln(2.0))).toInt()
    }
}

object VaultCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "yamraj_real_vault_aes256_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private const val PREFS_PIN = "yamraj_vault_security_prefs"
    private const val KEY_PIN_HASH = "pin_hash_b64"
    private const val KEY_PIN_SALT = "pin_salt_b64"
    private const val KEY_FAIL_COUNT = "pin_fail_count"
    private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val MAX_ATTEMPTS = 5
    private const val LOCKOUT_MS = 30_000L

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    fun resetKeyStoreKey() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS)
        }
    }

    fun encrypt(plaintext: String): CryptoResult<EncryptedPayload> {
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            CryptoResult.Ok(
                EncryptedPayload(
                    ciphertextB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
                    ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                )
            )
        } catch (e: KeyPermanentlyInvalidatedException) {
            CryptoResult.Error("Security key invalidated after lock change", keyInvalidated = true)
        } catch (e: UnrecoverableKeyException) {
            CryptoResult.Error("KeyStore key cannot be recovered", keyInvalidated = true)
        } catch (e: Exception) {
            CryptoResult.Error("Encryption failed: ${e.localizedMessage ?: "error"}")
        }
    }

    fun decrypt(ciphertextB64: String, ivB64: String): CryptoResult<String> {
        return try {
            val key = getOrCreateKey()
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipherBytes = Base64.decode(ciphertextB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, key, spec)
            val plainBytes = cipher.doFinal(cipherBytes)
            CryptoResult.Ok(String(plainBytes, Charsets.UTF_8))
        } catch (e: AEADBadTagException) {
            CryptoResult.Error("Integrity check failed (tampered or wrong key)", keyInvalidated = true)
        } catch (e: KeyPermanentlyInvalidatedException) {
            CryptoResult.Error("Security key invalidated after lock change", keyInvalidated = true)
        } catch (e: UnrecoverableKeyException) {
            CryptoResult.Error("KeyStore key unavailable", keyInvalidated = true)
        } catch (e: Exception) {
            CryptoResult.Error("Decryption failed: ${e.localizedMessage ?: "error"}")
        }
    }

    fun hasVaultPin(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank()
    }

    fun setVaultPin(context: Context, pin: String): Boolean {
        if (pin.length !in 4..8 || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(pin.toCharArray(), salt)
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .putInt(KEY_FAIL_COUNT, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        return true
    }

    fun remainingLockoutSeconds(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    fun verifyVaultPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
        if (remainingLockoutSeconds(context) > 0) return false
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val candidate = pbkdf2(pin.toCharArray(), salt)
        val matched = MessageDigest.isEqual(expected, candidate)
        if (matched) {
            prefs.edit().putInt(KEY_FAIL_COUNT, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).apply()
        } else {
            val fails = prefs.getInt(KEY_FAIL_COUNT, 0) + 1
            val editor = prefs.edit().putInt(KEY_FAIL_COUNT, fails)
            if (fails >= MAX_ATTEMPTS) {
                editor.putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + LOCKOUT_MS)
                editor.putInt(KEY_FAIL_COUNT, 0)
            }
            editor.apply()
        }
        return matched
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun checkBiometricStatus(context: Context): BiometricStatus {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceSecure = km?.isDeviceSecure == true

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return BiometricStatus.API_LEGACY
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            if (bm != null) {
                val res = bm.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                return when (res) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
                    else -> if (isDeviceSecure) BiometricStatus.DEVICE_CREDENTIAL_ONLY else BiometricStatus.NOT_SET_UP
                }
            }
        }

        return if (isDeviceSecure) BiometricStatus.DEVICE_CREDENTIAL_ONLY else BiometricStatus.NOT_SET_UP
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onFallbackPin()
            return null
        }

        return runCatching {
            val cancelSignal = CancellationSignal()
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                }
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                    builder.setDeviceCredentialAllowed(true)
                }
                else -> {
                    builder.setNegativeButton(
                        "Use Vault PIN",
                        context.mainExecutor
                    ) { _, _ -> onFallbackPin() }
                }
            }

            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT
                    ) {
                        onFallbackPin()
                    } else if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString() ?: "Authentication error ($errorCode)")
                    }
                }

                override fun onAuthenticationFailed() = Unit
            }

            builder.build().authenticate(cancelSignal, context.mainExecutor, callback)
            cancelSignal
        }.getOrElse {
            onError(it.localizedMessage ?: "Biometric prompt unavailable")
            null
        }
    }
}

package com.yamraj.real.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/**
 * Hardware-backed fast PIN gate verifier using Android Keystore HMAC-SHA256.
 * Keeps VaultCrypto's PBKDF2 + AES-256-GCM intact for vault/key data while
 * eliminating the ~2-3s main-thread freeze on app-lock PIN unlock.
 */
object FastPinVerifier {
    private const val KEY_ALIAS = "yamraj_fast_pin_hmac_v1"
    private const val PREFS_NAME = "yamraj_fast_pin_prefs"
    private const val KEY_TAG = "pin_hmac_tag"
    private const val KEY_FAILS = "pin_fail_count"
    private const val KEY_LOCK_UNTIL = "pin_lock_until_ms"
    private const val MAX_FREE_ATTEMPTS = 5

    sealed interface Result {
        data object Success : Result
        data object WrongPin : Result
        data class LockedOut(val remainingSeconds: Int) : Result
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateHmacKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        ).build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun computeTag(pin: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(getOrCreateHmacKey())
        return mac.doFinal(pin.toByteArray(Charsets.UTF_8))
    }

    fun hasCachedTag(context: Context): Boolean =
        !prefs(context).getString(KEY_TAG, null).isNullOrBlank()

    fun remainingLockoutSeconds(context: Context): Int {
        val until = prefs(context).getLong(KEY_LOCK_UNTIL, 0L)
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    suspend fun cacheVerifiedPin(context: Context, pin: String) = withContext(Dispatchers.Default) {
        runCatching {
            val tag = Base64.encodeToString(computeTag(pin), Base64.NO_WRAP)
            prefs(context).edit()
                .putString(KEY_TAG, tag)
                .putInt(KEY_FAILS, 0)
                .putLong(KEY_LOCK_UNTIL, 0L)
                .apply()
        }
    }

    suspend fun verifyAsync(
        context: Context,
        pin: String,
        slowFallbackVerify: suspend (String) -> Boolean
    ): Result = withContext(Dispatchers.Default) {
        val waitSec = remainingLockoutSeconds(context)
        if (waitSec > 0) return@withContext Result.LockedOut(waitSec)

        val storedB64 = prefs(context).getString(KEY_TAG, null)
        val ok = if (!storedB64.isNullOrBlank()) {
            runCatching {
                val expected = Base64.decode(storedB64, Base64.NO_WRAP)
                val actual = computeTag(pin)
                MessageDigest.isEqual(expected, actual)
            }.getOrElse {
                slowFallbackVerify(pin)
            }
        } else {
            slowFallbackVerify(pin)
        }

        if (ok) {
            if (storedB64.isNullOrBlank()) {
                runCatching {
                    val tag = Base64.encodeToString(computeTag(pin), Base64.NO_WRAP)
                    prefs(context).edit().putString(KEY_TAG, tag).apply()
                }
            }
            prefs(context).edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCK_UNTIL, 0L).apply()
            Result.Success
        } else {
            val fails = prefs(context).getInt(KEY_FAILS, 0) + 1
            val lockMs = if (fails >= MAX_FREE_ATTEMPTS) {
                val step = (fails - MAX_FREE_ATTEMPTS).coerceAtMost(4)
                (15_000L shl step).coerceAtMost(300_000L)
            } else 0L
            prefs(context).edit()
                .putInt(KEY_FAILS, fails)
                .putLong(KEY_LOCK_UNTIL, if (lockMs > 0L) System.currentTimeMillis() + lockMs else 0L)
                .apply()
            if (lockMs > 0L) Result.LockedOut((lockMs / 1000L).toInt()) else Result.WrongPin
        }
    }

    /** Call when PIN changes or App Lock is turned off. */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS)
        }
    }
}

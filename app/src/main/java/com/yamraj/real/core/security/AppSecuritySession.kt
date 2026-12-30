package com.yamraj.real.core.security

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global session & Auto-Lock manager for the entire app.
 * One timer + sessionEpoch drives both App Lock and every YamrajProtectedGate
 * in real time.
 */
object AppSecuritySession {
    private const val PREFS = "yamraj_security_session"
    private const val KEY_AUTO_LOCK_SECONDS = "auto_lock_seconds"

    private val _autoLockSeconds = MutableStateFlow(0L)
    val autoLockSeconds: StateFlow<Long> = _autoLockSeconds.asStateFlow()

    private val _sessionEpoch = MutableStateFlow(0)
    val sessionEpoch: StateFlow<Int> = _sessionEpoch.asStateFlow()

    private val unlockedTargets = mutableSetOf<String>()
    private var appUnlocked: Boolean = false
    private var lastBackgroundElapsedMs: Long = 0L

    /** false = only the background timeout re-locks inner targets. */
    var relockOnExit: Boolean = true

    private val visibleTargets = mutableMapOf<String, Int>()
    private val exitedAtMs = mutableMapOf<String, Long>()
    private var pickerDeadlineMs: Long = 0L

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val savedSec = prefs.getLong(KEY_AUTO_LOCK_SECONDS, -1L)
        if (savedSec >= 0L) {
            _autoLockSeconds.value = savedSec
        } else {
            val legacyMs = VaultCrypto.getAppLockTimeoutMs(context)
            _autoLockSeconds.value = (legacyMs / 1000L).coerceAtLeast(0L)
        }
    }

    fun setAutoLockSeconds(context: Context, seconds: Long) {
        val safe = seconds.coerceAtLeast(0L)
        _autoLockSeconds.value = safe
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_AUTO_LOCK_SECONDS, safe)
            .apply()
        VaultCrypto.setAppLockTimeoutMs(context, safe * 1000L)
    }

    fun normalize(targetId: String): String =
        targetId.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    fun isTargetUnlocked(targetId: String): Boolean {
        val key = normalize(targetId)
        val leftAt = exitedAtMs[key]
        if (relockOnExit && leftAt != null &&
            SystemClock.elapsedRealtime() - leftAt >= _autoLockSeconds.value * 1000L
        ) {
            unlockedTargets.remove(key)
            exitedAtMs.remove(key)
        }
        return unlockedTargets.contains(key)
    }

    fun onTargetEntered(targetId: String) {
        val key = normalize(targetId)
        visibleTargets[key] = (visibleTargets[key] ?: 0) + 1
        exitedAtMs.remove(key)
    }

    fun onTargetExited(targetId: String) {
        val key = normalize(targetId)
        val remaining = (visibleTargets[key] ?: 1) - 1
        if (remaining > 0) {
            visibleTargets[key] = remaining
        } else {
            visibleTargets.remove(key)
            exitedAtMs[key] = SystemClock.elapsedRealtime()
        }
    }

    /** Call before launching a system picker so its return trip does not lock. */
    fun expectExternalResult() {
        pickerDeadlineMs = SystemClock.elapsedRealtime() + 120_000L
    }

    fun markTargetUnlocked(targetId: String) {
        unlockedTargets.add(normalize(targetId))
    }

    fun isAppUnlocked(): Boolean = appUnlocked

    fun markAppUnlocked() {
        appUnlocked = true
    }

    fun onExternalResultDelivered() {
        pickerDeadlineMs = 0L
    }

    fun lockAll() {
        appUnlocked = false
        unlockedTargets.clear()
        exitedAtMs.clear()
        _sessionEpoch.value = _sessionEpoch.value + 1
    }

    fun onAppBackgrounded() {
        lastBackgroundElapsedMs = SystemClock.elapsedRealtime()
    }

    fun onAppForegrounded(): Boolean {
        val timerMs = _autoLockSeconds.value * 1000L
        if (lastBackgroundElapsedMs == 0L) return false
        val awayMs = SystemClock.elapsedRealtime() - lastBackgroundElapsedMs
        lastBackgroundElapsedMs = 0L
        val pickerReturn = SystemClock.elapsedRealtime() < pickerDeadlineMs
        pickerDeadlineMs = 0L
        if (pickerReturn) return false
        return if (timerMs == 0L || awayMs >= timerMs) {
            lockAll()
            true
        } else {
            false
        }
    }
}

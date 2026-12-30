package com.yamraj.real.core.security

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global session & Auto-Lock manager for the entire app.
 * One timer covers both App Lock and every protected target
 * (Settings, Labs, Battery, Jarvis Room, or any future target).
 */
object AppSecuritySession {
    private const val PREFS = "yamraj_security_session"
    private const val KEY_AUTO_LOCK_SECONDS = "auto_lock_seconds"

    private val _autoLockSeconds = MutableStateFlow(0L)
    val autoLockSeconds: StateFlow<Long> = _autoLockSeconds.asStateFlow()

    private val unlockedTargets = mutableSetOf<String>()
    private var appUnlocked: Boolean = false
    private var lastBackgroundElapsedMs: Long = 0L

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _autoLockSeconds.value = prefs.getLong(KEY_AUTO_LOCK_SECONDS, 0L)
    }

    fun setAutoLockSeconds(context: Context, seconds: Long) {
        val safe = seconds.coerceAtLeast(0L)
        _autoLockSeconds.value = safe
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_AUTO_LOCK_SECONDS, safe)
            .apply()
    }

    fun normalize(targetId: String): String = targetId.trim().lowercase().replace(" ", "_")

    fun isTargetUnlocked(targetId: String): Boolean {
        return unlockedTargets.contains(normalize(targetId))
    }

    fun markTargetUnlocked(targetId: String) {
        unlockedTargets.add(normalize(targetId))
    }

    fun isAppUnlocked(): Boolean = appUnlocked

    fun markAppUnlocked() {
        appUnlocked = true
    }

    fun lockAll() {
        appUnlocked = false
        unlockedTargets.clear()
    }

    fun onAppBackgrounded() {
        lastBackgroundElapsedMs = SystemClock.elapsedRealtime()
    }

    /**
     * Call on ON_RESUME / ON_START in MainActivity.
     * Returns true if expired sessions were locked.
     */
    fun onAppForegrounded(): Boolean {
        val timerMs = _autoLockSeconds.value * 1000L
        if (lastBackgroundElapsedMs == 0L) return false
        val awayMs = SystemClock.elapsedRealtime() - lastBackgroundElapsedMs
        return if (timerMs == 0L || awayMs >= timerMs) {
            lockAll()
            true
        } else {
            false
        }
    }
}

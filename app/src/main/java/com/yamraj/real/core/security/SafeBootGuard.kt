package com.yamraj.real.core.security

import android.content.Context
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SafeBootState(
    val safeModeTriggered: Boolean,
    val crashCount: Int,
    val lastCrashTrace: String,
    val lastCrashTime: String
)

/**
 * Crash-loop recovery guard (P0-03 Fixed):
 * - UncaughtExceptionHandler increments crashCount by +1 and clears boot_in_flight so install()
 *   never double-counts the same crash.
 * - markCleanExit() clears boot_in_flight on onStop()/onDestroy() so rapid swipe-kills under 3.5s
 *   never trigger a false Safe Mode.
 */
object SafeBootGuard {
    private const val PREFS_NAME = "yamraj_safe_boot_v1"
    private const val KEY_CRASH_COUNT = "consecutive_crashes"
    private const val KEY_BOOT_IN_FLIGHT = "boot_in_flight"
    private const val KEY_LAST_TRACE = "last_trace"
    private const val KEY_LAST_TIME = "last_time"
    private const val TRIGGER_THRESHOLD = 2

    @Volatile
    private var installed = false

    fun install(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Only counts as an unrecorded hard crash (e.g., native crash/SIGSEGV) if the previous launch
        // never exited cleanly AND never triggered our Java uncaught exception handler.
        if (prefs.getBoolean(KEY_BOOT_IN_FLIGHT, false)) {
            val prev = prefs.getInt(KEY_CRASH_COUNT, 0)
            prefs.edit().putInt(KEY_CRASH_COUNT, prev + 1).commit()
        }
        prefs.edit().putBoolean(KEY_BOOT_IN_FLIGHT, true).commit()

        if (installed) return
        installed = true
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val trace = "API ${Build.VERSION.SDK_INT} • ${Build.MODEL}\n" +
                    sw.toString().take(3000)
                val ts = SimpleDateFormat("dd MMM yyyy • HH:mm:ss", Locale.US).format(Date())
                val cur = prefs.getInt(KEY_CRASH_COUNT, 0)
                prefs.edit()
                    .putInt(KEY_CRASH_COUNT, cur + 1)
                    // CRITICAL FIX: clear boot_in_flight so next install() does NOT double-count!
                    .putBoolean(KEY_BOOT_IN_FLIGHT, false)
                    .putString(KEY_LAST_TRACE, trace)
                    .putString(KEY_LAST_TIME, ts)
                    .commit()
            }
            prevHandler?.uncaughtException(thread, throwable)
        }
    }

    fun armBootWatch(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_BOOT_IN_FLIGHT, true)
            .putInt(KEY_CRASH_COUNT, 0)
            .commit()
    }

    fun markCleanExit(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_BOOT_IN_FLIGHT, false).commit()
    }

    fun readState(context: Context): SafeBootState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_CRASH_COUNT, 0)
        return SafeBootState(
            safeModeTriggered = count >= TRIGGER_THRESHOLD,
            crashCount = count,
            lastCrashTrace = prefs.getString(KEY_LAST_TRACE, "") ?: "",
            lastCrashTime = prefs.getString(KEY_LAST_TIME, "") ?: ""
        )
    }

    fun markHealthy(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_BOOT_IN_FLIGHT, false)
            .putInt(KEY_CRASH_COUNT, 0)
            .commit()
    }

    fun clearCrashLog(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_TRACE, "")
            .putString(KEY_LAST_TIME, "")
            .putInt(KEY_CRASH_COUNT, 0)
            .putBoolean(KEY_BOOT_IN_FLIGHT, false)
            .commit()
    }
}

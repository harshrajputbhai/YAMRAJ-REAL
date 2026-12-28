package com.yamraj.real.core.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

data class ShizukuStatus(
    val installed: Boolean,
    val versionName: String,
    val bridgeEnabled: Boolean,
    val summary: String
)

/**
 * Clean non-root integration slot.
 * Detects Shizuku without linking any unverified third-party runtime dependency.
 * Keeps Knox, OTA updates and UPI/banking apps unaffected.
 */
object ShizukuBridge {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun checkStatus(context: Context): ShizukuStatus {
        val pm = context.packageManager
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(SHIZUKU_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
        }.getOrNull()

        return if (info == null) {
            ShizukuStatus(
                installed = false,
                versionName = "-",
                bridgeEnabled = false,
                summary = "Not installed • Optional add-on slot ready"
            )
        } else {
            val ver = info.versionName ?: "Installed"
            ShizukuStatus(
                installed = true,
                versionName = ver,
                bridgeEnabled = false,
                summary = "Shizuku v$ver detected • Bridge inactive (SDK slot ready)"
            )
        }
    }
}

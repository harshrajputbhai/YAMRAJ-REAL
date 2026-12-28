package com.yamraj.real.core.hardware

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.lifecycle.LifecycleOwner
import java.util.Locale

data class TorchState(
    val hasFlash: Boolean = false,
    val cameraId: String? = null,
    val isOn: Boolean = false,
    val maxStrengthLevel: Int = 1,
    val currentLevel: Int = 1,
    val error: String? = null
) {
    val supportsStrengthSlider: Boolean get() = maxStrengthLevel > 1
}

class TorchController(context: Context) {
    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val flashCameraId: String? by lazy {
        val cm = cameraManager ?: return@lazy null
        runCatching {
            val ids = cm.cameraIdList
            ids.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    val maxStrengthLevel: Int by lazy {
        val cm = cameraManager ?: return@lazy 1
        val id = flashCameraId ?: return@lazy 1
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            }.getOrDefault(1).coerceAtLeast(1)
        } else 1
    }

    val defaultStrengthLevel: Int by lazy {
        val cm = cameraManager ?: return@lazy 1
        val id = flashCameraId ?: return@lazy 1
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: maxStrengthLevel
            }.getOrDefault(maxStrengthLevel).coerceIn(1, maxStrengthLevel)
        } else 1
    }

    fun initialState(): TorchState = TorchState(
        hasFlash = flashCameraId != null,
        cameraId = flashCameraId,
        isOn = false,
        maxStrengthLevel = maxStrengthLevel,
        currentLevel = defaultStrengthLevel
    )

    fun setTorch(enabled: Boolean, level: Int = defaultStrengthLevel): Result<TorchState> {
        val cm = cameraManager ?: return Result.failure(IllegalStateException("Camera service unavailable"))
        val id = flashCameraId ?: return Result.failure(IllegalStateException("No flashlight hardware found"))
        val safeLevel = level.coerceIn(1, maxStrengthLevel)
        return runCatching {
            if (!enabled) {
                cm.setTorchMode(id, false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrengthLevel > 1) {
                cm.turnOnTorchWithStrengthLevel(id, safeLevel)
            } else {
                cm.setTorchMode(id, true)
            }
            TorchState(
                hasFlash = true,
                cameraId = id,
                isOn = enabled,
                maxStrengthLevel = maxStrengthLevel,
                currentLevel = safeLevel,
                error = null
            )
        }
    }

    fun registerCallback(onChanged: (Boolean) -> Unit): CameraManager.TorchCallback? {
        val cm = cameraManager ?: return null
        val targetId = flashCameraId ?: return null
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == targetId) onChanged(enabled)
            }
        }
        runCatching { cm.registerTorchCallback(cb, null) }
        return cb
    }

    fun unregisterCallback(cb: CameraManager.TorchCallback?) {
        if (cb != null) runCatching { cameraManager?.unregisterTorchCallback(cb) }
    }
}

data class BatterySnapshot(
    val percent: Int = 0,
    val isCharging: Boolean = false,
    val pluggedLabel: String = "Battery",
    val statusLabel: String = "Unknown",
    val healthLabel: String = "Good",
    val tempCelsius: Float = 0f,
    val voltageMv: Int = 0,
    val technology: String = "-",
    val currentNowMa: Int? = null
)

object BatteryTelemetry {
    fun readSnapshot(context: Context, intent: Intent? = null): BatterySnapshot {
        val i = intent ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (i == null) return BatterySnapshot()
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val pluggedLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Wall Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Power"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Pad"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                plugged == BatteryManager.BATTERY_PLUGGED_DOCK
            ) "Dock Power" else "On Battery"
        }
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }
        val healthLabel = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val volt = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val tech = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (currentUa != null && currentUa != Int.MIN_VALUE && currentUa != 0) {
            currentUa / 1000
        } else null

        return BatterySnapshot(
            percent = pct,
            isCharging = isCharging,
            pluggedLabel = pluggedLabel,
            statusLabel = statusLabel,
            healthLabel = healthLabel,
            tempCelsius = temp,
            voltageMv = volt,
            technology = tech,
            currentNowMa = currentMa
        )
    }

    fun registerReceiver(context: Context, onUpdate: (BatterySnapshot) -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                onUpdate(readSnapshot(ctx, intent))
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        }
        return receiver
    }
}

data class NetworkSnapshot(
    val isConnected: Boolean = false,
    val hasValidatedInternet: Boolean = false,
    val transportLabel: String = "Offline",
    val isVpnActive: Boolean = false,
    val isMetered: Boolean = false,
    val downKbps: Int = 0,
    val upKbps: Int = 0
)

object NetworkMonitor {
    fun readSnapshot(context: Context): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkSnapshot()
        val active = cm.activeNetwork ?: return NetworkSnapshot()
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkSnapshot()
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile 5G/LTE"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            vpn -> "VPN Tunnel"
            else -> "Connected"
        }
        return NetworkSnapshot(
            isConnected = hasInternet,
            hasValidatedInternet = validated,
            transportLabel = transport,
            isVpnActive = vpn,
            isMetered = metered,
            downKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            upKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)
        )
    }

    fun registerCallback(context: Context, onChanged: (NetworkSnapshot) -> Unit): ConnectivityManager.NetworkCallback? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = onChanged(readSnapshot(context))
            override fun onLost(network: Network) = onChanged(readSnapshot(context))
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                onChanged(readSnapshot(context))
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(cb) }
        return cb
    }

    fun unregisterCallback(context: Context, cb: ConnectivityManager.NetworkCallback?) {
        if (cb == null) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching { cm?.unregisterNetworkCallback(cb) }
    }
}

object GyroTiltMonitor {
    fun register(context: Context, onTilt: (pitchNorm: Float, rollNorm: Float) -> Unit): SensorEventListener? {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return null
        var smoothX = 0f
        var smoothY = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nx = (event.values[0] / 9.8f).coerceIn(-1f, 1f)
                val ny = ((event.values[1] - 4.8f) / 9.8f).coerceIn(-1f, 1f)
                smoothX += (nx - smoothX) * 0.14f
                smoothY += (ny - smoothY) * 0.14f
                onTilt(smoothY, -smoothX)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching { sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }
        return listener
    }

    fun unregister(context: Context, listener: SensorEventListener?) {
        if (listener == null) return
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        runCatching { sm?.unregisterListener(listener) }
    }
}

data class DeviceSpecSnapshot(
    val manufacturerModel: String,
    val androidVersion: String,
    val securityPatch: String,
    val hardwareBoard: String,
    val resolutionDpi: String,
    val refreshRateLabel: String,
    val supportedRates: String,
    val ramSummary: String,
    val storageSummary: String
)

object DeviceInspector {
    @Suppress("DEPRECATION")
    fun readSpecs(context: Context): DeviceSpecSnapshot {
        val model = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.US) }} ${Build.MODEL}"
        val androidVer = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        val patch = Build.VERSION.SECURITY_PATCH.ifBlank { "Unknown" }
        val hw = "${Build.HARDWARE} • ${Build.DEVICE}"

        val dm = context.resources.displayMetrics
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull() ?: wm?.defaultDisplay
        } else {
            wm?.defaultDisplay
        }
        val realMetrics = DisplayMetrics()
        if (display != null) runCatching { display.getRealMetrics(realMetrics) }
        val w = if (realMetrics.widthPixels > 0) realMetrics.widthPixels else dm.widthPixels
        val h = if (realMetrics.heightPixels > 0) realMetrics.heightPixels else dm.heightPixels
        val resDpi = "${w}×${h} • ${dm.densityDpi} dpi"

        val currentHz = display?.refreshRate ?: 60f
        val modes = display?.supportedModes
            ?.map { it.refreshRate.toInt() }
            ?.distinct()
            ?.sorted()
            ?.joinToString(" / ") { "${it}Hz" }
            ?: "${currentHz.toInt()}Hz"

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val ramFreeGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val ramTotalGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val ramStr = String.format(Locale.US, "%.1f GB free / %.1f GB", ramFreeGb, ramTotalGb)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
        val storageStr = String.format(Locale.US, "%.1f GB free / %.0f GB", freeGb, totalGb)

        return DeviceSpecSnapshot(
            manufacturerModel = model,
            androidVersion = androidVer,
            securityPatch = patch,
            hardwareBoard = hw,
            resolutionDpi = resDpi,
            refreshRateLabel = String.format(Locale.US, "%.0f Hz", currentHz),
            supportedRates = modes,
            ramSummary = ramStr,
            storageSummary = storageStr
        )
    }

    fun openConnectivityPanel(context: Context, kind: String) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (kind) {
                "wifi" -> Intent(Settings.Panel.ACTION_WIFI)
                "volume" -> Intent(Settings.Panel.ACTION_VOLUME)
                else -> Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            }
        } else {
            when (kind) {
                "wifi" -> Intent(Settings.ACTION_WIFI_SETTINGS)
                "volume" -> Intent(Settings.ACTION_SOUND_SETTINGS)
                else -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            }
        }
        launchSafe(context, intent)
    }

    fun openSystemSettings(context: Context, action: String) {
        val intent = if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
            Intent(action).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            Intent(action)
        }
        launchSafe(context, intent)
    }

    private fun launchSafe(context: Context, intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}

tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

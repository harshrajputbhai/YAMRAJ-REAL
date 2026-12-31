package com.yamraj.real.ui.screens
import android.content.Intent
import org.json.JSONObject
import org.json.JSONArray
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.horizontalScroll

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LiquidGlassEngine
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.hardware.BatterySnapshot
import com.yamraj.real.core.hardware.DeviceInspector
import com.yamraj.real.core.hardware.DeviceSpecSnapshot
import com.yamraj.real.core.hardware.NetworkSnapshot
import com.yamraj.real.core.hardware.TorchState
import com.yamraj.real.core.hardware.findActivity
import com.yamraj.real.core.security.SafeBootGuard
import com.yamraj.real.core.system.ShizukuBridge
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajStatPill
import com.yamraj.real.ui.components.YamrajTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TorchScreen(torch: TorchState, onToggle: () -> Unit, onSetLevel: (Int) -> Unit, onBack: () -> Unit, backLabel: String = "Settings") {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val mono = LocalYamrajMonoFamily.current
    val activeColor = Color(config.warningColor)
    val onActiveColor = Color(ColorMath.bestOnColor(config.warningColor))
    val orbColor by animateColorAsState(if (torch.isOn) activeColor else Color(config.surfaceElevated), tween(240), label = "torch_orb")
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp
    var softScreenMode by remember { mutableStateOf(false) }

    // Soft Light BackHandler + max brightness + KEEP_SCREEN_ON lifecycle!
    BackHandler(enabled = softScreenMode) { softScreenMode = false }
    DisposableEffect(softScreenMode) {
        val window = context.findActivity()?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (softScreenMode && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.attributes = window.attributes.apply { screenBrightness = 1.0f }
        }
        onDispose {
            if (softScreenMode && window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window.attributes = window.attributes.apply { screenBrightness = prevBrightness }
            }
        }
    }

    if (softScreenMode) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFFF8EC)).clickable { softScreenMode = false }, contentAlignment = Alignment.Center) {
            Text("Max brightness Soft Light • Tap or Back to close", style = MaterialTheme.typography.titleSmall, color = Color(0xFF1F2937))
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = dockClearance)
    ) {
        YamrajTopBar("Torch", "", onBack, backLabel = backLabel)
        Spacer(Modifier.height(22.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(190.dp).clip(CircleShape).background(Brush.radialGradient(if (torch.isOn) listOf(activeColor.copy(alpha = 0.42f), Color.Transparent) else listOf(Color(config.borderColor).copy(alpha = 0.25f), Color.Transparent)), CircleShape), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.size(134.dp).clip(CircleShape).background(orbColor, CircleShape).border(BorderStroke(2.dp, if (torch.isOn) Color.White.copy(alpha = 0.7f) else Color(config.borderColor)), CircleShape).clickable(enabled = torch.hasFlash) { ctrl.haptic(HapticKind.HEAVY_CLICK); ctrl.sound(SoundEvent.CLICK); onToggle() }, contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(YamrajIcons.Torch, "Toggle Torch", tint = if (torch.isOn) onActiveColor else Color(config.textPrimary), modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(if (torch.isOn) "ON" else "OFF", style = FontManager.tabular(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), mono), color = if (torch.isOn) onActiveColor else Color(config.textSecondary))
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!torch.error.isNullOrBlank()) YamrajSectionCard { Text(torch.error, style = MaterialTheme.typography.bodySmall, color = Color(config.warningColor)) }
            YamrajSectionCard {
                Text("Flash Strength", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                if (torch.supportsStrengthSlider) {
                    Text("Android 13+ hardware strength levels (1–${torch.maxStrengthLevel})", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                    Spacer(Modifier.height(10.dp))
                    YamrajSlider(
                        value = torch.currentLevel.toFloat(),
                        onValueChange = { raw ->
                            val lvl = raw.roundToInt().coerceIn(1, torch.maxStrengthLevel)
                            // Avoid spamming Camera2 HAL when integer level hasn't changed!
                            if (lvl != torch.currentLevel) onSetLevel(lvl)
                        },
                        valueRange = 1f..torch.maxStrengthLevel.toFloat(),
                        steps = (torch.maxStrengthLevel - 1).coerceAtLeast(1),
                        label = "Beam Level",
                        valueLabel = "${torch.currentLevel} / ${torch.maxStrengthLevel}",
                        accentColor = activeColor
                    )
                } else {
                    Text("This device supports on/off flashlight only.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                }
            }
            YamrajSectionCard {
                Text("Screen Soft Light", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Warm full-screen lamp at max brightness with screen kept awake.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(12.dp))
                YamrajPrimaryButton("Open Soft Light", { softScreenMode = true }, outlined = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun BatteryScreen(battery: BatterySnapshot, onBack: () -> Unit, backLabel: String = "Settings") {
    val config = LocalYamrajConfig.current
    val mono = LocalYamrajMonoFamily.current
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp
    val ringColor = when {
        battery.percent <= 20 && !battery.isCharging -> Color(config.dangerColor)
        battery.isCharging -> Color(config.successColor)
        else -> Color(config.accentColor)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = dockClearance)
    ) {
        YamrajTopBar("Battery", "", onBack, backLabel = backLabel)
        Spacer(Modifier.height(14.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(176.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    drawArc(Color(config.surfaceElevated), 0f, 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(ringColor, -90f, (battery.percent.coerceIn(0, 100) / 100f) * 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${battery.percent}%", style = FontManager.tabular(MaterialTheme.typography.displayLarge, mono), color = Color(config.textPrimary))
                    Text(battery.statusLabel, style = MaterialTheme.typography.labelMedium, color = ringColor)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajStatPill("Temperature", String.format(Locale.US, "%.1f °C", battery.tempCelsius), accent = if (battery.tempCelsius >= 41f) Color(config.dangerColor) else Color(config.accentColor), modifier = Modifier.weight(1f))
                YamrajStatPill("Voltage", "${battery.voltageMv} mV", accent = Color(config.accentSecondary), modifier = Modifier.weight(1f))
            }
            YamrajSectionCard {
                SpecRow("Power Source", battery.pluggedLabel); SpecDivider()
                SpecRow("Health", battery.healthLabel); SpecDivider()
                SpecRow("Technology", battery.technology)
                if (battery.currentDisplay != null) { SpecDivider(); SpecRow("Current Flow", battery.currentDisplay) }
            }
        }
    }
}

@Composable
fun NetworkScreen(network: NetworkSnapshot, onBack: () -> Unit, backLabel: String = "Settings") {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp
    val statusColor = if (network.hasValidatedInternet) Color(config.successColor) else Color(config.warningColor)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = dockClearance)
    ) {
        YamrajTopBar("Network", "", onBack, backLabel = backLabel)
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YamrajSectionCard(accentHighlight = network.hasValidatedInternet) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(statusColor.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) { Icon(YamrajIcons.Network, null, tint = statusColor, modifier = Modifier.size(24.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(network.transportLabel, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                        Text(if (network.hasValidatedInternet) "Internet validated" else "No validated internet", style = MaterialTheme.typography.bodySmall, color = statusColor)
                    }
                }
                Spacer(Modifier.height(14.dp))
                SpecRow("Badge Label", network.shortLabel); SpecDivider()
                SpecRow("VPN Active", if (network.isVpnActive) "Yes" else "No"); SpecDivider()
                SpecRow("Metered", if (network.isMetered) "Yes" else "No (Unmetered)"); SpecDivider()
                SpecRow("Est. Downlink", "${network.downKbps / 1000} Mbps"); SpecDivider()
                SpecRow("Est. Uplink", "${network.upKbps / 1000} Mbps")
            }
            YamrajSectionCard {
                Text("Floating System Panels", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Launched from Activity context so native floating panels overlay smoothly.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(12.dp))
                YamrajPrimaryButton("Internet Connectivity Sheet", {
                    if (!DeviceInspector.openConnectivityPanel(context, "internet")) ctrl.notifyToast("Panel unavailable on this ROM")
                }, icon = YamrajIcons.Network, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton("Wi-Fi Panel", {
                        if (!DeviceInspector.openConnectivityPanel(context, "wifi")) ctrl.notifyToast("Wi-Fi panel unavailable")
                    }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton("Volume Panel", {
                        if (!DeviceInspector.openConnectivityPanel(context, "volume")) ctrl.notifyToast("Volume panel unavailable")
                    }, outlined = true, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun ToolsScreen(onBack: () -> Unit, backLabel: String = "Settings") {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val dockClearance = (config.layout.dockBottomOffsetDp + 108f).dp

    var refreshKey by remember { mutableIntStateOf(0) }
    var specs by remember { mutableStateOf(DeviceSpecSnapshot()) }
    var crashCount by remember { mutableIntStateOf(0) }
    val motor = remember { ctrl.hapticsEngine.describeMotor() }
    val shizuku = remember { ShizukuBridge.checkStatus(context) }

    // Async disk/StatFs/SafeBoot reads off the UI main thread!
    LaunchedEffect(refreshKey) {
        specs = withContext(Dispatchers.IO) { DeviceInspector.readSpecs(context) }
        crashCount = withContext(Dispatchers.IO) { SafeBootGuard.readState(context).crashCount }
    }

    var hexInput by remember { mutableStateOf("#22C55E") }
    val parsedColor = ColorMath.parseHex(hexInput, 0xFF22C55E.toInt())
    val r = (parsedColor ushr 16) and 0xFF; val g = (parsedColor ushr 8) and 0xFF; val b = parsedColor and 0xFF
    val ratioVsBlack = ColorMath.contrastRatio(parsedColor, 0xFF000000.toInt())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = dockClearance)
    ) {
        YamrajTopBar("Tools & Inspector", "", onBack, backLabel = backLabel, trailing = {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(config.surfaceElevated), CircleShape)
                    .border(BorderStroke(1.dp, Color(config.borderColor)), CircleShape)
                    .clickable { ctrl.haptic(HapticKind.TICK); refreshKey++; ctrl.notifyToast("Specs refreshed") },
                contentAlignment = Alignment.Center
            ) { Icon(YamrajIcons.Refresh, "Refresh Specs", tint = Color(config.accentColor), modifier = Modifier.size(18.dp)) }
        })
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YamrajSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) { com.yamraj.real.ui.components.YamrajIconBadge(YamrajIcons.Cpu, Color(config.accentColor), size = 32.dp, iconSize = 17.dp, cornerRadius = 9.dp); Spacer(Modifier.width(10.dp)); Text("Device Info", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary)) }
                Spacer(Modifier.height(10.dp))
                SpecRow("Model", specs.manufacturerModel); SpecDivider()
                SpecRow("OS", specs.androidVersion); SpecDivider()
                SpecRow("Security Patch", specs.securityPatch); SpecDivider()
                SpecRow("Hardware", specs.hardwareBoard); SpecDivider()
                SpecRow("Display", specs.resolutionDpi); SpecDivider()
                SpecRow("Refresh Rate", "${specs.refreshRateLabel} (${specs.supportedRates})"); SpecDivider()
                SpecRow("RAM", specs.ramSummary); SpecDivider()
                SpecRow("Storage", specs.storageSummary); SpecDivider()
                SpecRow("Haptics Motor", motor.summary); SpecDivider()
                SpecRow("AGSL Shaders", if (LiquidGlassEngine.supportsAgslShaders) "Supported" else "Unavailable"); SpecDivider()
                SpecRow("Safe-Boot Guard", if (crashCount == 0) "Healthy" else "$crashCount crash(es)"); SpecDivider()
                SpecRow("Shizuku", if (shizuku.installed) "v${shizuku.versionName}" else "Not installed")
            }

            var showAddShortcutDialog by remember { mutableStateOf(false) }
            var newShortcutLabel by remember { mutableStateOf("") }
            var newShortcutAction by remember { mutableStateOf("") }
            val shortcutPrefs = remember(context) {
                context.getSharedPreferences("yamraj_custom_shortcuts", Context.MODE_PRIVATE)
            }
            var customShortcuts by remember {
                mutableStateOf(
                    runCatching {
                        val arr = JSONArray(shortcutPrefs.getString("items", "[]") ?: "[]")
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            o.getString("label") to o.getString("action")
                        }
                    }.getOrDefault(emptyList())
                )
            }
            fun persistShortcuts(list: List<Pair<String, String>>) {
                val arr = JSONArray()
                list.forEach { (label, action) ->
                    arr.put(JSONObject().put("label", label).put("action", action))
                }
                shortcutPrefs.edit().putString("items", arr.toString()).apply()
                customShortcuts = list
            }

            YamrajSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Safe System Shortcuts", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                    YamrajPrimaryButton(
                        text = "+ Add",
                        onClick = {
                            newShortcutLabel = ""
                            newShortcutAction = ""
                            showAddShortcutDialog = true
                        },
                        outlined = true
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton("Display", {
                        if (!DeviceInspector.openSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS)) ctrl.notifyToast("Display settings unavailable")
                    }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton("Vibration", {
                        if (!DeviceInspector.openSystemSettings(context, Settings.ACTION_SOUND_SETTINGS)) ctrl.notifyToast("Sound settings unavailable")
                    }, outlined = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton("Developer", {
                        if (!DeviceInspector.openSystemSettings(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) ctrl.notifyToast("Enable Developer Options in Settings first")
                    }, outlined = true, modifier = Modifier.weight(1f))
                    YamrajPrimaryButton("App Info", {
                        if (!DeviceInspector.openSystemSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)) ctrl.notifyToast("App Info unavailable")
                    }, outlined = true, modifier = Modifier.weight(1f))
                }
                if (customShortcuts.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    SpecDivider()
                    Spacer(Modifier.height(8.dp))
                    customShortcuts.forEachIndexed { idx, (label, action) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            YamrajPrimaryButton(
                                text = label,
                                onClick = {
                                    if (!DeviceInspector.openSystemSettings(context, action)) {
                                        ctrl.notifyToast("Action unavailable: $label")
                                    }
                                },
                                outlined = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                persistShortcuts(customShortcuts.filterIndexed { i, _ -> i != idx })
                                ctrl.notifyToast("Removed $label")
                            }) {
                                Icon(YamrajIcons.Close, contentDescription = "Remove", tint = Color(config.textSecondary), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (showAddShortcutDialog) {
                val presets = remember(context) {
                    val pm = context.packageManager
                    listOf(
                        "Wi-Fi" to Settings.ACTION_WIFI_SETTINGS,
                        "Mobile Data" to Settings.ACTION_DATA_ROAMING_SETTINGS,
                        "Network" to Settings.ACTION_WIRELESS_SETTINGS,
                        "Bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
                        "NFC" to Settings.ACTION_NFC_SETTINGS,
                        "VPN" to Settings.ACTION_VPN_SETTINGS,
                        "Airplane Mode" to Settings.ACTION_AIRPLANE_MODE_SETTINGS,
                        "Battery" to Settings.ACTION_BATTERY_SAVER_SETTINGS,
                        "Storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
                        "Apps" to Settings.ACTION_APPLICATION_SETTINGS,
                        "Notifications" to Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS,
                        "Location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
                        "Privacy" to Settings.ACTION_PRIVACY_SETTINGS,
                        "Security" to Settings.ACTION_SECURITY_SETTINGS,
                        "Accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
                        "Date & Time" to Settings.ACTION_DATE_SETTINGS,
                        "Language" to Settings.ACTION_LOCALE_SETTINGS,
                        "Keyboard" to Settings.ACTION_INPUT_METHOD_SETTINGS,
                        "Cast" to Settings.ACTION_CAST_SETTINGS,
                        "Print" to Settings.ACTION_PRINT_SETTINGS,
                        "Default Apps" to Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
                        "Device Info" to Settings.ACTION_DEVICE_INFO_SETTINGS,
                    ).filter { (_, action) ->
                        runCatching { pm.resolveActivity(Intent(action), 0) != null }.getOrDefault(false)
                    }
                }
                AlertDialog(
                    onDismissRequest = { showAddShortcutDialog = false },
                    title = { Text("Add Custom Shortcut") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                presets.forEach { (pLabel, pAction) ->
                                    YamrajPrimaryButton(
                                        text = pLabel,
                                        onClick = {
                                            newShortcutLabel = pLabel
                                            newShortcutAction = pAction
                                        },
                                        outlined = newShortcutAction != pAction
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = newShortcutLabel,
                                onValueChange = { newShortcutLabel = it },
                                label = { Text("Shortcut Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newShortcutAction,
                                onValueChange = { newShortcutAction = it.trim() },
                                label = { Text("Settings Action (e.g. android.settings.WIFI_SETTINGS)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val lbl = newShortcutLabel.trim()
                            val act = newShortcutAction.trim()
                            if (lbl.isEmpty() || act.isEmpty()) {
                                ctrl.notifyToast("Enter name and action")
                            } else {
                                persistShortcuts(customShortcuts + (lbl to act))
                                showAddShortcutDialog = false
                                ctrl.notifyToast("Added $lbl")
                            }
                        }) {
                            Text("Save")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddShortcutDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun SpecRow(label: String, value: String) {
    val config = LocalYamrajConfig.current
    val mono = LocalYamrajMonoFamily.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), modifier = Modifier.padding(end = 12.dp))
        Text(value, style = FontManager.tabular(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), mono), color = Color(config.textPrimary))
    }
}

@Composable
private fun SpecDivider() {
    val config = LocalYamrajConfig.current
    HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.45f), thickness = 0.7.dp)
}

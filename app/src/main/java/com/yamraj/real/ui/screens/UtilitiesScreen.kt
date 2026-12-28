package com.yamraj.real.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.hardware.BatterySnapshot
import com.yamraj.real.core.hardware.DeviceInspector
import com.yamraj.real.core.hardware.NetworkSnapshot
import com.yamraj.real.core.hardware.TorchState
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajStatPill
import com.yamraj.real.ui.components.YamrajTopBar
import java.util.Locale
import kotlin.math.roundToInt

// =============================== TORCH SCREEN ===============================

@Composable
fun TorchScreen(
    torch: TorchState,
    onToggle: () -> Unit,
    onSetLevel: (Int) -> Unit,
    onBack: () -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val activeColor = Color(0xFFF59E0B)
    val orbColor by animateColorAsState(
        targetValue = if (torch.isOn) activeColor else Color(config.surfaceElevated),
        animationSpec = tween(240),
        label = "torch_orb"
    )
    var softScreenMode by remember { mutableStateOf(false) }

    if (softScreenMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFFF8EC))
                .clickable { softScreenMode = false },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Tap anywhere to close Soft Light",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF1F2937)
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp)
    ) {
        YamrajTopBar(
            title = "Torch",
            subtitle = if (torch.hasFlash) "Direct CameraManager control" else "No rear flash detected",
            onBack = onBack
        )

        Spacer(Modifier.height(22.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (torch.isOn) listOf(activeColor.copy(alpha = 0.42f), Color.Transparent)
                            else listOf(Color(config.borderColor).copy(alpha = 0.25f), Color.Transparent)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(134.dp)
                        .clip(CircleShape)
                        .background(orbColor, CircleShape)
                        .border(
                            BorderStroke(2.dp, if (torch.isOn) Color.White.copy(alpha = 0.7f) else Color(config.borderColor)),
                            CircleShape
                        )
                        .clickable(enabled = torch.hasFlash) {
                            ctrl.haptic(HapticKind.HEAVY_CLICK)
                            onToggle()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = YamrajIcons.Torch,
                            contentDescription = "Toggle Torch",
                            tint = if (torch.isOn) Color(0xFF140C00) else Color(config.textPrimary),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (torch.isOn) "ON" else "OFF",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                            color = if (torch.isOn) Color(0xFF140C00) else Color(config.textSecondary)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!torch.error.isNullOrBlank()) {
                YamrajSectionCard {
                    Text(
                        text = torch.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.warningColor)
                    )
                }
            }

            YamrajSectionCard {
                Text("Flash Strength", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                if (torch.supportsStrengthSlider) {
                    Text(
                        text = "Android 13+ hardware strength levels (1–${torch.maxStrengthLevel})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.textSecondary)
                    )
                    Spacer(Modifier.height(10.dp))
                    YamrajSlider(
                        value = torch.currentLevel.toFloat(),
                        onValueChange = { onSetLevel(it.roundToInt()) },
                        valueRange = 1f..torch.maxStrengthLevel.toFloat(),
                        steps = (torch.maxStrengthLevel - 1).coerceAtLeast(1),
                        label = "Beam Level",
                        valueLabel = "${torch.currentLevel} / ${torch.maxStrengthLevel}",
                        accentColor = activeColor
                    )
                } else {
                    Text(
                        text = "This device or One UI build exposes ON/OFF torch only (no variable hardware level).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.textSecondary)
                    )
                }
            }

            YamrajSectionCard {
                Text("Screen Soft Light", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text("Warm full-screen night lamp when rear LED flash is too harsh.", style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary))
                Spacer(Modifier.height(12.dp))
                YamrajPrimaryButton(
                    text = "Open Soft Light",
                    outlined = true,
                    onClick = { softScreenMode = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ============================== BATTERY SCREEN ==============================

@Composable
fun BatteryScreen(
    battery: BatterySnapshot,
    onBack: () -> Unit
) {
    val config = LocalYamrajConfig.current
    val ringColor = when {
        battery.percent <= 20 && !battery.isCharging -> Color(config.dangerColor)
        battery.isCharging -> Color(config.successColor)
        else -> Color(config.accentColor)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp)
    ) {
        YamrajTopBar(
            title = "Battery",
            subtitle = "Live listener active only while viewing",
            onBack = onBack
        )

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(176.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    drawArc(
                        color = Color(config.surfaceElevated),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = (battery.percent.coerceIn(0, 100) / 100f) * 360f,
                        useCenter = false,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${battery.percent}%",
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = FontFamily.Monospace),
                        color = Color(config.textPrimary)
                    )
                    Text(
                        text = battery.statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ringColor
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YamrajStatPill(
                    label = "Temperature",
                    value = String.format(Locale.US, "%.1f °C", battery.tempCelsius),
                    accent = if (battery.tempCelsius >= 41f) Color(config.dangerColor) else Color(config.accentColor),
                    modifier = Modifier.weight(1f)
                )
                YamrajStatPill(
                    label = "Voltage",
                    value = "${battery.voltageMv} mV",
                    accent = Color(config.accentSecondary),
                    modifier = Modifier.weight(1f)
                )
            }

            YamrajSectionCard {
                SpecRow("Power Source", battery.pluggedLabel)
                SpecDivider()
                SpecRow("Health", battery.healthLabel)
                SpecDivider()
                SpecRow("Technology", battery.technology)
                if (battery.currentNowMa != null) {
                    SpecDivider()
                    SpecRow("Current Draw", "${battery.currentNowMa} mA")
                }
            }
        }
    }
}

// ============================== NETWORK SCREEN ==============================

@Composable
fun NetworkScreen(
    network: NetworkSnapshot,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val statusColor = if (network.hasValidatedInternet) Color(config.successColor) else Color(config.warningColor)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp)
    ) {
        YamrajTopBar(
            title = "Network",
            subtitle = "ConnectivityManager live readout",
            onBack = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YamrajSectionCard(accentHighlight = network.hasValidatedInternet) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(YamrajIcons.Network, null, tint = statusColor, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(network.transportLabel, style = MaterialTheme.typography.titleLarge, color = Color(config.textPrimary))
                        Text(
                            text = if (network.hasValidatedInternet) "Internet validated" else "No validated internet",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                SpecRow("VPN Active", if (network.isVpnActive) "Yes" else "No")
                SpecDivider()
                SpecRow("Metered", if (network.isMetered) "Yes" else "No (Unmetered)")
                SpecDivider()
                SpecRow("Est. Downlink", "${network.downKbps / 1000} Mbps (${network.downKbps} kbps)")
                SpecDivider()
                SpecRow("Est. Uplink", "${network.upKbps / 1000} Mbps (${network.upKbps} kbps)")
            }

            YamrajSectionCard {
                Text("Floating System Panels", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Non-root Android restricts silent Wi-Fi/Data toggles, so these open native floating sheets over the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary)
                )
                Spacer(Modifier.height(12.dp))
                YamrajPrimaryButton(
                    text = "Internet Connectivity Sheet",
                    icon = YamrajIcons.Network,
                    onClick = { DeviceInspector.openConnectivityPanel(context, "internet") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton(
                        text = "Wi-Fi Panel",
                        outlined = true,
                        onClick = { DeviceInspector.openConnectivityPanel(context, "wifi") },
                        modifier = Modifier.weight(1f)
                    )
                    YamrajPrimaryButton(
                        text = "Volume Panel",
                        outlined = true,
                        onClick = { DeviceInspector.openConnectivityPanel(context, "volume") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

// =============================== TOOLS SCREEN ===============================

@Composable
fun ToolsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current

    val specs = remember { DeviceInspector.readSpecs(context) }
    val motor = remember { ctrl.hapticsEngine.describeMotor() }

    var hexInput by remember { mutableStateOf("#22C55E") }
    val parsedColor = ColorMath.parseHex(hexInput, 0xFF22C55E.toInt())
    val r = (parsedColor ushr 16) and 0xFF
    val g = (parsedColor ushr 8) and 0xFF
    val b = parsedColor and 0xFF
    val ratioVsBlack = ColorMath.contrastRatio(parsedColor, 0xFF000000.toInt())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp)
    ) {
        YamrajTopBar(
            title = "Tools & Inspector",
            subtitle = specs.manufacturerModel,
            onBack = onBack
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YamrajSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(YamrajIcons.Cpu, null, tint = Color(config.accentColor), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Device Telemetry", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                }
                Spacer(Modifier.height(10.dp))
                SpecRow("Model", specs.manufacturerModel)
                SpecDivider()
                SpecRow("OS", specs.androidVersion)
                SpecDivider()
                SpecRow("Security Patch", specs.securityPatch)
                SpecDivider()
                SpecRow("Hardware", specs.hardwareBoard)
                SpecDivider()
                SpecRow("Display", specs.resolutionDpi)
                SpecDivider()
                SpecRow("Refresh Rate", "${specs.refreshRateLabel} (${specs.supportedRates})")
                SpecDivider()
                SpecRow("RAM", specs.ramSummary)
                SpecDivider()
                SpecRow("Storage", specs.storageSummary)
                SpecDivider()
                SpecRow("Haptics Motor", motor.summary)
            }

            YamrajSectionCard {
                Text("Hex ↔ RGB & Contrast Lab", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(parsedColor))
                            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it.take(9) },
                        label = { Text("Hex") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(config.accentColor),
                            unfocusedBorderColor = Color(config.borderColor),
                            focusedTextColor = Color(config.textPrimary),
                            unfocusedTextColor = Color(config.textPrimary)
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                SpecRow("RGB", "rgb($r, $g, $b)")
                SpecDivider()
                SpecRow("Contrast vs OLED Black", String.format(Locale.US, "%.2f : 1", ratioVsBlack))
                Spacer(Modifier.height(10.dp))
                YamrajPrimaryButton(
                    text = "Copy RGB String",
                    icon = YamrajIcons.Copy,
                    outlined = true,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("RGB", "rgb($r, $g, $b)"))
                        ctrl.notifyToast("Copied rgb($r, $g, $b)")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            YamrajSectionCard {
                Text("Safe System Shortcuts", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton(
                        text = "Display",
                        outlined = true,
                        onClick = { DeviceInspector.openSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                    YamrajPrimaryButton(
                        text = "Vibration",
                        outlined = true,
                        onClick = { DeviceInspector.openSystemSettings(context, Settings.ACTION_SOUND_SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YamrajPrimaryButton(
                        text = "Developer",
                        outlined = true,
                        onClick = { DeviceInspector.openSystemSettings(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                    YamrajPrimaryButton(
                        text = "App Info",
                        outlined = true,
                        onClick = { DeviceInspector.openSystemSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun SpecRow(label: String, value: String) {
    val config = LocalYamrajConfig.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(config.textSecondary),
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            color = Color(config.textPrimary)
        )
    }
}

@Composable
private fun SpecDivider() {
    val config = LocalYamrajConfig.current
    HorizontalDivider(color = Color(config.borderColor).copy(alpha = 0.45f), thickness = 0.7.dp)
}

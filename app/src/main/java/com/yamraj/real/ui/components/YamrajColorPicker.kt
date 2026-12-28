package com.yamraj.real.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import java.util.Locale

private val CURATED_SWATCHES = listOf(
    0xFF000000.toInt(), 0xFF050806.toInt(), 0xFF0D1117.toInt(), 0xFF161B22.toInt(),
    0xFF1E293B.toInt(), 0xFFF4F6FA.toInt(), 0xFFFFFFFF.toInt(), 0xFF22C55E.toInt(),
    0xFF10B981.toInt(), 0xFF14B8A6.toInt(), 0xFF06B6D4.toInt(), 0xFF38BDF8.toInt(),
    0xFF0A84FF.toInt(), 0xFF2563EB.toInt(), 0xFF6366F1.toInt(), 0xFF8B5CF6.toInt(),
    0xFFA855F7.toInt(), 0xFFEC4899.toInt(), 0xFFF43F5E.toInt(), 0xFFEF4444.toInt(),
    0xFFF97316.toInt(), 0xFFF59E0B.toInt(), 0xFFEAB308.toInt(), 0xFF84CC16.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YamrajColorPickerDialog(
    title: String,
    initialColor: Int,
    recentColors: List<Int>,
    lockOpaque: Boolean = false,
    contrastReferenceArgb: Int? = null,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current

    val startArgb = if (lockOpaque) ThemeConfig.enforceOpaque(initialColor) else initialColor
    val initialHsv = remember(startArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(startArgb, it) }
    }

    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember {
        mutableFloatStateOf(if (lockOpaque) 1f else ((startArgb ushr 24) and 0xFF) / 255f)
    }
    var activeTab by remember { mutableIntStateOf(0) }
    var hexText by remember { mutableStateOf(ColorMath.toHex(startArgb, includeAlpha = !lockOpaque)) }

    val currentArgb = run {
        val a = if (lockOpaque) 255 else (alpha * 255f).toInt().coerceIn(0, 255)
        android.graphics.Color.HSVToColor(a, floatArrayOf(hue, sat, value))
    }

    val currentHue by rememberUpdatedState(hue)
    val currentSat by rememberUpdatedState(sat)
    val currentVal by rememberUpdatedState(value)
    val currentAlpha by rememberUpdatedState(alpha)
    val currentLockOpaque by rememberUpdatedState(lockOpaque)

    fun refreshHexFromCurrentHsv(h: Float, s: Float, v: Float, a: Float) {
        val c = android.graphics.Color.HSVToColor(
            if (currentLockOpaque) 255 else (a * 255f).toInt().coerceIn(0, 255),
            floatArrayOf(h, s, v)
        )
        hexText = ColorMath.toHex(c, includeAlpha = !currentLockOpaque)
    }

    fun syncFromArgb(argb: Int) {
        val safe = if (lockOpaque) ThemeConfig.enforceOpaque(argb) else argb
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(safe, hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        alpha = if (lockOpaque) 1f else ((safe ushr 24) and 0xFF) / 255f
        hexText = ColorMath.toHex(safe, includeAlpha = !lockOpaque)
    }

    val tabs = listOf("Swatches", "Spectrum", "Hex/RGB", "Alpha", "Recent")
    val ratio = contrastReferenceArgb?.let {
        ColorMath.contrastRatio(ThemeConfig.enforceOpaque(currentArgb), ThemeConfig.enforceOpaque(it))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .yamrajSurface(config, shape = RoundedCornerShape(26.dp), elevated = true)
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(config.textPrimary)
                    )
                    Text(
                        text = ColorMath.toHex(currentArgb, includeAlpha = !lockOpaque),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color(config.textSecondary)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(currentArgb))
                        .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
                )
            }

            if (ratio != null) {
                Spacer(Modifier.height(10.dp))
                val good = ratio >= 4.5
                val badgeColor = if (good) Color(config.successColor) else Color(config.warningColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .border(BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (good) YamrajIcons.Check else YamrajIcons.Warning,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = String.format(
                            Locale.US,
                            "Contrast %.1f:1 — %s",
                            ratio,
                            if (good) "Readable (AA)" else "Low contrast warning"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(config.textPrimary)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Scroll-free compact tab strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, tabLabel ->
                    val active = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) Color(config.accentColor).copy(alpha = 0.22f)
                                else Color(config.surfaceElevated)
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (active) Color(config.accentColor).copy(alpha = 0.8f)
                                    else Color(config.borderColor)
                                ),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                ctrl.haptic(HapticKind.TICK)
                                activeTab = idx
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) Color(config.textPrimary) else Color(config.textSecondary),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            when (activeTab) {
                0 -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CURATED_SWATCHES.forEach { sw ->
                            val selected = (sw and 0x00FFFFFF) == (currentArgb and 0x00FFFFFF)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(sw), CircleShape)
                                    .border(
                                        BorderStroke(
                                            if (selected) 2.5.dp else 1.dp,
                                            if (selected) Color.White else Color.White.copy(alpha = 0.25f)
                                        ),
                                        CircleShape
                                    )
                                    .clickable {
                                        ctrl.haptic(HapticKind.CLICK)
                                        syncFromArgb(sw)
                                    }
                            )
                        }
                    }
                }
                1 -> {
                    // 2D Saturation / Value Spectrum Canvas
                    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { pos ->
                                    val ns = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val nv = 1f - (pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                                    sat = ns; value = nv
                                    refreshHexFromCurrentHsv(currentHue, ns, nv, currentAlpha)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val ns = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val nv = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                    sat = ns; value = nv
                                    refreshHexFromCurrentHsv(currentHue, ns, nv, currentAlpha)
                                }
                            }
                    ) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(Color.White, pureHue)),
                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                        )
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
                        drawCircle(Color.Black, radius = 11.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Hue", style = MaterialTheme.typography.labelLarge, color = Color(config.textPrimary))
                    Spacer(Modifier.height(6.dp))
                    val rainbow = remember {
                        listOf(
                            Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures { pos ->
                                    val nh = ((pos.x / size.width.toFloat()) * 360f).coerceIn(0f, 359.9f)
                                    hue = nh
                                    refreshHexFromCurrentHsv(nh, currentSat, currentVal, currentAlpha)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val nh = ((change.position.x / size.width.toFloat()) * 360f).coerceIn(0f, 359.9f)
                                    hue = nh
                                    refreshHexFromCurrentHsv(nh, currentSat, currentVal, currentAlpha)
                                }
                            }
                    ) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(rainbow),
                            size = Size(size.width, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                        val hx = (hue / 360f) * size.width
                        drawCircle(Color.White, radius = size.height / 2f - 2.dp.toPx(), center = Offset(hx, size.height / 2f), style = Stroke(3.dp.toPx()))
                    }
                }
                2 -> {
                    val r = (currentArgb ushr 16) and 0xFF
                    val g = (currentArgb ushr 8) and 0xFF
                    val b = currentArgb and 0xFF
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { input ->
                            hexText = input.take(9)
                            val parsed = ColorMath.parseHex(hexText, currentArgb)
                            if (hexText.removePrefix("#").length in listOf(6, 8)) {
                                val safe = if (lockOpaque) ThemeConfig.enforceOpaque(parsed) else parsed
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(safe, hsv)
                                hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                alpha = if (lockOpaque) 1f else ((safe ushr 24) and 0xFF) / 255f
                            }
                        },
                        label = { Text(if (lockOpaque) "Hex (#RRGGBB)" else "Hex (#AARRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(config.accentColor),
                            unfocusedBorderColor = Color(config.borderColor),
                            focusedTextColor = Color(config.textPrimary),
                            unfocusedTextColor = Color(config.textPrimary)
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    YamrajSlider(
                        value = r.toFloat(),
                        onValueChange = { syncFromArgb(android.graphics.Color.argb((alpha * 255).toInt(), it.toInt(), g, b)) },
                        valueRange = 0f..255f,
                        label = "Red",
                        valueLabel = "$r",
                        accentColor = Color(0xFFEF4444)
                    )
                    YamrajSlider(
                        value = g.toFloat(),
                        onValueChange = { syncFromArgb(android.graphics.Color.argb((alpha * 255).toInt(), r, it.toInt(), b)) },
                        valueRange = 0f..255f,
                        label = "Green",
                        valueLabel = "$g",
                        accentColor = Color(0xFF22C55E)
                    )
                    YamrajSlider(
                        value = b.toFloat(),
                        onValueChange = { syncFromArgb(android.graphics.Color.argb((alpha * 255).toInt(), r, g, it.toInt())) },
                        valueRange = 0f..255f,
                        label = "Blue",
                        valueLabel = "$b",
                        accentColor = Color(0xFF3B82F6)
                    )
                }
                3 -> {
                    if (lockOpaque) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(config.accentColor).copy(alpha = 0.14f))
                                .border(BorderStroke(1.dp, Color(config.accentColor).copy(alpha = 0.5f)), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = YamrajIcons.Lock,
                                contentDescription = null,
                                tint = Color(config.accentColor),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Alpha Locked at 100%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(config.textPrimary)
                                )
                                Text(
                                    text = "Root background opacity stays solid so screens never wash out into hazy grey.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(config.textSecondary)
                                )
                            }
                        }
                    } else {
                        YamrajSlider(
                            value = alpha,
                            onValueChange = {
                                alpha = it
                                val c = android.graphics.Color.HSVToColor((it * 255).toInt().coerceIn(0, 255), floatArrayOf(hue, sat, value))
                                hexText = ColorMath.toHex(c, includeAlpha = true)
                            },
                            valueRange = 0.10f..1f,
                            label = "Opacity (Alpha)",
                            valueLabel = "${(alpha * 100).toInt()}%"
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Use translucent alpha for glass cards and borders, never for root background.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(config.textSecondary)
                        )
                    }
                }
                4 -> {
                    if (recentColors.isEmpty()) {
                        Text(
                            text = "No recent colors yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(config.textSecondary)
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            recentColors.forEach { rc ->
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(if (lockOpaque) ThemeConfig.enforceOpaque(rc) else rc), CircleShape)
                                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)), CircleShape)
                                        .clickable {
                                            ctrl.haptic(HapticKind.CLICK)
                                            syncFromArgb(rc)
                                        }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                YamrajPrimaryButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    outlined = true,
                    modifier = Modifier.weight(1f)
                )
                YamrajPrimaryButton(
                    text = "Apply Color",
                    onClick = { onApply(if (lockOpaque) ThemeConfig.enforceOpaque(currentArgb) else currentArgb) },
                    icon = YamrajIcons.Check,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

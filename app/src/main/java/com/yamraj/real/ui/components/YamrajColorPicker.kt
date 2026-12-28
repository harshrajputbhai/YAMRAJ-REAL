package com.yamraj.real.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.argbToHex
import com.yamraj.real.core.design.parseHexToArgb
import com.yamraj.real.core.design.toComposeColor
import kotlin.math.roundToInt

private const val SWATCH_COLS = 12
private const val SWATCH_ROWS = 10

@Composable
fun YamrajColorPickerDialog(
    title: String,
    initialArgb: Long,
    recentColors: List<Long>,
    config: ThemeConfig,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialArgb.toInt(), it) }
    }
    var activeTab by remember { mutableIntStateOf(0) }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember {
        mutableFloatStateOf((((initialArgb ushr 24) and 0xFFL).toFloat() / 255f).coerceIn(0f, 1f))
    }

    val currentInt = remember(hue, saturation, brightness, alpha) {
        AndroidColor.HSVToColor(
            (alpha * 255f).roundToInt().coerceIn(0, 255),
            floatArrayOf(hue, saturation, brightness)
        )
    }
    val currentArgb = currentInt.toLong() and 0xFFFFFFFFL
    val currentColor = Color(currentInt)

    val red = (currentInt ushr 16) and 0xFF
    val green = (currentInt ushr 8) and 0xFF
    val blue = currentInt and 0xFF

    var hexText by remember { mutableStateOf(argbToHex(currentArgb, includeAlpha = false)) }
    var rText by remember { mutableStateOf(red.toString()) }
    var gText by remember { mutableStateOf(green.toString()) }
    var bText by remember { mutableStateOf(blue.toString()) }

    LaunchedEffect(currentArgb) {
        hexText = argbToHex(currentArgb, includeAlpha = false)
        rText = red.toString()
        gText = green.toString()
        bText = blue.toString()
    }

    fun applyArgb(argb: Long) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb.toInt(), hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
        alpha = (((argb ushr 24) and 0xFFL).toFloat() / 255f).coerceIn(0f, 1f)
    }

    fun applyRgb(newR: Int, newG: Int, newB: Int) {
        val a = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val intColor = AndroidColor.argb(a, newR.coerceIn(0, 255), newG.coerceIn(0, 255), newB.coerceIn(0, 255))
        applyArgb(intColor.toLong() and 0xFFFFFFFFL)
    }

    val panelBg = config.surfaceColor.toComposeColor()
    val borderColor = config.borderColor.toComposeColor().copy(alpha = 0.85f)
    val accent = config.accentColor.toComposeColor()
    val textPrimary = config.textPrimary.toComposeColor()
    val textMuted = config.textMuted.toComposeColor()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(config.cornerRadiusDp.coerceAtLeast(20f).dp))
                    .background(panelBg)
                    .border(1.dp, borderColor, RoundedCornerShape(config.cornerRadiusDp.coerceAtLeast(20f).dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = argbToHex(currentArgb, includeAlpha = alpha < 0.999f),
                        style = MaterialTheme.typography.labelMedium,
                        color = textMuted
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(4.dp)
                ) {
                    listOf("Swatches", "Spectrum").forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) accent.copy(alpha = 0.28f) else Color.Transparent,
                            animationSpec = config.motion.spec(),
                            label = "picker_tab_bg"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) textPrimary else textMuted,
                            animationSpec = config.motion.spec(),
                            label = "picker_tab_fg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(pillBg)
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) accent.copy(alpha = 0.7f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { activeTab = idx }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = labelColor
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (activeTab == 0) {
                    SwatchMatrix(
                        selectedArgb = currentArgb,
                        onPick = { picked ->
                            applyArgb((picked and 0x00FFFFFFL) or (((alpha * 255f).roundToInt().toLong() and 0xFFL) shl 24))
                        }
                    )
                } else {
                    SpectrumPlane(
                        hue = hue,
                        saturation = saturation,
                        brightness = brightness,
                        onChange = { h, s ->
                            hue = h
                            saturation = s
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                    GradientValueSlider(
                        label = "${(brightness * 100f).roundToInt()}%",
                        fraction = brightness,
                        gradientColors = listOf(
                            Color.Black,
                            Color(AndroidColor.HSVToColor(255, floatArrayOf(hue, saturation.coerceAtLeast(0.01f), 1f)))
                        ),
                        textColor = textPrimary,
                        onChange = { brightness = it }
                    )
                }

                Spacer(Modifier.height(12.dp))

                GradientValueSlider(
                    label = "A ${(alpha * 100f).roundToInt()}%",
                    fraction = alpha,
                    gradientColors = listOf(
                        Color(currentInt).copy(alpha = 0f),
                        Color(currentInt).copy(alpha = 1f)
                    ),
                    checkerboard = true,
                    textColor = textMuted,
                    onChange = { alpha = it }
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .size(width = 58.dp, height = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(initialArgb.toComposeColor())
                                .clickable { applyArgb(initialArgb) }
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(currentColor)
                        )
                    }

                    ReadoutInputBox(
                        label = "Hex",
                        value = hexText,
                        keyboardType = KeyboardType.Ascii,
                        modifier = Modifier.weight(1.6f),
                        textPrimary = textPrimary,
                        textMuted = textMuted,
                        borderColor = borderColor,
                        onValueChange = { input ->
                            val clean = input.uppercase().take(9)
                            hexText = clean
                            parseHexToArgb(clean)?.let { parsed ->
                                val preserveAlpha = if (clean.removePrefix("#").length == 8) {
                                    parsed
                                } else {
                                    (parsed and 0x00FFFFFFL) or (((alpha * 255f).roundToInt().toLong() and 0xFFL) shl 24)
                                }
                                applyArgb(preserveAlpha)
                            }
                        }
                    )

                    ReadoutInputBox(
                        label = "R",
                        value = rText,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.9f),
                        textPrimary = textPrimary,
                        textMuted = textMuted,
                        borderColor = borderColor,
                        onValueChange = { s ->
                            val v = s.filter(Char::isDigit).take(3)
                            rText = v
                            v.toIntOrNull()?.let { applyRgb(it, green, blue) }
                        }
                    )
                    ReadoutInputBox(
                        label = "G",
                        value = gText,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.9f),
                        textPrimary = textPrimary,
                        textMuted = textMuted,
                        borderColor = borderColor,
                        onValueChange = { s ->
                            val v = s.filter(Char::isDigit).take(3)
                            gText = v
                            v.toIntOrNull()?.let { applyRgb(red, it, blue) }
                        }
                    )
                    ReadoutInputBox(
                        label = "B",
                        value = bText,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.9f),
                        textPrimary = textPrimary,
                        textMuted = textMuted,
                        borderColor = borderColor,
                        onValueChange = { s ->
                            val v = s.filter(Char::isDigit).take(3)
                            bText = v
                            v.toIntOrNull()?.let { applyRgb(red, green, it) }
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Recently used colours",
                    style = MaterialTheme.typography.labelMedium,
                    color = textMuted
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recentColors.forEach { swatchArgb ->
                        val isMatch = (swatchArgb and 0x00FFFFFFL) == (currentArgb and 0x00FFFFFFL)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchArgb.toComposeColor())
                                .border(
                                    width = if (isMatch) 2.5.dp else 1.dp,
                                    color = if (isMatch) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { applyArgb(swatchArgb) }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.titleSmall,
                            color = textMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(borderColor.copy(alpha = 0.7f))
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onConfirm(currentArgb) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.titleSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchMatrix(
    selectedArgb: Long,
    onPick: (Long) -> Unit
) {
    val swatches = remember { buildSwatchMatrix() }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val pickState by rememberUpdatedState(onPick)

    val selectedCell = remember(selectedArgb, swatches) {
        val targetRgb = selectedArgb and 0x00FFFFFFL
        var bestIdx = -1
        var bestDist = Int.MAX_VALUE
        val tr = ((targetRgb ushr 16) and 0xFF).toInt()
        val tg = ((targetRgb ushr 8) and 0xFF).toInt()
        val tb = (targetRgb and 0xFF).toInt()
        swatches.forEachIndexed { idx, col ->
            val r = ((col ushr 16) and 0xFF).toInt()
            val g = ((col ushr 8) and 0xFF).toInt()
            val b = (col and 0xFF).toInt()
            val d = (r - tr) * (r - tr) + (g - tg) * (g - tg) + (b - tb) * (b - tb)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        bestIdx
    }

    fun pickAt(offset: Offset) {
        if (boxSize.width <= 0 || boxSize.height <= 0) return
        val col = ((offset.x / boxSize.width) * SWATCH_COLS).toInt().coerceIn(0, SWATCH_COLS - 1)
        val row = ((offset.y / boxSize.height) * SWATCH_ROWS).toInt().coerceIn(0, SWATCH_ROWS - 1)
        pickState(swatches[row * SWATCH_COLS + col])
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures { pos -> pickAt(pos) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    pickAt(change.position)
                }
            }
    ) {
        val cw = size.width / SWATCH_COLS
        val ch = size.height / SWATCH_ROWS
        for (row in 0 until SWATCH_ROWS) {
            for (col in 0 until SWATCH_COLS) {
                val color = Color(swatches[row * SWATCH_COLS + col])
                drawRect(
                    color = color,
                    topLeft = Offset(col * cw, row * ch),
                    size = Size(cw + 0.5f, ch + 0.5f)
                )
            }
        }
        if (selectedCell >= 0) {
            val sr = selectedCell / SWATCH_COLS
            val sc = selectedCell % SWATCH_COLS
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(sc * cw + 1.dp.toPx(), sr * ch + 1.dp.toPx()),
                size = Size(cw - 2.dp.toPx(), ch - 2.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun SpectrumPlane(
    hue: Float,
    saturation: Float,
    brightness: Float,
    onChange: (Float, Float) -> Unit
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val changeState by rememberUpdatedState(onChange)

    val hueStops = remember(brightness) {
        val v = brightness.coerceIn(0f, 1f)
        listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { h ->
            Color(AndroidColor.HSVToColor(255, floatArrayOf(if (h == 360f) 0f else h, 1f, v)))
        }
    }
    val topWhite = Color(brightness, brightness, brightness, 1f)
    val thumbColor = Color(AndroidColor.HSVToColor(255, floatArrayOf(hue, saturation, brightness)))

    fun updateAt(pos: Offset) {
        if (boxSize.width <= 0 || boxSize.height <= 0) return
        val newHue = ((pos.x / boxSize.width).coerceIn(0f, 1f) * 359.9f)
        val newSat = (pos.y / boxSize.height).coerceIn(0f, 1f)
        changeState(newHue, newSat)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures { pos -> updateAt(pos) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    updateAt(change.position)
                }
            }
    ) {
        drawRect(brush = Brush.horizontalGradient(hueStops))
        drawRect(brush = Brush.verticalGradient(listOf(topWhite, Color.Transparent)))

        val tx = (hue / 360f).coerceIn(0f, 1f) * size.width
        val ty = saturation.coerceIn(0f, 1f) * size.height
        val r = 11.dp.toPx()
        drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = r + 2.dp.toPx(), center = Offset(tx, ty))
        drawCircle(color = thumbColor, radius = r, center = Offset(tx, ty))
        drawCircle(color = Color.White, radius = r, center = Offset(tx, ty), style = Stroke(width = 2.2.dp.toPx()))
    }
}

@Composable
private fun GradientValueSlider(
    label: String,
    fraction: Float,
    gradientColors: List<Color>,
    textColor: Color,
    checkerboard: Boolean = false,
    onChange: (Float) -> Unit
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val changeState by rememberUpdatedState(onChange)

    fun updateAt(x: Float) {
        if (boxSize.width <= 0) return
        changeState((x / boxSize.width).coerceIn(0f, 1f))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(CircleShape)
                .onSizeChanged { boxSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { pos -> updateAt(pos.x) }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        updateAt(change.position.x)
                    }
                }
        ) {
            val trackH = 14.dp.toPx()
            val topY = (size.height - trackH) / 2f
            if (checkerboard) {
                val cell = 5.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (trackH / cell).toInt() + 1
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val dark = (r + c) % 2 == 0
                        drawRect(
                            color = if (dark) Color(0xFF2B2F36) else Color(0xFF4B525E),
                            topLeft = Offset(c * cell, topY + r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }
            drawRoundRect(
                brush = Brush.horizontalGradient(gradientColors),
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH / 2f)
            )
            val thumbR = 9.dp.toPx()
            val tx = (thumbR + fraction.coerceIn(0f, 1f) * (size.width - thumbR * 2f))
            drawCircle(
                color = Color.Black.copy(alpha = 0.4f),
                radius = thumbR + 1.5.dp.toPx(),
                center = Offset(tx, size.height / 2f)
            )
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(tx, size.height / 2f)
            )
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            textAlign = TextAlign.End,
            modifier = Modifier.width(50.dp)
        )
    }
}

@Composable
private fun ReadoutInputBox(
    label: String,
    value: String,
    keyboardType: KeyboardType,
    modifier: Modifier,
    textPrimary: Color,
    textMuted: Color,
    borderColor: Color,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = textMuted,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 4.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.labelMedium.copy(
                    color = textPrimary,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(textPrimary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    capitalization = KeyboardCapitalization.Characters
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun buildSwatchMatrix(): LongArray {
    val result = LongArray(SWATCH_COLS * SWATCH_ROWS)
    val hues = floatArrayOf(0f, 22f, 44f, 62f, 118f, 165f, 198f, 222f, 260f, 292f, 330f)
    for (row in 0 until SWATCH_ROWS) {
        val gray = (255 - (row * 255 / (SWATCH_ROWS - 1))).coerceIn(0, 255)
        result[row * SWATCH_COLS] = AndroidColor.argb(255, gray, gray, gray).toLong() and 0xFFFFFFFFL

        for (col in 1 until SWATCH_COLS) {
            val hue = hues[col - 1]
            val sat: Float
            val value: Float
            if (row <= 4) {
                sat = (0.16f + row * 0.21f).coerceIn(0f, 1f)
                value = 1f
            } else {
                sat = 1f
                value = (1f - (row - 4) * 0.145f).coerceIn(0.22f, 1f)
            }
            result[row * SWATCH_COLS + col] =
                AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
        }
    }
    return result
}

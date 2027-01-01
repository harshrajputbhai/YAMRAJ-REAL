package com.yamraj.real.ui.components

import com.yamraj.real.core.design.YamrajIcons
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.core.security.AppLockMode
import com.yamraj.real.core.security.VaultCrypto
import com.yamraj.real.core.security.FastPinVerifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun YamrajSecretField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    showStrength: Boolean = false,
    accentOverride: Color? = null
) {
    val config = LocalYamrajConfig.current
    val accent = accentOverride ?: Color(config.accentColor)
    var focused by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val borderCol = if (focused) accent.copy(alpha = 0.85f) else Color(config.borderColor)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(config.surfaceElevated).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else config.glass.cardOpacity.coerceIn(0.05f, 1f)), shape)
                .border(BorderStroke(if (focused) 1.4.dp else 1.dp, borderCol), shape)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Minimal Canvas lock badge
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.18f, h * 0.44f),
                        size = Size(w * 0.64f, h * 0.46f),
                        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                    )
                    drawArc(
                        color = accent,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.28f, h * 0.14f),
                        size = Size(w * 0.44f, h * 0.56f),
                        style = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(config.textSecondary).copy(alpha = 0.72f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    textStyle = TextStyle(
                        color = Color(config.textPrimary),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { visible = !visible },
                contentAlignment = Alignment.Center
            ) {
                YamrajEyeIcon(
                    isVisible = visible,
                    tint = if (visible) accent else Color(config.textSecondary),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showStrength && value.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            val score = (
                (if (value.length >= 6) 1 else 0) +
                    (if (value.length >= 10) 1 else 0) +
                    (if (value.any(Char::isUpperCase) && value.any(Char::isLowerCase)) 1 else 0) +
                    (if (value.any { !it.isLetterOrDigit() || it.isDigit() }) 1 else 0)
                ).coerceIn(1, 4)
            val barColor = when (score) {
                1 -> Color(config.dangerColor)
                2 -> Color(config.warningColor)
                3 -> accent
                else -> Color(0xFF22C55E)
            }
            val label = when (score) { 1 -> "Weak"; 2 -> "Fair"; 3 -> "Strong"; else -> "Very Strong" }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(config.borderColor))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(score / 4f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                Text(label, style = MaterialTheme.typography.labelSmall, color = barColor)
            }
        }
    }
}

@Composable
fun YamrajEyeIcon(isVisible: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.12f, w * 0.92f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.88f, w * 0.08f, h * 0.5f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color = tint, radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.5f))
        if (!isVisible) {
            drawLine(
                color = tint,
                start = Offset(w * 0.16f, h * 0.84f),
                end = Offset(w * 0.84f, h * 0.16f),
                strokeWidth = w * 0.1f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun YamrajPinPad(
    pin: String,
    errorTrigger: Int,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    showBiometric: Boolean = false,
    onBiometric: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorTrigger) {
        if (errorTrigger > 0) {
            for (v in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) {
                shake.animateTo(v, animationSpec = tween(42))
            }
        }
    }
    val accent = Color(config.accentColor)
    val errActive = errorTrigger > 0 && pin.isEmpty()

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Glowing PIN dot slots (up to 8)
        Row(
            modifier = Modifier
                .offset { IntOffset(shake.value.roundToInt(), 0) }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val slotCount = maxOf(4, pin.length).coerceAtMost(8)
            for (i in 0 until slotCount) {
                val filled = i < pin.length
                val col = if (errActive) Color(config.dangerColor) else if (filled) accent else Color(config.borderColor)
                Box(
                    modifier = Modifier
                        .size(if (filled) 15.dp else 13.dp)
                        .clip(CircleShape)
                        .background(if (filled) col else Color.Transparent, CircleShape)
                        .border(BorderStroke(1.6.dp, col), CircleShape)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("BIO", "0", "DEL")
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "BIO" -> {
                                if (showBiometric && onBiometric != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(66.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f), CircleShape)
                                            .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), CircleShape)
                                            .clickable { ctrl.haptic(HapticKind.CLICK); onBiometric() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(YamrajIcons.Fingerprint, "Fingerprint", tint = accent, modifier = Modifier.size(26.dp))
                                    }
                                } else {
                                    Spacer(Modifier.size(66.dp))
                                }
                            }
                            "DEL" -> {
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(CircleShape)
                                        .background(Color(config.surfaceElevated).copy(alpha = 0.5f), CircleShape)
                                        .clickable { ctrl.haptic(HapticKind.TICK); onBackspace() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.material3.Icon(imageVector = com.yamraj.real.core.design.YamrajIcons.Backspace, contentDescription = "Backspace", tint = Color(config.textPrimary), modifier = Modifier.size(22.dp))
                                }
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(CircleShape)
                                        .background(
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(config.surfaceElevated).copy(alpha = 0.92f),
                                                    Color(config.surfaceColor).copy(alpha = 0.78f)
                                                )
                                            ),
                                            CircleShape
                                        )
                                        .border(
                                            BorderStroke(
                                                1.dp,
                                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = if (config.isDark) 0.36f else 0.75f),
                                                        Color(config.borderColor)
                                                    )
                                                )
                                            ),
                                            CircleShape
                                        )
                                        .clickable {
                                            if (pin.length < 8) {
                                                ctrl.haptic(HapticKind.TICK)
                                                onDigit(key)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(key, color = Color(config.textPrimary), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YamrajPatternLock(
    isError: Boolean,
    onPatternComplete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val selected = remember { mutableStateListOf<Int>() }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(isError) {
        if (isError) {
            for (v in listOf(-16f, 16f, -10f, 10f, 0f)) {
                shake.animateTo(v, animationSpec = tween(45))
            }
            delay(320)
            selected.clear()
            dragPos = null
        }
    }

    val accent = if (isError) Color(config.dangerColor) else Color(config.accentColor)
    val idleCol = Color(config.borderColor)

    fun centerOf(index: Int, w: Float, h: Float): Offset {
        val col = index % 3
        val row = index / 3
        val padX = w * 0.18f
        val padY = h * 0.18f
        val stepX = (w - 2 * padX) / 2f
        val stepY = (h - 2 * padY) / 2f
        return Offset(padX + col * stepX, padY + row * stepY)
    }

    Box(
        modifier = modifier
            .size(252.dp)
            .offset { IntOffset(shake.value.roundToInt(), 0) }
            .clip(RoundedCornerShape(24.dp))
            .background(Color(config.surfaceElevated).copy(alpha = if (config.surfaceMode.name == "OLED_SOLID") 1f else config.glass.cardOpacity.coerceIn(0.05f, 1f)), RoundedCornerShape(24.dp))
            .border(BorderStroke(1.dp, if (isError) accent.copy(alpha = 0.7f) else idleCol), RoundedCornerShape(24.dp))
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        selected.clear()
                        dragPos = start
                        val w = boxSize.width.toFloat()
                        val h = boxSize.height.toFloat()
                        val hitR = minOf(w, h) * 0.14f
                        for (i in 0..8) {
                            val c = centerOf(i, w, h)
                            if (hypot(start.x - c.x, start.y - c.y) <= hitR) {
                                selected.add(i)
                                ctrl.haptic(HapticKind.TICK)
                                break
                            }
                        }
                    },
                    onDrag = { change, _ ->
                        val p = change.position
                        dragPos = p
                        val w = boxSize.width.toFloat()
                        val h = boxSize.height.toFloat()
                        val hitR = minOf(w, h) * 0.14f
                        for (i in 0..8) {
                            if (i !in selected) {
                                val c = centerOf(i, w, h)
                                if (hypot(p.x - c.x, p.y - c.y) <= hitR) {
                                    selected.add(i)
                                    ctrl.haptic(HapticKind.TICK)
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        val pattern = selected.joinToString("-")
                        dragPos = null
                        if (pattern.isNotEmpty()) {
                            onPatternComplete(pattern)
                        }
                        selected.clear()
                    },
                    onDragCancel = {
                        selected.clear()
                        dragPos = null
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Draw trail beam
            if (selected.size > 1) {
                for (i in 0 until selected.size - 1) {
                    val a = centerOf(selected[i], w, h)
                    val b = centerOf(selected[i + 1], w, h)
                    drawLine(accent.copy(alpha = 0.30f), a, b, strokeWidth = 22f, cap = StrokeCap.Round)
                    drawLine(accent, a, b, strokeWidth = 7f, cap = StrokeCap.Round)
                }
            }
            val live = dragPos
            if (live != null && selected.isNotEmpty()) {
                val last = centerOf(selected.last(), w, h)
                drawLine(accent.copy(alpha = 0.55f), last, live, strokeWidth = 5f, cap = StrokeCap.Round)
            }
            // Draw 9 nodes
            for (i in 0..8) {
                val c = centerOf(i, w, h)
                val active = i in selected
                if (active) {
                    drawCircle(accent.copy(alpha = 0.22f), radius = 34f, center = c)
                    drawCircle(accent, radius = 15f, center = c)
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 5f, center = c)
                } else {
                    drawCircle(Color(config.textSecondary).copy(alpha = 0.14f), radius = 24f, center = c)
                    drawCircle(idleCol, radius = 10f, center = c)
                }
            }
        }
    }
}

@Composable
fun YamrajAuthModal(
    isSetup: Boolean,
    titleOverride: String? = null,
    showCancel: Boolean = true,
    onDismiss: () -> Unit = {},
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val scope = rememberCoroutineScope()

    val savedMode = remember { VaultCrypto.getLockMode(context) }
    var activeMode by remember { mutableStateOf(if (isSetup) savedMode else savedMode) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var firstPattern by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var setupStep by remember { mutableIntStateOf(0) } // 0 = enter, 1 = confirm
    var errorTrigger by remember { mutableIntStateOf(0) }
    var patternError by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var lockoutSeconds by remember { mutableIntStateOf(FastPinVerifier.remainingLockoutSeconds(context).coerceAtLeast(VaultCrypto.remainingLockoutSeconds(context))) }
    var savedPinLen by remember { mutableIntStateOf(context.getSharedPreferences("yamraj_lock_meta", android.content.Context.MODE_PRIVATE).getInt("pin_len", 0)) }
    var unlockSuccess by remember { mutableStateOf(false) }
    LaunchedEffect(activeMode, isSetup) { unlockSuccess = false }

    val bioStatus = remember { VaultCrypto.checkBiometricStatus(context) }
    val showBio = !isSetup && bioStatus.canPrompt && VaultCrypto.isFingerprintEnabled(context)

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            pin = ""
            password = ""
            msg = "Try again in ${lockoutSeconds}s"
            delay(1000L)
            lockoutSeconds = FastPinVerifier.remainingLockoutSeconds(context).coerceAtLeast(VaultCrypto.remainingLockoutSeconds(context))
            if (lockoutSeconds == 0) msg = null
        }
    }

    fun resetEntry() {
        pin = ""; confirmPin = ""; firstPattern = null; password = ""; confirmPass = ""; setupStep = 0; msg = null
    }

    fun tryBiometric() {
        msg = null
        VaultCrypto.authenticateWithBiometrics(
            context = context,
            title = "Unlock YAMRAJ REAL",
            subtitle = "Touch the fingerprint sensor",
            onSuccess = {
                when (val res = VaultCrypto.unlockOrInitWithHardwareAuth(context)) {
                    is com.yamraj.real.core.security.CryptoResult.Ok -> {
                        ctrl.sound(SoundEvent.CLICK)
                        if (!isSetup && activeMode == AppLockMode.PIN) unlockSuccess = true else onAuthenticated()
                    }
                    is com.yamraj.real.core.security.CryptoResult.Error -> msg = res.message
                }
            },
            onFallbackPin = { msg = "Enter ${activeMode.label}" },
            onError = { msg = it }
        )
    }

    fun handleUnlock(secret: String) {
        if (checking) return
        val waitSec = FastPinVerifier.remainingLockoutSeconds(context)
            .coerceAtLeast(VaultCrypto.remainingLockoutSeconds(context))
        if (waitSec > 0) {
            lockoutSeconds = waitSec.toInt()
            pin = ""
            password = ""
            msg = "Try again in ${waitSec}s"
            errorTrigger++
            return
        }
        checking = true
        if (!FastPinVerifier.hasCachedTag(context)) {
            msg = "Verifying..."
        }
        scope.launch {
            try {
                val res = FastPinVerifier.verifyAsync(context, secret) { raw ->
                    VaultCrypto.verifyAndUnlockWithCredential(context, raw)
                }
                when (res) {
                    FastPinVerifier.Result.Success -> {
                        msg = null
                        VaultCrypto.bindActiveDekToHardwareIfPossible(context)
                        ctrl.haptic(HapticKind.CLICK)
                        if (!isSetup) {
                        if (activeMode == AppLockMode.PIN) { context.getSharedPreferences("yamraj_lock_meta", android.content.Context.MODE_PRIVATE).edit().putInt("pin_len", secret.length).apply(); savedPinLen = secret.length }
                        unlockSuccess = true
                    } else onAuthenticated()
                    }
                    FastPinVerifier.Result.WrongPin -> {
                        msg = "Incorrect ${activeMode.label}"
                        ctrl.haptic(HapticKind.WARNING)
                        patternError = true
                        errorTrigger++
                        delay(420)
                        pin = ""
                        patternError = false
                    }
                    is FastPinVerifier.Result.LockedOut -> {
                        lockoutSeconds = res.remainingSeconds.toInt()
                        pin = ""
                        password = ""
                        msg = "Try again in ${res.remainingSeconds}s"
                        ctrl.haptic(HapticKind.WARNING)
                        pin = ""
                        patternError = true
                        errorTrigger++
                        delay(420)
                        patternError = false
                    }
                }
            } finally {
                checking = false
            }
        }
    }

    fun handleSave(secret: String) {
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                VaultCrypto.setAppCredential(context, activeMode, secret)
            }
            if (ok) {
                if (activeMode == AppLockMode.PIN) { context.getSharedPreferences("yamraj_lock_meta", android.content.Context.MODE_PRIVATE).edit().putInt("pin_len", secret.length).apply(); savedPinLen = secret.length }
                FastPinVerifier.cacheVerifiedPin(context, secret)
                VaultCrypto.bindActiveDekToHardwareIfPossible(context)
                ctrl.haptic(HapticKind.CLICK)
                onAuthenticated()
            } else {
                msg = "Invalid ${activeMode.label}"
            }
        }
    }

    if (!isSetup && activeMode == AppLockMode.PIN) {
        val isUnknownLen = savedPinLen !in 4..8
        val effectiveLen = if (isUnknownLen) 8 else savedPinLen
        NeumorphicShieldLockScreen(
            isDark = config.isDark,
            pinLength = effectiveLen,
            enteredPin = pin,
            accentColor = Color(config.accentColor),
            title = titleOverride ?: "Unlock App",
            subtitle = when {
                lockoutSeconds > 0 -> "Try again in ${lockoutSeconds}s"
                msg != null -> msg!!
                else -> YamrajLockCopy.ENTER_PIN
            },
            isError = patternError,
            isSuccess = unlockSuccess,
            isVerifying = checking,
            isLockedOut = lockoutSeconds > 0,
            isUnknownLength = isUnknownLen,
            showBiometric = showBio,
            bottomClearance = if ((titleOverride ?: "").contains("Labs", ignoreCase = true) || (titleOverride ?: "").contains("Vault", ignoreCase = true)) 88.dp else 0.dp,
            onDigit = { d -> if (!checking && !unlockSuccess && lockoutSeconds == 0 && pin.length < effectiveLen) { pin += d; if (!isUnknownLen && pin.length == effectiveLen) handleUnlock(pin) } },
            onBackspace = { if (!checking && !unlockSuccess && lockoutSeconds == 0 && pin.isNotEmpty()) pin = pin.dropLast(1) },
            onClearAll = { if (!checking && !unlockSuccess && lockoutSeconds == 0) pin = "" },
            onSubmitClick = { if (!checking && !unlockSuccess && lockoutSeconds == 0 && pin.length >= 4) handleUnlock(pin) },
            onBiometricClick = { if (!unlockSuccess) tryBiometric() },
            onFadeToBlackComplete = { onAuthenticated() }
        )
        return
    }

    if (!isSetup && activeMode == AppLockMode.PATTERN) {
        var patCount by remember { mutableIntStateOf(0) }
        val titleText = titleOverride ?: YamrajLockCopy.UNLOCK_APP
        val isTabLock = titleText.contains("Labs", ignoreCase = true) ||
            titleText.contains("Vault", ignoreCase = true) ||
            titleText.contains("Jarvis", ignoreCase = true) ||
            titleText.contains("Notes", ignoreCase = true) ||
            titleText.contains("Tools", ignoreCase = true) ||
            titleText.contains("Network", ignoreCase = true) ||
            titleText.contains("Battery", ignoreCase = true) ||
            titleText.contains("Torch", ignoreCase = true)
        val tabClear = if (isTabLock) 88.dp else 0.dp
        NeumorphicAuthShell(
            isDark = config.isDark,
            accentColor = Color(config.accentColor),
            title = titleText,
            subtitle = when {
                lockoutSeconds > 0 -> YamrajLockCopy.retryIn(lockoutSeconds)
                msg != null -> msg!!
                else -> YamrajLockCopy.DRAW_PATTERN
            },
            progress = (patCount / 4f).coerceIn(0f, 1f),
            isError = patternError,
            isSuccess = unlockSuccess,
            isVerifying = checking,
            isLockedOut = lockoutSeconds > 0,
            bottomClearance = tabClear,
            onUnlockTransitionComplete = {
                onAuthenticated()
            },
            footerContent = if (showBio) {
                {
                    NeumorphicFingerprintKeycap(
                        isDark = config.isDark,
                        accentColor = Color(config.accentColor),
                        width = if (tabClear > 0.dp) 68.dp else 72.dp,
                        height = if (tabClear > 0.dp) 58.dp else 62.dp,
                        cornerRadius = 18.dp,
                        onClick = { if (!unlockSuccess && !checking) tryBiometric() }
                    )
                }
            } else null
        ) {
            NeumorphicPatternPad(
                isDark = config.isDark,
                accentColor = Color(config.accentColor),
                isError = patternError,
                isSuccess = unlockSuccess,
                enabled = !checking && !unlockSuccess && lockoutSeconds == 0,
                indexOffset = 0,
                onProgressChange = { patCount = it },
                onPatternComplete = { pat ->
                    if (checking || unlockSuccess || lockoutSeconds > 0) return@NeumorphicPatternPad
                    if (pat.split("-").size < 4) {
                        msg = YamrajLockCopy.PATTERN_TOO_SHORT
                        patternError = true
                        scope.launch { delay(420); patternError = false }
                        return@NeumorphicPatternPad
                    }
                    msg = null
                    handleUnlock(pat)
                }
            )
        }
        return
    }

    if (!isSetup && activeMode == AppLockMode.PASSWORD) {
        val titleText = titleOverride ?: YamrajLockCopy.UNLOCK_APP
        val isTabLock = titleText.contains("Labs", ignoreCase = true) ||
            titleText.contains("Vault", ignoreCase = true) ||
            titleText.contains("Jarvis", ignoreCase = true) ||
            titleText.contains("Notes", ignoreCase = true) ||
            titleText.contains("Tools", ignoreCase = true) ||
            titleText.contains("Network", ignoreCase = true) ||
            titleText.contains("Battery", ignoreCase = true) ||
            titleText.contains("Torch", ignoreCase = true)
        val tabClear = if (isTabLock) 88.dp else 0.dp
        NeumorphicAuthShell(
            isDark = config.isDark,
            accentColor = Color(config.accentColor),
            title = titleText,
            subtitle = when {
                lockoutSeconds > 0 -> YamrajLockCopy.retryIn(lockoutSeconds)
                msg != null -> msg!!
                else -> YamrajLockCopy.ENTER_PASSWORD
            },
            progress = (password.length / 8f).coerceIn(0f, 1f),
            isError = patternError,
            isSuccess = unlockSuccess,
            isVerifying = checking,
            isLockedOut = lockoutSeconds > 0,
            bottomClearance = tabClear,
            onUnlockTransitionComplete = {
                onAuthenticated()
            }
        ) {
            NeumorphicPasswordField(
                isDark = config.isDark,
                accentColor = Color(config.accentColor),
                value = password,
                placeholder = YamrajLockCopy.ENTER_PASSWORD,
                enabled = !checking && !unlockSuccess && lockoutSeconds == 0,
                onValueChange = { password = it.take(64); msg = null },
                onSubmit = {
                    if (!checking && !unlockSuccess && lockoutSeconds == 0 && password.isNotEmpty()) {
                        handleUnlock(password)
                    }
                }
            )
            Spacer(Modifier.height(14.dp))
            NeumorphicPasswordActionRow(
                isDark = config.isDark,
                accentColor = Color(config.accentColor),
                unlockText = if (checking) YamrajLockCopy.VERIFYING else YamrajLockCopy.UNLOCK,
                unlockEnabled = !checking && !unlockSuccess && lockoutSeconds == 0 && password.isNotEmpty(),
                showBiometric = showBio,
                onBiometricClick = { if (!unlockSuccess && !checking) tryBiometric() },
                onUnlockClick = {
                    if (!checking && !unlockSuccess && lockoutSeconds == 0 && password.isNotEmpty()) {
                        handleUnlock(password)
                    }
                }
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .yamrajSurface(config, shape = RoundedCornerShape(28.dp), elevated = true, alphaFloor = 0f)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = titleOverride ?: if (isSetup) {
                if (setupStep == 0) "Set Dedicated ${activeMode.label}" else "Confirm ${activeMode.label}"
            } else "Enter ${activeMode.label}",
            style = MaterialTheme.typography.titleLarge,
            color = Color(config.textPrimary),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isSetup) "Separate from your phone screen lock" else when (activeMode) { AppLockMode.PIN -> "Enter PIN"; AppLockMode.PATTERN -> "Draw pattern"; AppLockMode.PASSWORD -> "Enter password" },
            style = MaterialTheme.typography.bodySmall,
            color = Color(config.textSecondary),
            textAlign = TextAlign.Center
        )

        if (isSetup) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLockMode.entries.forEach { mode ->
                    YamrajChip(mode.label, activeMode == mode, {
                        activeMode = mode
                        resetEntry()
                    })
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        when (activeMode) {
            AppLockMode.PIN -> {
                val activeVal = if (isSetup && setupStep == 1) confirmPin else pin
                YamrajPinPad(
                    pin = activeVal,
                    errorTrigger = errorTrigger,
                    showBiometric = showBio,
                    onBiometric = { tryBiometric() },
                    onDigit = { d ->
                        msg = null
                        if (isSetup && setupStep == 1) confirmPin += d else pin += d
                    },
                    onBackspace = {
                        if (isSetup && setupStep == 1) confirmPin = confirmPin.dropLast(1)
                        else pin = pin.dropLast(1)
                    }
                )
            }
            AppLockMode.PATTERN -> {
                YamrajPatternLock(
                    isError = patternError,
                    onPatternComplete = { pat ->
                        val count = pat.split("-").size
                        if (count < 4) {
                            msg = "Connect at least 4 dots"
                            patternError = true
                            scope.launch { delay(380); patternError = false }
                            return@YamrajPatternLock
                        }
                        msg = null
                        if (isSetup) {
                            if (setupStep == 0) {
                                firstPattern = pat
                                setupStep = 1
                            } else if (pat == firstPattern) {
                                handleSave(pat)
                            } else {
                                msg = "Patterns do not match"
                                patternError = true
                                scope.launch { delay(420); patternError = false }
                            }
                        } else {
                            handleUnlock(pat)
                        }
                    }
                )
                if (showBio) {
                    Spacer(Modifier.height(12.dp))
                    YamrajPrimaryButton("Fingerprint", { tryBiometric() }, icon = YamrajIcons.Fingerprint, outlined = true, modifier = Modifier.fillMaxWidth())
                }
            }
            AppLockMode.PASSWORD -> {
                if (isSetup) {
                    YamrajSecretField(
                        value = password,
                        onValueChange = { password = it.take(64); msg = null },
                        placeholder = "Create Password (min 4 chars)",
                        showStrength = true
                    )
                    Spacer(Modifier.height(10.dp))
                    YamrajSecretField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it.take(64); msg = null },
                        placeholder = "Confirm Password"
                    )
                } else {
                    YamrajSecretField(
                        value = password,
                        onValueChange = { password = it.take(64); msg = null },
                        placeholder = "Enter password"
                    )
                    if (showBio) {
                        Spacer(Modifier.height(10.dp))
                        YamrajPrimaryButton("Fingerprint", { tryBiometric() }, icon = YamrajIcons.Fingerprint, outlined = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (!msg.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = msg ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = Color(config.dangerColor),
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showCancel) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
            }
            if (activeMode != AppLockMode.PATTERN) {
                YamrajPrimaryButton(
                    text = if (isSetup) {
                        if (activeMode == AppLockMode.PIN && setupStep == 0) "Next" else "Save"
                    } else "Unlock",
                    onClick = {
                        when (activeMode) {
                            AppLockMode.PIN -> {
                                if (isSetup) {
                                    if (setupStep == 0) {
                                        if (pin.length < 4) { msg = "Enter at least 4 digits"; errorTrigger++; return@YamrajPrimaryButton }
                                        setupStep = 1; msg = null
                                    } else {
                                        if (confirmPin != pin) { msg = "PINs do not match"; confirmPin = ""; errorTrigger++; return@YamrajPrimaryButton }
                                        handleSave(pin)
                                    }
                                } else {
                                    if (pin.length < 4) { msg = "Enter your PIN"; errorTrigger++; return@YamrajPrimaryButton }
                                    handleUnlock(pin)
                                }
                            }
                            AppLockMode.PASSWORD -> {
                                if (isSetup) {
                                    if (password.length < 4) { msg = "Min 4 characters required"; return@YamrajPrimaryButton }
                                    if (password != confirmPass) { msg = "Passwords do not match"; return@YamrajPrimaryButton }
                                    handleSave(password)
                                } else {
                                    if (password.isEmpty()) { msg = "Enter your password"; return@YamrajPrimaryButton }
                                    handleUnlock(password)
                                }
                            }
                            AppLockMode.PATTERN -> Unit
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
fun YamrajAppLockOverlay(onUnlocked: () -> Unit) {
    val config = LocalYamrajConfig.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(config.bgColor)),
        contentAlignment = Alignment.Center
    ) {
        YamrajAuthModal(
            isSetup = false,
            titleOverride = "Unlock App",
            showCancel = false,
            onAuthenticated = onUnlocked
        )
    }
}

package com.yamraj.real.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private val AuthEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val AuthEaseExit = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Official production lock wording shared across PIN, Pattern, and Password modes.
 */
object YamrajLockCopy {
    const val UNLOCK_APP = "Unlock App"
    const val ENTER_PIN = "Enter PIN"
    const val DRAW_PATTERN = "Draw pattern"
    const val ENTER_PASSWORD = "Enter password"
    const val UNLOCK = "Unlock"
    const val VERIFYING = "Verifying\u2026"
    const val UNLOCKED = "Unlocked"
    const val FINGERPRINT = "Fingerprint"
    const val PATTERN_TOO_SHORT = "Connect at least 4 dots"
    fun retryIn(seconds: Int): String = "Try again in ${seconds}s"
}

/**
 * Unified tactile haptics and zero-asset synthesized audio feedback.
 * Respects device ringer mode and system touch-sound preference.
 */
object YamrajLockFeedback {

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun vibrator(context: Context): Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    private fun canPlaySound(context: Context): Boolean = try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerOk = am == null || am.ringerMode == AudioManager.RINGER_MODE_NORMAL
        val sysSoundsOk = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SOUND_EFFECTS_ENABLED,
            1
        ) == 1
        ringerOk && sysSoundsOk
    } catch (_: Throwable) {
        false
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun tick(view: View, context: Context, withSound: Boolean = true) {
        try {
            val vib = vibrator(context)
            if (vib != null && vib.hasVibrator()) {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                        vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                        vib.vibrate(VibrationEffect.createOneShot(9L, 70))
                    else ->
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        } catch (_: Throwable) {
            try { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } catch (_: Throwable) {}
        }
        if (withSound && canPlaySound(context)) {
            playSynth(sampleRate = 22050) { i, sr ->
                val t = i.toDouble() / sr
                if (t > 0.015) return@playSynth null
                val freq = 660.0 - (240.0 * (t / 0.015))
                val env = exp(-t * 210.0)
                sin(2.0 * PI * freq * t) * env * 0.14
            }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun press(view: View, context: Context, withSound: Boolean = true) {
        try {
            val vib = vibrator(context)
            if (vib != null && vib.hasVibrator()) {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                        vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                        vib.vibrate(VibrationEffect.createOneShot(14L, 120))
                    else ->
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
        } catch (_: Throwable) {
            try { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } catch (_: Throwable) {}
        }
        if (withSound && canPlaySound(context)) {
            playSynth(sampleRate = 22050) { i, sr ->
                val t = i.toDouble() / sr
                if (t > 0.020) return@playSynth null
                val freq = 520.0 - (180.0 * (t / 0.020))
                val env = exp(-t * 160.0)
                sin(2.0 * PI * freq * t) * env * 0.17
            }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun error(view: View, context: Context) {
        try {
            val vib = vibrator(context)
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val timings = longArrayOf(0L, 38L, 58L, 46L)
                    val amps = intArrayOf(0, 180, 0, 210)
                    vib.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
                } else {
                    vib.vibrate(longArrayOf(0L, 40L, 60L, 45L), -1)
                }
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        } catch (_: Throwable) {
            try { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
        }
        if (canPlaySound(context)) {
            playSynth(sampleRate = 22050) { i, sr ->
                val t = i.toDouble() / sr
                if (t > 0.165) return@playSynth null
                val env = when {
                    t < 0.065 -> sin(PI * (t / 0.065)) * 0.85
                    t < 0.090 -> 0.0
                    else -> sin(PI * ((t - 0.090) / 0.075))
                }
                val freq = if (t < 0.080) 215.0 else 172.0
                sin(2.0 * PI * freq * t) * env * 0.19
            }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun success(view: View, context: Context) {
        try {
            val vib = vibrator(context)
            if (vib != null && vib.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val timings = longArrayOf(0L, 18L, 48L, 26L)
                    val amps = intArrayOf(0, 110, 0, 185)
                    vib.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
                } else {
                    vib.vibrate(longArrayOf(0L, 18L, 48L, 26L), -1)
                }
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
        } catch (_: Throwable) {
            try { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } catch (_: Throwable) {}
        }
        if (canPlaySound(context)) {
            playSynth(sampleRate = 22050) { i, sr ->
                val t = i.toDouble() / sr
                if (t > 0.21) return@playSynth null
                val tone1 = if (t <= 0.11) {
                    sin(2.0 * PI * 523.25 * t) * exp(-t * 24.0) * 0.72
                } else 0.0
                val tone2 = if (t >= 0.065) {
                    val dt = t - 0.065
                    sin(2.0 * PI * 783.99 * dt) * exp(-dt * 18.0) * 0.85
                } else 0.0
                (tone1 + tone2) * 0.18
            }
        }
    }

    private fun playSynth(sampleRate: Int, generator: (Int, Int) -> Double?) {
        thread(start = true, isDaemon = true, name = "yamraj-lock-sfx") {
            var track: AudioTrack? = null
            try {
                val maxSamples = (sampleRate * 0.25).toInt()
                val pcm = ShortArray(maxSamples)
                var count = 0
                for (i in 0 until maxSamples) {
                    val sample = generator(i, sampleRate) ?: break
                    pcm[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                    count++
                }
                if (count <= 0) return@thread
                val byteCount = count * 2
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    val format = AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                    track = AudioTrack.Builder()
                        .setAudioAttributes(attrs)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(byteCount)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    track.write(pcm, 0, count)
                    track.play()
                    Thread.sleep((count * 1000L / sampleRate) + 45L)
                }
            } catch (_: Throwable) {
                // Silent fail on restricted devices
            } finally {
                try { track?.stop() } catch (_: Throwable) {}
                try { track?.release() } catch (_: Throwable) {}
            }
        }
    }
}

private data class NeumorphicPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val keySurfaceTop: Color,
    val keySurfaceBottom: Color,
    val wellFill: Color,
    val lightShadow: Color,
    val darkShadow: Color,
    val innerLight: Color,
    val innerDark: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val trackColor: Color
)

@Composable
private fun rememberNeumorphicPalette(isDark: Boolean): NeumorphicPalette = remember(isDark) {
    if (isDark) {
        NeumorphicPalette(
            bgTop = Color(0xFF191B22),
            bgBottom = Color(0xFF101116),
            surface = Color(0xFF1B1D24),
            keySurfaceTop = Color(0xFF21242D),
            keySurfaceBottom = Color(0xFF171920),
            wellFill = Color(0xFF12141A),
            lightShadow = Color(0xFF2C3140),
            darkShadow = Color(0xFF06070A),
            innerLight = Color.White.copy(alpha = 0.085f),
            innerDark = Color.Black.copy(alpha = 0.72f),
            rimTop = Color.White.copy(alpha = 0.10f),
            rimBottom = Color.Black.copy(alpha = 0.44f),
            textPrimary = Color(0xFFF3F4F6),
            textSecondary = Color(0xFF9CA3AF),
            trackColor = Color.White.copy(alpha = 0.075f)
        )
    } else {
        NeumorphicPalette(
            bgTop = Color(0xFFF6F7FB),
            bgBottom = Color(0xFFE9ECF2),
            surface = Color(0xFFF0F2F6),
            keySurfaceTop = Color(0xFFF7F8FB),
            keySurfaceBottom = Color(0xFFE6E9F0),
            wellFill = Color(0xFFE5E8F0),
            lightShadow = Color(0xFFFFFFFF),
            darkShadow = Color(0xFFBCC3D1),
            innerLight = Color.White.copy(alpha = 0.92f),
            innerDark = Color(0xFFAEB6C8).copy(alpha = 0.62f),
            rimTop = Color.White.copy(alpha = 0.95f),
            rimBottom = Color(0xFFC0C7D6).copy(alpha = 0.48f),
            textPrimary = Color(0xFF111827),
            textSecondary = Color(0xFF6B7280),
            trackColor = Color(0xFF111827).copy(alpha = 0.065f)
        )
    }
}

/**
 * Full-screen unified soft-3D neumorphic shell shared by Pattern and Password locks.
 * Matches the outer PIN lock colors, depth, concentric shield, haptics, sounds,
 * and smooth dissolve unlock animation (zero cold-start flash, zero hard cut).
 */
@Composable
fun NeumorphicAuthShell(
    isDark: Boolean,
    accentColor: Color,
    title: String,
    subtitle: String,
    progress: Float = 0f,
    isError: Boolean = false,
    isSuccess: Boolean = false,
    isVerifying: Boolean = false,
    isLockedOut: Boolean = false,
    bottomClearance: Dp = 0.dp,
    onUnlockTransitionComplete: (() -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val effectiveBottomClearance = if (isImeVisible) 0.dp else bottomClearance
    val isCompact = bottomClearance > 0.dp

    // Background is 100% opaque on frame 0 so private content never flashes on cold open.
    // Only inner content eases in crisply; on unlock success the entire overlay dissolves smoothly.
    var contentEntered by remember { mutableStateOf(false) }
    var exitStarted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentEntered = true }

    val enterShiftTarget = with(density) { 16.dp.toPx() }
    val enterAlpha by animateFloatAsState(
        targetValue = if (contentEntered) 1f else 0f,
        animationSpec = tween(230, easing = AuthEaseOut),
        label = "enterAlpha"
    )
    val enterShiftPx by animateFloatAsState(
        targetValue = if (contentEntered) 0f else enterShiftTarget,
        animationSpec = tween(270, easing = AuthEaseOut),
        label = "enterShift"
    )
    val enterScale by animateFloatAsState(
        targetValue = if (contentEntered) 1f else 0.975f,
        animationSpec = tween(270, easing = AuthEaseOut),
        label = "enterScale"
    )

    val exitAlpha by animateFloatAsState(
        targetValue = if (exitStarted) 0f else 1f,
        animationSpec = tween(300, easing = AuthEaseExit),
        label = "exitAlpha"
    )
    val exitScale by animateFloatAsState(
        targetValue = if (exitStarted) 1.035f else 1f,
        animationSpec = tween(300, easing = AuthEaseExit),
        label = "exitScale"
    )

    val checkDraw = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(isError) {
        if (isError) {
            YamrajLockFeedback.error(view, context)
            for (v in listOf(15f, -15f, 11f, -11f, 6f, -6f, 0f)) {
                shake.animateTo(v, tween(42, easing = LinearEasing))
            }
        }
    }

    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            YamrajLockFeedback.success(view, context)
            checkDraw.snapTo(0f)
            checkDraw.animateTo(1f, tween(290, easing = AuthEaseOut))
            delay(165L)
            if (onUnlockTransitionComplete != null) {
                exitStarted = true
                delay(305L)
                onUnlockTransitionComplete()
            }
        } else {
            if (!exitStarted) {
                checkDraw.snapTo(0f)
            }
        }
    }

    val ringColor by animateColorAsState(
        when {
            isSuccess -> Color(0xFF10B981)
            isError || isLockedOut -> Color(0xFFEF4444)
            else -> accentColor
        },
        tween(200),
        label = "ringColor"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = when {
            isSuccess || isError || isLockedOut -> 1f
            else -> progress.coerceIn(0f, 1f)
        },
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "ringProgress"
    )

    val infinite = rememberInfiniteTransition(label = "shieldAmbient")
    val verifySweepStart by infinite.animateFloat(
        initialValue = -90f,
        targetValue = 270f,
        animationSpec = infiniteRepeatable(tween(880, easing = LinearEasing), RepeatMode.Restart),
        label = "verifySweep"
    )
    val idleGlow by infinite.animateFloat(
        initialValue = 0.80f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            tween(1800, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
            RepeatMode.Reverse
        ),
        label = "idleGlow"
    )

    val badgeSize = if (isCompact) 112.dp else 128.dp
    val innerDiscSize = if (isCompact) 68.dp else 76.dp
    val shieldPathLeft = remember { Path() }
    val shieldPathRight = remember { Path() }
    val shieldPathOutline = remember { Path() }
    val checkPath = remember { Path() }
    val checkOut = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(99f)
            .graphicsLayer {
                alpha = exitAlpha
                scaleX = exitScale
                scaleY = exitScale
            }
            .background(Brush.linearGradient(listOf(pal.bgTop, pal.bgBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(
                    top = if (isImeVisible) 12.dp else if (isCompact) 18.dp else 32.dp,
                    bottom = if (isImeVisible) 14.dp else if (isCompact) 18.dp + effectiveBottomClearance else 32.dp
                )
                .graphicsLayer {
                    alpha = enterAlpha
                    translationY = enterShiftPx
                    scaleX = enterScale
                    scaleY = enterScale
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isImeVisible) Arrangement.Center else Arrangement.SpaceBetween
        ) {
            if (!isImeVisible) {
                Spacer(Modifier.height(2.dp))
            }

            // Concentric soft-3D shield disc matching PIN lock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }
            ) {
                val activeOuter = if (isImeVisible) 96.dp else badgeSize
                val activeInner = if (isImeVisible) 58.dp else innerDiscSize
                Box(
                    modifier = Modifier
                        .size(activeOuter)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        ringColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                                        Color.Transparent
                                    ),
                                    radius = size.maxDimension * 0.78f
                                )
                            )
                        }
                        .nmRaised(activeOuter / 2, true, pal, if (isCompact) 8.dp else 10.dp, if (isCompact) 16.dp else 20.dp)
                        .background(Brush.linearGradient(listOf(pal.keySurfaceTop, pal.keySurfaceBottom)), CircleShape)
                        .border(1.dp, Brush.verticalGradient(listOf(pal.rimTop, pal.rimBottom)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(if (isImeVisible) 8.dp else 10.dp)) {
                        val sw = (if (isImeVisible) 5.5.dp else if (isCompact) 6.5.dp else 7.dp).toPx()
                        // Recessed milled track ring
                        drawArc(
                            brush = Brush.linearGradient(listOf(pal.innerDark.copy(alpha = 0.45f), pal.innerLight.copy(alpha = 0.35f))),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = sw + 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = pal.trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                        val startA = if (isVerifying) verifySweepStart else -90f
                        val sweepA = if (isVerifying) 115f else animatedProgress * 360f
                        if (sweepA > 1f) {
                            drawArc(
                                color = ringColor.copy(alpha = 0.28f),
                                startAngle = startA,
                                sweepAngle = sweepA,
                                useCenter = false,
                                style = Stroke(width = sw + 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = startA,
                                sweepAngle = sweepA,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(activeInner)
                            .nmRaised(activeInner / 2, true, pal, 5.dp, 11.dp)
                            .background(Brush.linearGradient(listOf(pal.keySurfaceTop, pal.keySurfaceBottom)), CircleShape)
                            .border(0.9.dp, Brush.verticalGradient(listOf(pal.rimTop, pal.rimBottom)), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(if (isImeVisible) 24.dp else if (isCompact) 28.dp else 32.dp)) {
                            val w = size.width; val h = size.height
                            if (isSuccess) {
                                checkPath.reset()
                                checkPath.moveTo(w * 0.20f, h * 0.53f)
                                checkPath.lineTo(w * 0.41f, h * 0.74f)
                                checkPath.lineTo(w * 0.82f, h * 0.29f)
                                pathMeasure.setPath(checkPath, false)
                                checkOut.reset()
                                pathMeasure.getSegment(0f, pathMeasure.length * checkDraw.value, checkOut, true)
                                drawPath(
                                    checkOut,
                                    color = ringColor.copy(alpha = 0.30f),
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    checkOut,
                                    color = ringColor,
                                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            } else {
                                shieldPathLeft.reset()
                                shieldPathLeft.moveTo(w * 0.50f, h * 0.08f)
                                shieldPathLeft.lineTo(w * 0.13f, h * 0.24f)
                                shieldPathLeft.lineTo(w * 0.13f, h * 0.52f)
                                shieldPathLeft.cubicTo(w * 0.13f, h * 0.74f, w * 0.32f, h * 0.88f, w * 0.50f, h * 0.94f)
                                shieldPathLeft.close()

                                shieldPathRight.reset()
                                shieldPathRight.moveTo(w * 0.50f, h * 0.08f)
                                shieldPathRight.lineTo(w * 0.87f, h * 0.24f)
                                shieldPathRight.lineTo(w * 0.87f, h * 0.52f)
                                shieldPathRight.cubicTo(w * 0.87f, h * 0.74f, w * 0.68f, h * 0.88f, w * 0.50f, h * 0.94f)
                                shieldPathRight.close()

                                shieldPathOutline.reset()
                                shieldPathOutline.moveTo(w * 0.50f, h * 0.08f)
                                shieldPathOutline.lineTo(w * 0.87f, h * 0.24f)
                                shieldPathOutline.lineTo(w * 0.87f, h * 0.52f)
                                shieldPathOutline.cubicTo(w * 0.87f, h * 0.74f, w * 0.68f, h * 0.88f, w * 0.50f, h * 0.94f)
                                shieldPathOutline.cubicTo(w * 0.32f, h * 0.88f, w * 0.13f, h * 0.74f, w * 0.13f, h * 0.52f)
                                shieldPathOutline.lineTo(w * 0.13f, h * 0.24f)
                                shieldPathOutline.close()

                                drawPath(shieldPathLeft, color = ringColor.copy(alpha = 0.18f * idleGlow))
                                drawPath(shieldPathRight, color = ringColor.copy(alpha = 0.44f * idleGlow))
                                drawPath(
                                    shieldPathOutline,
                                    color = ringColor.copy(alpha = idleGlow),
                                    style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(if (isImeVisible) 12.dp else if (isCompact) 14.dp else 18.dp))
                Text(
                    text = title,
                    color = pal.textPrimary,
                    fontSize = if (isImeVisible) 20.sp else if (isCompact) 21.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isSuccess) YamrajLockCopy.UNLOCKED else subtitle,
                    color = when {
                        isSuccess -> Color(0xFF10B981)
                        isError || isLockedOut -> Color(0xFFEF4444)
                        else -> pal.textSecondary
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            if (isImeVisible) {
                Spacer(Modifier.height(22.dp))
            }

            // Center Mode Input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 368.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )

            // Footer (used cleanly by Pattern mode for matching keycap fingerprint button)
            if (!isImeVisible) {
                if (footerContent != null) {
                    footerContent()
                } else {
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

/**
 * Deeply carved 3x3 neumorphic pattern lock with pixel-accurate hit detection,
 * live shield progress callback, held error/success trail fade, and tick haptics.
 */
@Composable
fun NeumorphicPatternPad(
    isDark: Boolean,
    accentColor: Color,
    isError: Boolean = false,
    isSuccess: Boolean = false,
    enabled: Boolean = true,
    indexOffset: Int = 0,
    onProgressChange: (Int) -> Unit = {},
    onPatternComplete: (String) -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val context = LocalContext.current
    val view = LocalView.current

    val selected = remember { mutableStateListOf<Int>() }
    val heldTrail = remember { mutableStateListOf<Int>() }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    val trailAlpha = remember { Animatable(1f) }
    val padPaddingDp = 16.dp
    val padPaddingPx = with(LocalDensity.current) { padPaddingDp.toPx() }

    LaunchedEffect(isError) {
        if (isError && heldTrail.isNotEmpty()) {
            trailAlpha.snapTo(1f)
            delay(360L)
            trailAlpha.animateTo(0f, tween(220))
            heldTrail.clear()
            trailAlpha.snapTo(1f)
        }
    }

    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            trailAlpha.snapTo(1f)
        }
    }

    val activeColor by animateColorAsState(
        when {
            isSuccess -> Color(0xFF10B981)
            isError -> Color(0xFFEF4444)
            else -> accentColor
        },
        tween(160),
        label = "patCol"
    )

    val displayed = if (selected.isNotEmpty()) selected else heldTrail

    Box(
        modifier = Modifier
            .fillMaxWidth(0.86f)
            .widthIn(max = 296.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(28.dp))
            .background(pal.wellFill)
            .nmTrueInset(28.dp, pal, 7.dp)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(pal.rimBottom.copy(alpha = 0.55f), pal.rimTop.copy(alpha = 0.40f))),
                RoundedCornerShape(28.dp)
            )
            .pointerInput(enabled, padPaddingPx) {
                if (!enabled) return@pointerInput
                fun centerOf(index: Int): Offset {
                    val col = index % 3
                    val row = index / 3
                    val innerW = (size.width - padPaddingPx * 2f).coerceAtLeast(1f)
                    val innerH = (size.height - padPaddingPx * 2f).coerceAtLeast(1f)
                    return Offset(
                        padPaddingPx + (innerW / 3f) * (col + 0.5f),
                        padPaddingPx + (innerH / 3f) * (row + 0.5f)
                    )
                }
                fun hitNode(pos: Offset): Int {
                    val innerW = (size.width - padPaddingPx * 2f).coerceAtLeast(1f)
                    val hitRadius = (innerW / 3f) * 0.43f
                    for (i in 0..8) {
                        val c = centerOf(i)
                        if (hypot((pos.x - c.x).toDouble(), (pos.y - c.y).toDouble()) <= hitRadius) {
                            return i
                        }
                    }
                    return -1
                }
                detectDragGestures(
                    onDragStart = { start ->
                        heldTrail.clear()
                        selected.clear()
                        dragPos = start
                        val idx = hitNode(start)
                        if (idx != -1) {
                            selected.add(idx)
                            onProgressChange(selected.size)
                            YamrajLockFeedback.tick(view, context, withSound = true)
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragPos = change.position
                        val idx = hitNode(change.position)
                        if (idx != -1 && idx !in selected) {
                            selected.add(idx)
                            onProgressChange(selected.size)
                            YamrajLockFeedback.tick(view, context, withSound = true)
                        }
                    },
                    onDragEnd = {
                        dragPos = null
                        if (selected.isNotEmpty()) {
                            heldTrail.clear()
                            heldTrail.addAll(selected)
                            val pat = selected.joinToString("-") { (it + indexOffset).toString() }
                            selected.clear()
                            onProgressChange(0)
                            onPatternComplete(pat)
                        }
                    },
                    onDragCancel = {
                        dragPos = null
                        selected.clear()
                        onProgressChange(0)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val innerW = (size.width - padPaddingPx * 2f).coerceAtLeast(1f)
            val innerH = (size.height - padPaddingPx * 2f).coerceAtLeast(1f)
            val cellW = innerW / 3f
            val cellH = innerH / 3f
            fun centerOf(index: Int): Offset = Offset(
                padPaddingPx + cellW * ((index % 3) + 0.5f),
                padPaddingPx + cellH * ((index / 3) + 0.5f)
            )

            // Draw glowing connecting lines with held error/success fade
            val lineAlpha = if (selected.isNotEmpty()) 1f else trailAlpha.value
            if (displayed.size > 1 && lineAlpha > 0.01f) {
                for (i in 0 until displayed.size - 1) {
                    val a = centerOf(displayed[i])
                    val b = centerOf(displayed[i + 1])
                    drawLine(
                        activeColor.copy(alpha = 0.24f * lineAlpha),
                        a,
                        b,
                        strokeWidth = 12.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        activeColor.copy(alpha = lineAlpha),
                        a,
                        b,
                        strokeWidth = 3.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            val currentDrag = dragPos
            if (selected.isNotEmpty() && currentDrag != null) {
                val last = centerOf(selected.last())
                val clamped = Offset(
                    currentDrag.x.coerceIn(padPaddingPx, size.width - padPaddingPx),
                    currentDrag.y.coerceIn(padPaddingPx, size.height - padPaddingPx)
                )
                drawLine(activeColor.copy(alpha = 0.52f), last, clamped, strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
            }

            // Draw 3x3 deeply concave circular wells and orb nodes
            val wellR = innerW * 0.088f
            for (i in 0..8) {
                val c = centerOf(i)
                val isActive = i in displayed && lineAlpha > 0.05f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) listOf(Color(0xFF07080C), Color(0xFF1E212B))
                        else listOf(Color(0xFFCFD6E2), Color(0xFFF6F8FC)),
                        center = Offset(c.x + wellR * 0.26f, c.y + wellR * 0.26f),
                        radius = wellR * 1.42f
                    ),
                    radius = wellR,
                    center = c
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(pal.innerDark.copy(alpha = 0.55f), pal.innerLight.copy(alpha = 0.45f)),
                        start = Offset(c.x - wellR, c.y - wellR),
                        end = Offset(c.x + wellR, c.y + wellR)
                    ),
                    radius = wellR,
                    center = c,
                    style = Stroke(width = 1.dp.toPx())
                )
                if (isActive) {
                    drawCircle(activeColor.copy(alpha = 0.24f * lineAlpha), radius = wellR * 1.18f, center = c)
                    drawCircle(activeColor.copy(alpha = lineAlpha), radius = wellR * 0.44f, center = c)
                    drawCircle(Color.White.copy(alpha = 0.88f * lineAlpha), radius = wellR * 0.17f, center = c)
                } else {
                    drawCircle(
                        color = if (isDark) Color(0xFF7B8394).copy(alpha = 0.72f) else Color(0xFF8B95A8),
                        radius = wellR * 0.25f,
                        center = c
                    )
                }
            }
        }
    }
}

/**
 * Deeply recessed inset password well matching the soft-3D neumorphic PIN boxes.
 */
@Composable
fun NeumorphicPasswordField(
    isDark: Boolean,
    accentColor: Color,
    value: String,
    placeholder: String = YamrajLockCopy.ENTER_PASSWORD,
    enabled: Boolean = true,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val context = LocalContext.current
    val view = LocalView.current
    var visible by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    val borderCol by animateColorAsState(
        when {
            focused || value.isNotEmpty() -> accentColor.copy(alpha = if (isDark) 0.55f else 0.60f)
            else -> pal.rimBottom.copy(alpha = 0.35f)
        },
        tween(180),
        label = "pwBorder"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(pal.wellFill)
            .nmTrueInset(18.dp, pal, 6.dp)
            .border(1.1.dp, borderCol, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LockVectorIcon(color = accentColor, modifier = Modifier.size(20.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = pal.textSecondary.copy(alpha = 0.80f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { if (enabled) onValueChange(it.take(64)) },
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = pal.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = if (visible) 0.sp else 1.5.sp
                    ),
                    cursorBrush = SolidColor(accentColor),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        YamrajLockFeedback.press(view, context)
                        onSubmit()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable {
                        visible = !visible
                        YamrajLockFeedback.tick(view, context, withSound = false)
                    },
                contentAlignment = Alignment.Center
            ) {
                EyeVectorIcon(
                    visible = visible,
                    color = pal.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Approved Password Action Row:
 * [ LEFT: Soft-3D raised rounded-square Fingerprint keycap (matching PIN keypad icon) ]
 * [ RIGHT: Wider soft-3D raised Unlock button ]
 * Never gets squished or overlapped when the keyboard opens!
 */
@Composable
fun NeumorphicPasswordActionRow(
    isDark: Boolean,
    accentColor: Color,
    unlockText: String = YamrajLockCopy.UNLOCK,
    unlockEnabled: Boolean = true,
    showBiometric: Boolean = true,
    onBiometricClick: () -> Unit,
    onUnlockClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBiometric) {
            NeumorphicFingerprintKeycap(
                isDark = isDark,
                accentColor = accentColor,
                width = 62.dp,
                height = 58.dp,
                onClick = onBiometricClick
            )
        }
        NeumorphicUnlockButton(
            isDark = isDark,
            accentColor = accentColor,
            text = unlockText,
            enabled = unlockEnabled,
            onClick = onUnlockClick,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Soft-3D raised rounded rectangle Unlock keycap matching the matte PIN keypad surface.
 */
@Composable
fun NeumorphicUnlockButton(
    isDark: Boolean,
    accentColor: Color,
    text: String = YamrajLockCopy.UNLOCK,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = rememberNeumorphicPalette(isDark)
    val context = LocalContext.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.965f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "uScale")
    val dip by animateDpAsState(if (pressed && enabled) 1.5.dp else 0.dp, spring(stiffness = Spring.StiffnessHigh), label = "uDip")
    val shape = RoundedCornerShape(18.dp)

    val borderBrush = if (enabled) {
        Brush.verticalGradient(
            listOf(
                accentColor.copy(alpha = if (isDark) 0.45f else 0.55f),
                pal.rimBottom
            )
        )
    } else {
        Brush.verticalGradient(listOf(pal.rimTop.copy(alpha = 0.65f), pal.rimBottom.copy(alpha = 0.65f)))
    }

    Box(
        modifier = modifier
            .height(58.dp)
            .scale(scale)
            .nmRaised(18.dp, false, pal, if (pressed && enabled) 2.dp else 6.dp, if (pressed && enabled) 5.dp else 12.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(pal.keySurfaceTop, pal.keySurfaceBottom)))
            .border(1.dp, borderBrush, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    YamrajLockFeedback.press(view, context)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) pal.textPrimary else pal.textSecondary.copy(alpha = 0.72f),
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.offset(y = dip)
        )
    }
}

/**
 * Matching soft-3D raised rounded-square Fingerprint keycap (used on LEFT in Password row
 * and centered above dock in Pattern mode). Exact blue fingerprint icon silhouette from PIN keypad.
 */
@Composable
fun NeumorphicFingerprintKeycap(
    isDark: Boolean,
    accentColor: Color,
    width: Dp = 68.dp,
    height: Dp = 60.dp,
    cornerRadius: Dp = 18.dp,
    onClick: () -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val context = LocalContext.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "fpScale")
    val dip by animateDpAsState(if (pressed) 1.5.dp else 0.dp, spring(stiffness = Spring.StiffnessHigh), label = "fpDip")
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = Modifier
            .requiredSize(width = width, height = height)
            .scale(scale)
            .nmRaised(cornerRadius, false, pal, if (pressed) 2.dp else 6.dp, if (pressed) 5.dp else 12.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(pal.keySurfaceTop, pal.keySurfaceBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(pal.rimTop, pal.rimBottom)), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    YamrajLockFeedback.press(view, context, withSound = true)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        PinMatchedFingerprintIcon(
            color = accentColor,
            modifier = Modifier
                .size(28.dp)
                .offset(y = dip)
        )
    }
}


@Composable
fun NeumorphicFingerprintPill(
    isDark: Boolean,
    accentColor: Color,
    label: String = YamrajLockCopy.FINGERPRINT,
    height: Dp = 56.dp,
    cornerRadius: Dp = 18.dp,
    onClick: () -> Unit
) {
    val pal = rememberNeumorphicPalette(isDark)
    val context = LocalContext.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(stiffness = Spring.StiffnessHigh),
        label = "fpPillScale"
    )
    val dip by animateDpAsState(
        if (pressed) 1.5.dp else 0.dp,
        spring(stiffness = Spring.StiffnessHigh),
        label = "fpPillDip"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth(0.76f)
            .widthIn(max = 280.dp)
            .height(height)
            .scale(scale)
            .nmRaised(cornerRadius, false, pal, if (pressed) 2.dp else 6.dp, if (pressed) 5.dp else 12.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(pal.keySurfaceTop, pal.keySurfaceBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(pal.rimTop, pal.rimBottom)), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    YamrajLockFeedback.press(view, context, withSound = true)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.offset(y = dip),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PinMatchedFingerprintIcon(color = accentColor, modifier = Modifier.size(26.dp))
            Text(
                text = label,
                color = pal.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun LockVectorIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = 2.dp.toPx()
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.12f),
            size = Size(w * 0.44f, h * 0.42f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.42f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        drawCircle(Color.White.copy(alpha = 0.88f), radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.64f))
    }
}

@Composable
private fun EyeVectorIcon(visible: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val sw = 1.9.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.14f, w * 0.90f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.86f, w * 0.10f, h * 0.50f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = sw, join = StrokeJoin.Round))
        drawCircle(color = color, radius = w * 0.11f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = sw))
        if (!visible) {
            drawLine(color, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.82f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

/**
 * Exact matching blue fingerprint ridge silhouette used on the outer PIN keypad keycap,
 * centered cleanly with safe padding so zero strokes ever clip.
 */
@Composable
private fun PinMatchedFingerprintIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val cx = w * 0.50f; val cy = h * 0.51f
        val sw = 2.05.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        fun arc(rx: Float, ry: Float, start: Float, sweep: Float) {
            drawArc(
                color = color,
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
                style = stroke
            )
        }
        drawLine(color, Offset(cx, cy - h * 0.08f), Offset(cx, cy + h * 0.15f), sw, StrokeCap.Round)
        arc(w * 0.13f, h * 0.16f, -155f, 200f)
        arc(w * 0.23f, h * 0.26f, -165f, 240f)
        arc(w * 0.33f, h * 0.35f, -150f, 130f)
        arc(w * 0.33f, h * 0.35f, 10f, 105f)
        arc(w * 0.41f, h * 0.42f, -130f, 80f)
        arc(w * 0.41f, h * 0.42f, -15f, 82f)
    }
}

private fun Modifier.nmRaised(
    cornerRadius: Dp,
    isCircle: Boolean,
    pal: NeumorphicPalette,
    elevation: Dp,
    blur: Dp
): Modifier = drawBehind {
    val offsetPx = elevation.toPx()
    val blurPx = blur.toPx()
    val radiusPx = if (isCircle) size.minDimension / 2f else cornerRadius.toPx()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                isAntiAlias = true
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            paint.color = pal.darkShadow.copy(alpha = 0.72f).toArgb()
            canvas.nativeCanvas.drawRoundRect(
                offsetPx, offsetPx, size.width + offsetPx, size.height + offsetPx,
                radiusPx, radiusPx, paint
            )
            paint.color = pal.lightShadow.copy(alpha = 0.76f).toArgb()
            canvas.nativeCanvas.drawRoundRect(
                -offsetPx, -offsetPx, size.width - offsetPx, size.height - offsetPx,
                radiusPx, radiusPx, paint
            )
        }
    } else {
        drawRoundRect(pal.darkShadow.copy(alpha = 0.32f), Offset(offsetPx * 0.65f, offsetPx * 0.65f), size, CornerRadius(radiusPx))
        drawRoundRect(pal.lightShadow.copy(alpha = 0.42f), Offset(-offsetPx * 0.55f, -offsetPx * 0.55f), size, CornerRadius(radiusPx))
    }
}

/**
 * True clipped inner shadow (CSS box-shadow: inset) drawn over the well fill
 * so Pattern pad and Password field genuinely feel carved inward in soft-3D.
 */
private fun Modifier.nmTrueInset(
    cornerRadius: Dp,
    pal: NeumorphicPalette,
    depth: Dp
): Modifier = drawWithContent {
    drawContent()
    val r = cornerRadius.toPx()
    val d = depth.toPx()
    val clipShape = Path().apply {
        addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(r, r)))
    }
    clipPath(clipShape, clipOp = ClipOp.Intersect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            drawIntoCanvas { canvas ->
                val strokeW = d * 2.1f
                val darkPaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    color = pal.innerDark.toArgb()
                    maskFilter = BlurMaskFilter(d * 1.35f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.nativeCanvas.drawRoundRect(
                    -d * 0.45f, -d * 0.45f, size.width + d * 1.35f, size.height + d * 1.35f,
                    r + d * 0.4f, r + d * 0.4f, darkPaint
                )
                val lightPaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW * 0.8f
                    color = pal.innerLight.toArgb()
                    maskFilter = BlurMaskFilter(d * 1.25f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.nativeCanvas.drawRoundRect(
                    -d * 1.35f, -d * 1.35f, size.width + d * 0.45f, size.height + d * 0.45f,
                    r + d * 0.4f, r + d * 0.4f, lightPaint
                )
            }
        } else {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(pal.innerDark.copy(alpha = 0.45f), Color.Transparent), 0f, d * 2f),
                cornerRadius = CornerRadius(r)
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(pal.innerDark.copy(alpha = 0.35f), Color.Transparent), 0f, d * 2f),
                cornerRadius = CornerRadius(r)
            )
        }
    }
}

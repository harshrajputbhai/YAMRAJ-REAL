package com.yamraj.real.ui.boot

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

object LaunchPrefs {
    private const val PREFS = "yamraj_launch_prefs"
    private const val KEY_UNLOCK_ANIM = "unlock_animation_enabled"

    fun isUnlockAnimationEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_UNLOCK_ANIM, true)

    fun setUnlockAnimationEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_UNLOCK_ANIM, enabled)
            .apply()
    }
}

enum class LaunchStage {
    BOOT_INTRO,
    LOCKED,
    UNLOCK_MORPH,
    HOME
}

@Composable
fun YamrajLaunchHost(
    appLockEnabled: Boolean,
    isAuthenticated: Boolean,
    playBootIntroOnColdStart: Boolean,
    playUnlockMorph: Boolean,
    reduceMotion: Boolean,
    lockContent: @Composable (onUnlockSuccess: () -> Unit) -> Unit,
    homeContent: @Composable (homeRevealed: Boolean) -> Unit
) {
    var bootDone by remember(playBootIntroOnColdStart) {
        mutableStateOf(!playBootIntroOnColdStart)
    }
    var unlockedOnceThisColdStart by remember { mutableStateOf(false) }
    var playingUnlockMorph by remember { mutableStateOf(false) }
    var everEnteredLock by remember { mutableStateOf(false) }

    LaunchedEffect(isAuthenticated) {
        if (!isAuthenticated) {
            playingUnlockMorph = false
        }
    }

    val stage = when {
        !bootDone -> LaunchStage.BOOT_INTRO
        appLockEnabled && !isAuthenticated -> LaunchStage.LOCKED
        playingUnlockMorph -> LaunchStage.UNLOCK_MORPH
        else -> LaunchStage.HOME
    }

    LaunchedEffect(stage) {
        if (stage == LaunchStage.LOCKED) everEnteredLock = true
    }

    val homeRevealed = stage == LaunchStage.HOME
    val lockVisible = (stage == LaunchStage.LOCKED || (!bootDone && appLockEnabled && !isAuthenticated))

    val premiumEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    // Home depth reveal (100% independent of system Animator scale)
    val homeProgressState = remember { mutableFloatStateOf(if (homeRevealed) 1f else 0f) }
    LaunchedEffect(homeRevealed, reduceMotion) {
        val target = if (homeRevealed) 1f else 0f
        val start = homeProgressState.floatValue
        if (start == target) return@LaunchedEffect
        val durMs = if (reduceMotion) 180f else 520f
        var startNanos = -1L
        while (true) {
            val done = withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                val frac = (((now - startNanos) / 1_000_000f) / durMs).coerceIn(0f, 1f)
                homeProgressState.floatValue = start + (target - start) * premiumEase.transform(frac)
                frac >= 1f
            }
            if (done) break
        }
    }
    val hp = homeProgressState.floatValue
    val homeScale = if (reduceMotion) 1f else (1.055f - 0.055f * hp)
    val homeAlpha = hp
    val homeBlur = if (reduceMotion) 0.dp else (16f * (1f - hp)).dp

    // Lock screen depth transition (100% independent of system Animator scale)
    val lockProgressState = remember { mutableFloatStateOf(if (lockVisible) 1f else 0f) }
    LaunchedEffect(lockVisible, reduceMotion) {
        val target = if (lockVisible) 1f else 0f
        val start = lockProgressState.floatValue
        if (start == target) return@LaunchedEffect
        val durMs = if (reduceMotion) 150f else 420f
        var startNanos = -1L
        while (true) {
            val done = withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                val frac = (((now - startNanos) / 1_000_000f) / durMs).coerceIn(0f, 1f)
                lockProgressState.floatValue = start + (target - start) * premiumEase.transform(frac)
                frac >= 1f
            }
            if (done) break
        }
    }
    val lp = lockProgressState.floatValue
    val lockScale = if (reduceMotion) 1f else (0.93f + 0.07f * lp)
    val lockAlpha = lp

    // Smooth Boot Intro exit cross-dissolve (eliminates abrupt cut after boot finishes)
    val bootOverlayProgress = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(bootDone, reduceMotion) {
        if (!bootDone) {
            bootOverlayProgress.floatValue = 1f
            return@LaunchedEffect
        }
        val start = bootOverlayProgress.floatValue
        if (start <= 0f) return@LaunchedEffect
        val durMs = if (reduceMotion) 160f else 400f
        var startNanos = -1L
        while (true) {
            val done = withFrameNanos { now ->
                if (startNanos < 0L) startNanos = now
                val frac = (((now - startNanos) / 1_000_000f) / durMs).coerceIn(0f, 1f)
                bootOverlayProgress.floatValue = start * (1f - premiumEase.transform(frac))
                frac >= 1f
            }
            if (done) break
        }
    }
    val bp = bootOverlayProgress.floatValue

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        if (stage == LaunchStage.HOME || stage == LaunchStage.UNLOCK_MORPH || !appLockEnabled || isAuthenticated) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && homeBlur > 0.dp && !reduceMotion) {
                Modifier.blur(homeBlur)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = homeScale
                        scaleY = homeScale
                        alpha = homeAlpha
                    }
                    .then(blurMod)
            ) {
                homeContent(homeRevealed)
            }
        }

        if (stage == LaunchStage.LOCKED || (!bootDone && appLockEnabled && !isAuthenticated) || (everEnteredLock && appLockEnabled && lockAlpha > 0.01f)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = lockScale
                        scaleY = lockScale
                        alpha = lockAlpha
                    }
            ) {
                lockContent {
                    if (playingUnlockMorph) return@lockContent
                    val shouldMorph = playUnlockMorph
                    unlockedOnceThisColdStart = true
                    playingUnlockMorph = false
                }
            }
        }

        if (stage == LaunchStage.BOOT_INTRO || bp > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = bp
                        val zoom = 1f + (1f - bp) * 0.06f
                        scaleX = zoom
                        scaleY = zoom
                    }
            ) {
                AndroidToIosBootOverlay(
                    compact = false,
                    reduceMotion = false,
                    onFinished = { bootDone = true }
                )
            }
        }
        // Compact unlock replay removed for seamless unlock -> Home transition
    }
}

fun Modifier.yamrajEntrance(
    visible: Boolean,
    delayMs: Int = 0,
    reduceMotion: Boolean = false
): Modifier = composed {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(visible, delayMs) {
        if (visible) {
            if (delayMs > 0 && !reduceMotion) delay(delayMs.toLong())
            started = true
        } else {
            started = false
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = if (reduceMotion) tween(120) else tween(260, easing = FastOutSlowInEasing),
        label = "entrance_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (started || reduceMotion) 0f else 18f,
        animationSpec = if (reduceMotion) tween(120) else spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "entrance_y"
    )
    this.graphicsLayer {
        this.alpha = alpha
        this.translationY = offsetY * density
    }
}

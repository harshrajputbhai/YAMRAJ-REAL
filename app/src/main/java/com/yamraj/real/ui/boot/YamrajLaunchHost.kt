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
    val lockVisible = stage == LaunchStage.LOCKED

    val homeScale by animateFloatAsState(
        targetValue = if (homeRevealed || reduceMotion) 1f else 1.045f,
        animationSpec = if (reduceMotion) tween(140) else tween(320, easing = FastOutSlowInEasing),
        label = "home_depth_scale"
    )
    val homeAlpha by animateFloatAsState(
        targetValue = if (homeRevealed) 1f else 0f,
        animationSpec = if (reduceMotion) tween(140) else tween(280, easing = FastOutSlowInEasing),
        label = "home_depth_alpha"
    )
    val homeBlur by animateDpAsState(
        targetValue = if (homeRevealed || reduceMotion) 0.dp else 14.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "home_depth_blur"
    )

    val lockScale by animateFloatAsState(
        targetValue = when (stage) {
            LaunchStage.LOCKED -> 1f
            LaunchStage.BOOT_INTRO -> 0.96f
            else -> 0.94f
        },
        animationSpec = if (reduceMotion) tween(120) else tween(240, easing = FastOutSlowInEasing),
        label = "lock_depth_scale"
    )
    val lockAlpha by animateFloatAsState(
        targetValue = if (lockVisible) 1f else 0f,
        animationSpec = if (reduceMotion) tween(120) else tween(220, easing = FastOutSlowInEasing),
        label = "lock_depth_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (stage == LaunchStage.HOME || stage == LaunchStage.UNLOCK_MORPH || (bootDone && !appLockEnabled)) {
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

        if (stage == LaunchStage.LOCKED || (everEnteredLock && appLockEnabled && lockAlpha > 0.01f)) {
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
                    val shouldMorph = playUnlockMorph && !reduceMotion && !unlockedOnceThisColdStart
                    unlockedOnceThisColdStart = true
                    if (shouldMorph) {
                        playingUnlockMorph = true
                    }
                }
            }
        }

        if (stage == LaunchStage.BOOT_INTRO) {
            AndroidToIosBootOverlay(
                compact = false,
                reduceMotion = reduceMotion,
                onFinished = { bootDone = true }
            )
        }

        if (stage == LaunchStage.UNLOCK_MORPH) {
            AndroidToIosBootOverlay(
                compact = true,
                reduceMotion = reduceMotion,
                onFinished = { playingUnlockMorph = false }
            )
        }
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

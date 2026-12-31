package com.yamraj.real.core.design.tokens

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object MotionTokens {

    private const val NO_BOUNCE = Spring.DampingRatioNoBouncy
    private const val LOW_BOUNCE = Spring.DampingRatioLowBouncy
    private const val MED_BOUNCE = Spring.DampingRatioMediumBouncy

    val DragFollow: FiniteAnimationSpec<Float> = spring(
        dampingRatio = NO_BOUNCE,
        stiffness = Spring.StiffnessMediumLow
    )

    val TabDetent: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 440f
    )

    val CapsuleMorph: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.74f,
        stiffness = 380f
    )

    val ToggleSlide: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = 520f
    )

    val PressScale: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.70f,
        stiffness = 640f
    )

    val SheetPresent: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.85f,
        stiffness = 340f
    )

    val ScreenTransition: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = 280f
    )

    val ExpandCollapse: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.85f,
        stiffness = 320f
    )

    val SliderStep: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.85f,
        stiffness = 700f
    )

    const val PRESS_SCALE_TARGET: Float = 0.97f
    const val PRESS_SCALE_MIN: Float = 0.96f
    const val PRESS_SCALE_MAX: Float = 0.98f

    fun <T> respectMotion(reduceMotion: Boolean, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spec

    fun safeTween(durationMs: Int = 160): FiniteAnimationSpec<Float> =
        tween(durationMillis = durationMs)

    @Suppress("unused")
    val PickerSettle: FiniteAnimationSpec<Float> = spring(
        dampingRatio = LOW_BOUNCE,
        stiffness = 380f
    )

    @Suppress("unused")
    val MediaPop: FiniteAnimationSpec<Float> = spring(
        dampingRatio = MED_BOUNCE,
        stiffness = 300f
    )
}

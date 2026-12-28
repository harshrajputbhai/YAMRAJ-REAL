package com.yamraj.real.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils

val LocalThemeConfig = staticCompositionLocalOf { ThemeConfig() }
val LocalMotionConfig = staticCompositionLocalOf { MotionConfig() }

@Composable
fun YamrajRealTheme(
    config: ThemeConfig,
    fontFamily: FontFamily,
    content: @Composable () -> Unit
) {
    val bg = config.bgColor.toComposeColor()
    val surface = config.surfaceColor.toComposeColor()
    val accent = config.accentColor.toComposeColor()
    val secondary = config.secondaryAccent.toComposeColor()
    val textPrimary = config.textPrimary.toComposeColor()
    val textMuted = config.textMuted.toComposeColor()
    val onAccent = if (ColorUtils.calculateLuminance(accent.toArgb()) > 0.5) Color(0xFF0A0A0A) else Color.White

    val scheme = darkColorScheme(
        primary = accent,
        secondary = secondary,
        background = bg,
        surface = surface,
        onPrimary = onAccent,
        onSecondary = onAccent,
        onBackground = textPrimary,
        onSurface = textPrimary,
        onSurfaceVariant = textMuted
    )

    val typography = remember(fontFamily, config.letterSpacingSp) {
        FontManager.buildTypography(fontFamily, config.letterSpacingSp)
    }

    val shapes = remember(config.cornerRadiusDp) {
        val r = config.cornerRadiusDp
        Shapes(
            extraSmall = RoundedCornerShape((r * 0.4f).coerceAtLeast(2f).dp),
            small = RoundedCornerShape((r * 0.65f).coerceAtLeast(4f).dp),
            medium = RoundedCornerShape(r.dp),
            large = RoundedCornerShape((r + 4f).coerceAtMost(40f).dp),
            extraLarge = RoundedCornerShape((r + 8f).coerceAtMost(44f).dp)
        )
    }

    val baseDensity = LocalDensity.current
    val effectiveDensity = remember(
        baseDensity.density,
        baseDensity.fontScale,
        config.followSystemFontScale,
        config.fontScale
    ) {
        Density(
            density = baseDensity.density,
            fontScale = if (config.followSystemFontScale) baseDensity.fontScale else config.fontScale
        )
    }

    CompositionLocalProvider(
        LocalThemeConfig provides config,
        LocalMotionConfig provides config.motion,
        LocalDensity provides effectiveDensity
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes
        ) {
            ProvideTextStyle(
                value = TextStyle(fontFamily = fontFamily, color = textPrimary),
                content = content
            )
        }
    }
}

fun Modifier.yamrajSurfaceCard(
    config: ThemeConfig,
    cornerRadiusDp: Dp = config.cornerRadiusDp.dp,
    accentHighlight: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(cornerRadiusDp)
    val baseSurface = config.surfaceColor.toComposeColor()
    val alpha = when (config.surfaceMode) {
        SurfaceMode.FLAT_OLED -> config.surfaceAlpha.coerceAtLeast(0.85f)
        SurfaceMode.TINTED_GLASS -> config.surfaceAlpha
        SurfaceMode.FROSTED_SOFT -> (config.surfaceAlpha * 0.78f).coerceIn(0.32f, 0.92f)
    }
    val topFill = if (config.surfaceMode == SurfaceMode.FLAT_OLED) {
        baseSurface.copy(alpha = alpha)
    } else {
        baseSurface.copy(alpha = (alpha + 0.06f).coerceAtMost(1f))
    }
    val bottomFill = baseSurface.copy(alpha = (alpha - 0.08f).coerceAtLeast(0.24f))

    val borderBase = if (accentHighlight) {
        config.accentColor.toComposeColor().copy(alpha = (config.borderAlpha * 0.9f).coerceAtLeast(0.4f))
    } else {
        config.borderColor.toComposeColor().copy(alpha = config.borderAlpha)
    }
    val rimColor = Color.White.copy(
        alpha = when (config.surfaceMode) {
            SurfaceMode.FLAT_OLED -> config.rimHighlightAlpha * 0.45f
            SurfaceMode.TINTED_GLASS -> config.rimHighlightAlpha
            SurfaceMode.FROSTED_SOFT -> (config.rimHighlightAlpha * 1.35f).coerceAtMost(0.75f)
        }
    )

    val borderBrush = Brush.verticalGradient(
        colors = listOf(rimColor, borderBase, borderBase.copy(alpha = borderBase.alpha * 0.65f))
    )

    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(colors = listOf(topFill, bottomFill)),
            shape = shape
        )
        .then(
            if (config.borderWidthDp > 0.05f) {
                Modifier.border(
                    width = config.borderWidthDp.dp,
                    brush = borderBrush,
                    shape = shape
                )
            } else {
                Modifier
            }
        )
}

@Composable
fun Modifier.yamrajPressScale(
    interactionSource: InteractionSource,
    motion: MotionConfig = LocalMotionConfig.current
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reduceMotion) motion.pressScale else 1f,
        animationSpec = motion.spec(),
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

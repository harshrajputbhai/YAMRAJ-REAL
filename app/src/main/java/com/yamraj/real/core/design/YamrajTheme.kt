package com.yamraj.real.core.design

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class YamrajThemeController(
    val updateConfig: ((ThemeConfig) -> ThemeConfig) -> Unit,
    val replaceConfig: (ThemeConfig) -> Unit,
    val haptic: (HapticKind) -> Unit,
    val hapticsEngine: HapticsEngine,
    val notifyToast: (String) -> Unit
)

val LocalYamrajConfig = staticCompositionLocalOf { YamrajPresets.CyberKernel }
val LocalYamrajController = staticCompositionLocalOf<YamrajThemeController> {
    error("LocalYamrajController not provided")
}

@Composable
fun YamrajRealTheme(
    config: ThemeConfig,
    controller: YamrajThemeController,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemFontScale = LocalDensity.current.fontScale
    val fontFamily = remember(config.fontSource, config.importedFontPath) {
        FontManager.resolveFamily(context, config)
    }
    val typography = remember(
        fontFamily,
        config.followSystemFontScale,
        config.appFontScale,
        config.letterSpacingSp,
        config.lineHeightMultiplier,
        config.headerWeight,
        systemFontScale
    ) {
        FontManager.buildTypography(fontFamily, config, systemFontScale)
    }

    val colorScheme = remember(config) {
        val bg = Color(ThemeConfig.enforceOpaque(config.bgColor))
        val surface = Color(config.surfaceColor)
        val surfaceVar = Color(config.surfaceElevated)
        val primary = Color(config.accentColor)
        val secondary = Color(config.accentSecondary)
        val text = Color(config.textPrimary)
        val textSec = Color(config.textSecondary)
        val outline = Color(config.borderColor)
        val error = Color(config.dangerColor)

        if (config.isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = if (ColorMath.isLightColor(config.accentColor)) Color(0xFF0A0F14) else Color.White,
                secondary = secondary,
                background = bg,
                onBackground = text,
                surface = surface,
                onSurface = text,
                surfaceVariant = surfaceVar,
                onSurfaceVariant = textSec,
                outline = outline,
                error = error
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = if (ColorMath.isLightColor(config.accentColor)) Color(0xFF0F172A) else Color.White,
                secondary = secondary,
                background = bg,
                onBackground = text,
                surface = surface,
                onSurface = text,
                surfaceVariant = surfaceVar,
                onSurfaceVariant = textSec,
                outline = outline,
                error = error
            )
        }
    }

    val shapes = remember(config.cardRadiusDp, config.buttonRadiusDp, config.dockRadiusDp) {
        Shapes(
            small = RoundedCornerShape(config.buttonRadiusDp.dp),
            medium = RoundedCornerShape(config.cardRadiusDp.dp),
            large = RoundedCornerShape(config.dockRadiusDp.dp)
        )
    }

    CompositionLocalProvider(
        LocalYamrajConfig provides config,
        LocalYamrajController provides controller
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun YamrajRootBackground(
    config: ThemeConfig,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgOpaque = Color(ThemeConfig.enforceOpaque(config.bgColor))
    val bgEndOpaque = Color(ThemeConfig.enforceOpaque(config.bgGradientEnd))
    val glow = Color(config.glowColor)
    val glowAlpha = config.glowIntensity.coerceIn(0f, 0.85f)

    val wallpaperBitmap by produceState<ImageBitmap?>(initialValue = null, config.bgMode, config.wallpaperPath) {
        if (config.bgMode != BgMode.WALLPAPER || config.wallpaperPath.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(config.wallpaperPath)
                if (!f.exists()) null else BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgOpaque)
            .drawBehind {
                when (config.bgMode) {
                    BgMode.SOLID -> {
                        drawRect(bgOpaque)
                    }
                    BgMode.GRADIENT_LINEAR -> {
                        val rad = config.bgGradientAngle * (PI / 180.0)
                        val dx = cos(rad).toFloat()
                        val dy = sin(rad).toFloat()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = max(size.width, size.height) * 0.65f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(bgOpaque, bgEndOpaque),
                                start = Offset(cx - dx * r, cy - dy * r),
                                end = Offset(cx + dx * r, cy + dy * r)
                            )
                        )
                    }
                    BgMode.GRADIENT_RADIAL -> {
                        drawRect(bgOpaque)
                        if (glowAlpha > 0.01f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glow.copy(alpha = glowAlpha * 0.55f),
                                        bgEndOpaque.copy(alpha = 0.65f),
                                        bgOpaque
                                    ),
                                    center = Offset(size.width * 0.18f, size.height * 0.08f),
                                    radius = max(size.width, size.height) * 0.90f
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(config.accentSecondary).copy(alpha = glowAlpha * 0.24f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.92f, size.height * 0.88f),
                                    radius = max(size.width, size.height) * 0.72f
                                )
                            )
                        }
                    }
                    BgMode.WALLPAPER -> {
                        drawRect(bgOpaque)
                    }
                }
            }
    ) {
        val wp = wallpaperBitmap
        if (config.bgMode == BgMode.WALLPAPER && wp != null) {
            Image(
                bitmap = wp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgOpaque.copy(alpha = config.wallpaperDim.coerceIn(0.15f, 0.94f)))
            )
        }
        content()
    }
}

/**
 * Single hook-point for surface styling.
 * Phase 6 AGSL RuntimeShader / RenderEffect backdrop blur plugs cleanly inside here.
 */
fun Modifier.yamrajSurface(
    config: ThemeConfig,
    shape: Shape = RoundedCornerShape(config.cardRadiusDp.dp),
    elevated: Boolean = false,
    accentHighlight: Boolean = false,
    borderWidth: Dp = config.layout.borderWidthDp.dp
): Modifier {
    val baseArgb = if (elevated) config.surfaceElevated else config.surfaceColor
    val baseColor = Color(baseArgb)
    val rimAlpha = config.rimOpacity.coerceIn(0f, 0.60f)
    val rimColor = if (config.isDark) Color.White else Color.Black
    val accent = Color(config.accentColor)
    val defaultBorder = Color(config.borderColor)
    val resolvedBorder = if (accentHighlight) accent.copy(alpha = 0.65f) else defaultBorder

    return when (config.surfaceMode) {
        SurfaceMode.OLED_SOLID -> {
            val solidColor = Color(ThemeConfig.enforceOpaque(baseArgb))
            this
                .clip(shape)
                .background(solidColor, shape)
                .border(BorderStroke(borderWidth, resolvedBorder), shape)
        }
        SurfaceMode.SOFT_GLASS -> {
            val topColor = if (accentHighlight) {
                accent.copy(alpha = if (config.isDark) 0.16f else 0.12f)
            } else {
                baseColor.copy(alpha = (baseColor.alpha * 0.96f).coerceIn(0.55f, 0.96f))
            }
            val bottomColor = baseColor.copy(alpha = (baseColor.alpha * 0.88f).coerceIn(0.50f, 0.95f))
            val rimBrush = Brush.verticalGradient(
                colors = listOf(
                    if (accentHighlight) accent.copy(alpha = 0.72f) else rimColor.copy(alpha = rimAlpha.coerceAtLeast(0.10f)),
                    resolvedBorder.copy(alpha = 0.45f),
                    rimColor.copy(alpha = rimAlpha * 0.25f)
                )
            )
            this
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)), shape)
                .border(BorderStroke(borderWidth, rimBrush), shape)
        }
        SurfaceMode.FROSTED_GLASS -> {
            val sheen = if (config.isDark) Color.White else Color.White
            val topTint = if (accentHighlight) accent.copy(alpha = 0.20f) else sheen.copy(alpha = rimAlpha * 0.32f)
            val midTint = baseColor.copy(alpha = (baseColor.alpha * 0.78f).coerceIn(0.45f, 0.88f))
            val lowTint = Color(config.surfaceElevated).copy(alpha = 0.68f)
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    sheen.copy(alpha = (rimAlpha * 1.1f).coerceAtMost(0.65f)),
                    if (accentHighlight) accent.copy(alpha = 0.72f) else resolvedBorder,
                    sheen.copy(alpha = (rimAlpha * 0.35f).coerceAtMost(0.28f))
                )
            )
            this
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topTint, midTint, lowTint)), shape)
                .border(BorderStroke((borderWidth * 1.1f), rimBrush), shape)
        }
        SurfaceMode.OUTLINE_ONLY -> {
            this
                .clip(shape)
                .background(if (accentHighlight) accent.copy(alpha = 0.10f) else Color.Transparent, shape)
                .border(BorderStroke(borderWidth.coerceAtLeast(1.dp), resolvedBorder), shape)
        }
        SurfaceMode.MATERIAL_3 -> {
            val tonal = if (accentHighlight) {
                accent.copy(alpha = if (config.isDark) 0.18f else 0.12f)
            } else {
                Color(ThemeConfig.enforceOpaque(baseArgb))
            }
            this
                .clip(shape)
                .background(tonal, shape)
                .border(BorderStroke(borderWidth * 0.8f, resolvedBorder.copy(alpha = 0.55f)), shape)
        }
    }
}

fun Modifier.yamrajPressScale(
    pressed: Boolean,
    motion: MotionConfig
): Modifier = composed {
    val target = if (pressed) motion.pressScale else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motion.reduceMotion) {
            androidx.compose.animation.core.tween(60)
        } else {
            spring(
                dampingRatio = motion.dampingRatio,
                stiffness = motion.stiffness
            )
        },
        label = "yamraj_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

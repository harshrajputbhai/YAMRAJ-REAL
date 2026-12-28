package com.yamraj.real.core.design

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.hardware.findLifecycleOwner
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
    val sound: (SoundEvent) -> Unit,
    val hapticsEngine: HapticsEngine,
    val soundEngine: SoundEngine,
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val bgOpaque = Color(ThemeConfig.enforceOpaque(config.bgColor))
    val bgEndOpaque = Color(ThemeConfig.enforceOpaque(config.bgGradientEnd))
    val glow = Color(config.glowColor)
    val glowAlpha = config.glowIntensity.coerceIn(0f, 0.85f)

    // Auto-pause shader clock when app is backgrounded (saves battery on M35 5G!)
    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(context) {
        val lc = context.findLifecycleOwner()?.lifecycle
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lc?.addObserver(obs)
        onDispose { lc?.removeObserver(obs) }
    }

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

    val useBackdropBlur = config.glass.gpuTier != GpuTier.LITE &&
        config.glass.backdropBlurDp > 0.5f &&
        LiquidGlassEngine.supportsBackdropBlur
    val blurEffect = remember(useBackdropBlur, config.glass.backdropBlurDp, density.density) {
        if (!useBackdropBlur) null
        else LiquidGlassEngine.createBackdropBlurEffect(config.glass.backdropBlurDp * density.density * 0.7f)
    }

    val useAgslAurora = config.glass.agslShaderEnabled &&
        config.glass.gpuTier == GpuTier.ULTRA &&
        !config.motion.reduceMotion &&
        config.glass.shaderIntensity > 0.02f &&
        LiquidGlassEngine.supportsAgslShaders

    val shaderTime = if (useAgslAurora && isResumed && !config.anim.paused) {
        val inf = rememberInfiniteTransition(label = "aurora_clock")
        val t by inf.animateFloat(
            initialValue = 0f,
            targetValue = 62.8318f,
            animationSpec = infiniteRepeatable(
                animation = tween((40_000f / config.glass.shaderSpeed.coerceAtLeast(0.15f)).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_t"
        )
        t
    } else 1.2f

    Box(modifier = modifier.fillMaxSize().background(bgOpaque)) {
        // ISOLATED BACKDROP LAYER — blurs ONLY wallpaper & ambient mesh, NEVER text!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    renderEffect = blurEffect
                }
                .drawBehind {
                    when (config.bgMode) {
                        BgMode.SOLID -> drawRect(bgOpaque)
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
                                            glow.copy(alpha = glowAlpha * 0.62f),
                                            bgEndOpaque.copy(alpha = 0.68f),
                                            bgOpaque
                                        ),
                                        center = Offset(size.width * 0.16f, size.height * 0.08f),
                                        radius = max(size.width, size.height) * 0.90f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(config.accentSecondary).copy(alpha = glowAlpha * 0.30f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.90f, size.height * 0.85f),
                                        radius = max(size.width, size.height) * 0.72f
                                    )
                                )
                            }
                        }
                        BgMode.WALLPAPER -> drawRect(bgOpaque)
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
            }
        }

        // Wallpaper OLED dim overlay (keeps wallpaper readable under bright cards)
        if (config.bgMode == BgMode.WALLPAPER && wallpaperBitmap != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgOpaque.copy(alpha = config.wallpaperDim.coerceIn(0.15f, 0.94f)))
            )
        }

        // Live AGSL Liquid Aurora Shader Mesh (API 33+, Ultra tier only)
        if (useAgslAurora) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val brush = LiquidGlassEngine.buildAuroraBrush(
                    widthPx = size.width,
                    heightPx = size.height,
                    timeSec = shaderTime,
                    intensity = config.glass.shaderIntensity,
                    iridescence = config.glass.iridescence,
                    tintA = Color(config.accentColor),
                    tintB = Color(config.accentSecondary)
                )
                if (brush != null) {
                    drawRect(brush = brush)
                }
            }
        }

        // Single-draw GPU repeated Film Grain (adds tactile OLED depth with minimal cost)
        if (config.glass.grainOpacity > 0.005f) {
            val grainBrush = remember { LiquidGlassEngine.getFilmGrainBrush() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(brush = grainBrush, alpha = config.glass.grainOpacity)
            }
        }

        // Foreground UI layer — razor sharp, zero blur
        content()
    }
}

/**
 * Single hook-point for all surfaces across YAMRAJ REAL.
 * Applies solid/glass/frosted/wire/material-3 + optional AGSL edge shimmer on Ultra tier.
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
    val resolvedBorder = if (accentHighlight) accent.copy(alpha = 0.72f) else defaultBorder

    val baseMod = when (config.surfaceMode) {
        SurfaceMode.OLED_SOLID -> {
            val solidColor = Color(ThemeConfig.enforceOpaque(baseArgb))
            this
                .clip(shape)
                .background(solidColor, shape)
                .border(BorderStroke(borderWidth, resolvedBorder), shape)
        }
        SurfaceMode.SOFT_GLASS -> {
            val topColor = if (accentHighlight) {
                accent.copy(alpha = if (config.isDark) 0.18f else 0.13f)
            } else {
                baseColor.copy(alpha = (baseColor.alpha * 0.96f).coerceIn(0.55f, 0.96f))
            }
            val bottomColor = baseColor.copy(alpha = (baseColor.alpha * 0.88f).coerceIn(0.50f, 0.95f))
            val rimBrush = Brush.verticalGradient(
                colors = listOf(
                    if (accentHighlight) accent.copy(alpha = 0.78f) else rimColor.copy(alpha = rimAlpha.coerceAtLeast(0.10f)),
                    resolvedBorder.copy(alpha = 0.45f),
                    rimColor.copy(alpha = rimAlpha * 0.24f)
                )
            )
            this
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)), shape)
                .border(BorderStroke(borderWidth, rimBrush), shape)
        }
        SurfaceMode.FROSTED_GLASS -> {
            val sheen = Color.White
            val topTint = if (accentHighlight) accent.copy(alpha = 0.22f) else sheen.copy(alpha = rimAlpha * 0.36f)
            val midTint = baseColor.copy(alpha = (baseColor.alpha * 0.78f).coerceIn(0.45f, 0.88f))
            val lowTint = Color(config.surfaceElevated).copy(alpha = 0.68f)
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    sheen.copy(alpha = (rimAlpha * 1.15f).coerceAtMost(0.68f)),
                    if (accentHighlight) accent.copy(alpha = 0.80f) else resolvedBorder,
                    Color(config.accentSecondary).copy(alpha = (config.glass.iridescence * 0.35f).coerceAtMost(0.32f)),
                    sheen.copy(alpha = (rimAlpha * 0.32f).coerceAtMost(0.28f))
                )
            )
            this
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topTint, midTint, lowTint)), shape)
                .border(BorderStroke((borderWidth * 1.15f), rimBrush), shape)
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

    // Subtle static specular glass highlight across top bevel for Frosted/Soft Glass
    val applyShimmer = config.glass.cardEdgeShimmer &&
        (config.surfaceMode == SurfaceMode.FROSTED_GLASS || config.surfaceMode == SurfaceMode.SOFT_GLASS) &&
        config.glass.gpuTier != GpuTier.LITE &&
        LiquidGlassEngine.supportsAgslShaders

    return if (applyShimmer) {
        val shimmerStrength = if (config.surfaceMode == SurfaceMode.FROSTED_GLASS) 0.38f else 0.18f
        val shimmerTint = if (accentHighlight) accent else Color(config.accentSecondary)
        baseMod.drawWithCache {
            val rimBrush = LiquidGlassEngine.buildRimBrush(
                widthPx = size.width,
                heightPx = size.height,
                timeSec = 1.6f,
                strength = shimmerStrength,
                tint = shimmerTint
            )
            onDrawWithContent {
                drawContent()
                if (rimBrush != null) {
                    drawRect(brush = rimBrush)
                }
            }
        }
    } else {
        baseMod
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
            tween(60)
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

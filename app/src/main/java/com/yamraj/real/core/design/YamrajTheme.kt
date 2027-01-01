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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.design.tokens.AccessibilityTokens
import com.yamraj.real.core.design.tokens.DesignTokens
import com.yamraj.real.core.design.tokens.LocalDesignTokens
import com.yamraj.real.core.design.tokens.LocalHaptics
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import com.yamraj.real.core.design.glass.BackdropState
import com.yamraj.real.core.design.glass.LocalBackdropState
import com.yamraj.real.core.design.tokens.rememberHapticDispatcher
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
val LocalYamrajMonoFamily = staticCompositionLocalOf<FontFamily> { FontFamily.SansSerif }

// P0-01 FIX: Holds a STABLE State<Float> reference — reading .value ONLY inside DrawScope
// means ZERO recompositions across the app tree even at 120Hz on Ultra GPU tier!
val LocalYamrajShaderClock = staticCompositionLocalOf<State<Float>> {
    mutableFloatStateOf(1.6f)
}

@Composable
private fun rememberSharedShaderClockState(active: Boolean, speed: Float): State<Float> {
    val staticState = remember { mutableFloatStateOf(1.4f) }
    if (!active) return staticState
    val inf = rememberInfiniteTransition(label = "yamraj_shared_shader_clock")
    val durMs = (38_000f / speed.coerceIn(0.15f, 2.5f)).toInt().coerceAtLeast(6_000)
    return inf.animateFloat(
        initialValue = 0f,
        targetValue = 62.8318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "yamraj_shader_t"
    )
}

@Composable
fun YamrajRealTheme(
    config: ThemeConfig,
    controller: YamrajThemeController,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseDensity = LocalDensity.current
    val targetFontScale = remember(config.followSystemFontScale, config.appFontScale, baseDensity.fontScale) {
        FontManager.computeTargetFontScale(config, baseDensity.fontScale)
    }
    val overrideDensity = remember(baseDensity.density, targetFontScale) {
        Density(density = baseDensity.density, fontScale = targetFontScale)
    }

    val fontFamily = remember(config.fontSource, config.importedFontPath) {
        FontManager.resolveFamily(context, config)
    }
    val numericFamily = remember(fontFamily, config.useSystemMonoForNumbers) {
        FontManager.resolveNumericFamily(context, config, fontFamily)
    }
    val typography = remember(
        fontFamily,
        config.letterSpacingSp,
        config.lineHeightMultiplier,
        config.headerWeight
    ) {
        FontManager.buildTypography(fontFamily, config)
    }

    val colorScheme = remember(
        config.isDark,
        config.bgColor,
        config.surfaceColor,
        config.surfaceElevated,
        config.accentColor,
        config.accentSecondary,
        config.textPrimary,
        config.textSecondary,
        config.borderColor,
        config.dangerColor
    ) {
        val bg = Color(ThemeConfig.enforceOpaque(config.bgColor))
        val surface = Color(config.surfaceColor)
        val surfaceVar = Color(config.surfaceElevated)
        val primary = Color(config.accentColor)
        val secondary = Color(config.accentSecondary)
        val text = Color(config.textPrimary)
        val textSec = Color(config.textSecondary)
        val outline = Color(config.borderColor)
        val error = Color(config.dangerColor)
        val onPrimary = Color(ColorMath.bestOnColor(config.accentColor))

        if (config.isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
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
                onPrimary = onPrimary,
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

    val hapticDispatcher = rememberHapticDispatcher()
    val designTokens = remember(
        config.isDark,
        config.surfaceMode,
        config.glass.cardOpacity,
        config.motion.reduceMotion
    ) {
        DesignTokens(
            isDark = config.isDark,
            accessibility = AccessibilityTokens(
                reduceTransparency = config.surfaceMode == SurfaceMode.OLED_SOLID,
                increaseContrast = false,
                reduceMotion = config.motion.reduceMotion
            ),
            glassTransparency = (1f - config.glass.cardOpacity).coerceIn(0f, 1f)
        )
    }

    CompositionLocalProvider(
        LocalDensity provides overrideDensity,
        LocalYamrajConfig provides config,
        LocalYamrajController provides controller,
        LocalYamrajMonoFamily provides numericFamily,
        LocalDesignTokens provides designTokens,
        LocalHaptics provides hapticDispatcher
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
    screenKey: String = "all",
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val bgOpaque = Color(ThemeConfig.enforceOpaque(config.bgColor))
    val bgEndOpaque = Color(ThemeConfig.enforceOpaque(config.bgGradientEnd))
    val glow = Color(config.glowColor)
    val glowAlpha = config.glowIntensity.coerceIn(0f, 0.85f)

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

    val activeWpPath = config.resolveWallpaperPath(screenKey)
    val wallpaperBitmap by produceState<ImageBitmap?>(initialValue = null, config.bgMode, activeWpPath) {
        if (config.bgMode != BgMode.WALLPAPER || activeWpPath.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(activeWpPath)
                val ext = f.extension.lowercase()
                if (!f.exists() || ext in listOf("mp4", "webm", "mkv", "mov")) null
                else BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val useBackdropBlur = config.glass.gpuTier != GpuTier.LITE &&
        config.glass.backdropBlurDp > 0.5f &&
        LiquidGlassEngine.supportsBackdropBlur
    val blurEffect = remember(useBackdropBlur, config.glass.backdropBlurDp, density.density) {
        if (!useBackdropBlur) null
        else LiquidGlassEngine.createBackdropBlurEffect(config.glass.backdropBlurDp * density.density * 0.65f)
    }

    val useAnyAgsl = config.glass.gpuTier == GpuTier.ULTRA &&
        !config.motion.reduceMotion &&
        config.glass.shaderIntensity > 0.02f &&
        LiquidGlassEngine.supportsAgslShaders &&
        (config.glass.agslShaderEnabled || (config.glass.customAgslEnabled && config.glass.customAgslCode.isNotBlank()))

    val needsClock = (useAnyAgsl || (config.glass.animatedRimSweep && config.glass.gpuTier == GpuTier.ULTRA)) &&
        isResumed &&
        !config.anim.paused &&
        !config.motion.reduceMotion

    // Pass stable State<Float> — NEVER dereference .value here!
    val shaderClockState = rememberSharedShaderClockState(active = needsClock, speed = config.glass.shaderSpeed)
    val backdropState = remember { BackdropState() }
    val bgCaptureLayer = rememberGraphicsLayer()

    CompositionLocalProvider(
        LocalYamrajShaderClock provides shaderClockState,
        LocalBackdropState provides backdropState
    ) {
        Box(modifier = modifier.fillMaxSize().background(bgOpaque)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        backdropState.bgCoords = coords
                        if (backdropState.bgLayer !== bgCaptureLayer) backdropState.bgLayer = bgCaptureLayer
                    }
                    .drawWithContent {
                        val w = size.width.toInt()
                        val h = size.height.toInt()
                        if (w > 0 && h > 0) {
                            bgCaptureLayer.record(
                                density = this,
                                layoutDirection = layoutDirection,
                                size = IntSize(w, h)
                            ) {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(bgCaptureLayer)
                        } else {
                            drawContent()
                        }
                    }
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { renderEffect = if (config.bgMode == BgMode.WALLPAPER) null else blurEffect }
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
                                                glow.copy(alpha = glowAlpha * 0.56f),
                                                bgEndOpaque.copy(alpha = 0.65f),
                                                bgOpaque
                                            ),
                                            center = Offset(size.width * 0.16f, size.height * 0.08f),
                                            radius = max(size.width, size.height) * 0.90f
                                        )
                                    )
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(config.accentSecondary).copy(alpha = glowAlpha * 0.28f),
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
                val wpFile = if (config.bgMode == BgMode.WALLPAPER && activeWpPath.isNotBlank()) File(activeWpPath) else null
                val wpExt = wpFile?.extension?.lowercase() ?: ""
                val isLiveVideo = wpFile != null && wpFile.exists() && wpExt in listOf("mp4", "webm", "mkv", "mov")
                val isAnimatedImg = wpFile != null && wpFile.exists() && wpExt in listOf("gif", "webp") && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
                val hasAnyWallpaper = config.bgMode == BgMode.WALLPAPER && (isLiveVideo || isAnimatedImg || wp != null)
                val activeWpBlurDp = config.resolveWallpaperBlur(screenKey)
    val wpMod = if (activeWpBlurDp > 0.5f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    Modifier.fillMaxSize().blur(activeWpBlurDp.dp)
                } else {
                    Modifier.fillMaxSize()
                }
                if (isLiveVideo && wpFile != null) {
            androidx.compose.runtime.key(activeWpPath) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        modifier = wpMod,
                        factory = { ctx ->
                            android.view.TextureView(ctx).apply {
                        var mp: android.media.MediaPlayer? = null
                        var videoW = 0
                        var videoH = 0
                        val fitMode = config.wallpaperFit
                        fun applyScale(vw: Int, vh: Int) {
                            if (vw <= 0 || vh <= 0 || videoW <= 0 || videoH <= 0) return
                            if (fitMode == "stretch") {
                                setTransform(android.graphics.Matrix())
                                return
                            }
                            val viewRatio = vw.toFloat() / vh.toFloat()
                            val videoRatio = videoW.toFloat() / videoH.toFloat()
                            val scaleX: Float
                            val scaleY: Float
                            if (fitMode == "fit") {
                                if (videoRatio > viewRatio) {
                                    scaleX = 1f
                                    scaleY = viewRatio / videoRatio
                                } else {
                                    scaleX = videoRatio / viewRatio
                                    scaleY = 1f
                                }
                            } else {
                                // Center-crop: sharp, zero stretch
                                if (videoRatio > viewRatio) {
                                    scaleX = videoRatio / viewRatio
                                    scaleY = 1f
                                } else {
                                    scaleX = 1f
                                    scaleY = viewRatio / videoRatio
                                }
                            }
                            val m = android.graphics.Matrix()
                            m.setScale(scaleX, scaleY, vw / 2f, vh / 2f)
                            setTransform(m)
                        }
                        surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                                runCatching {
                                    mp = android.media.MediaPlayer().apply {
                                        setDataSource(wpFile.absolutePath)
                                        setSurface(android.view.Surface(st))
                                        isLooping = true
                                        setVolume(0f, 0f)
                                        setOnVideoSizeChangedListener { _, vw, vh ->
                                            videoW = vw
                                            videoH = vh
                                            post { applyScale(width, height) }
                                        }
                                        setOnPreparedListener { it.start() }
                                        prepareAsync()
                                    }
                                }
                            }
                            override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                                applyScale(w, h)
                            }
                            override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                                runCatching { mp?.stop(); mp?.release() }
                                mp = null
                                return true
                            }
                            override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) = Unit
                        }
                    }
                        },
                        update = { _ -> }
                    )
            }
                } else if (isAnimatedImg && wpFile != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    val ivScale = when (config.wallpaperFit) {
                        "fit" -> android.widget.ImageView.ScaleType.FIT_CENTER
                        "stretch" -> android.widget.ImageView.ScaleType.FIT_XY
                        else -> android.widget.ImageView.ScaleType.CENTER_CROP
                    }
            androidx.compose.runtime.key(activeWpPath) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        modifier = wpMod,
                        factory = { ctx ->
                            android.widget.ImageView(ctx).apply {
                                scaleType = ivScale
                                runCatching {
                                    val d = android.graphics.ImageDecoder.decodeDrawable(
                                        android.graphics.ImageDecoder.createSource(wpFile)
                                    )
                                    setImageDrawable(d)
                                    if (d is android.graphics.drawable.AnimatedImageDrawable) {
                                        d.repeatCount = android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE
                                        d.start()
                                    }
                                }
                            }
                        },
                        update = { iv -> iv.scaleType = ivScale }
                    )
            }
                } else if (config.bgMode == BgMode.WALLPAPER && wp != null) {
                    val wpScale = when (config.wallpaperFit) {
                        "fit" -> ContentScale.Fit
                        "stretch" -> ContentScale.FillBounds
                        else -> ContentScale.Crop
                    }
                    Image(
                        bitmap = wp,
                        contentDescription = null,
                        contentScale = wpScale,
                        modifier = wpMod
                    )
                }
            }

            if (config.bgMode == BgMode.WALLPAPER && activeWpPath.isNotBlank() && File(activeWpPath).exists()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgOpaque.copy(alpha = config.resolveWallpaperDim(screenKey)))
                )
            }

            // shaderClockState.value read ONLY in DrawScope -> zero tree recompositions!
            if (useAnyAgsl) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = shaderClockState.value
                    val brush = if (config.glass.customAgslEnabled && config.glass.customAgslCode.isNotBlank()) {
                        LiquidGlassEngine.buildCustomAgslBrush(
                            source = config.glass.customAgslCode,
                            widthPx = size.width,
                            heightPx = size.height,
                            timeSec = t,
                            intensity = config.glass.shaderIntensity,
                            iridescence = config.glass.iridescence,
                            tintA = Color(config.accentColor),
                            tintB = Color(config.accentSecondary)
                        )
                    } else {
                        LiquidGlassEngine.buildAuroraBrush(
                            widthPx = size.width,
                            heightPx = size.height,
                            timeSec = t,
                            intensity = config.glass.shaderIntensity,
                            iridescence = config.glass.iridescence,
                            tintA = Color(config.accentColor),
                            tintB = Color(config.accentSecondary)
                        )
                    }
                    if (brush != null) drawRect(brush = brush)
                }
            }

            if (config.glass.grainOpacity > 0.005f) {
                val grainBrush = remember { LiquidGlassEngine.getFilmGrainBrush() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = grainBrush, alpha = config.glass.grainOpacity)
                }
            }
            }

            content()
        }
    }
}

fun Modifier.yamrajSurface(
    config: ThemeConfig,
    shape: Shape = RoundedCornerShape(config.cardRadiusDp.dp),
    elevated: Boolean = false,
    accentHighlight: Boolean = false,
    borderWidth: Dp = config.layout.borderWidthDp.coerceAtMost(0.85f).dp,
    surfaceModeOverride: SurfaceMode? = null,
    accentOverride: Color? = null,
    alphaFloor: Float = 0f,
    enableAnimatedShimmer: Boolean = false
): Modifier = composed {
    val shaderClockState = LocalYamrajShaderClock.current
    val mode = surfaceModeOverride ?: config.surfaceMode
    val baseArgb = if (elevated) config.surfaceElevated else config.surfaceColor
    val baseColor = Color(baseArgb)
    val cardOp = config.glass.cardOpacity.coerceIn(0.06f, 0.48f)
    val rimAlpha = config.rimOpacity.coerceIn(0f, 0.55f)
    val rimContrast = if (config.isDark) Color.White else Color(0xFF0F172A)
    val accent = accentOverride ?: Color(config.accentColor)
    val defaultBorder = Color(config.borderColor)
    val resolvedBorder = if (accentHighlight || accentOverride != null) accent.copy(alpha = 0.72f) else defaultBorder

    val baseMod = when (mode) {
        SurfaceMode.OLED_SOLID -> {
            val solidColor = Color(ThemeConfig.enforceOpaque(baseArgb)).copy(alpha = max(alphaFloor, config.glass.cardOpacity.coerceIn(0.05f, 1f)))
            this.clip(shape).background(solidColor, shape).border(BorderStroke(borderWidth, resolvedBorder), shape)
        }
        SurfaceMode.SOFT_GLASS -> {
            val topAlpha = max(alphaFloor, (cardOp * (if (config.isDark) 0.92f else 0.78f)).coerceIn(0.08f, 0.72f))
            val botAlpha = max(alphaFloor, (cardOp * (if (config.isDark) 0.72f else 0.62f)).coerceIn(0.05f, 0.58f))
            val topColor = if (accentHighlight) {
                Color(
                    red = baseColor.red * 0.78f + accent.red * 0.22f,
                    green = baseColor.green * 0.78f + accent.green * 0.22f,
                    blue = baseColor.blue * 0.78f + accent.blue * 0.22f,
                    alpha = topAlpha
                )
            } else baseColor.copy(alpha = topAlpha)
            val bottomColor = baseColor.copy(alpha = botAlpha)
            val rimBrush = Brush.verticalGradient(
                colors = listOf(
                    if (accentHighlight) accent.copy(alpha = 0.82f) else Color.White.copy(alpha = if (config.isDark) rimAlpha.coerceAtLeast(0.30f).coerceAtMost(0.62f) else 0.78f),
                    resolvedBorder.copy(alpha = if (config.isDark) 0.16f else 0.22f),
                    rimContrast.copy(alpha = if (config.isDark) 0.20f else 0.14f)
                )
            )
            this.clip(shape).background(Brush.verticalGradient(listOf(topColor, bottomColor)), shape).border(BorderStroke(borderWidth, rimBrush), shape)
        }
        SurfaceMode.FROSTED_GLASS -> {
            val maxGlass = if (config.isDark) 0.44f else 0.50f
            val deepAlpha = max(alphaFloor, (cardOp * (if (config.isDark) 0.88f else 0.72f)).coerceIn(0.10f, maxGlass))
            val topColor = if (accentHighlight) {
                Color(
                    red = baseColor.red * 0.78f + accent.red * 0.22f,
                    green = baseColor.green * 0.78f + accent.green * 0.22f,
                    blue = baseColor.blue * 0.78f + accent.blue * 0.22f,
                    alpha = max(alphaFloor, (deepAlpha + 0.04f).coerceAtMost(0.56f))
                )
            } else baseColor.copy(alpha = deepAlpha)
            val lowColor = Color(config.surfaceElevated).copy(alpha = max(alphaFloor, (deepAlpha * 0.78f).coerceAtMost(0.46f)))
            val topWash = Color.White.copy(alpha = if (config.isDark) 0.14f else 0.42f)
            val rimBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (config.isDark) rimAlpha.coerceAtLeast(0.42f).coerceAtMost(0.72f) else 0.90f),
                    if (accentHighlight || accentOverride != null) accent.copy(alpha = 0.70f) else rimContrast.copy(alpha = if (config.isDark) 0.14f else 0.18f),
                    Color.White.copy(alpha = if (config.isDark) 0.24f else 0.34f)
                )
            )
            this.clip(shape)
                .background(Brush.verticalGradient(listOf(topColor, lowColor)), shape)
                .background(Brush.verticalGradient(0f to topWash, 0.34f to Color.Transparent), shape)
                .border(BorderStroke(borderWidth, rimBrush), shape)
        }
        SurfaceMode.OUTLINE_ONLY -> {
            this.clip(shape)
                .background(if (alphaFloor > 0f) baseColor.copy(alpha = alphaFloor) else if (accentHighlight) accent.copy(alpha = 0.12f) else Color.Transparent, shape)
                .border(BorderStroke(borderWidth.coerceAtLeast(1.dp), resolvedBorder), shape)
        }
        SurfaceMode.MATERIAL_3 -> {
            val tonal = if (accentHighlight) {
                accent.copy(alpha = if (config.isDark) 0.20f else 0.14f)
            } else Color(ThemeConfig.enforceOpaque(baseArgb)).copy(alpha = max(alphaFloor, cardOp))
            this.clip(shape).background(tonal, shape).border(BorderStroke(borderWidth * 0.8f, resolvedBorder.copy(alpha = 0.58f)), shape)
        }
    }

    val applyShimmer = config.glass.cardEdgeShimmer &&
        (mode == SurfaceMode.FROSTED_GLASS || mode == SurfaceMode.SOFT_GLASS) &&
        config.glass.gpuTier != GpuTier.LITE &&
        LiquidGlassEngine.supportsAgslShaders

    if (!applyShimmer) {
        baseMod
    } else {
        // P0-01 FIX: Allocate RuntimeShader ONCE per surface node via remember(), update uniforms in-place!
        val rimHolder = remember(applyShimmer) { LiquidGlassEngine.createRimShaderHolder() }
        if (rimHolder == null) {
            baseMod
        } else {
            val shimmerStrength = if (mode == SurfaceMode.FROSTED_GLASS) 0.26f else 0.16f
            val shimmerTint = if (accentHighlight || accentOverride != null) accent else Color(config.accentSecondary)
            val animateNow = enableAnimatedShimmer && config.glass.animatedRimSweep && config.glass.gpuTier == GpuTier.ULTRA
            baseMod.drawWithContent {
                drawContent()
                val t = if (animateNow) shaderClockState.value else 1.4f
                rimHolder.update(size.width, size.height, t, shimmerStrength, shimmerTint)
                drawRect(brush = rimHolder.brush)
            }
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
        animationSpec = if (motion.reduceMotion) tween(60) else spring(
            dampingRatio = motion.dampingRatio,
            stiffness = motion.stiffness
        ),
        label = "yamraj_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

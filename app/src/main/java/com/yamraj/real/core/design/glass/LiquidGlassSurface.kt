package com.yamraj.real.core.design.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.tokens.LocalDesignTokens
import com.yamraj.real.core.design.tokens.LocalGlassNesting

/**
 * Tier 1 Floating Chrome Liquid Glass Surface (Apple Laws 1–6).
 *
 * Isolates the AGSL/RenderEffect optical pass on a `matchParentSize` background
 * layer while keeping foreground content 100% sharp and un-blurred.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    variant: GlassVariant = GlassVariant.REGULAR,
    surfaceMode: SurfaceMode = SurfaceMode.LIQUID_GLASS,
    tint: Color? = null,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.Center,
    requiresRichBackdrop: Boolean = false,
    lightDirX: Float = -0.35f,
    lightDirY: Float = -0.85f,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalDesignTokens.current
    val nested = LocalGlassNesting.current
    val a11y = tokens.accessibility

    val effectiveVariant = when {
        nested -> GlassVariant.IDENTITY
        variant == GlassVariant.CLEAR && !requiresRichBackdrop -> GlassVariant.REGULAR
        a11y.reduceTransparency -> GlassVariant.IDENTITY
        else -> variant
    }

    val resolvedTint = tint ?: tokens.glassBaseTint
    val transparency = tokens.glassTransparency.coerceIn(0f, 1f)
    val tintAlpha: Float = when (effectiveVariant) {
        GlassVariant.IDENTITY -> 0.92f
        GlassVariant.CLEAR -> 0.10f + transparency * 0.12f
        GlassVariant.REGULAR -> 0.22f + transparency * 0.34f
    }

    val topRimAlpha = if (a11y.increaseContrast) 0.68f else 0.42f
    val bottomRimAlpha = if (a11y.increaseContrast) 0.30f else 0.12f
    val rimColor = if (tokens.isDark) Color.White else Color(0xFF1C2331)

    val shape = RoundedCornerShape(cornerRadius)
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    val shadowPx = with(density) { if (nested) 0f else elevation.toPx() }
    var size by remember { mutableStateOf(IntSize.Zero) }

    val renderPath = remember(effectiveVariant, surfaceMode, a11y.reduceTransparency) {
        if (effectiveVariant == GlassVariant.IDENTITY) GlassRenderPath.TINT_FALLBACK
        else resolveGlassRenderPath(Build.VERSION.SDK_INT, a11y.reduceTransparency, surfaceMode)
    }

    val effect: ComposeRenderEffect? = remember(
        renderPath, size, radiusPx, resolvedTint, tintAlpha, a11y.increaseContrast, lightDirX, lightDirY
    ) {
        if (size.width <= 0 || size.height <= 0 || renderPath == GlassRenderPath.TINT_FALLBACK) null
        else LiquidGlassEngine.buildRenderEffect(
            path = renderPath,
            widthPx = size.width.toFloat(),
            heightPx = size.height.toFloat(),
            radiusPx = radiusPx,
            tint = resolvedTint,
            tintAlpha = tintAlpha,
            increaseContrast = a11y.increaseContrast,
            lightDirX = lightDirX,
            lightDirY = lightDirY
        )
    }

    val baseBrush = remember(resolvedTint, tintAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                resolvedTint.copy(alpha = (tintAlpha * 1.15f).coerceAtMost(1f)),
                resolvedTint.copy(alpha = (tintAlpha * 0.80f).coerceAtMost(1f))
            )
        )
    }

    val rimBrush = remember(rimColor, topRimAlpha, bottomRimAlpha) {
        Brush.linearGradient(
            colors = listOf(
                rimColor.copy(alpha = topRimAlpha),
                rimColor.copy(alpha = bottomRimAlpha),
                rimColor.copy(alpha = topRimAlpha * 0.45f)
            )
        )
    }

    val shadowColor = if (tokens.isDark) Color(0x99000000) else Color(0x33000000)

    CompositionLocalProvider(LocalGlassNesting provides true) {
        Box(
            modifier = modifier
                .graphicsLayer {
                    shadowElevation = shadowPx
                    this.shape = shape
                    ambientShadowColor = shadowColor
                    spotShadowColor = shadowColor
                    clip = false
                }
                .clip(shape)
                .onSizeChanged { size = it },
            propagateMinConstraints = true
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        this.renderEffect = effect
                    }
                    .background(baseBrush, shape)
                    .border(1.dp, rimBrush, shape)
            )
            Box(
                modifier = Modifier.padding(contentPadding),
                contentAlignment = contentAlignment,
                content = content
            )
        }
    }
}

package com.yamraj.real.core.design.glass

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.tokens.LocalDesignTokens

@Stable
class BackdropState {
    var bgLayer by mutableStateOf<GraphicsLayer?>(null)
    var bgCoords: LayoutCoordinates? = null
    var contentLayer by mutableStateOf<GraphicsLayer?>(null)
    var contentCoords: LayoutCoordinates? = null
}

val LocalBackdropState = staticCompositionLocalOf { BackdropState() }

internal object RealBackdropAgslEngine {

    private const val BACKDROP_GLASS_AGSL: String = """
        uniform shader content;
        uniform float2 size;
        uniform float  cornerRadius;
        uniform float4 tintColor;
        uniform float  tintAlpha;
        uniform float  refractionPx;
        uniform float  dispersion;
        uniform float  rimIntensity;
        uniform float2 lightDir;

        float roundedBoxSDF(float2 p, float2 halfSize, float r) {
            float cr = clamp(r, 0.0, min(halfSize.x, halfSize.y));
            float2 b = halfSize - float2(cr);
            float2 q = abs(p) - b;
            return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
        }

        half4 main(float2 coord) {
            float2 halfSize = size * 0.5;
            float2 p = coord - halfSize;
            float d = roundedBoxSDF(p, halfSize, cornerRadius);
            float shapeAlpha = smoothstep(1.2, -1.2, d);

            float bevelWidth = clamp(min(halfSize.x, halfSize.y) * 0.44, 8.0, 26.0);
            float bevelT = clamp(1.0 - (max(-d, 0.0) / bevelWidth), 0.0, 1.0);
            float bevelCurve = bevelT * bevelT * bevelT;

            float eps = 1.0;
            float dx = roundedBoxSDF(p + float2(eps, 0.0), halfSize, cornerRadius) - d;
            float dy = roundedBoxSDF(p + float2(0.0, eps), halfSize, cornerRadius) - d;
            float2 normal = normalize(float2(dx, dy) + float2(0.0001, 0.0001));

            float2 offsetVec = -normal * (refractionPx * bevelCurve);
            float2 minUv = float2(0.5);
            float2 maxUv = max(size - float2(0.5), float2(1.0));

            float2 uvG = clamp(coord + offsetVec, minUv, maxUv);
            float2 uvR = clamp(coord + offsetVec * (1.0 + dispersion), minUv, maxUv);
            float2 uvB = clamp(coord + offsetVec * (1.0 - dispersion), minUv, maxUv);

            half4 sG = content.eval(uvG);
            half4 sR = content.eval(uvR);
            half4 sB = content.eval(uvB);

            float aR = max(float(sR.a), 0.001);
            float aG = max(float(sG.a), 0.001);
            float aB = max(float(sB.a), 0.001);
            float3 refracted = clamp(
                float3(float(sR.r) / aR, float(sG.g) / aG, float(sB.b) / aB),
                float3(0.0),
                float3(1.0)
            ) * float(sG.a);

            // Clamp base above 0 to prevent undefined pow(0, y) NaNs on mobile GPUs
            float2 lDir = normalize(lightDir);
            float ndlKey = clamp(dot(normal, lDir), 0.0001, 1.0);
            float ndlBack = clamp(dot(normal, -lDir), 0.0001, 1.0);
            float rim = (pow(ndlKey, 2.2) + pow(ndlBack, 3.0) * 0.42) * bevelCurve * rimIntensity;
            float edgeLine = exp(-abs(d + 1.0) * 0.85) * (0.28 + 0.42 * ndlKey) * rimIntensity;
            float sheen = clamp(1.0 - (coord.y / max(size.y, 1.0)), 0.0, 1.0);
            float innerGloss = sheen * sheen * 0.18;

            float3 lifted = mix(refracted, float3(1.0), 0.08);
            float3 glassRgb = mix(lifted, tintColor.rgb, clamp(tintAlpha, 0.0, 1.0));
            glassRgb += float3(rim + edgeLine + innerGloss);
            glassRgb = clamp(glassRgb, float3(0.0), float3(1.0));

            float outAlpha = shapeAlpha;
            return half4(half3(glassRgb * outAlpha), half(outAlpha));
        }
    """

    @RequiresApi(Build.VERSION_CODES.S)
    fun buildBlurOnlyEffect(blurPx: Float): ComposeRenderEffect? = runCatching {
        val safeBlur = blurPx.coerceIn(1f, 64f)
        PlatformRenderEffect
            .createBlurEffect(safeBlur, safeBlur, AndroidShader.TileMode.CLAMP)
            .asComposeRenderEffect()
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun buildChainedGlassEffect(
        widthPx: Float,
        heightPx: Float,
        radiusPx: Float,
        blurPx: Float,
        tint: Color,
        tintAlpha: Float,
        refractionPx: Float,
        dispersion: Float,
        rimIntensity: Float
    ): ComposeRenderEffect? = runCatching {
        val shader = RuntimeShader(BACKDROP_GLASS_AGSL).apply {
            setFloatUniform("size", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
            setFloatUniform("cornerRadius", radiusPx.coerceAtLeast(0f))
            setFloatUniform("tintColor", tint.red, tint.green, tint.blue, tint.alpha)
            setFloatUniform("tintAlpha", tintAlpha.coerceIn(0f, 1f))
            setFloatUniform("refractionPx", refractionPx.coerceIn(0f, 24f))
            setFloatUniform("dispersion", dispersion.coerceIn(0f, 0.5f))
            setFloatUniform("rimIntensity", rimIntensity.coerceIn(0f, 1f))
            setFloatUniform("lightDir", -0.35f, -0.88f)
        }
        val agslEffect = PlatformRenderEffect.createRuntimeShaderEffect(shader, "content")
        val chained = if (blurPx > 0.5f) {
            val safeBlur = blurPx.coerceIn(1f, 64f)
            val blurEffect = PlatformRenderEffect.createBlurEffect(
                safeBlur, safeBlur, AndroidShader.TileMode.CLAMP
            )
            PlatformRenderEffect.createChainEffect(agslEffect, blurEffect)
        } else {
            agslEffect
        }
        chained.asComposeRenderEffect()
    }.getOrNull()
}

@Composable
fun RealBackdropGlassSurface(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    cornerRadius: Dp = 28.dp,
    blurRadius: Dp = 18.dp,
    tintAlpha: Float = 0.24f,
    refractionDp: Dp = 9.dp,
    dispersion: Float = 0.14f,
    shadowElevation: Dp = 12.dp,
    sampleContentLayer: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalDesignTokens.current
    val backdrop = LocalBackdropState.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(cornerRadius)
    val reduceTransparency = tokens.accessibility.reduceTransparency
    val increaseContrast = tokens.accessibility.increaseContrast

    val resolvedTint = tint ?: tokens.glassBaseTint
    val effectiveTintAlpha = if (reduceTransparency) 0.90f else tintAlpha.coerceIn(0.04f, 0.72f)
    val radiusPx = with(density) { cornerRadius.toPx() }
    val blurPx = with(density) { blurRadius.toPx() }
    val refractPx = with(density) { refractionDp.toPx() }
    val rimIntensity = if (increaseContrast) 0.78f else 0.52f

    var size by remember { mutableStateOf(IntSize.Zero) }
    var myCoords: LayoutCoordinates? by remember { mutableStateOf(null) }

    val glassEffect: ComposeRenderEffect? = remember(
        reduceTransparency, size, radiusPx, blurPx, resolvedTint, effectiveTintAlpha, refractPx, dispersion, rimIntensity
    ) {
        if (reduceTransparency || size.width <= 0 || size.height <= 0) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RealBackdropAgslEngine.buildChainedGlassEffect(
                widthPx = size.width.toFloat(),
                heightPx = size.height.toFloat(),
                radiusPx = radiusPx,
                blurPx = blurPx,
                tint = resolvedTint,
                tintAlpha = effectiveTintAlpha,
                refractionPx = refractPx,
                dispersion = dispersion,
                rimIntensity = rimIntensity
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RealBackdropAgslEngine.buildBlurOnlyEffect(blurPx)
        } else {
            null
        }
    }

    val rimBrush = remember(tokens.isDark, increaseContrast) {
        val top = if (tokens.isDark) Color.White.copy(alpha = if (increaseContrast) 0.78f else 0.56f) else Color.White.copy(alpha = 0.92f)
        val mid = if (tokens.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.10f)
        val bot = if (tokens.isDark) Color.White.copy(alpha = if (increaseContrast) 0.44f else 0.28f) else Color(0xFF0F172A).copy(alpha = 0.18f)
        Brush.verticalGradient(listOf(top, mid, bot))
    }

    val fallbackBgBrush = remember(resolvedTint, effectiveTintAlpha) {
        Brush.verticalGradient(
            listOf(
                resolvedTint.copy(alpha = (effectiveTintAlpha * 1.15f).coerceAtMost(0.95f)),
                resolvedTint.copy(alpha = (effectiveTintAlpha * 0.85f).coerceAtMost(0.92f))
            )
        )
    }

    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.42f),
                        spotColor = Color.Black.copy(alpha = 0.52f)
                    )
                } else Modifier
            )
            .clip(shape)
            .onSizeChanged { size = it }
            .onGloballyPositioned { myCoords = it }
    ) {
        val bgLayerRef = backdrop.bgLayer
        val contentLayerRef = if (sampleContentLayer) backdrop.contentLayer else null
        val canSample = !reduceTransparency && bgLayerRef != null

        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (canSample) {
                        Modifier
                            .graphicsLayer {
                                clip = true
                                this.shape = shape
                                this.renderEffect = glassEffect
                            }
                            .drawWithContent {
                                val dst = myCoords
                                val bgSrc = backdrop.bgCoords
                                val bg = backdrop.bgLayer
                                val drewBg = if (dst != null && dst.isAttached && bgSrc != null && bgSrc.isAttached && bg != null) {
                                    val pos = bgSrc.localPositionOf(dst, Offset.Zero)
                                    translate(left = -pos.x, top = -pos.y) {
                                        drawLayer(bg)
                                    }
                                    true
                                } else false

                                if (!drewBg) {
                                    drawRect(brush = fallbackBgBrush)
                                }

                                if (sampleContentLayer) {
                                    val cSrc = backdrop.contentCoords
                                    val c = contentLayerRef
                                    if (dst != null && dst.isAttached && cSrc != null && cSrc.isAttached && c != null) {
                                        val cPos = cSrc.localPositionOf(dst, Offset.Zero)
                                        translate(left = -cPos.x, top = -cPos.y) {
                                            drawLayer(c)
                                        }
                                    }
                                }

                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    drawRect(brush = fallbackBgBrush)
                                }
                            }
                    } else {
                        Modifier.background(fallbackBgBrush, shape)
                    }
                )
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.dp, rimBrush, shape)
        )

        Box(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

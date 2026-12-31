package com.yamraj.real.core.design.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * First-party Android AGSL + RenderEffect optical glass engine (V3 Ultra).
 *
 * Skia/HWUI premultiplied-alpha compliant: unpremultiplies `content.eval()`
 * samples before refraction/lighting/tinting, and outputs strictly premultiplied
 * `half4(rgb * outAlpha, outAlpha)` to prevent OLED edge halos.
 */
internal object LiquidGlassEngine {

    private const val AGSL_GLASS: String = """
        uniform shader content;
        uniform float2 size;
        uniform float  cornerRadius;
        uniform float  tintAlpha;
        uniform float4 tintColor;
        uniform float2 lightDir;
        uniform float  rimIntensity;
        uniform float  dispersionStrength;
        uniform float  refractionStrength;
        uniform float  contrastBoost;

        float roundedBoxSDF(float2 p, float2 halfSize, float r) {
            float cr = clamp(r, 0.0, min(halfSize.x, halfSize.y));
            float2 b = halfSize - float2(cr);
            float2 q = abs(p) - b;
            return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
        }

        half3 unpremul(half4 c) {
            return c.rgb / max(c.a, half(0.0001));
        }

        half4 main(float2 coord) {
            float2 halfSize = size * 0.5;
            float2 p = coord - halfSize;
            float d = roundedBoxSDF(p, halfSize, cornerRadius);
            float shapeAlpha = smoothstep(1.0, -1.0, d);
            if (shapeAlpha <= 0.001) {
                return half4(0.0);
            }

            // Physical bevel zone near perimeter (6..18px inward)
            float bevelWidth = max(6.0, min(18.0, min(halfSize.x, halfSize.y) * 0.35));
            float bevelFactor = clamp(1.0 - (-d / bevelWidth), 0.0, 1.0);
            float bevelCurve = bevelFactor * bevelFactor;

            float eps = 1.0;
            float dx = roundedBoxSDF(p + float2(eps, 0.0), halfSize, cornerRadius) - d;
            float dy = roundedBoxSDF(p + float2(0.0, eps), halfSize, cornerRadius) - d;
            float2 normal = normalize(float2(dx, dy) + float2(0.0001, 0.0001));

            float2 refractOffset = normal * refractionStrength * bevelCurve * 14.0;
            float2 minUv = float2(0.5);
            float2 maxUv = max(size - float2(0.5), float2(1.0));

            float2 uvG = clamp(coord + refractOffset, minUv, maxUv);
            float2 uvR = clamp(coord + refractOffset * (1.0 + dispersionStrength), minUv, maxUv);
            float2 uvB = clamp(coord + refractOffset * (1.0 - dispersionStrength), minUv, maxUv);

            half4 sG = content.eval(uvG);
            half4 sR = content.eval(uvR);
            half4 sB = content.eval(uvB);

            half3 rgbG = unpremul(sG);
            half3 rgbR = unpremul(sR);
            half3 rgbB = unpremul(sB);

            // Directional top-left key specular + soft bottom-right secondary rim
            float2 lDir = normalize(lightDir);
            float keyRim = pow(clamp(dot(normal, lDir), 0.0, 1.0), 2.4) * bevelCurve;
            float backRim = pow(clamp(dot(normal, -lDir), 0.0, 1.0), 3.2) * bevelCurve * 0.35;
            float specular = (keyRim + backRim) * rimIntensity;

            // Subtle top inner gloss sheen
            float topGloss = clamp(1.0 - (coord.y / max(size.y, 1.0)), 0.0, 1.0) * 0.08 * (1.0 - bevelCurve * 0.5);

            half3 dispersed = half3(rgbR.r, rgbG.g, rgbB.b);
            half3 tinted = mix(dispersed, half3(tintColor.rgb), half(tintAlpha));
            half3 lit = clamp(tinted + half3(half(specular + topGloss)), half3(0.0), half3(1.0));
            half3 finalRgb = clamp(mix(lit, lit * half(1.0 + contrastBoost), half(contrastBoost * 0.45)), half3(0.0), half3(1.0));

            half outAlpha = half(shapeAlpha) * max(sG.a, half(tintAlpha));
            return half4(finalRgb * outAlpha, outAlpha);
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun buildShader(
        widthPx: Float,
        heightPx: Float,
        radiusPx: Float,
        tint: Color,
        tintAlpha: Float,
        increaseContrast: Boolean,
        lightDirX: Float = -0.35f,
        lightDirY: Float = -0.85f
    ): RuntimeShader? = runCatching {
        RuntimeShader(AGSL_GLASS).apply {
            setFloatUniform("size", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
            setFloatUniform("cornerRadius", radiusPx.coerceAtLeast(0f))
            setFloatUniform("tintAlpha", tintAlpha.coerceIn(0f, 1f))
            setFloatUniform("tintColor", tint.red, tint.green, tint.blue, tint.alpha)
            setFloatUniform("lightDir", lightDirX, lightDirY)
            setFloatUniform("rimIntensity", if (increaseContrast) 0.72f else 0.45f)
            setFloatUniform("dispersionStrength", if (increaseContrast) 0.22f else 0.14f)
            setFloatUniform("refractionStrength", 0.55f)
            setFloatUniform("contrastBoost", if (increaseContrast) 0.28f else 0.08f)
        }
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun chainedGlassEffect(shader: RuntimeShader, blurRadiusPx: Float): RenderEffect {
        val shaderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        return if (blurRadiusPx >= 1f) {
            val blur = blurEffect(blurRadiusPx)
            RenderEffect.createChainEffect(shaderEffect, blur)
        } else {
            shaderEffect
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun blurEffect(radiusPx: Float): RenderEffect =
        RenderEffect.createBlurEffect(
            radiusPx.coerceIn(1f, 36f),
            radiusPx.coerceIn(1f, 36f),
            AndroidShader.TileMode.CLAMP
        )

    fun buildRenderEffect(
        path: GlassRenderPath,
        widthPx: Float,
        heightPx: Float,
        radiusPx: Float,
        tint: Color,
        tintAlpha: Float,
        increaseContrast: Boolean,
        lightDirX: Float = -0.35f,
        lightDirY: Float = -0.85f
    ): androidx.compose.ui.graphics.RenderEffect? {
        return when (path) {
            GlassRenderPath.AGSL -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
                val shader = buildShader(
                    widthPx, heightPx, radiusPx, tint, tintAlpha, increaseContrast, lightDirX, lightDirY
                ) ?: return null
                chainedGlassEffect(shader, blurRadiusPx = 6f).asComposeRenderEffect()
            }
            GlassRenderPath.RENDER_EFFECT_BLUR -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
                blurEffect(radiusPx = 16f).asComposeRenderEffect()
            }
            GlassRenderPath.TINT_FALLBACK -> null
        }
    }
}

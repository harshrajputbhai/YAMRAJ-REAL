package com.yamraj.real.core.design

import android.graphics.Bitmap
import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Random

object LiquidGlassEngine {
    /**
     * Pure AGSL procedural aurora caustic mesh — zero sampler dependencies.
     * Uses constant bounds, float2 fragCoord, max() zero-guards & clamped half4 output.
     */
    const val AURORA_AGSL = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
uniform float uIridescence;
uniform float4 uTintA;
uniform float4 uTintB;

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

    float t = uTime * 0.42;
    float w1 = sin(p.x * 3.1 + t) * cos(p.y * 2.6 - t * 0.7);
    float w2 = cos(p.x * 2.2 - t * 0.65 + p.y * 2.9);
    float w3 = sin((p.x + p.y) * 4.0 - t * 0.85);
    float field = (w1 * 0.45 + w2 * 0.35 + w3 * 0.20) * 0.5 + 0.5;

    float2 c1 = float2(sin(t * 0.7) * 0.32, cos(t * 0.5) * 0.28);
    float2 c2 = float2(cos(t * 0.6) * 0.36, sin(t * 0.8) * 0.26);
    float orb1 = exp(-dot(p - c1, p - c1) * 4.2);
    float orb2 = exp(-dot(p - c2, p - c2) * 3.8);

    float3 col = mix(uTintA.rgb, uTintB.rgb, clamp(field + orb2 * 0.35, 0.0, 1.0));
    float irid = sin((uv.x * 5.0 + uv.y * 3.5 + t) * 3.14159) * 0.5 + 0.5;
    float3 prism = float3(0.55 + 0.45 * irid, 0.72, 1.0 - 0.35 * irid);
    col = mix(col, prism * col * 1.25, uIridescence * 0.45);

    float energy = clamp((orb1 * 0.58 + orb2 * 0.52 + field * 0.16) * uIntensity, 0.0, 0.68);
    return half4(half3(clamp(col * energy, 0.0, 1.0)), half(energy));
}
"""

    /**
     * Subtle liquid specular sheen overlay for glass card rims (API 33+).
     */
    const val GLASS_RIM_AGSL = """
uniform float2 uRes;
uniform float uTime;
uniform float uStrength;
uniform float4 uTint;

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float diag = uv.x * 0.75 + uv.y * 0.35;
    float sweep = fract(uTime * 0.16);
    float dist = abs(diag - sweep);
    float band = exp(-dist * dist * 46.0);
    float edge = smoothstep(0.0, 0.08, uv.y) * (1.0 - smoothstep(0.18, 0.65, uv.y));
    float alpha = clamp((band * 0.45 + edge * 0.30) * uStrength, 0.0, 0.42);
    float3 rgb = mix(float3(1.0, 1.0, 1.0), uTint.rgb, 0.38);
    return half4(half3(clamp(rgb * alpha, 0.0, 1.0)), half(alpha));
}
"""

    val supportsBackdropBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val supportsAgslShaders: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun createBackdropBlurEffect(radiusPx: Float): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val safe = radiusPx.coerceIn(1f, 80f)
        return runCatching {
            BlurApi31.create(safe)
        }.getOrNull()
    }

    fun buildAuroraBrush(
        widthPx: Float,
        heightPx: Float,
        timeSec: Float,
        intensity: Float,
        iridescence: Float,
        tintA: Color,
        tintB: Color
    ): ShaderBrush? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (intensity <= 0.01f) return null
        return runCatching {
            AgslApi33.createAuroraBrush(widthPx, heightPx, timeSec, intensity, iridescence, tintA, tintB)
        }.getOrNull()
    }

    fun buildRimBrush(
        widthPx: Float,
        heightPx: Float,
        timeSec: Float,
        strength: Float,
        tint: Color
    ): ShaderBrush? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (strength <= 0.01f) return null
        return runCatching {
            // Isolated shader instance cached via drawWithCache avoids cross-card uniform bleed
            AgslApi33.createIsolatedRimBrush(widthPx, heightPx, timeSec, strength, tint)
        }.getOrNull()
    }

    @Volatile
    private var cachedGrain: ImageBitmap? = null

    @Volatile
    private var cachedGrainBrush: ShaderBrush? = null

    fun getFilmGrainBrush(): ShaderBrush {
        cachedGrainBrush?.let { return it }
        val bmp = getFilmGrainTile()
        val brush = ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
        cachedGrainBrush = brush
        return brush
    }

    fun getFilmGrainTile(): ImageBitmap {
        cachedGrain?.let { return it }
        val size = 64
        val rng = Random(202605L)
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val luma = rng.nextInt(256)
            pixels[i] = (0xFF shl 24) or (luma shl 16) or (luma shl 8) or luma
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val img = bmp.asImageBitmap()
        cachedGrain = img
        return img
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private object BlurApi31 {
        fun create(radiusPx: Float): RenderEffect {
            return PlatformRenderEffect
                .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object AgslApi33 {
        private var auroraShader: RuntimeShader? = null

        fun createAuroraBrush(
            w: Float,
            h: Float,
            t: Float,
            intensity: Float,
            iridescence: Float,
            a: Color,
            b: Color
        ): ShaderBrush {
            val sh = auroraShader ?: RuntimeShader(AURORA_AGSL).also { auroraShader = it }
            sh.setFloatUniform("uRes", w.coerceAtLeast(1f), h.coerceAtLeast(1f))
            sh.setFloatUniform("uTime", t)
            sh.setFloatUniform("uIntensity", intensity.coerceIn(0f, 0.9f))
            sh.setFloatUniform("uIridescence", iridescence.coerceIn(0f, 1f))
            sh.setFloatUniform("uTintA", a.red, a.green, a.blue, 1f)
            sh.setFloatUniform("uTintB", b.red, b.green, b.blue, 1f)
            return ShaderBrush(sh)
        }

        fun createIsolatedRimBrush(
            w: Float,
            h: Float,
            t: Float,
            strength: Float,
            tint: Color
        ): ShaderBrush {
            val sh = RuntimeShader(GLASS_RIM_AGSL)
            sh.setFloatUniform("uRes", w.coerceAtLeast(1f), h.coerceAtLeast(1f))
            sh.setFloatUniform("uTime", t)
            sh.setFloatUniform("uStrength", strength.coerceIn(0f, 0.8f))
            sh.setFloatUniform("uTint", tint.red, tint.green, tint.blue, 1f)
            return ShaderBrush(sh)
        }
    }
}

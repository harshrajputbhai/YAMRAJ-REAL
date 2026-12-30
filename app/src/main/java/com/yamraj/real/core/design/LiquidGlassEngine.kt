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
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Random

sealed class AgslCompileResult {
    data class Ok(val summary: String, val uniforms: Set<String> = emptySet()) : AgslCompileResult()
    data class Error(val message: String) : AgslCompileResult()
}

data class AgslTemplate(
    val name: String,
    val code: String
)

/**
 * Reusable per-surface AGSL rim shader holder (P0-01 Fix).
 * Compiled ONCE per surface via remember() and updated in-place inside DrawScope.
 */
interface RimShaderHolder {
    val brush: ShaderBrush
    fun update(w: Float, h: Float, timeSec: Float, strength: Float, tint: Color)
}

object LiquidGlassEngine {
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

    float2 c1 = float2(sin(t * 0.7) * 0.34, cos(t * 0.5) * 0.28);
    float2 c2 = float2(cos(t * 0.6) * 0.38, sin(t * 0.8) * 0.28);
    float orb1 = exp(-dot(p - c1, p - c1) * 4.5);
    float orb2 = exp(-dot(p - c2, p - c2) * 4.1);

    float3 col = mix(uTintA.rgb, uTintB.rgb, clamp(field + orb2 * 0.35, 0.0, 1.0));
    float irid = sin((uv.x * 5.0 + uv.y * 3.5 + t) * 3.14159) * 0.5 + 0.5;
    float3 prism = float3(0.55 + 0.45 * irid, 0.72, 1.0 - 0.35 * irid);
    col = mix(col, prism * col * 1.18, uIridescence * 0.42);

    float energy = clamp((orb1 * 0.55 + orb2 * 0.48 + field * 0.14) * uIntensity, 0.0, 0.62);
    return half4(half3(clamp(col * energy, 0.0, 1.0)), half(energy));
}
"""

    const val GLASS_RIM_AGSL = """
uniform float2 uRes;
uniform float uTime;
uniform float uStrength;
uniform float4 uTint;

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float diag = uv.x * 0.72 + uv.y * 0.32;
    float sweep = fract(uTime * 0.18);
    float dist = abs(diag - sweep);
    float band = exp(-dist * dist * 54.0);
    float topBevel = (1.0 - smoothstep(0.0, 0.16, uv.y)) * 0.42;
    float alpha = clamp((band * 0.48 + topBevel) * uStrength, 0.0, 0.34);
    float3 rgb = mix(float3(1.0, 1.0, 1.0), uTint.rgb, 0.40);
    return half4(half3(clamp(rgb * alpha, 0.0, 1.0)), half(alpha));
}
"""

    val builtInTemplates: List<AgslTemplate> = listOf(
        AgslTemplate(
            name = "Plasma Wave",
            code = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
uniform float4 uTintA;
uniform float4 uTintB;

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float v = sin(uv.x * 8.0 + uTime * 1.1) + sin((uv.y * 6.0 - uTime * 0.8));
    v = v * 0.25 + 0.5;
    float ring = sin(length(uv - 0.5) * 14.0 - uTime * 1.6) * 0.5 + 0.5;
    float3 col = mix(uTintA.rgb, uTintB.rgb, clamp(v * 0.65 + ring * 0.35, 0.0, 1.0));
    float a = clamp((v * 0.42 + ring * 0.28) * uIntensity, 0.0, 0.60);
    return half4(half3(clamp(col * a, 0.0, 1.0)), half(a));
}
""".trimIndent()
        ),
        AgslTemplate(
            name = "Cyber Grid",
            code = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
uniform float4 uTintA;
uniform float4 uTintB;

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float2 g = fract(uv * float2(10.0, 20.0) + float2(0.0, uTime * 0.15));
    float line = step(0.95, g.x) + step(0.95, g.y);
    line = clamp(line, 0.0, 1.0);
    float fade = smoothstep(1.0, 0.25, uv.y) * 0.85;
    float3 col = mix(uTintA.rgb, uTintB.rgb, uv.y);
    float a = clamp(line * fade * uIntensity * 0.72, 0.0, 0.48);
    return half4(half3(clamp(col * a, 0.0, 1.0)), half(a));
}
""".trimIndent()
        ),
        AgslTemplate(
            name = "Neon Vignette",
            code = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
uniform float4 uTintA;
uniform float4 uTintB;

half4 main(float2 fragCoord) {
    float2 res = max(uRes, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float d = length(uv - float2(0.5, 0.5)) * 1.414;
    float pulse = 0.85 + 0.15 * sin(uTime * 1.2);
    float edge = smoothstep(0.42, 1.0, d) * pulse;
    float3 col = mix(uTintA.rgb, uTintB.rgb, uv.x);
    float a = clamp(edge * uIntensity * 0.85, 0.0, 0.65);
    return half4(half3(clamp(col * a, 0.0, 1.0)), half(a));
}
""".trimIndent()
        )
    )

    private val blockCommentRegex = Regex("""/\*[\s\S]*?\*/""")
    private val lineCommentRegex = Regex("""//[^\n]*""")
    private val uniformDeclRegex = Regex("""\buniform\s+\w+\s+(\w+)\s*;""")

    val supportsBackdropBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val supportsAgslShaders: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun stripCommentsAndParseUniforms(source: String): Set<String> {
        val noBlock = blockCommentRegex.replace(source, " ")
        val noLine = lineCommentRegex.replace(noBlock, " ")
        return uniformDeclRegex.findAll(noLine).map { it.groupValues[1] }.toSet()
    }

    fun createBackdropBlurEffect(radiusPx: Float): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val safe = radiusPx.coerceIn(1f, 80f)
        return runCatching { BlurApi31.create(safe) }.getOrNull()
    }

    fun createRimShaderHolder(): RimShaderHolder? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return runCatching { AgslApi33.createRimHolder() }.getOrNull()
    }

    fun validateAndCompileCustomAgsl(source: String): AgslCompileResult {
        val trimmed = source.trim()
        if (trimmed.isEmpty()) return AgslCompileResult.Error("Shader code is empty")
        if (trimmed.length > 16_000) return AgslCompileResult.Error("Shader exceeds 16 KB limit")
        val cleaned = lineCommentRegex.replace(blockCommentRegex.replace(trimmed, " "), " ")
        if ("#version" in cleaned || "gl_FragCoord" in cleaned || "sampler2D" in cleaned) {
            return AgslCompileResult.Error("Use AGSL syntax (no #version, gl_FragCoord or sampler2D)")
        }
        if (!Regex("""half4\s+main\s*\(\s*float2""").containsMatchIn(cleaned)) {
            return AgslCompileResult.Error("Entry point must be: half4 main(float2 fragCoord)")
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return AgslCompileResult.Error("Custom AGSL requires Android 13+ (API 33+)")
        }
        return AgslApi33.compileCustom(trimmed)
    }

    fun buildCustomAgslBrush(
        source: String,
        widthPx: Float,
        heightPx: Float,
        timeSec: Float,
        intensity: Float,
        iridescence: Float,
        tintA: Color,
        tintB: Color
    ): ShaderBrush? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (source.isBlank() || intensity <= 0.01f) return null
        return runCatching {
            AgslApi33.updateAndGetCustomBrush(source, widthPx, heightPx, timeSec, intensity, iridescence, tintA, tintB)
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
            AgslApi33.updateAndGetAuroraBrush(widthPx, heightPx, timeSec, intensity, iridescence, tintA, tintB)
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
        val rng = Random(202606L)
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
        private var auroraBrush: ShaderBrush? = null

        private var lastCustomSrc: String = ""
        private var customShader: RuntimeShader? = null
        private var customBrush: ShaderBrush? = null
        private var customUniforms: Set<String> = emptySet()

        fun createRimHolder(): RimShaderHolder {
            val sh = RuntimeShader(GLASS_RIM_AGSL)
            val br = ShaderBrush(sh)
            return object : RimShaderHolder {
                override val brush: ShaderBrush = br
                override fun update(w: Float, h: Float, timeSec: Float, strength: Float, tint: Color) {
                    sh.setFloatUniform("uRes", w.coerceAtLeast(1f), h.coerceAtLeast(1f))
                    sh.setFloatUniform("uTime", timeSec)
                    sh.setFloatUniform("uStrength", strength.coerceIn(0f, 0.8f))
                    sh.setFloatUniform("uTint", tint.red, tint.green, tint.blue, 1f)
                }
            }
        }

        fun compileCustom(source: String): AgslCompileResult {
            return try {
                val uniforms = stripCommentsAndParseUniforms(source)
                val sh = RuntimeShader(source)
                lastCustomSrc = source
                customShader = sh
                customBrush = ShaderBrush(sh)
                customUniforms = uniforms
                AgslCompileResult.Ok("Compiled cleanly on API ${Build.VERSION.SDK_INT}", uniforms)
            } catch (e: Exception) {
                AgslCompileResult.Error(e.message?.take(220) ?: "AGSL compile error")
            }
        }

        fun updateAndGetCustomBrush(
            source: String,
            w: Float,
            h: Float,
            t: Float,
            intensity: Float,
            iridescence: Float,
            a: Color,
            b: Color
        ): ShaderBrush? {
            if (customShader == null || lastCustomSrc != source) {
                if (compileCustom(source) is AgslCompileResult.Error) return null
            }
            val sh = customShader ?: return null
            val u = customUniforms
            if ("uRes" in u) sh.setFloatUniform("uRes", w.coerceAtLeast(1f), h.coerceAtLeast(1f))
            if ("uTime" in u) sh.setFloatUniform("uTime", t)
            if ("uIntensity" in u) sh.setFloatUniform("uIntensity", intensity.coerceIn(0f, 0.9f))
            if ("uIridescence" in u) sh.setFloatUniform("uIridescence", iridescence.coerceIn(0f, 1f))
            if ("uTintA" in u) sh.setFloatUniform("uTintA", a.red, a.green, a.blue, 1f)
            if ("uTintB" in u) sh.setFloatUniform("uTintB", b.red, b.green, b.blue, 1f)
            return customBrush
        }

        fun updateAndGetAuroraBrush(
            w: Float,
            h: Float,
            t: Float,
            intensity: Float,
            iridescence: Float,
            a: Color,
            b: Color
        ): ShaderBrush {
            val sh = auroraShader ?: RuntimeShader(AURORA_AGSL).also {
                auroraShader = it
                auroraBrush = ShaderBrush(it)
            }
            sh.setFloatUniform("uRes", w.coerceAtLeast(1f), h.coerceAtLeast(1f))
            sh.setFloatUniform("uTime", t)
            sh.setFloatUniform("uIntensity", intensity.coerceIn(0f, 0.9f))
            sh.setFloatUniform("uIridescence", iridescence.coerceIn(0f, 1f))
            sh.setFloatUniform("uTintA", a.red, a.green, a.blue, 1f)
            sh.setFloatUniform("uTintB", b.red, b.green, b.blue, 1f)
            return auroraBrush ?: ShaderBrush(sh).also { auroraBrush = it }
        }
    }
}

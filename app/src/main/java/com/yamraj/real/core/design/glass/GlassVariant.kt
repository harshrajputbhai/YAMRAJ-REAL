package com.yamraj.real.core.design.glass

enum class GlassVariant {
    REGULAR,
    CLEAR,
    IDENTITY
}

enum class SurfaceMode {
    LIQUID_GLASS,
    FROSTED_MATTE,
    SOLID_CLEAN
}

internal enum class GlassRenderPath {
    AGSL,
    RENDER_EFFECT_BLUR,
    TINT_FALLBACK
}

internal fun resolveGlassRenderPath(
    sdkInt: Int,
    reduceTransparency: Boolean,
    surfaceMode: SurfaceMode
): GlassRenderPath = when {
    surfaceMode == SurfaceMode.SOLID_CLEAN -> GlassRenderPath.TINT_FALLBACK
    reduceTransparency -> GlassRenderPath.TINT_FALLBACK
    surfaceMode == SurfaceMode.FROSTED_MATTE && sdkInt >= 31 -> GlassRenderPath.RENDER_EFFECT_BLUR
    sdkInt >= 33 -> GlassRenderPath.AGSL
    sdkInt >= 31 -> GlassRenderPath.RENDER_EFFECT_BLUR
    else -> GlassRenderPath.TINT_FALLBACK
}

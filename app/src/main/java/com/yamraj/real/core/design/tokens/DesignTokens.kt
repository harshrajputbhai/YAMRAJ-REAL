package com.yamraj.real.core.design.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class RadiusTokens(
    val sheet: Dp = 28.dp,
    val dialog: Dp = 26.dp,
    val card: Dp = 22.dp,
    val row: Dp = 16.dp,
    val iconTile: Dp = 14.dp,
    val pill: Dp = 24.dp,
    val capsule: Dp = 999.dp,
    val toggleKnob: Dp = 999.dp,
    val input: Dp = 14.dp,
    val badge: Dp = 10.dp
) {
    /** Apple Concentric Corner Law: outerRadius = innerRadius + padding. */
    fun outerFor(innerRadius: Dp, padding: Dp): Dp = innerRadius + padding
}

@Immutable
data class SpacingTokens(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val gap: Dp = 8.dp,
    val screenHorizontal: Dp = 16.dp,
    val rowVertical: Dp = 12.dp
)

@Immutable
data class ColorTokens(
    val obsidian: Color = Color(0xFF0A0D12),
    val obsidianElevated: Color = Color(0xE6131820),
    val obsidianSurface: Color = Color(0xFF1A2230),
    val obsidianInput: Color = Color(0xFF0B0F14),
    val porcelain: Color = Color(0xFFF5F5F7),
    val porcelainElevated: Color = Color(0xEBFFFFFF),
    val porcelainSurface: Color = Color(0xFFE8EBF0),
    val hairlineDark: Color = Color(0x2BFFFFFF),
    val hairlineStrongDark: Color = Color(0x55FFFFFF),
    val hairlineLight: Color = Color(0x1F000000),
    val hairlineStrongLight: Color = Color(0x3D000000),
    val scrimDark: Color = Color(0xCC000000),
    val scrimLight: Color = Color(0x99FFFFFF),
    val accentPrimary: Color = Color(0xFF0A84FF),
    val accentCyan: Color = Color(0xFF00D4FF),
    val accentSuccess: Color = Color(0xFF30D158),
    val accentWarning: Color = Color(0xFFFF9F0A),
    val accentDanger: Color = Color(0xFFFF453A),
    val textPrimaryDark: Color = Color(0xFFF5F7FA),
    val textSecondaryDark: Color = Color(0xFFA0AAB8),
    val textPrimaryLight: Color = Color(0xFF0D1117),
    val textSecondaryLight: Color = Color(0xFF4B5563)
)

@Immutable
data class TypographyTokens(
    val display: TextUnit = 28.sp,
    val title: TextUnit = 20.sp,
    val headline: TextUnit = 17.sp,
    val rowLabel: TextUnit = 15.sp,
    val subtitle: TextUnit = 13.sp,
    val caption: TextUnit = 12.sp,
    val badge: TextUnit = 11.sp,
    val mono: TextUnit = 12.sp,
    val weightRegular: FontWeight = FontWeight.Normal,
    val weightMedium: FontWeight = FontWeight.Medium,
    val weightSemibold: FontWeight = FontWeight.SemiBold,
    val weightBold: FontWeight = FontWeight.Bold,
    val sansFamily: FontFamily = FontFamily.SansSerif,
    val tabularFeatureSettings: String = "tnum"
)

@Immutable
data class AccessibilityTokens(
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val reduceMotion: Boolean = false
)

@Immutable
data class DesignTokens(
    val isDark: Boolean = true,
    val radius: RadiusTokens = RadiusTokens(),
    val spacing: SpacingTokens = SpacingTokens(),
    val color: ColorTokens = ColorTokens(),
    val typography: TypographyTokens = TypographyTokens(),
    val accessibility: AccessibilityTokens = AccessibilityTokens(),
    val glassTransparency: Float = 0.5f
) {
    val surfaceBase: Color
        get() = if (isDark) color.obsidian else color.porcelain

    val surfaceElevated: Color
        get() = if (accessibility.reduceTransparency) {
            if (isDark) color.obsidianSurface else color.porcelain
        } else {
            if (isDark) color.obsidianElevated else color.porcelainElevated
        }

    val textPrimary: Color
        get() = if (isDark) color.textPrimaryDark else color.textPrimaryLight

    val textSecondary: Color
        get() = if (isDark) color.textSecondaryDark else color.textSecondaryLight

    val hairlineColor: Color
        get() = when {
            isDark && accessibility.increaseContrast -> color.hairlineStrongDark
            isDark -> color.hairlineDark
            accessibility.increaseContrast -> color.hairlineStrongLight
            else -> color.hairlineLight
        }

    val glassBaseTint: Color
        get() = if (isDark) Color(0xFF1C2331) else Color(0xFFFFFFFF)
}

val LocalDesignTokens = staticCompositionLocalOf { DesignTokens() }
val LocalGlassNesting = staticCompositionLocalOf { false }

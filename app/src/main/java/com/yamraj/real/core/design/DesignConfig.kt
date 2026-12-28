package com.yamraj.real.core.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.util.Locale

enum class LayoutPreset(val label: String) {
    GRID_DOCK("Grid + Dock"),
    DASHBOARD("Dashboard"),
    MIX("Mix")
}

enum class SurfaceMode(val label: String) {
    FLAT_OLED("Flat OLED"),
    TINTED_GLASS("Tinted Glass"),
    FROSTED_SOFT("Frosted Soft")
}

enum class FontSource(val label: String) {
    SYSTEM_SANS("System Sans"),
    SYSTEM_MONO("Mono"),
    BUNDLED_INTER("Bundled Inter"),
    CUSTOM_IMPORT("Imported")
}

enum class MotionPreset(val label: String) {
    SMOOTH("Smooth"),
    SNAPPY("Snappy"),
    BOUNCY("Bouncy"),
    INSTANT("Instant")
}

enum class TransitionStyle(val label: String) {
    SLIDE("Slide"),
    FADE("Fade"),
    SCALE("Scale"),
    ZOOM("Zoom")
}

enum class DockStyle(val label: String) {
    FLOATING_GLASS("Floating Glass"),
    PINNED_BAR("Pinned Bar"),
    HIDDEN("Hidden")
}

enum class ColorTarget(val label: String, val subtitle: String) {
    BG("Background", "Root OLED / screen base"),
    SURFACE("Surface Card", "Tiles, sheets and dock fill"),
    ACCENT("Primary Accent", "Active icons, pills and sliders"),
    SECONDARY("Secondary Accent", "Highlights and status tags"),
    BORDER("Border", "Hairline edges around cards"),
    TEXT_PRIMARY("Text Primary", "Headings and main labels"),
    TEXT_MUTED("Text Muted", "Subtitles and helper copy"),
    GLOW("Glow Aura", "Ambient top & active dock glow")
}

@Immutable
data class MotionConfig(
    val preset: MotionPreset = MotionPreset.SMOOTH,
    val durationMs: Int = 280,
    val dampingRatio: Float = 0.78f,
    val stiffness: Float = 420f,
    val pressScale: Float = 0.94f,
    val staggerMs: Int = 35,
    val speedMultiplier: Float = 1.0f,
    val transitionStyle: TransitionStyle = TransitionStyle.SCALE,
    val hapticsEnabled: Boolean = true,
    val reduceMotion: Boolean = false
) {
    fun effectiveDurationMs(): Int {
        if (reduceMotion || preset == MotionPreset.INSTANT) return 0
        val scaled = (durationMs / speedMultiplier.coerceIn(0.4f, 2.5f)).toInt()
        return scaled.coerceIn(50, 1200)
    }

    fun effectiveStaggerMs(): Long {
        if (reduceMotion || preset == MotionPreset.INSTANT) return 0L
        return (staggerMs / speedMultiplier.coerceIn(0.4f, 2.5f)).toLong().coerceIn(0L, 120L)
    }

    fun <T> spec(): FiniteAnimationSpec<T> {
        if (reduceMotion || preset == MotionPreset.INSTANT) return snap()
        return when (preset) {
            MotionPreset.SNAPPY -> tween(
                durationMillis = effectiveDurationMs(),
                easing = FastOutSlowInEasing
            )
            MotionPreset.SMOOTH, MotionPreset.BOUNCY -> spring(
                dampingRatio = dampingRatio.coerceIn(0.35f, 1.0f),
                stiffness = (stiffness * speedMultiplier.coerceIn(0.4f, 2.5f)).coerceIn(60f, 1800f)
            )
            MotionPreset.INSTANT -> snap()
        }
    }

    fun withPreset(target: MotionPreset): MotionConfig = when (target) {
        MotionPreset.SMOOTH -> copy(
            preset = target,
            durationMs = 280,
            dampingRatio = 0.78f,
            stiffness = 420f,
            pressScale = 0.94f,
            staggerMs = 35,
            reduceMotion = false
        )
        MotionPreset.SNAPPY -> copy(
            preset = target,
            durationMs = 150,
            dampingRatio = 0.92f,
            stiffness = 900f,
            pressScale = 0.96f,
            staggerMs = 18,
            reduceMotion = false
        )
        MotionPreset.BOUNCY -> copy(
            preset = target,
            durationMs = 420,
            dampingRatio = 0.48f,
            stiffness = 340f,
            pressScale = 0.90f,
            staggerMs = 50,
            reduceMotion = false
        )
        MotionPreset.INSTANT -> copy(
            preset = target,
            durationMs = 0,
            pressScale = 1.0f,
            staggerMs = 0,
            reduceMotion = true
        )
    }
}

@Immutable
data class ThemeConfig(
    val presetName: String = "OLED Blue",
    val bgColor: Long = 0xFF000000L,
    val surfaceColor: Long = 0xFF0D1117L,
    val accentColor: Long = 0xFF2563EBL,
    val secondaryAccent: Long = 0xFF38BDF8L,
    val borderColor: Long = 0xFF1E293BL,
    val textPrimary: Long = 0xFFE6EDF3L,
    val textMuted: Long = 0xFF8B949EL,
    val glowColor: Long = 0xFF2563EBL,
    val surfaceMode: SurfaceMode = SurfaceMode.TINTED_GLASS,
    val surfaceAlpha: Float = 0.92f,
    val borderWidthDp: Float = 1.0f,
    val borderAlpha: Float = 0.75f,
    val rimHighlightAlpha: Float = 0.20f,
    val glowIntensity: Float = 0.28f,
    val cornerRadiusDp: Float = 20f,
    val dockCornerRadiusDp: Float = 28f,
    val outerPaddingDp: Float = 16f,
    val gridGapDp: Float = 12f,
    val cardPaddingDp: Float = 14f,
    val gridColumns: Int = 4,
    val tileHeightDp: Float = 86f,
    val fontSource: FontSource = FontSource.BUNDLED_INTER,
    val customFontName: String = "",
    val followSystemFontScale: Boolean = false,
    val fontScale: Float = 1.0f,
    val letterSpacingSp: Float = 0.1f,
    val layoutPreset: LayoutPreset = LayoutPreset.MIX,
    val dockStyle: DockStyle = DockStyle.FLOATING_GLASS,
    val showHeader: Boolean = true,
    val showStatusPill: Boolean = true,
    val recentColors: List<Long> = DEFAULT_RECENT_COLORS,
    val motion: MotionConfig = MotionConfig()
) {
    fun getColor(target: ColorTarget): Long = when (target) {
        ColorTarget.BG -> bgColor
        ColorTarget.SURFACE -> surfaceColor
        ColorTarget.ACCENT -> accentColor
        ColorTarget.SECONDARY -> secondaryAccent
        ColorTarget.BORDER -> borderColor
        ColorTarget.TEXT_PRIMARY -> textPrimary
        ColorTarget.TEXT_MUTED -> textMuted
        ColorTarget.GLOW -> glowColor
    }

    fun withColor(target: ColorTarget, argb: Long): ThemeConfig {
        val clean = argb and 0xFFFFFFFFL
        val updatedRecent = (listOf(clean) + recentColors.filter { it != clean }).take(12)
        return when (target) {
            ColorTarget.BG -> copy(bgColor = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.SURFACE -> copy(surfaceColor = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.ACCENT -> copy(accentColor = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.SECONDARY -> copy(secondaryAccent = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.BORDER -> copy(borderColor = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.TEXT_PRIMARY -> copy(textPrimary = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.TEXT_MUTED -> copy(textMuted = clean, recentColors = updatedRecent, presetName = "Custom")
            ColorTarget.GLOW -> copy(glowColor = clean, recentColors = updatedRecent, presetName = "Custom")
        }
    }

    companion object {
        val DEFAULT_RECENT_COLORS = listOf(
            0xFF2563EBL,
            0xFF38BDF8L,
            0xFFFF1212L,
            0xFF22C55EL,
            0xFFA855F7L,
            0xFFE6EDF3L
        )
    }
}

object DesignPresets {
    val all: List<ThemeConfig> = listOf(
        ThemeConfig(
            presetName = "OLED Blue",
            bgColor = 0xFF000000L,
            surfaceColor = 0xFF0D1117L,
            accentColor = 0xFF2563EBL,
            secondaryAccent = 0xFF38BDF8L,
            borderColor = 0xFF1E293BL,
            glowColor = 0xFF2563EBL,
            surfaceMode = SurfaceMode.TINTED_GLASS,
            cornerRadiusDp = 20f
        ),
        ThemeConfig(
            presetName = "Graphite Glass",
            bgColor = 0xFF080A0FL,
            surfaceColor = 0xFF151922L,
            accentColor = 0xFF60A5FAL,
            secondaryAccent = 0xFF94A3B8L,
            borderColor = 0xFF2D3548L,
            glowColor = 0xFF64748BL,
            surfaceMode = SurfaceMode.FROSTED_SOFT,
            surfaceAlpha = 0.78f,
            rimHighlightAlpha = 0.34f,
            cornerRadiusDp = 24f
        ),
        ThemeConfig(
            presetName = "Crimson Night",
            bgColor = 0xFF000000L,
            surfaceColor = 0xFF120B0EL,
            accentColor = 0xFFFF1212L,
            secondaryAccent = 0xFFFB7185L,
            borderColor = 0xFF3B1A22L,
            glowColor = 0xFFDC2626L,
            surfaceMode = SurfaceMode.TINTED_GLASS,
            cornerRadiusDp = 18f
        ),
        ThemeConfig(
            presetName = "Emerald Matrix",
            bgColor = 0xFF000000L,
            surfaceColor = 0xFF08120DL,
            accentColor = 0xFF10B981L,
            secondaryAccent = 0xFF34D399L,
            borderColor = 0xFF143828L,
            glowColor = 0xFF059669L,
            surfaceMode = SurfaceMode.FLAT_OLED,
            cornerRadiusDp = 14f,
            fontSource = FontSource.SYSTEM_MONO
        ),
        ThemeConfig(
            presetName = "Mono Stealth",
            bgColor = 0xFF000000L,
            surfaceColor = 0xFF111111L,
            accentColor = 0xFFE5E7EBL,
            secondaryAccent = 0xFF9CA3AFL,
            borderColor = 0xFF2A2A2AL,
            textPrimary = 0xFFF9FAFBL,
            textMuted = 0xFF737373L,
            glowColor = 0xFF525252L,
            glowIntensity = 0.14f,
            surfaceMode = SurfaceMode.FLAT_OLED,
            cornerRadiusDp = 10f
        )
    )
}

fun argbToHex(argb: Long, includeAlpha: Boolean = false): String {
    val clean = argb and 0xFFFFFFFFL
    val a = ((clean ushr 24) and 0xFF).toInt()
    val r = ((clean ushr 16) and 0xFF).toInt()
    val g = ((clean ushr 8) and 0xFF).toInt()
    val b = (clean and 0xFF).toInt()
    return if (includeAlpha && a < 255) {
        String.format(Locale.US, "#%02X%02X%02X%02X", a, r, g, b)
    } else {
        String.format(Locale.US, "#%02X%02X%02X", r, g, b)
    }
}

fun parseHexToArgb(raw: String): Long? {
    val clean = raw.trim().removePrefix("#")
    val normalized = when (clean.length) {
        6 -> "FF$clean"
        8 -> clean
        else -> return null
    }
    return normalized.toLongOrNull(16)?.and(0xFFFFFFFFL)
}

fun Long.toComposeColor(): Color = Color(this and 0xFFFFFFFFL)

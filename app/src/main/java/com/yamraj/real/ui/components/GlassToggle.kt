package com.yamraj.real.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Centralized, extensible semantic icon registry for all toggles across the app.
 * Any future feature using `YamrajToggleRow` or `YamrajSwitch` inherits the full
 * Liquid Glass dome, spring physics, accessibility, and matching icons automatically.
 *
 * Add new semantic domains here (order matters: more specific entries come first).
 */
enum class GlassIconKey(val words: List<String>) {
    ThemeDark(listOf("dark", "night", "theme", "amoled", "oled")),
    ThemeLight(listOf("light mode", "bright", "day mode", "light")),
    Battery(listOf("battery", "power", "charge", "saver", "energy", "eco")),
    Font(listOf("font", "text", "type", "typography", "label", "title", "spacing")),
    Sound(listOf("sound", "audio", "mute", "sfx", "volume", "click sound")),
    Haptics(listOf("haptic", "vibrat", "tick", "feedback", "tactile")),
    Biometric(listOf("biometric", "fingerprint", "face id", "face unlock")),
    Lock(listOf("lock", "vault", "secur", "pin", "auth", "key", "password")),
    Network(listOf("network", "wifi", "wi-fi", "data", "online", "sync", "internet")),
    Torch(listOf("torch", "flash", "lamp")),
    MediaCapture(listOf("screenshot", "capture", "image", "wallpaper", "wall", "photo")),
    Privacy(listOf("privacy", "hide", "mask", "incognito", "stealth", "obfuscate")),
    Visibility(listOf("show", "visible", "status bar", "display", "preview", "hint")),
    Shield(listOf("shield", "protect", "safe", "guard", "firewall")),
    Motion(listOf("motion", "anim", "reduce", "blur", "glass", "effect", "shimmer", "ripple", "ios")),
    Performance(listOf("cpu", "perf", "boost", "fps", "gpu", "speed", "hardware")),
    Notes(listOf("note", "memo", "doc")),
    Tools(listOf("tool", "debug", "dev", "compact", "dense", "layout")),
    Backup(listOf("save", "auto", "backup", "export", "restore", "import")),
    Media(listOf("play", "music", "video", "media")),
    Search(listOf("search", "find", "filter")),
    Code(listOf("code", "json", "schema", "script")),
    Generic(emptyList());

    companion object {
        fun resolve(title: String, explicit: GlassIconKey? = null): GlassIconKey {
            if (explicit != null) return explicit
            val lower = title.lowercase()
            return entries.firstOrNull { key ->
                key.words.any { word -> word in lower }
            } ?: Generic
        }
    }
}

private fun approxLuminance(c: Color): Float =
    0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

private fun thumbCenterX(
    boxWidthPx: Float,
    trackWidthPx: Float,
    trackHeightPx: Float,
    domeDiameterPx: Float,
    value: Float,
    press: Float,
    rtl: Boolean
): Float {
    val originX = (boxWidthPx - trackWidthPx) / 2f
    val rDome = domeDiameterPx / 2f
    val tw = domeDiameterPx + rDome * 0.30f * press
    val t = value.coerceIn(0f, 1f)
    val restX = originX + trackHeightPx / 2f + (trackWidthPx - trackHeightPx) * value
    // Pull slightly inward when squashing near edges so the floating glass dome never clips.
    val inwardShift = (0.5f - t) * (tw - domeDiameterPx) * 0.65f
    val cx = restX + inwardShift
    return if (rtl) boxWidthPx - cx else cx
}

/**
 * Production Liquid Glass toggle with an always-on floating 3D translucent glass lens dome.
 *
 * - Pure Compose GPU-friendly rendering (zero offscreen RenderEffect churn inside scrolling lists).
 * - Tap or drag/flick sideways with rubber-band overscroll and inward-growing press squash.
 * - Calibrated for Dark, Light, and OLED_SOLID modes with monochrome hairline Fresnel rims.
 * - Supports RTL, disabled dimming, reduceMotion, minimum 48dp touch height, Role.Switch,
 *   built-in semantic icons via `GlassIconKey`, and optional custom `ImageVector` overrides.
 */
@Composable
fun GlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hero: Boolean = false,
    iconKey: GlassIconKey = GlassIconKey.Generic,
    checkedIcon: ImageVector? = null,
    uncheckedIcon: ImageVector? = null,
    isDark: Boolean = true,
    oledSolid: Boolean = false,
    accent: Color = Color(0xFF2F6FD6),
    offTrack: Color = if (isDark) Color(0xFF181E29) else Color(0xFFCFD6E0),
    reduceMotion: Boolean = false,
    dampingRatio: Float = 0.70f,
    stiffness: Float = 520f
) {
    val density = LocalDensity.current
    val trackW = if (hero) 68.dp else 54.dp
    val trackH = if (hero) 30.dp else 24.dp
    val domeD = if (hero) 36.dp else 30.dp
    val boxW = trackW + if (hero) 16.dp else 14.dp
    val boxH = if (hero) 52.dp else 48.dp

    val trackWPx = with(density) { trackW.toPx() }
    val trackHPx = with(density) { trackH.toPx() }
    val domeDPx = with(density) { domeD.toPx() }
    val boxWPx = with(density) { boxW.toPx() }
    val travelPx = (trackWPx - trackHPx).coerceAtLeast(1f)
    val flickThresholdPx = with(density) { 280.dp.toPx() }

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latestChecked by rememberUpdatedState(checked)
    val latestChange by rememberUpdatedState(onCheckedChange)
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var dragging by remember { mutableStateOf(false) }
    val position = remember { Animatable(if (checked) 1f else 0f) }

    val safeDamping = dampingRatio.coerceIn(0.45f, 1.0f)
    val safeStiffness = stiffness.coerceIn(180f, 1500f)
    val spec: AnimationSpec<Float> = if (reduceMotion) {
        snap()
    } else {
        spring(dampingRatio = safeDamping, stiffness = safeStiffness)
    }

    val press by animateFloatAsState(
        targetValue = if ((pressed || dragging) && !reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 680f),
        label = "glass_toggle_press"
    )

    LaunchedEffect(checked, dragging, reduceMotion) {
        if (!dragging) {
            position.animateTo(if (checked) 1f else 0f, spec)
        }
    }

    // Calibrated deep translucent active track (avoids washed-out pastel fills)
    val onTrack = remember(accent, isDark, oledSolid) {
        when {
            oledSolid -> accent.copy(alpha = 0.92f)
            isDark -> lerp(Color(0xFF0E1624), accent, 0.68f).copy(alpha = 0.90f)
            else -> accent.copy(alpha = 0.88f)
        }
    }
    val offTrackResolved = remember(offTrack, isDark, oledSolid) {
        when {
            oledSolid && isDark -> Color(0xFF141820)
            oledSolid -> Color(0xFFD5DBE3)
            isDark -> offTrack.copy(alpha = 0.84f)
            else -> offTrack.copy(alpha = 0.88f)
        }
    }
    val hasCustomVector = checkedIcon != null || uncheckedIcon != null
    val onIconInk = if (approxLuminance(onTrack) > 0.56f && !isDark) {
        Color(0xFF0F172A)
    } else if (approxLuminance(onTrack) > 0.66f) {
        Color(0xFF0F172A)
    } else {
        Color(0xFFF8FAFC)
    }
    val offIconInk = if (isDark) Color(0xFFF1F5F9).copy(alpha = 0.86f) else Color(0xFF334155)
    val vectorSize = if (hero) 17.dp else 13.5.dp

    Box(
        modifier = modifier
            .size(width = boxW, height = boxH)
            .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
            .pointerInput(enabled, travelPx, rtl, flickThresholdPx) {
                if (!enabled) return@pointerInput
                val direction = if (rtl) -1f else 1f
                val tracker = VelocityTracker()
                var raw = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        raw = position.value
                        dragging = true
                    },
                    onDragEnd = {
                        val velocity = tracker.calculateVelocity().x * direction
                        val next = if (abs(velocity) > flickThresholdPx) {
                            velocity > 0f
                        } else {
                            raw > 0.5f
                        }
                        if (next != latestChecked) {
                            latestChange(next)
                        }
                        dragging = false
                    },
                    onDragCancel = {
                        dragging = false
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        raw += (amount * direction) / travelPx
                        val shown = when {
                            raw < 0f -> (raw * 0.20f).coerceAtLeast(-0.08f)
                            raw > 1f -> (1f + (raw - 1f) * 0.20f).coerceAtMost(1.08f)
                            else -> raw
                        }
                        scope.launch { position.snapTo(shown) }
                    }
                )
            }
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { latestChange(it) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(boxW, boxH)) {
            val w = trackW.toPx()
            val h = trackH.toPx()
            val origin = Offset((size.width - w) / 2f, (size.height - h) / 2f)
            val corner = CornerRadius(h / 2f)
            val value = position.value
            val t = value.coerceIn(0f, 1f)
            val p = press

            // 1. Recessed matte capsule track
            drawRoundRect(
                color = lerp(offTrackResolved, onTrack, t),
                topLeft = origin,
                size = Size(w, h),
                cornerRadius = corner
            )
            // Inner top cavity shadow for sculpted depth
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = if (isDark) 0.42f else 0.16f),
                    0.55f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = if (isDark) 0.08f else 0.24f),
                    startY = origin.y,
                    endY = origin.y + h
                ),
                topLeft = origin,
                size = Size(w, h),
                cornerRadius = corner
            )
            // Hairline monochrome Fresnel track rim
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.14f else 0.42f),
                        Color.White.copy(alpha = if (isDark) 0.05f else 0.18f),
                        Color.White.copy(alpha = if (isDark) 0.36f else 0.72f)
                    ),
                    startY = origin.y,
                    endY = origin.y + h
                ),
                topLeft = origin,
                size = Size(w, h),
                cornerRadius = corner,
                style = Stroke(width = 0.75.dp.toPx())
            )

            // 2. Always-on floating 3D translucent glass lens dome
            val r = domeDPx / 2f
            val tw = domeDPx + r * 0.30f * p
            val th = domeDPx - r * 0.08f * p
            val cx = thumbCenterX(
                boxWidthPx = size.width,
                trackWidthPx = w,
                trackHeightPx = h,
                domeDiameterPx = domeDPx,
                value = value,
                press = p,
                rtl = rtl
            )
            val cy = size.height / 2f
            val top = Offset(cx - tw / 2f, cy - th / 2f)
            val thumbSize = Size(tw, th)
            val round = CornerRadius(th / 2f)

            // Layered ambient + key drop shadows (floating Z-depth above the recessed track)
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isDark) 0.22f + 0.08f * p else 0.10f + 0.05f * p),
                topLeft = top + Offset(0f, (2.6f + 0.8f * p).dp.toPx()),
                size = thumbSize,
                cornerRadius = round
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f),
                topLeft = top + Offset(0f, 1.0.dp.toPx()),
                size = thumbSize,
                cornerRadius = round
            )

            // Translucent optical glass body (clear center reveals the track color beneath!)
            val bodyBrush = when {
                oledSolid && isDark -> Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.56f),
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.36f)
                    ),
                    startY = top.y,
                    endY = top.y + th
                )
                isDark -> Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.44f - 0.04f * p),
                        Color.White.copy(alpha = 0.13f - 0.03f * p),
                        Color.White.copy(alpha = 0.24f + 0.04f * p)
                    ),
                    startY = top.y,
                    endY = top.y + th
                )
                else -> Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.88f),
                        Color.White.copy(alpha = 0.46f - 0.08f * p),
                        Color.White.copy(alpha = 0.72f)
                    ),
                    startY = top.y,
                    endY = top.y + th
                )
            }
            drawRoundRect(
                brush = bodyBrush,
                topLeft = top,
                size = thumbSize,
                cornerRadius = round
            )

            // Subtle radial internal refraction glow tinted softly by active state
            val activeSheen = if (isDark) lerp(Color.White, accent, 0.35f * t) else Color.White
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeSheen.copy(alpha = if (isDark) 0.18f + 0.10f * p else 0.34f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy - th * 0.12f),
                    radius = tw * 0.62f
                ),
                topLeft = top,
                size = thumbSize,
                cornerRadius = round
            )

            // Curved top specular crescent highlight
            val glossW = tw * 0.60f
            val glossH = th * 0.28f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.72f else 0.94f),
                        Color.White.copy(alpha = 0.0f)
                    ),
                    startY = top.y + th * 0.06f,
                    endY = top.y + th * 0.38f
                ),
                topLeft = top + Offset((tw - glossW) / 2f, th * 0.07f),
                size = Size(glossW, glossH),
                cornerRadius = CornerRadius(glossH / 2f)
            )

            // Faint lower caustic bounce arc inside the glass bottom
            val causticW = tw * 0.50f
            val causticH = th * 0.16f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (isDark) 0.34f else 0.56f)
                    ),
                    startY = top.y + th * 0.74f,
                    endY = top.y + th * 0.94f
                ),
                topLeft = top + Offset((tw - causticW) / 2f, th * 0.77f),
                size = Size(causticW, causticH),
                cornerRadius = CornerRadius(causticH / 2f)
            )

            // Razor-sharp hairline monochrome Fresnel rim (zero rainbow/neon)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color.White.copy(alpha = if (isDark) 0.22f + 0.16f * p else 0.42f),
                        Color.White.copy(alpha = 0.66f)
                    ),
                    startY = top.y,
                    endY = top.y + th
                ),
                topLeft = top,
                size = thumbSize,
                cornerRadius = round,
                style = Stroke(width = (0.85f + 0.20f * p).dp.toPx())
            )

            // 3. Built-in semantic monoline vector icon (never stretches during squash!)
            if (false && !hasCustomVector) {
                val iconSize = if (hero) 17.dp.toPx() else 13.5.dp.toPx()
                if (t > 0.01f) {
                    drawSemanticIcon(iconKey, true, cx, cy, iconSize, onIconInk.copy(alpha = onIconInk.alpha * t))
                }
                if (t < 0.99f) {
                    drawSemanticIcon(iconKey, false, cx, cy, iconSize, offIconInk.copy(alpha = offIconInk.alpha * (1f - t)))
                }
            }
        }

        // Optional custom ImageVector icons (tracks dome center via GPU-only graphicsLayer)
        if (false && hasCustomVector) {
            if (checkedIcon != null) {
                Icon(
                    imageVector = checkedIcon,
                    contentDescription = null,
                    tint = onIconInk,
                    modifier = Modifier
                        .size(vectorSize)
                        .graphicsLayer {
                            val cx = thumbCenterX(
                                boxWidthPx = boxWPx,
                                trackWidthPx = trackWPx,
                                trackHeightPx = trackHPx,
                                domeDiameterPx = domeDPx,
                                value = position.value,
                                press = press,
                                rtl = rtl
                            )
                            translationX = cx - boxWPx / 2f
                            alpha = position.value.coerceIn(0f, 1f)
                        }
                )
            }
            if (uncheckedIcon != null) {
                Icon(
                    imageVector = uncheckedIcon,
                    contentDescription = null,
                    tint = offIconInk,
                    modifier = Modifier
                        .size(vectorSize)
                        .graphicsLayer {
                            val cx = thumbCenterX(
                                boxWidthPx = boxWPx,
                                trackWidthPx = trackWPx,
                                trackHeightPx = trackHPx,
                                domeDiameterPx = domeDPx,
                                value = position.value,
                                press = press,
                                rtl = rtl
                            )
                            translationX = cx - boxWPx / 2f
                            alpha = (1f - position.value).coerceIn(0f, 1f)
                        }
                )
            }
        }
    }
}

private fun DrawScope.drawSemanticIcon(
    key: GlassIconKey,
    on: Boolean,
    cx: Float,
    cy: Float,
    side: Float,
    color: Color
) {
    val path = Path()
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
    }
    fun circle(ox: Float, oy: Float, r: Float) {
        path.addOval(Rect(ox - r, oy - r, ox + r, oy + r))
    }
    fun rect(l: Float, t: Float, r: Float, b: Float) {
        path.moveTo(l, t); path.lineTo(r, t); path.lineTo(r, b); path.lineTo(l, b); path.close()
    }
    fun moon() {
        path.moveTo(19f, 14.3f)
        path.cubicTo(17.7f, 17.5f, 14.7f, 19.6f, 11.4f, 19.6f)
        path.cubicTo(7.0f, 19.6f, 3.6f, 16.2f, 3.6f, 11.8f)
        path.cubicTo(3.6f, 8.2f, 5.8f, 5.2f, 9.1f, 4.1f)
        path.cubicTo(8.3f, 5.3f, 7.9f, 6.6f, 7.9f, 8.0f)
        path.cubicTo(7.9f, 12.4f, 11.5f, 16.0f, 15.9f, 16.0f)
        path.cubicTo(17.0f, 16.0f, 18.0f, 15.3f, 19f, 14.3f)
    }
    fun sun() {
        circle(12f, 12f, 4f)
        line(12f, 2.8f, 12f, 5.2f); line(12f, 18.8f, 12f, 21.2f)
        line(2.8f, 12f, 5.2f, 12f); line(18.8f, 12f, 21.2f, 12f)
        line(5.6f, 5.6f, 7.2f, 7.2f); line(16.8f, 16.8f, 18.4f, 18.4f)
        line(18.4f, 5.6f, 16.8f, 7.2f); line(7.2f, 16.8f, 5.6f, 18.4f)
    }
    fun eye(slashed: Boolean) {
        path.moveTo(2.6f, 12f)
        path.cubicTo(5.6f, 7.0f, 8.7f, 5.2f, 12f, 5.2f)
        path.cubicTo(15.3f, 5.2f, 18.4f, 7.0f, 21.4f, 12f)
        path.cubicTo(18.4f, 17.0f, 15.3f, 18.8f, 12f, 18.8f)
        path.cubicTo(8.7f, 18.8f, 5.6f, 17.0f, 2.6f, 12f)
        circle(12f, 12f, 2.6f)
        if (slashed) line(4.2f, 4.2f, 19.8f, 19.8f)
    }

    when (key) {
        GlassIconKey.ThemeDark -> if (on) moon() else sun()
        GlassIconKey.ThemeLight -> if (on) sun() else moon()
        GlassIconKey.Battery -> {
            rect(2.5f, 7.5f, 18.8f, 16.5f)
            line(21.4f, 10.2f, 21.4f, 13.8f)
            if (on) {
                path.moveTo(11.6f, 9.2f); path.lineTo(9.0f, 12.2f)
                path.lineTo(11.4f, 12.2f); path.lineTo(9.8f, 14.8f)
            } else {
                line(6.2f, 12f, 10.2f, 12f)
            }
        }
        GlassIconKey.Font -> {
            line(5.2f, 5.6f, 18.8f, 5.6f)
            line(12f, 5.6f, 12f, 19.0f)
            line(8.6f, 19.0f, 15.4f, 19.0f)
            if (!on) {
                line(5.2f, 5.6f, 5.2f, 8.2f)
                line(18.8f, 5.6f, 18.8f, 8.2f)
            }
        }
        GlassIconKey.Sound -> {
            path.moveTo(4f, 9.2f); path.lineTo(7.8f, 9.2f); path.lineTo(12.6f, 5.2f)
            path.lineTo(12.6f, 18.8f); path.lineTo(7.8f, 14.8f); path.lineTo(4f, 14.8f); path.close()
            if (on) {
                path.moveTo(16.0f, 8.8f); path.cubicTo(17.8f, 10.4f, 17.8f, 13.6f, 16.0f, 15.2f)
                path.moveTo(18.8f, 6.2f); path.cubicTo(21.6f, 9.2f, 21.6f, 14.8f, 18.8f, 17.8f)
            } else {
                line(16.2f, 9.2f, 21.2f, 14.8f)
                line(21.2f, 9.2f, 16.2f, 14.8f)
            }
        }
        GlassIconKey.Haptics -> {
            rect(8.6f, 5.0f, 15.4f, 19.0f)
            if (on) {
                path.moveTo(5.6f, 8.6f); path.cubicTo(4.0f, 10.6f, 4.0f, 13.4f, 5.6f, 15.4f)
                path.moveTo(18.4f, 8.6f); path.cubicTo(20.0f, 10.6f, 20.0f, 13.4f, 18.4f, 15.4f)
            } else {
                line(4.5f, 4.5f, 19.5f, 19.5f)
            }
        }
        GlassIconKey.Biometric -> {
            if (on) {
                path.moveTo(5.2f, 11.2f); path.cubicTo(5.2f, 6.8f, 8.3f, 3.8f, 12f, 3.8f)
                path.cubicTo(15.7f, 3.8f, 18.8f, 6.8f, 18.8f, 11.2f)
                path.moveTo(8.2f, 12f); path.cubicTo(8.2f, 8.8f, 9.9f, 6.8f, 12f, 6.8f)
                path.cubicTo(14.1f, 6.8f, 15.8f, 8.8f, 15.8f, 12f)
                path.cubicTo(15.8f, 15.4f, 14.8f, 18.0f, 13.4f, 20.0f)
                path.moveTo(12f, 10.6f); path.cubicTo(12f, 14.2f, 11.3f, 17.2f, 9.4f, 20.0f)
            } else {
                rect(5.5f, 11f, 18.5f, 20f)
                path.moveTo(8.2f, 11f); path.lineTo(8.2f, 7.8f)
                path.cubicTo(8.2f, 3.8f, 14.8f, 3.8f, 15.6f, 7.0f)
            }
        }
        GlassIconKey.Lock -> {
            rect(5.2f, 11f, 18.8f, 20.2f)
            path.moveTo(8.2f, 11f); path.lineTo(8.2f, 7.6f)
            path.cubicTo(8.2f, 3.6f, 15.8f, 3.6f, 15.8f, 7.6f)
            if (on) path.lineTo(15.8f, 11f)
            line(12f, 14.6f, 12f, 16.8f)
        }
        GlassIconKey.Network -> {
            path.moveTo(3.2f, 9.0f); path.cubicTo(8.2f, 4.4f, 15.8f, 4.4f, 20.8f, 9.0f)
            path.moveTo(6.4f, 12.6f); path.cubicTo(9.6f, 9.6f, 14.4f, 9.6f, 17.6f, 12.6f)
            path.moveTo(9.8f, 16.0f); path.cubicTo(11.1f, 14.8f, 12.9f, 14.8f, 14.2f, 16.0f)
            circle(12f, 19.2f, 0.7f)
            if (!on) line(4.2f, 4.2f, 19.8f, 19.8f)
        }
        GlassIconKey.Torch -> {
            path.moveTo(13.2f, 2.8f); path.lineTo(5.6f, 13.0f); path.lineTo(11.6f, 13.0f)
            path.lineTo(10.6f, 21.2f); path.lineTo(18.4f, 10.6f); path.lineTo(12.4f, 10.6f); path.close()
            if (!on) line(4.2f, 4.2f, 19.8f, 19.8f)
        }
        GlassIconKey.MediaCapture -> {
            rect(4.2f, 5.2f, 19.8f, 18.8f)
            path.moveTo(4.8f, 16.6f); path.lineTo(9.4f, 11.8f)
            path.lineTo(13.0f, 15.2f); path.lineTo(16.0f, 12.2f); path.lineTo(19.2f, 16.0f)
            circle(8.6f, 9.2f, 1.0f)
            if (!on) line(4.2f, 4.2f, 19.8f, 19.8f)
        }
        GlassIconKey.Privacy -> eye(slashed = on)
        GlassIconKey.Visibility -> eye(slashed = !on)
        GlassIconKey.Shield -> {
            path.moveTo(12f, 3.2f); path.lineTo(19.0f, 6.2f); path.lineTo(19.0f, 11.6f)
            path.cubicTo(19.0f, 16.2f, 16.0f, 19.4f, 12f, 21.0f)
            path.cubicTo(8.0f, 19.4f, 5.0f, 16.2f, 5.0f, 11.6f)
            path.lineTo(5.0f, 6.2f); path.close()
            if (on) {
                path.moveTo(8.8f, 12.0f); path.lineTo(11.1f, 14.3f); path.lineTo(15.4f, 9.8f)
            }
        }
        GlassIconKey.Motion -> {
            path.moveTo(12f, 3.8f); path.lineTo(20.6f, 8.2f); path.lineTo(12f, 12.6f); path.lineTo(3.4f, 8.2f); path.close()
            if (on) {
                path.moveTo(3.4f, 12.6f); path.lineTo(12f, 17.0f); path.lineTo(20.6f, 12.6f)
                path.moveTo(3.4f, 16.8f); path.lineTo(12f, 21.0f); path.lineTo(20.6f, 16.8f)
            }
        }
        GlassIconKey.Performance -> {
            rect(7.5f, 7.5f, 16.5f, 16.5f)
            line(9.8f, 3.8f, 9.8f, 7.5f); line(14.2f, 3.8f, 14.2f, 7.5f)
            line(9.8f, 16.5f, 9.8f, 20.2f); line(14.2f, 16.5f, 14.2f, 20.2f)
            line(3.8f, 9.8f, 7.5f, 9.8f); line(3.8f, 14.2f, 7.5f, 14.2f)
            line(16.5f, 9.8f, 20.2f, 9.8f); line(16.5f, 14.2f, 20.2f, 14.2f)
            if (on) rect(10.2f, 10.2f, 13.8f, 13.8f)
        }
        GlassIconKey.Notes -> {
            rect(5.5f, 3.6f, 18.5f, 20.4f)
            if (on) {
                line(8.6f, 9.4f, 15.4f, 9.4f)
                line(8.6f, 13.0f, 15.4f, 13.0f)
                line(8.6f, 16.6f, 12.8f, 16.6f)
            }
        }
        GlassIconKey.Tools -> {
            line(4f, 8f, 12f, 8f); line(16f, 8f, 20f, 8f); circle(14f, 8f, 2.0f)
            if (on) {
                line(4f, 16f, 8f, 16f); line(12f, 16f, 20f, 16f); circle(10f, 16f, 2.0f)
            } else {
                line(4f, 16f, 20f, 16f)
            }
        }
        GlassIconKey.Backup -> {
            line(4.5f, 19.0f, 19.5f, 19.0f)
            if (on) {
                line(12f, 4.2f, 12f, 14.6f)
                path.moveTo(7.6f, 10.4f); path.lineTo(12f, 14.8f); path.lineTo(16.4f, 10.4f)
            }
        }
        GlassIconKey.Media -> {
            if (on) {
                path.moveTo(7.2f, 5.2f); path.lineTo(18.6f, 12f); path.lineTo(7.2f, 18.8f); path.close()
            } else {
                line(8.5f, 5.4f, 8.5f, 18.6f)
                line(15.5f, 5.4f, 15.5f, 18.6f)
            }
        }
        GlassIconKey.Search -> {
            circle(10.6f, 10.6f, 6.2f)
            if (on) line(15.2f, 15.2f, 20.0f, 20.0f)
        }
        GlassIconKey.Code -> {
            path.moveTo(8.2f, 7.6f); path.lineTo(3.6f, 12f); path.lineTo(8.2f, 16.4f)
            path.moveTo(15.8f, 7.6f); path.lineTo(20.4f, 12f); path.lineTo(15.8f, 16.4f)
            if (on) line(13.4f, 5.6f, 10.6f, 18.4f)
        }
        GlassIconKey.Generic -> {
            if (on) {
                path.moveTo(5.6f, 12.6f); path.lineTo(10.0f, 17.0f); path.lineTo(18.6f, 7.4f)
            } else {
                line(7.4f, 12f, 16.6f, 12f)
            }
        }
    }

    translate(left = cx - side / 2f, top = cy - side / 2f) {
        scale(scale = side / 24f, pivot = Offset.Zero) {
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

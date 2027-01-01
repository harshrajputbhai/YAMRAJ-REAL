// ===== FILE: app/src/main/java/com/yamraj/real/ui/liquidglass/LiquidGlassSystem.kt =====
// Single-file Liquid Glass design system for YAMRAJ-REAL (Compose).
// Put everything in ONE file. Package is separate from ui/components to avoid name clashes.
//
// Design rules this file enforces:
//   1. Real refraction (Backdrop lens) is used ONLY for top-level chrome: dock, floating buttons.
//      Cards, rows, toggles, sliders and keys use frostedSurface (no backdrop sampling).
//      Glass-inside-glass is avoided on purpose (nested Backdrop sampling is a known crash risk).
//   2. Backdrop = screen content + wallpaper layer. Overlay chrome samples it.
//   3. API < 33 (no AGSL): liquidGlass automatically falls back to frostedSurface.
//   4. No icon library dependency: icons are passed as composable slots.
//   5. Sentence case labels. No all-caps eyebrow labels.
//
// Dependency (verify latest stable on Maven Central before use):
//   implementation("io.github.kyant0:backdrop:2.0.0")
//
// STATUS: Not compiled here. Backdrop API names verified from official docs snippets.
// Known upstream issue #139 (2.0.0): a still backdrop pane may not repaint until
// something redraws. Test the dock on a static screen.

package com.yamraj.real.ui.liquidglass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CcircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// =============================================================================
// 0. TOKENS  (change the whole app's feel here)
// =============================================================================

object GlassTokens {
    /** Single UI typeface. Swap here to change the whole app's font. */
    val UiFont: FontFamily = FontFamily.Default

    val Ink = Color(0xFFF2F4F8)
    val InkMuted = Color(0xFF9AA3B2)

    /** One muted accent. Do not add per-row colours. */
    val Accent = Color(0xFF8FA6C4)

    val TrackOn = Color(0xFF3B5B85)
    val TrackOff = Color(0xFF1B1E25)

    val GlassTint = Color(0x1AFFFFFF)
    val DockTint = Color(0x26101418)
    val FrostTop = Color(0xCC262B34)
    val FrostBottom = Color(0xCC161A21)

    val Rim = Color.White.copy(alpha = 0.14f)
    val RimStrong = Color.White.copy(alpha = 0.26f)
    val Hairline = Color.White.copy(alpha = 0.08f)
    val IndicatorFill = Color.White.copy(alpha = 0.14f)

    val DomeTop = Color(0xFFFFFFFF)
    val DomeMid = Color(0xFFE6EBF2)
    val DomeBottom = Color(0xFFB9C1CD)

    val CardRadius = 28.dp
    val DockHeight = 64.dp

    val Title = TextStyle(fontFamily = UiFont, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    val Subtitle = TextStyle(fontFamily = UiFont, color = InkMuted, fontSize = 13.sp)
    val SectionLabel = TextStyle(fontFamily = UiFont, color = InkMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val Screen = TextStyle(fontFamily = UiFont, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
    val ScreenSub = TextStyle(fontFamily = UiFont, color = InkMuted, fontSize = 14.sp)
    val DockOn = TextStyle(fontFamily = UiFont, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    val DockOff = TextStyle(fontFamily = UiFont, color = InkMuted, fontSize = 11.sp)
    val KeyLabel = TextStyle(fontFamily = UiFont, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Medium)
    val ButtonLabel = TextStyle(fontFamily = UiFont, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)

    val SpringPress = spring<Float>(dampingRatio = 0.75f, stiffness = 700f)
    val SpringSettle = spring<Float>(dampingRatio = 0.7f, stiffness = 500f)
    val SpringLeading = spring<Float>(dampingRatio = 0.8f, stiffness = 900f)
    val SpringTrailing = spring<Float>(dampingRatio = 0.85f, stiffness = 380f)
    val SpringTilt = spring<Float>(dampingRatio = 0.55f, stiffness = 380f)
    val SpringBubble = spring<Float>(dampingRatio = 0.9f, stiffness = 600f)
}

// =============================================================================
// 1. ROOT: wallpaper + screen content are captured; overlay chrome samples them
// =============================================================================

/** Provided by GlassRoot. Null when glass is unavailable. */
val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * @param wallpaper  background drawn inside the captured layer (gradient, photo, anything)
 * @param content    screen content, inside the captured layer (so glass chrome can blur it)
 * @param overlay    top-level glass chrome (dock, floating buttons). Not captured.
 */
@Composable
fun GlassRoot(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color(0xFF07090C),
    wallpaper: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {}
) {
    Box(modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= 33) {
            val backdrop = rememberLayerBackdrop {
                drawRect(backgroundColor)
                drawContent()
            }
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                wallpaper()
                content()
            }
            CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
                overlay()
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                wallpaper()
                content()
            }
            overlay()
        }
    }
}

// =============================================================================
// 2. SURFACE MODIFIERS
// =============================================================================

/**
 * Real refraction glass. Use ONLY for top-level overlay chrome (dock, floating buttons).
 * Do NOT place inside another liquidGlass or inside the captured layer.
 * Falls back to frostedSurface on API < 33 or when no backdrop is provided.
 *
 * lens() needs a CornerBasedShape. RoundedCornerShape is one; CircleShape is not,
 * so lens is skipped automatically for non-corner-based shapes.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = GlassTokens.DockTint,
    blurRadius: Dp = 10.dp,
    lensHeight: Dp = 14.dp,
    lensAmount: Dp = 28.dp,
    withLens: Boolean = true,
    rim: Color = GlassTokens.Rim
): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current
    if (backdrop == null || Build.VERSION.SDK_INT < 33) {
        return frostedSurface(shape = shape, rim = rim)
    }
    val blurPx = with(density) { blurRadius.toPx() }
    val lensHPx = with(density) { lensHeight.toPx() }
    val lensAPx = with(density) { lensAmount.toPx() }
    val canLens = withLens && shape is CornerBasedShape
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blurPx)
                if (canLens) lens(lensHPx, lensAPx)
            },
            onDrawSurface = { drawRect(tint) }
        )
        .border(0.6.dp, rim, shape)
}

/** Frosted, non-sampling surface. Safe anywhere, including inside cards and lists. */
fun Modifier.frostedSurface(
    shape: Shape,
    top: Color = GlassTokens.FrostTop,
    bottom: Color = GlassTokens.FrostBottom,
    rim: Color = GlassTokens.Rim
): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(top, bottom)))
    .border(0.6.dp, rim, shape)

// =============================================================================
// 3. CONTAINERS AND LAYOUT PARTS
// =============================================================================

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .frostedSurface(RoundedCornerShape(GlassTokens.CardRadius))
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassSectionLabel(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp),
        style = GlassTokens.SectionLabel
    )
}

@Composable
fun GlassIconTile(
    modifier: Modifier = Modifier,
    tone: Color = GlassTokens.Accent,
    icon: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .background(tone.copy(alpha = 0.16f), shape)
            .border(0.6.dp, tone.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

/**
 * Settings row. Optional leading icon, title, subtitle, trailing control.
 * Hairline divider at the bottom. Use this for every row so spacing stays identical.
 */
@Composable
fun GlassRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    divider: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 60.dp)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                BasicText(text = title, style = GlassTokens.Title)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    BasicText(text = subtitle, style = GlassTokens.Subtitle)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        if (divider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 0.dp)
                    .height(0.5.dp)
                    .background(GlassTokens.Hairline)
            )
        }
    }
}

// =============================================================================
// 4. TOGGLE
// =============================================================================

/**
 * Glass toggle: recessed track, frosted dome knob, no icon inside the knob.
 * State = track tone + knob position. Fixed 60x44dp footprint so every switch aligns.
 */
@Composable
fun GlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    haptic: () -> Unit = {}
) {
    val density = LocalDensity.current
    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val inset = 3.dp
    val knob = trackHeight - inset * 2
    val trackLeftPx = with(density) { ((60.dp - trackWidth) / 2).toPx() }
    val insetPx = with(density) { inset.toPx() }
    val travelPx = with(density) { (trackWidth - inset * 2 - knob).toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val latestChecked by rememberUpdatedState(checked)
    val latestChange by rememberUpdatedState(onCheckedChange)
    val latestHaptic by rememberUpdatedState(haptic)
    val scope = rememberCoroutineScope()

    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var dragging by remember { mutableStateOf(false) }
    val position = remember { Animatable(if (checked) 1f else 0f) }
    val settleSpec: AnimationSpec<Float> = if (reduceMotion) snap() else GlassTokens.SpringSettle

    val press by animateFloatAsState(
        targetValue = if ((pressed || dragging) && !reduceMotion) 1f else 0f,
        animationSpec = GlassTokens.SpringPress,
        label = "toggle-press"
    )

    LaunchedEffect(checked, dragging) {
        if (!dragging) position.animateTo(if (checked) 1f else 0f, settleSpec)
    }

    Box(
        modifier = modifier
            .size(width = 60.dp, height = 44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .pointerInput(enabled, rtl) {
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
                        val v = tracker.calculateVelocity().x * direction
                        val next = if (abs(v) > 400f) v > 0f else raw > 0.5f
                        dragging = false
                        if (next != latestChecked) {
                            latestHaptic()
                            latestChange(next)
                        }
                    },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        raw += amount * direction / travelPx
                        val shown = when {
                            raw < 0f -> raw * 0.25f
                            raw > 1f -> 1f + (raw - 1f) * 0.25f
                            else -> raw
                        }
                        scope.launch { position.snapTo(shown) }
                    }
                )
            }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = source,
                indication = null,
                onValueChange = {
                    latestHaptic()
                    latestChange(it)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(trackWidth, trackHeight)) {
            val w = size.width
            val h = size.height
            val t = position.value.coerceIn(0f, 1f)
            val corner = CornerRadius(h / 2f)
            drawRoundRect(
                color = lerp(GlassTokens.TrackOff, GlassTokens.TrackOn, t),
                size = Size(w, h),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.6f
                ),
                size = Size(w, h),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.10f),
                size = Size(w, h),
                cornerRadius = corner,
                style = Stroke(width = 0.6.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(knob)
                .graphicsLayer {
                    val t = position.value.coerceIn(0f, 1f)
                    val along = if (rtl) 1f - t else t
                    translationX = trackLeftPx + insetPx + travelPx * along
                    scaleX = 1f + 0.3f * press
                    scaleY = 1f - 0.08f * press
                }
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(GlassTokens.DomeTop, GlassTokens.DomeMid, GlassTokens.DomeBottom)
                    )
                )
                .border(0.6.dp, Color.White.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                Modifier
                    .padding(top = 3.dp)
                    .size(width = 12.dp, height = 5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.9f))
            )
        }
    }
}

/** Settings row with a toggle in the trailing slot. */
@Composable
fun GlassToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    divider: Boolean = true,
    haptic: () -> Unit = {}
) {
    GlassRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        leading = leading,
        divider = divider,
        trailing = {
            GlassToggle(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                reduceMotion = reduceMotion,
                haptic = haptic
            )
        }
    )
}

// =============================================================================
// 5. SLIDER
// =============================================================================

/**
 * Slider with frosted dome thumb. Value pill floats above on drag and tilts with velocity.
 * Tap anywhere on the track to jump.
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    valueText: String = "",
    enabled: Boolean = true,
    accent: Color = GlassTokens.Accent,
    trackColor: Color = Color(0xFF2A2E37)
) {
    val density = LocalDensity.current
    val min = valueRange.start
    val max = valueRange.endInclusive
    val knobDp = 24.dp
    val knobPx = with(density) { knobDp.toPx() }
    val knobR = knobPx / 2f
    val pillWidth = 60.dp
    val pillHalfPx = with(density) { pillWidth.toPx() / 2f }

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var velocityX by remember { mutableFloatStateOf(0f) }
    val tracker = remember { VelocityTracker() }
    val latestChange by rememberUpdatedState(onValueChange)

    val fraction = if (dragging) dragFraction else ((value - min) / (max - min)).coerceIn(0f, 1f)

    val targetTilt = if (dragging) (velocityX / 2000f).coerceIn(-12f, 12f) else 0f
    val tilt by animateFloatAsState(targetTilt, GlassTokens.SpringTilt, label = "slider-tilt")
    val bubbleAlpha by animateFloatAsState(
        if (dragging) 1f else 0f, GlassTokens.SpringBubble, label = "slider-bubble"
    )

    fun fractionFromX(x: Float): Float = ((x - knobR) / (widthPx - 2f * knobR)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    latestChange(min + fractionFromX(offset.x) * (max - min))
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        tracker.resetTracking()
                        dragging = true
                        dragFraction = fractionFromX(offset.x)
                        latestChange(min + dragFraction * (max - min))
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        velocityX = tracker.calculateVelocity().x
                        dragFraction = fractionFromX(change.position.x)
                        latestChange(min + dragFraction * (max - min))
                    }
                )
            }
    ) {
        // Value pill + stem
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(pillWidth)
                .graphicsLayer {
                    val thumbX = knobR + fraction * (widthPx - 2f * knobR)
                    translationX = thumbX - pillHalfPx
                    rotationZ = tilt
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    alpha = bubbleAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(width = pillWidth, height = 30.dp)
                    .frostedSurface(RoundedCornerShape(12.dp), top = Color(0xE6303640), bottom = Color(0xE61B2028)),
                contentAlignment = Alignment.Center
            ) {
                BasicText(text = valueText, style = GlassTokens.ButtonLabel)
            }
            Box(Modifier.width(1.dp).height(8.dp).background(Color(0xE61B2028)))
        }

        // Track + thumb
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(knobDp)
        ) {
            Canvas(Modifier.matchParentSize()) {
                val cy = size.height / 2f
                val trackH = 4.dp.toPx()
                val x = knobR + fraction * (size.width - 2f * knobR)
                val corner = CornerRadius(trackH / 2f)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(x.coerceAtLeast(trackH), trackH),
                    cornerRadius = corner
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(knobDp)
                    .graphicsLayer {
                        translationX = fraction * (widthPx - 2f * knobR)
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(GlassTokens.DomeTop, GlassTokens.DomeMid, GlassTokens.DomeBottom)
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

// =============================================================================
// 6. SHARED INDICATOR (used by segmented control and dock)
// =============================================================================

/** Leading edge springs quicker than trailing edge: the pill stretches, then catches up. */
@Composable
private fun rememberGlassIndicator(
    selectedIndex: Int,
    itemWidthPx: Float,
    insetPx: Float,
    reduceMotion: Boolean
): Pair<Animatable<Float, AnimationVector1D>, Animatable<Float, AnimationVector1D>> {
    val leading = remember { Animatable(0f) }
    val trailing = remember { Animatable(0f) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex, itemWidthPx) {
        if (itemWidthPx <= 0f) return@LaunchedEffect
        val l = selectedIndex * itemWidthPx + insetPx
        val r = (selectedIndex + 1) * itemWidthPx - insetPx
        if (reduceMotion || !ready) {
            leading.snapTo(l)
            trailing.snapTo(r)
            ready = true
            return@LaunchedEffect
        }
        coroutineScope {
            launch { leading.animateTo(l, GlassTokens.SpringLeading) }
            launch { trailing.animateTo(r, GlassTokens.SpringTrailing) }
        }
    }
    return leading to trailing
}

// =============================================================================
// 7. SEGMENTED CONTROL (inside cards: frosted, no backdrop sampling)
// =============================================================================

@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    haptic: () -> Unit = {}
) {
    require(options.isNotEmpty()) { "GlassSegmentedControl needs at least one option" }
    val density = LocalDensity.current
    val insetPx = with(density) { 3.dp.toPx() }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val itemWidth = if (widthPx > 0f) widthPx / options.size else 0f
    val (leading, trailing) = rememberGlassIndicator(selectedIndex, itemWidth, insetPx, reduceMotion)
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .frostedSurface(shape, top = Color(0xFF1E232B), bottom = Color(0xFF15181E))
    ) {
        if (itemWidth > 0f) {
            val pillWidth = with(density) { (trailing.value - leading.value).coerceAtLeast(0f).toDp() }
            Box(
                Modifier
                    .offset { IntOffset(leading.value.roundToInt(), insetPx.roundToInt()) }
                    .size(width = pillWidth, height = 38.dp)
                    .clip(shape)
                    .background(GlassTokens.IndicatorFill)
                    .border(0.6.dp, GlassTokens.RimStrong, shape)
            )
        }
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            enabled = enabled,
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!selected) {
                                haptic()
                                onSelect(index)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = label,
                        style = if (selected) GlassTokens.DockOn else GlassTokens.DockOff
                    )
                }
            }
        }
    }
}

// =============================================================================
// 8. FLOATING DOCK (top-level liquid glass chrome)
// =============================================================================

data class GlassDockItem(
    val label: String,
    val icon: @Composable (selected: Boolean) -> Unit
)

/** Floating glass dock. Place it in GlassRoot's overlay slot. */
@Composable
fun GlassDock(
    items: List<GlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    haptic: () -> Unit = {}
) {
    val density = LocalDensity.current
    val insetPx = with(density) { 4.dp.toPx() }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val itemWidth = if (items.isNotEmpty() && widthPx > 0f) widthPx / items.size else 0f
    val (leading, trailing) = rememberGlassIndicator(selectedIndex, itemWidth, insetPx, reduceMotion)
    val capsule = RoundedCornerShape(50)
    val pillHeight = GlassTokens.DockHeight - 8.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassTokens.DockHeight)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .liquidGlass(
                shape = capsule,
                tint = GlassTokens.DockTint,
                blurRadius = 12.dp,
                lensHeight = 14.dp,
                lensAmount = 28.dp
            )
    ) {
        if (itemWidth > 0f) {
            val pillWidth = with(density) { (trailing.value - leading.value).coerceAtLeast(0f).toDp() }
            Box(
                Modifier
                    .offset { IntOffset(leading.value.roundToInt(), insetPx.roundToInt()) }
                    .size(width = pillWidth, height = pillHeight)
                    .clip(capsule)
                    .background(GlassTokens.IndicatorFill)
                    .border(0.6.dp, GlassTokens.RimStrong, capsule)
            )
        }
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) {
                            if (!selected) {
                                haptic()
                                onSelect(index)
                            }
                        },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item.icon(selected)
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        text = item.label,
                        style = if (selected) GlassTokens.DockOn else GlassTokens.DockOff
                    )
                }
            }
        }
    }
}

/** Floating round glass button (back, close). Place in overlay. */
@Composable
fun GlassFloatingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    haptic: () -> Unit = {},
    icon: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .size(44.dp)
            .liquidGlass(shape = shape, blurRadius = 10.dp, lensHeight = 10.dp, lensAmount = 20.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button
            ) {
                haptic()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

// =============================================================================
// 9. BUTTONS
// =============================================================================

/** Primary action. Solid muted accent, not glass, so it reads as the one decisive control. */
@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    haptic: () -> Unit = {}
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(GlassTokens.TrackOn, Color(0xFF2E4A70))))
            .border(0.6.dp, Color.White.copy(alpha = 0.2f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button
            ) {
                haptic()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        BasicText(text = text, style = GlassTokens.ButtonLabel)
    }
}

/** Destructive action with hold-to-confirm. Progress fills while pressed; releasing early cancels. */
@Composable
fun GlassHoldToConfirm(
    text: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    holdMillis: Int = 900,
    haptic: () -> Unit = {}
) {
    val shape = RoundedCornerShape(50)
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestConfirm by rememberUpdatedState(onConfirm)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    LaunchedEffect(pressed) {
        if (pressed) {
            progress.animateTo(1f, tween(durationMillis = holdMillis))
            haptic()
            latestConfirm()
            progress.snapTo(0f)
        } else {
            progress.animateTo(0f, tween(durationMillis = 180))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(GlassTokens.TrackOff)
            .border(0.6.dp, Color(0x55E07A6E), shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button) { },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { scaleX = progress.value; transformOrigin = TransformOrigin(0f, 0.5f) }
                .background(Color(0x66B85C52))
        )
        BasicText(text = text, style = GlassTokens.ButtonLabel.copy(color = Color(0xFFF1B8B2)))
    }
}

// =============================================================================
// 10. UNLOCK KEYPAD (security screens: solid, shant, no decorative glass)
// =============================================================================

@Composable
fun GlassKeypadUnlock(
    entered: Int,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    onUnlock: () -> Unit,
    onBiometric: () -> Unit,
    modifier: Modifier = Modifier,
    pinLength: Int = 4,
    errorTick: Int = 0,
    title: String = "Unlock app",
    subtitle: String = "Encrypted local gate",
    biometricIcon: @Composable () -> Unit = {},
    backspaceIcon: @Composable () -> Unit = {},
    haptic: () -> Unit = {}
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorTick) {
        if (errorTick == 0) return@LaunchedEffect
        for (target in listOf(-14f, 14f, -9f, 9f, -4f, 0f)) {
            shake.animateTo(target, tween(durationMillis = 55))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shake.value }
            .frostedSurface(RoundedCornerShape(GlassTokens.CardRadius))
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BasicText(text = title, style = GlassTokens.Screen)
        BasicText(text = subtitle, style = GlassTokens.ScreenSub)

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            repeat(pinLength) { i ->
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (i < entered) GlassTokens.Accent else Color.Transparent)
                        .border(1.dp, GlassTokens.Rim, CircleShape)
                )
            }
        }

        val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
        rows.forEach { digits ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                digits.forEach { d ->
                    KeypadKey(haptic = haptic, onClick = { onDigit(d) }) {
                        BasicText(text = d.toString(), style = GlassTokens.KeyLabel)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            KeypadKey(haptic = haptic, onClick = onBiometric) { biometricIcon() }
            KeypadKey(haptic = haptic, onClick = { onDigit(0) }) {
                BasicText(text = "0", style = GlassTokens.KeyLabel)
            }
            KeypadKey(haptic = haptic, onClick = onBackspace) { backspaceIcon() }
        }

        Spacer(Modifier.height(8.dp))
        GlassPrimaryButton(text = "Unlock", onClick = onUnlock, haptic = haptic)
    }
}

@Composable
private fun KeypadKey(
    haptic: () -> Unit,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF242932), Color(0xFF12151A)))
            )
            .border(0.6.dp, GlassTokens.Rim, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button
            ) {
                haptic()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

// =============================================================================
// 11. DEMO: a complete screen wired to the system (replace strings and icons)
// =============================================================================

/**
 * Example of the full wiring. Copy the pattern for each screen:
 * GlassRoot { wallpaper }, { screen content }, { overlay chrome }.
 * Icons here are text placeholders. Replace with YamrajIcons.
 */
@Composable
fun GlassDemoScreen(
    selectedTab: Int,
    onTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var darkMode by remember { mutableStateOf(true) }
    var animated by remember { mutableStateOf(true) }
    var opacity by remember { mutableFloatStateOf(0.55f) }
    var segment by remember { mutableStateOf(1) }

    GlassRoot(
        modifier = modifier,
        wallpaper = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF1C2330), Color(0xFF07090C), Color(0xFF0B0D12)))
                    )
            )
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp)
            ) {
                BasicText(text = "Appearance", style = GlassTokens.Screen)
                BasicText(text = "Themes, colors and glass", style = GlassTokens.ScreenSub)

                GlassSectionLabel(text = "Theme")
                GlassCard {
                    GlassToggleRow(
                        title = "Dark mode",
                        subtitle = "Follows your theme choice",
                        checked = darkMode,
                        onCheckedChange = { darkMode = it },
                        leading = { GlassIconTile { BasicText(text = "◐", style = GlassTokens.Title) } }
                    )
                    GlassToggleRow(
                        title = "Animated background",
                        checked = animated,
                        onCheckedChange = { animated = it },
                        divider = false
                    )
                }

                GlassSectionLabel(text = "Glass")
                GlassCard {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        BasicText(
                            text = "Card opacity ${(opacity * 100).toInt()}%",
                            style = GlassTokens.Title
                        )
                        Spacer(Modifier.height(8.dp))
                        GlassSlider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueText = "${(opacity * 100).toInt()}%"
                        )
                    }
                }

                GlassSectionLabel(text = "Density")
                GlassSegmentedControl(
                    options = listOf("Compact", "Comfortable", "Airy"),
                    selectedIndex = segment,
                    onSelect = { segment = it }
                )
            }
        },
        overlay = {
            GlassFloatingButton(
                onClick = { },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 20.dp, top = 16.dp),
                icon = { BasicText(text = "‹", style = GlassTokens.Title) }
            )
            GlassDock(
                items = listOf(
                    GlassDockItem("Home") { s -> BasicText(text = "⌂", style = if (s) GlassTokens.DockOn else GlassTokens.DockOff) },
                    GlassDockItem("Labs") { s -> BasicText(text = "⚗", style = if (s) GlassTokens.DockOn else GlassTokens.DockOff) },
                    GlassDockItem("Settings") { s -> BasicText(text = "≡", style = if (s) GlassTokens.DockOn else GlassTokens.DockOff) }
                ),
                selectedIndex = selectedTab,
                onSelect = onTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            )
        }
    )
}
// ===== END FILE: app/src/main/java/com/yamraj/real/ui/liquidglass/LiquidGlassSystem.kt =====
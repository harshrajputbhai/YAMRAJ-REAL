package com.yamraj.real.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.LocalYamrajMonoFamily
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajPressScale
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import com.yamraj.real.core.design.glass.RealBackdropGlassSurface
import com.yamraj.real.core.design.yamrajSurface

@Composable
fun YamrajSectionCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentHighlight: Boolean = false,
    padding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalYamrajConfig.current
    val pad = padding ?: config.layout.cardPaddingDp.dp
    val isSolid = config.surfaceMode.name == "OLED_SOLID"
    val baseTint = when {
        accentHighlight -> Color(config.accentColor).copy(alpha = 0.45f)
        elevated -> if (config.isDark) Color(0xFF1E293B) else Color.White
        else -> if (config.isDark) Color(0xFF0F172A) else Color.White
    }
    // Keep glass frosted and readable even if Card Opacity slider is dragged very low (e.g. 5%)
    val alpha = if (config.isDark) {
        config.glass.cardOpacity.coerceIn(0.14f, 0.48f)
    } else {
        config.glass.cardOpacity.coerceIn(0.28f, 0.62f)
    }
    RealBackdropGlassSurface(
        modifier = modifier.fillMaxWidth(),
        tint = baseTint,
        cornerRadius = config.cardRadiusDp.dp,
        blurRadius = if (isSolid) 0.dp else 22.dp,
        tintAlpha = if (isSolid) 0.90f else alpha,
        refractionDp = if (isSolid) 0.dp else 9.dp,
        dispersion = 0.14f,
        shadowElevation = if (isSolid) 0.dp else 10.dp,
        sampleContentLayer = false,
        contentPadding = PaddingValues(pad)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

private fun resolveToggleIcons(title: String): Pair<ImageVector, ImageVector> {
    val t = title.lowercase()
    return when {
        "dark" in t || "night" in t || "theme" in t -> YamrajIcons.Moon to YamrajIcons.Sun
        "light" in t -> YamrajIcons.Sun to YamrajIcons.Moon
        "battery" in t || "power" in t || "charge" in t || "saver" in t -> YamrajIcons.Battery to YamrajIcons.Battery
        "font" in t || "text" in t || "type" in t || "typography" in t || "label" in t || "title" in t -> YamrajIcons.Type to YamrajIcons.Type
        "sound" in t || "audio" in t || "mute" in t || "sfx" in t || "volume" in t -> YamrajIcons.Volume to YamrajIcons.Close
        "haptic" in t || "vibrat" in t || "tick" in t || "feedback" in t -> YamrajIcons.Sparkle to YamrajIcons.Close
        "biometric" in t || "fingerprint" in t -> YamrajIcons.Fingerprint to YamrajIcons.Lock
        "lock" in t || "vault" in t || "secur" in t || "pin" in t || "auth" in t -> YamrajIcons.Lock to YamrajIcons.Unlock
        "network" in t || "wifi" in t || "data" in t || "online" in t || "sync" in t -> YamrajIcons.Network to YamrajIcons.Close
        "torch" in t || "flash" in t || "lamp" in t -> YamrajIcons.Torch to YamrajIcons.Close
        "screenshot" in t || "capture" in t || "image" in t || "wall" in t || "photo" in t -> YamrajIcons.Image to YamrajIcons.EyeOff
        "hide" in t || "privacy" in t || "status" in t || "show" in t || "visible" in t || "mask" in t -> YamrajIcons.Eye to YamrajIcons.EyeOff
        "shield" in t || "protect" in t || "safe" in t || "guard" in t -> YamrajIcons.Shield to YamrajIcons.Warning
        "motion" in t || "anim" in t || "reduce" in t || "blur" in t || "glass" in t || "effect" in t || "shimmer" in t || "ripple" in t -> YamrajIcons.Layers to YamrajIcons.Close
        "cpu" in t || "perf" in t || "boost" in t || "fps" in t || "gpu" in t || "speed" in t -> YamrajIcons.Cpu to YamrajIcons.Close
        "note" in t || "memo" in t || "doc" in t -> YamrajIcons.Notes to YamrajIcons.Close
        "tool" in t || "debug" in t || "dev" in t || "compact" in t || "dense" in t -> YamrajIcons.Tools to YamrajIcons.Close
        "save" in t || "auto" in t || "backup" in t || "export" in t -> YamrajIcons.Save to YamrajIcons.Close
        "play" in t || "media" in t || "music" in t -> YamrajIcons.Play to YamrajIcons.Pause
        "search" in t || "find" in t -> YamrajIcons.Search to YamrajIcons.Close
        "code" in t || "json" in t || "schema" in t -> YamrajIcons.Code to YamrajIcons.Close
        else -> YamrajIcons.Check to YamrajIcons.Close
    }
}

@Composable
fun YamrajToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    checkedIcon: ImageVector? = null,
    uncheckedIcon: ImageVector? = null
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val (autoOn, autoOff) = remember(title) { resolveToggleIcons(title) }
    val onIcon = checkedIcon ?: autoOn
    val offIcon = uncheckedIcon ?: autoOff
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(config.buttonRadiusDp.dp))
            .clickable {
                ctrl.haptic(HapticKind.CLICK)
                ctrl.sound(SoundEvent.CLICK)
                onCheckedChange(!checked)
            }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height((2f + (config.lineHeightMultiplier - 1.2f) * 10f).coerceIn(0f, 16f).dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        YamrajSwitch(
            checked = checked,
            onCheckedChange = {
                ctrl.haptic(HapticKind.CLICK)
                ctrl.sound(SoundEvent.CLICK)
                onCheckedChange(it)
            },
            checkedIcon = onIcon,
            uncheckedIcon = offIcon
        )
    }
}

@Composable
fun YamrajSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    checkedIcon: ImageVector? = YamrajIcons.Check,
    uncheckedIcon: ImageVector? = YamrajIcons.Close
) {
    val config = LocalYamrajConfig.current
    val accent = Color(config.accentColor)
    if (!config.useIosControls) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(ColorMath.bestOnColor(config.accentColor)),
                checkedTrackColor = accent,
                uncheckedThumbColor = Color(config.textSecondary),
                uncheckedTrackColor = Color(config.surfaceElevated),
                uncheckedBorderColor = Color(config.borderColor)
            )
        )
        return
    }

    val density = LocalDensity.current
    val travelPx = with(density) { 26.dp.toPx() }.coerceAtLeast(1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val updatedOnChange by rememberUpdatedState(onCheckedChange)
    val updatedChecked by rememberUpdatedState(checked)

    val visualOn = if (isDragging) dragFraction >= 0.5f else checked
    val trackColor by animateColorAsState(
        targetValue = when {
            visualOn && config.isDark -> accent.copy(alpha = 0.34f)
            visualOn -> accent.copy(alpha = 0.28f)
            config.isDark -> Color(0xFF0A0F1A).copy(alpha = 0.62f)
            else -> Color(0xFFCBD5E1).copy(alpha = 0.62f)
        },
        animationSpec = tween(config.motion.effectiveDuration(180)),
        label = "ios_sw_track"
    )
    val thumbFrac by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging) dragFraction else if (checked) 1f else 0f,
        animationSpec = if (config.motion.reduceMotion) tween(60) else spring(0.70f, 500f),
        label = "ios_sw_thumb_frac"
    )
    val stretchX by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging && !config.motion.reduceMotion) 1.18f else 1f,
        animationSpec = if (config.motion.reduceMotion) tween(60) else spring(0.68f, 580f),
        label = "ios_sw_stretch_x"
    )
    val iconRotate by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (visualOn) 0f else -22f,
        animationSpec = if (config.motion.reduceMotion) tween(60) else spring(0.72f, 480f),
        label = "ios_sw_icon_rot"
    )
    val trackRim = if (visualOn) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), accent.copy(alpha = 0.48f), Color.White.copy(alpha = 0.14f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f)))
    }
    // Always-on translucent 3D glass bubble dome (not an opaque flat white circle!)
    val domeBrush = remember(isDragging, config.isDark) {
        if (config.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isDragging) 0.46f else 0.36f),
                    Color.White.copy(alpha = if (isDragging) 0.14f else 0.10f),
                    Color(0xFF94A3B8).copy(alpha = if (isDragging) 0.26f else 0.20f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.90f),
                    Color.White.copy(alpha = 0.56f),
                    Color(0xFFE2E8F0).copy(alpha = 0.72f)
                )
            )
        }
    }
    val domeRim = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.92f),
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.58f)
            )
        )
    }

    // Outer Box is NOT clipped so the oversized 3D glass bubble floats slightly over the track
    Box(
        modifier = modifier
            .size(width = 58.dp, height = 34.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = if (updatedChecked) 1f else 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragFraction = (dragFraction + dragAmount / travelPx).coerceIn(0f, 1f)
                    },
                    onDragCancel = { isDragging = false },
                    onDragEnd = {
                        isDragging = false
                        val next = dragFraction >= 0.5f
                        if (next != updatedChecked) updatedOnChange(next)
                    }
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Inner matte glass capsule track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(trackColor, CircleShape)
                .border(BorderStroke(0.9.dp, trackRim), CircleShape)
        )
        // Floating oversized 3D glass bubble thumb
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = thumbFrac * travelPx
                    scaleX = stretchX
                    scaleY = if (isDragging && !config.motion.reduceMotion) 0.96f else 1f
                    shadowElevation = if (isDragging) 14f else 9f
                    shape = CircleShape
                    clip = false
                }
                .size(32.dp)
                .background(domeBrush, CircleShape)
                .border(1.1.dp, domeRim, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val activeIcon = if (visualOn) checkedIcon else uncheckedIcon
            if (activeIcon != null) {
                Icon(
                    imageVector = activeIcon,
                    contentDescription = null,
                    tint = if (config.isDark) {
                        if (visualOn) Color.White else Color.White.copy(alpha = 0.78f)
                    } else {
                        if (visualOn) accent else Color(0xFF334155)
                    },
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            scaleX = 1f / stretchX.coerceAtLeast(0.5f)
                            rotationZ = iconRotate
                        }
                )
            }
        }
    }
}

@Composable
fun YamrajSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val fontScale = LocalDensity.current.fontScale
    val count = options.size.coerceAtLeast(1)
    val safeIndex = selectedIndex.coerceIn(0, count - 1)
    val shape = RoundedCornerShape(config.buttonRadiusDp.dp)

    // Use scrollable chip bar when high fontScale + long labels would otherwise truncate ("Wallpaper")
    val needsScrollFallback = fontScale > 1.15f && options.size >= 4 && options.any { it.length >= 8 }
    if (needsScrollFallback) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEachIndexed { idx, label ->
                YamrajChip(
                    label = label,
                    selected = idx == safeIndex,
                    onClick = { if (idx != safeIndex) onSelect(idx) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        return
    }

    val accent = Color(config.accentColor)
    val trackFill = if (config.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.06f)
    val trackRim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (config.isDark) 0.28f else 0.70f),
            Color.White.copy(alpha = 0.08f)
        )
    )
    val pillShape = RoundedCornerShape((config.buttonRadiusDp - 3f).coerceAtLeast(8f).dp)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(trackFill, shape)
            .border(BorderStroke(1.dp, trackRim), shape)
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / count
        val targetStart = segWidth * safeIndex
        val leadStart by animateDpAsState(
            targetStart,
            if (config.motion.reduceMotion) tween(60) else spring(0.76f, 520f),
            label = "seg_lead"
        )
        val trailStart by animateDpAsState(
            targetStart,
            if (config.motion.reduceMotion) tween(60) else spring(0.84f, 320f),
            label = "seg_trail"
        )
        val pillLeft = minOf(leadStart, trailStart)
        val pillRight = maxOf(leadStart, trailStart) + segWidth
        val pillWidth = (pillRight - pillLeft).coerceAtLeast(segWidth)
        Box(
            modifier = Modifier
                .offset(x = pillLeft)
                .width(pillWidth)
                .fillMaxHeight()
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.40f),
                            accent.copy(alpha = 0.18f)
                        )
                    ),
                    pillShape
                )
                .border(
                    BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.78f),
                                accent.copy(alpha = 0.60f),
                                Color(0xFF38BDF8).copy(alpha = 0.48f)
                            )
                        )
                    ),
                    pillShape
                )
        )
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { idx, label ->
                val selected = idx == safeIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape((config.buttonRadiusDp - 3f).coerceAtLeast(6f).dp))
                        .clickable {
                            if (idx != safeIndex) {
                                ctrl.haptic(HapticKind.TICK)
                                ctrl.sound(SoundEvent.TICK)
                                onSelect(idx)
                            }
                        }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) Color(config.textPrimary) else Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun YamrajChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentOverride: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val accent = accentOverride ?: Color(config.accentColor)
    val shape = CircleShape
    val bg = if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = if (config.isDark) 0.10f else 0.42f)
    val border = if (selected) accent.copy(alpha = 0.82f) else Color.White.copy(alpha = if (config.isDark) 0.22f else 0.55f)
    val fg = if (selected) Color(config.textPrimary) else Color(config.textSecondary)
    val shineBrush = if (pressed && config.glass.touchRippleShine) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent))
    } else null

    Row(
        modifier = modifier
            .yamrajPressScale(pressed, config.motion)
            .clip(shape)
            .background(bg, shape)
            .let { mod -> if (shineBrush != null) mod.background(shineBrush, shape) else mod }
            .border(BorderStroke(if (selected) 1.2.dp else 1.dp, border), shape)
            .clickable(interactionSource = interaction, indication = null) {
                ctrl.haptic(HapticKind.TICK)
                ctrl.sound(SoundEvent.TICK)
                onClick()
            }
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = if (selected) accent else fg, modifier = Modifier.size(15.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = fg, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun YamrajPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color? = null,
    outlined: Boolean = false,
    enabled: Boolean = true
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val accent = containerColor ?: Color(config.accentColor)
    val shape = RoundedCornerShape(config.buttonRadiusDp.dp)
    val bg = when {
        !enabled -> Color.White.copy(alpha = if (config.isDark) 0.06f else 0.24f)
        outlined -> Color.White.copy(alpha = if (config.isDark) 0.10f else 0.42f)
        else -> accent.copy(alpha = 0.90f)
    }
    val border = when {
        !enabled -> Color(config.borderColor)
        outlined -> Color.White.copy(alpha = if (config.isDark) 0.26f else 0.65f)
        else -> Color.White.copy(alpha = 0.45f)
    }
    // WCAG 2.1 optimal foreground (CyberKernel #22C55E gets ~8.5:1 dark text instead of 2.28:1 white!)
    val fg = when {
        !enabled -> Color(config.textMuted)
        outlined -> Color(config.textPrimary)
        else -> Color(ColorMath.bestOnColor(accent.toArgb()))
    }
    val shineBrush = if (enabled && pressed && config.glass.touchRippleShine) {
        val shineColor = if (config.isDark) Color.White else accent
        Brush.verticalGradient(listOf(shineColor.copy(alpha = 0.24f), Color.Transparent))
    } else null

    Row(
        modifier = modifier
            .yamrajPressScale(pressed && enabled, config.motion)
            .clip(shape)
            .background(bg, shape)
            .let { mod -> if (shineBrush != null) mod.background(shineBrush, shape) else mod }
            .border(BorderStroke(1.dp, border), shape)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) {
                ctrl.haptic(HapticKind.CLICK)
                ctrl.sound(SoundEvent.CLICK)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun YamrajGlassBackButton(
    label: String = "Home",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    RealBackdropGlassSurface(
        modifier = modifier
            .yamrajPressScale(pressed, config.motion)
            .clickable(interactionSource = interaction, indication = null) {
                ctrl.haptic(HapticKind.TICK)
                ctrl.sound(SoundEvent.TICK)
                onClick()
            },
        tint = if (config.isDark) Color(0xFF1E293B) else Color.White,
        cornerRadius = 999.dp,
        blurRadius = 20.dp,
        tintAlpha = if (config.isDark) 0.12f else 0.26f,
        refractionDp = 9.dp,
        shadowElevation = 8.dp,
        sampleContentLayer = false,
        contentPadding = PaddingValues(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                YamrajIcons.Back,
                contentDescription = label,
                tint = Color(config.textPrimary),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color(config.textPrimary),
                maxLines = 1
            )
        }
    }
}

@Composable
fun YamrajTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backLabel: String = "Home",
    trailing: (@Composable () -> Unit)? = null
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = if (config.layout.compactHeader) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            YamrajGlassBackButton(label = backLabel, onClick = onBack)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = if (config.layout.compactHeader) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium, color = Color(config.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun YamrajStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color? = null
) {
    val config = LocalYamrajConfig.current
    val mono = LocalYamrajMonoFamily.current
    val tint = accent ?: Color(config.accentColor)
    RealBackdropGlassSurface(
        modifier = modifier,
        tint = if (config.isDark) Color(0xFF1E293B) else Color.White,
        cornerRadius = 16.dp,
        blurRadius = if (config.surfaceMode.name == "OLED_SOLID") 0.dp else 18.dp,
        tintAlpha = if (config.isDark) 0.18f else 0.34f,
        refractionDp = 6.dp,
        shadowElevation = 6.dp,
        sampleContentLayer = false,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(config.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = FontManager.tabular(MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), mono),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    }
}

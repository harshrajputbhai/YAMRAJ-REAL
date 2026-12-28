package com.yamraj.real.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.SoundEvent
import com.yamraj.real.core.design.YamrajIcons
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
    val shape = RoundedCornerShape(config.cardRadiusDp.dp)
    val pad = padding ?: config.layout.cardPaddingDp.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .yamrajSurface(config, shape = shape, elevated = elevated, accentHighlight = accentHighlight)
            .padding(pad),
        content = content
    )
}

@Composable
fun YamrajToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color(config.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        YamrajSwitch(checked = checked, onCheckedChange = {
            ctrl.haptic(HapticKind.CLICK)
            ctrl.sound(SoundEvent.CLICK)
            onCheckedChange(it)
        })
    }
}

@Composable
fun YamrajSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val accent = Color(config.accentColor)
    if (!config.useIosControls) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = Color(config.textSecondary),
                uncheckedTrackColor = Color(config.surfaceElevated),
                uncheckedBorderColor = Color(config.borderColor)
            )
        )
        return
    }

    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else Color(config.surfaceElevated),
        animationSpec = tween(config.motion.effectiveDuration(180)),
        label = "ios_sw_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = if (config.motion.reduceMotion) tween(60) else spring(
            dampingRatio = 0.78f,
            stiffness = 520f
        ),
        label = "ios_sw_thumb"
    )
    val borderCol = if (checked) accent.copy(alpha = 0.8f) else Color(config.borderColor)

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 29.dp)
            .clip(CircleShape)
            .background(trackColor, CircleShape)
            .border(BorderStroke(1.dp, borderCol), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(23.dp)
                .background(Color.White, CircleShape)
                .border(0.5.dp, Color.Black.copy(alpha = 0.14f), CircleShape)
        )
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
    val count = options.size.coerceAtLeast(1)
    val safeIndex = selectedIndex.coerceIn(0, count - 1)
    val shape = RoundedCornerShape(config.buttonRadiusDp.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(Color(config.surfaceElevated), shape)
            .border(BorderStroke(1.dp, Color(config.borderColor)), shape)
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / count
        val offset by animateDpAsState(
            targetValue = segWidth * safeIndex,
            animationSpec = if (config.motion.reduceMotion) tween(60) else spring(
                dampingRatio = config.motion.dampingRatio,
                stiffness = config.motion.stiffness
            ),
            label = "seg_pill"
        )
        Box(
            modifier = Modifier
                .offset(x = offset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape((config.buttonRadiusDp - 3f).coerceAtLeast(6f).dp))
                .background(Color(config.accentColor).copy(alpha = 0.22f))
                .border(
                    BorderStroke(1.dp, Color(config.accentColor).copy(alpha = 0.72f)),
                    RoundedCornerShape((config.buttonRadiusDp - 3f).coerceAtLeast(6f).dp)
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
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) Color(config.textPrimary) else Color(config.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
    val accent = accentOverride ?: Color(config.accentColor)
    val shape = CircleShape
    val bg = if (selected) accent.copy(alpha = 0.20f) else Color(config.surfaceElevated).copy(alpha = 0.75f)
    val border = if (selected) accent.copy(alpha = 0.85f) else Color(config.borderColor)
    val fg = if (selected) Color(config.textPrimary) else Color(config.textSecondary)

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(BorderStroke(if (selected) 1.2.dp else 1.dp, border), shape)
            .clickable {
                ctrl.haptic(HapticKind.TICK)
                ctrl.sound(SoundEvent.TICK)
                onClick()
            }
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) accent else fg,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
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
    val accent = containerColor ?: Color(config.accentColor)
    val shape = RoundedCornerShape(config.buttonRadiusDp.dp)
    val bg = when {
        !enabled -> Color(config.surfaceElevated).copy(alpha = 0.5f)
        outlined -> accent.copy(alpha = 0.12f)
        else -> accent
    }
    val border = when {
        !enabled -> Color(config.borderColor)
        outlined -> accent.copy(alpha = 0.70f)
        else -> accent
    }
    val fg = when {
        !enabled -> Color(config.textMuted)
        outlined -> Color(config.textPrimary)
        else -> if (ColorMath.isLightColor(accent.toArgb())) Color(0xFF041008) else Color.White
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(BorderStroke(1.dp, border), shape)
            .clickable(enabled = enabled) {
                ctrl.haptic(HapticKind.CLICK)
                ctrl.sound(SoundEvent.CLICK)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun YamrajTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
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
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .yamrajSurface(config, shape = CircleShape, elevated = true)
                    .clickable {
                        ctrl.haptic(HapticKind.TICK)
                        ctrl.sound(SoundEvent.TICK)
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = YamrajIcons.Back,
                    contentDescription = "Back",
                    tint = Color(config.textPrimary),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (config.layout.compactHeader) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                color = Color(config.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(config.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    val tint = accent ?: Color(config.accentColor)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(config.surfaceElevated).copy(alpha = 0.72f), shape)
            .border(BorderStroke(1.dp, Color(config.borderColor)), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(config.textSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

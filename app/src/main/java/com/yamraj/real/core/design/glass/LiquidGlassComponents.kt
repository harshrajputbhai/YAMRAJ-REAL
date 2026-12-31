package com.yamraj.real.core.design.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yamraj.real.core.design.tokens.HapticCue
import com.yamraj.real.core.design.tokens.LocalDesignTokens
import com.yamraj.real.core.design.tokens.LocalHaptics
import com.yamraj.real.core.design.tokens.MotionTokens

@Composable
fun RegularFrostedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalDesignTokens.current.radius.card,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = remember(tokens.isDark, tokens.accessibility.increaseContrast) {
        val top = if (tokens.isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.75f)
        val bottom = tokens.hairlineColor
        Brush.verticalGradient(listOf(top, bottom))
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(tokens.surfaceElevated, shape)
            .border(1.dp, rimBrush, shape)
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
fun InsetGroupedSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    cornerRadius: Dp = LocalDesignTokens.current.radius.card,
    content: @Composable () -> Unit
) {
    val tokens = LocalDesignTokens.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title.uppercase(),
                color = tokens.textSecondary,
                fontSize = tokens.typography.caption,
                fontFamily = tokens.typography.sansFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(
                    start = tokens.spacing.md,
                    end = tokens.spacing.md,
                    top = tokens.spacing.sm,
                    bottom = tokens.spacing.xs
                )
            )
        }
        RegularFrostedCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = cornerRadius,
            contentPadding = PaddingValues(0.dp)
        ) {
            content()
        }
    }
}

@Composable
fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(LocalDesignTokens.current.hairlineColor)
    )
}

@Composable
fun TabularMetricBadge(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    val tokens = LocalDesignTokens.current
    val shape = RoundedCornerShape(tokens.radius.capsule)
    val bg = if (accent) tokens.color.accentPrimary.copy(alpha = 0.22f) else tokens.surfaceBase.copy(alpha = 0.55f)
    val border = if (accent) tokens.color.accentPrimary.copy(alpha = 0.55f) else tokens.hairlineColor

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(0.75.dp, border, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = tokens.textPrimary,
            style = TextStyle(
                fontSize = tokens.typography.badge,
                fontWeight = FontWeight.SemiBold,
                fontFamily = tokens.typography.sansFamily,
                fontFeatureSettings = tokens.typography.tabularFeatureSettings
            ),
            maxLines = 1
        )
    }
}

@Composable
fun LiquidGlassPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val tokens = LocalDesignTokens.current
    val a11y = tokens.accessibility
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scaleTarget = if (pressed) MotionTokens.PRESS_SCALE_TARGET else 1f
    val scale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = MotionTokens.respectMotion(a11y.reduceMotion, MotionTokens.PressScale),
        label = "glass_pill_scale"
    )
    val tint = if (accent) tokens.color.accentPrimary else tokens.glassBaseTint
    LiquidGlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.fire(HapticCue.BUTTON_CONFIRM)
                    onClick()
                }
            ),
        variant = GlassVariant.REGULAR,
        tint = tint,
        cornerRadius = tokens.radius.pill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = tokens.textPrimary,
                fontSize = tokens.typography.rowLabel,
                fontFamily = tokens.typography.sansFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiquidGlassIconTile(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    accent: Boolean = false,
    enabled: Boolean = true,
    glyph: @Composable () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val a11y = tokens.accessibility
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) MotionTokens.PRESS_SCALE_TARGET else 1f,
        animationSpec = MotionTokens.respectMotion(a11y.reduceMotion, MotionTokens.PressScale),
        label = "icon_tile_scale"
    )
    val tint = if (accent) tokens.color.accentPrimary else tokens.glassBaseTint
    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.fire(HapticCue.BUTTON_CONFIRM)
                    onClick()
                }
            )
            .semantics {
                this.contentDescription = contentDescription
            },
        variant = GlassVariant.REGULAR,
        tint = tint,
        cornerRadius = tokens.radius.iconTile,
        contentPadding = PaddingValues(0.dp)
    ) {
        glyph()
    }
}

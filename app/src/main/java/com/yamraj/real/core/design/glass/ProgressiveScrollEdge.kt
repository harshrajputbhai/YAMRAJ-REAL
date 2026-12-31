package com.yamraj.real.core.design.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.tokens.LocalDesignTokens
import com.yamraj.real.core.design.tokens.MotionTokens

enum class Edge { TOP, BOTTOM }

@Composable
fun ProgressiveScrollEdge(
    scrollOffset: () -> Int,
    modifier: Modifier = Modifier,
    edge: Edge = Edge.TOP,
    maxHeight: Dp = 56.dp,
    maxScrimAlpha: Float = 0.58f
) {
    val tokens = LocalDesignTokens.current
    val a11y = tokens.accessibility
    val currentScrollOffset by rememberUpdatedState(scrollOffset)

    val targetFraction by remember {
        derivedStateOf {
            (currentScrollOffset().coerceAtLeast(0) / 140f).coerceIn(0f, 1f)
        }
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = MotionTokens.respectMotion(a11y.reduceMotion, MotionTokens.DragFollow),
        label = "scroll_edge_alpha"
    )

    val baseColor = tokens.surfaceBase

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(maxHeight)
            .drawBehind {
                val effectiveAlpha = (animatedFraction * maxScrimAlpha).coerceIn(0f, 1f)
                if (effectiveAlpha > 0.005f) {
                    val colors = if (edge == Edge.TOP) {
                        listOf(baseColor.copy(alpha = effectiveAlpha), Color.Transparent)
                    } else {
                        listOf(Color.Transparent, baseColor.copy(alpha = effectiveAlpha))
                    }
                    drawRect(brush = Brush.verticalGradient(colors = colors))
                }
            }
    )
}

@Composable
fun WithTopScrollEdge(
    scrollOffset: () -> Int,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        content()
        ProgressiveScrollEdge(
            scrollOffset = scrollOffset,
            edge = Edge.TOP,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

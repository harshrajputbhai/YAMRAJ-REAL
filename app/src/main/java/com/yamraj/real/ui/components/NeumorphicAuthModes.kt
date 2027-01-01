package com.yamraj.real.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

private val ModeEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
fun NeumorphicAuthShell(
    isDark: Boolean,
    accentColor: Color,
    title: String,
    subtitle: String,
    isError: Boolean = false,
    isLockedOut: Boolean = false,
    bottomClearance: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(if (entered) 1f else 0f, tween(300, easing = ModeEaseOut), label = "authAlpha")
    val scale by animateFloatAsState(if (entered) 1f else 1.03f, tween(340, easing = ModeEaseOut), label = "authScale")

    val bgTop = if (isDark) Color(0xFF191B22) else Color(0xFFF6F7FB)
    val bgBottom = if (isDark) Color(0xFF111216) else Color(0xFFEBECEF)
    val surface = if (isDark) Color(0xFF1B1D24) else Color(0xFFF2F3F7)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val ringColor by animateColorAsState(
        if (isError || isLockedOut) Color(0xFFEF4444) else accentColor,
        tween(200),
        label = "modeRing"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(99f)
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(top = 24.dp, bottom = 20.dp + bottomClearance)
                .scale(scale)
                .alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(4.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(surface)
                        .border(2.5.dp, ringColor.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(32.dp)) {
                        val w = size.width; val h = size.height
                        val path = Path().apply {
                            moveTo(w * 0.50f, h * 0.08f)
                            lineTo(w * 0.87f, h * 0.24f)
                            lineTo(w * 0.87f, h * 0.52f)
                            cubicTo(w * 0.87f, h * 0.74f, w * 0.68f, h * 0.88f, w * 0.50f, h * 0.94f)
                            cubicTo(w * 0.32f, h * 0.88f, w * 0.13f, h * 0.74f, w * 0.13f, h * 0.52f)
                            lineTo(w * 0.13f, h * 0.24f)
                            close()
                        }
                        drawPath(path, color = ringColor.copy(alpha = 0.20f))
                        drawPath(path, color = ringColor, style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(title, color = textPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(5.dp))
                Text(
                    subtitle,
                    color = if (isError || isLockedOut) Color(0xFFEF4444) else textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun NeumorphicBioButton(
    isDark: Boolean,
    accentColor: Color,
    label: String = "Fingerprint",
    onClick: () -> Unit
) {
    val surface = if (isDark) Color(0xFF1F222B) else Color(0xFFFFFFFF)
    val borderCol = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFF111827).copy(alpha = 0.08f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

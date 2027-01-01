package com.yamraj.real.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.HomeTitleAlignment
import androidx.compose.foundation.layout.PaddingValues
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.glass.RealBackdropGlassSurface

/**
 * Pure read-only Home launch surface (v1.2):
 * - Zero hardcoded title or editing controls (customized exclusively inside Settings -> Brand).
 * - Zero status bar clutter (hidden cleanly by MainActivity when hideHomeStatusBar = true).
 * - Zero tiles, telemetry pills, style packs, or long-press sheets.
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val brand = config.brand
    val titleOverride = brand.titleFont
    val displayTitle = brand.homeTitle.trim().ifBlank { "YAMRAJ REAL" }
    val baseStyle = MaterialTheme.typography.displayLarge

    val resolvedStyle = remember(
        context,
        config.fontSource,
        config.importedFontPath,
        config.letterSpacingSp,
        config.lineHeightMultiplier,
        config.headerWeight,
        titleOverride,
        baseStyle
    ) {
        FontManager.resolveElementTextStyle(context, config, baseStyle, titleOverride)
    }

    val textColor = titleOverride.colorArgb?.let { Color(it) } ?: Color(config.textPrimary)
    val boxAlign = when (brand.homeTitleAlignment) {
        HomeTitleAlignment.TOP_LEFT -> Alignment.TopStart
        HomeTitleAlignment.TOP_CENTER -> Alignment.TopCenter
        HomeTitleAlignment.CENTER -> Alignment.Center
    }
    val textAlign = when (brand.homeTitleAlignment) {
        HomeTitleAlignment.TOP_LEFT -> TextAlign.Start
        HomeTitleAlignment.TOP_CENTER, HomeTitleAlignment.CENTER -> TextAlign.Center
    }
    val topPad = if (brand.homeTitleAlignment == HomeTitleAlignment.CENTER) 0.dp else brand.homeTitleTopOffsetDp.dp
    val bottomPad = if (brand.homeTitleAlignment == HomeTitleAlignment.CENTER) 90.dp else 0.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = topPad, bottom = bottomPad),
        contentAlignment = boxAlign
    ) {
        RealBackdropGlassSurface(
            tint = if (config.isDark) Color(0xFF0F172A) else Color.White,
            cornerRadius = 28.dp,
            blurRadius = if (config.surfaceMode.name == "OLED_SOLID") 0.dp else config.glass.backdropBlurDp.dp,
            tintAlpha = config.glass.cardOpacity.coerceIn(0.05f, 1f),
            refractionDp = 10.dp,
            dispersion = 0.16f,
            shadowElevation = 12.dp,
            sampleContentLayer = false,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Text(
                text = displayTitle,
                style = resolvedStyle,
                color = textColor,
                textAlign = textAlign,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

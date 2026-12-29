package com.yamraj.real.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.design.BrandConfig
import com.yamraj.real.core.design.ElementFontResolver
import com.yamraj.real.core.design.LocalYamrajConfig

/**
 * Pure read-only full-bleed Home screen:
 * - Zero editing controls, zero long-press editors, zero extra tiles or permissions.
 * - Renders ONLY the dynamic non-hardcoded brand.homeTitle with its dedicated ElementFontOverride.
 */
@Composable
fun MinimalHomeScreen(
    brand: BrandConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = LocalYamrajConfig.current
    val titleStyle = ElementFontResolver.resolveStyle(
        context = context,
        themeConfig = config,
        baseStyle = MaterialTheme.typography.displayLarge,
        override = brand.titleFont
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = brand.homeTitle,
            style = titleStyle,
            color = Color(config.textPrimary),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

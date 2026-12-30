package com.yamraj.real.ui.screens

import com.yamraj.real.core.design.DockTabId
import com.yamraj.real.core.design.LocalYamrajConfig
import androidx.compose.runtime.LaunchedEffect
import com.yamraj.real.ui.components.YamrajGlassBackButton
import com.yamraj.real.ui.components.YamrajProtectedGate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SettingsPillar(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String
) {
    IDENTITY("identity", "Identity", "App title, navigation bar, and presets", "Brand"),
    APPEARANCE("appearance", "Appearance", "Themes, colors, and visual style", "Visual"),
    TYPOGRAPHY("typography", "Font & Display", "Manage fonts, text size, and spacing", "Fonts"),
    MOTION("motion", "Sounds & Haptics", "Touch feedback, motion, and audio", "Physics"),
    SECURITY("security", "Security", "Biometric Lock, Vault & Backup", "System")
}

data class PillarStyleToken(
    val containerColor: Color,
    val borderColor: Color,
    val accentColor: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val cornerRadius: Dp = 24.dp,
    val borderWidth: Dp = 1.dp
)

@Composable
fun SettingsPillarHubScreen(
    onActivePillarChange: (SettingsPillar?) -> Unit = {},
    primaryColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    pillarIcons: Map<SettingsPillar, ImageVector>,
    pillarStyleOverride: (SettingsPillar) -> PillarStyleToken? = { null },
    identityContent: @Composable ColumnScope.() -> Unit,
    appearanceContent: @Composable ColumnScope.() -> Unit,
    typographyContent: @Composable ColumnScope.() -> Unit,
    motionContent: @Composable ColumnScope.() -> Unit,
    securityContent: @Composable ColumnScope.() -> Unit,
    backIcon: ImageVector,
    modifier: Modifier = Modifier
) {
    var activePillar by remember { mutableStateOf<SettingsPillar?>(null) }
    LaunchedEffect(activePillar) { onActivePillarChange(activePillar) }

    AnimatedContent(
        targetState = activePillar,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 4 } + fadeOut())
            }
        },
        label = "SettingsPillarTransition",
        modifier = modifier.fillMaxSize()
    ) { pillar ->
        if (pillar == null) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(SettingsPillar.entries, key = { it.id }) { item ->
                    val token = pillarStyleOverride(item) ?: PillarStyleToken(
                        containerColor = surfaceColor.copy(alpha = 0.52f),
                        borderColor = borderColor.copy(alpha = 0.18f),
                        accentColor = primaryColor,
                        titleColor = textPrimary,
                        subtitleColor = textSecondary
                    )
                    SettingsPillarCard(
                        pillar = item,
                        icon = pillarIcons[item],
                        style = token,
                        onClick = { activePillar = item }
                    )
                }
            }
        } else {
            val token = pillarStyleOverride(pillar) ?: PillarStyleToken(
                containerColor = surfaceColor.copy(alpha = 0.52f),
                borderColor = borderColor.copy(alpha = 0.18f),
                accentColor = primaryColor,
                titleColor = textPrimary,
                subtitleColor = textSecondary
            )
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    YamrajGlassBackButton(label = LocalYamrajConfig.current.brand.labelFor(DockTabId.SETTINGS), onClick = { activePillar = null })
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = pillar.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = token.titleColor
                        )
                        Text(
                            text = pillar.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = token.subtitleColor
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = pillar.id) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            YamrajProtectedGate(
                    id = "settings_${pillar.name.lowercase()}",
                    title = pillar.name.lowercase().replaceFirstChar { it.uppercase() },
                    subtitle = "Settings section",
                    defaultLocked = false
                ) {
                    when (pillar) {
                                SettingsPillar.IDENTITY -> identityContent()
                                SettingsPillar.APPEARANCE -> appearanceContent()
                                SettingsPillar.TYPOGRAPHY -> typographyContent()
                                SettingsPillar.MOTION -> motionContent()
                                SettingsPillar.SECURITY -> securityContent()
                            }
                }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPillarCard(
    pillar: SettingsPillar,
    icon: ImageVector?,
    style: PillarStyleToken,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(style.cornerRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        style.containerColor.copy(alpha = (style.containerColor.alpha + 0.08f).coerceIn(0f, 1f)),
                        style.containerColor
                    )
                )
            )
            .border(BorderStroke(style.borderWidth, style.borderColor), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(style.accentColor.copy(alpha = 0.16f))
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = pillar.title,
                        tint = style.accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = pillar.badge.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = style.accentColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(style.accentColor.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = pillar.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = style.titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pillar.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = style.subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
package com.yamraj.real.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.BrandConfig
import com.yamraj.real.core.design.DockTabId
import com.yamraj.real.core.design.FontSourceType
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajSlider
import com.yamraj.real.ui.components.YamrajToggleRow
import com.yamraj.real.ui.components.YamrajTopBar
import java.util.Locale

@Composable
fun SettingsHubScreen(
    db: YamrajDb,
    brand: BrandConfig,
    onUpdateBrand: ((BrandConfig) -> BrandConfig) -> Unit,
    onOpenVault: () -> Unit,
    onOpenLabsTools: () -> Unit,
    onOpenDesignStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalYamrajConfig.current
    val dockClearance = (config.layout.dockBottomOffsetDp + 110f).dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = dockClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        YamrajTopBar(
            title = brand.labelFor(DockTabId.SETTINGS),
            subtitle = "Unlocked hub • Brand, Vault, Labs Tools & Studio"
        )

        // 1. Dedicated Home Title Customization (scoped ONLY to Home Title)
        YamrajSectionCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Home Title (Dedicated)", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = brand.homeTitle,
                onValueChange = { txt -> onUpdateBrand { it.copy(homeTitle = txt) } },
                label = { Text("Brand Title on Home") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text("Title Font Source", style = MaterialTheme.typography.labelMedium, color = Color(config.textSecondary))
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FontSourceType.entries.filter { it != FontSourceType.IMPORTED }.forEach { src ->
                    YamrajChip(
                        label = src.label,
                        selected = brand.titleFont.fontSource == src,
                        onClick = {
                            onUpdateBrand { cur ->
                                cur.copy(titleFont = cur.titleFont.copy(fontSource = src))
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            YamrajSlider(
                value = brand.titleFont.scale,
                onValueChange = { s -> onUpdateBrand { it.copy(titleFont = it.titleFont.copy(scale = s)) } },
                valueRange = 0.75f..1.50f,
                label = "Title Scale",
                valueLabel = String.format(Locale.US, "%.2fx", brand.titleFont.scale)
            )
            YamrajSlider(
                value = brand.titleFont.letterSpacingSp,
                onValueChange = { ls -> onUpdateBrand { it.copy(titleFont = it.titleFont.copy(letterSpacingSp = ls)) } },
                valueRange = -0.3f..2.0f,
                label = "Title Letter Spacing",
                valueLabel = String.format(Locale.US, "%.2f sp", brand.titleFont.letterSpacingSp)
            )
        }

        // 2. 3-Tab Dock Customization (scoped ONLY to each tab)
        YamrajSectionCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("3-Tab Dock Labels & Fonts", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(8.dp))
            DockTabId.entries.forEach { tab ->
                val curFont = brand.fontFor(tab)
                OutlinedTextField(
                    value = brand.labelFor(tab),
                    onValueChange = { txt ->
                        onUpdateBrand { cur ->
                            val next = cur.dockLabels.toMutableMap().apply { put(tab, txt) }
                            cur.copy(dockLabels = next)
                        }
                    },
                    label = { Text("${tab.defaultLabel} Tab Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontSourceType.entries.filter { it != FontSourceType.IMPORTED }.forEach { src ->
                        YamrajChip(
                            label = src.label,
                            selected = curFont.fontSource == src,
                            onClick = {
                                onUpdateBrand { cur ->
                                    val nextFonts = cur.dockFonts.toMutableMap().apply {
                                        put(tab, curFont.copy(fontSource = src))
                                    }
                                    cur.copy(dockFonts = nextFonts)
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        // 3. Home Full-Bleed & Labs Lock Controls
        YamrajSectionCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Screen & Lock Controls", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(4.dp))
            YamrajToggleRow(
                title = "Hide Status Bar on Home",
                subtitle = "Full-bleed Home (time, 5G & battery hidden; cutout safe)",
                checked = brand.hideHomeStatusBar,
                onCheckedChange = { hide -> onUpdateBrand { it.copy(hideHomeStatusBar = hide) } }
            )
            YamrajToggleRow(
                title = "Lock Labs Tab (Biometric / PIN)",
                subtitle = "Labs stays completely blank after unlocking",
                checked = brand.labsLockEnabled,
                onCheckedChange = { lock -> onUpdateBrand { it.copy(labsLockEnabled = lock) } }
            )
        }

        // 4. Modules Moved Inside Settings (Vault + Former Labs Tools + Design Studio)
        YamrajSectionCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Vault, Tools & Studio", style = MaterialTheme.typography.titleMedium, color = Color(config.textPrimary))
            Spacer(Modifier.height(10.dp))
            YamrajPrimaryButton(
                text = "Open Encrypted Vault",
                onClick = onOpenVault,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            YamrajPrimaryButton(
                text = "Open Labs Tools (Shaders, Lottie, SFX)",
                outlined = true,
                onClick = onOpenLabsTools,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            YamrajPrimaryButton(
                text = "Open Full Design Studio & Packs",
                outlined = true,
                onClick = onOpenDesignStudio,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

package com.yamraj.real

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.graphics.ColorUtils
import com.yamraj.real.core.design.FontManager
import com.yamraj.real.core.design.ThemeStore
import com.yamraj.real.core.design.TransitionStyle
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.YamrajRealTheme
import com.yamraj.real.core.design.toComposeColor
import com.yamraj.real.ui.components.DockItem
import com.yamraj.real.ui.components.ElasticDock
import com.yamraj.real.ui.screens.HomeScreen
import com.yamraj.real.ui.screens.LabsScreen
import com.yamraj.real.ui.screens.NotesScreen
import com.yamraj.real.ui.screens.SettingsScreen
import com.yamraj.real.ui.screens.VaultScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialConfig = ThemeStore.load(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            var config by remember { mutableStateOf(initialConfig) }
            var initialized by remember { mutableStateOf(false) }
            var showNotes by remember { mutableStateOf(false) }

            val solidBg = config.bgColor or 0xFF000000L
            val isLightBg = remember(solidBg) {
                ColorUtils.calculateLuminance(solidBg.toInt()) > 0.52
            }

            LaunchedEffect(isLightBg) {
                val style = if (isLightBg) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(config) {
                if (!initialized) {
                    initialized = true
                } else {
                    delay(200)
                    ThemeStore.save(applicationContext, config)
                }
            }

            val fontFamily = remember(config.fontSource, config.customFontName) {
                FontManager.resolveFontFamily(applicationContext, config.fontSource, config.customFontName)
            }

            val dockItems = remember {
                listOf(
                    DockItem(0, "Home", YamrajIcons.Home),
                    DockItem(1, "Vault", YamrajIcons.Vault),
                    DockItem(2, "Labs", YamrajIcons.Labs),
                    DockItem(3, "Studio", YamrajIcons.Settings)
                )
            }

            YamrajRealTheme(config = config, fontFamily = fontFamily) {
                val pagerState = rememberPagerState(initialPage = 0) { 4 }
                val scope = rememberCoroutineScope()

                val navigateTo: (Int) -> Unit = { page ->
                    showNotes = false
                    scope.launch {
                        pagerState.animateScrollToPage(
                            page = page.coerceIn(0, 3),
                            animationSpec = config.motion.spec()
                        )
                    }
                }

                val glow = config.glowColor.toComposeColor()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(solidBg.toComposeColor())
                        .drawBehind {
                            if (config.glowIntensity > 0.02f) {
                                val r = size.width * 0.9f
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            glow.copy(alpha = (0.30f * config.glowIntensity).coerceAtMost(0.38f)),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.04f),
                                        radius = r
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.04f),
                                    radius = r
                                )
                            }
                        }
                ) {
                    if (showNotes) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .displayCutoutPadding()
                                .statusBarsPadding()
                                .imePadding()
                        ) {
                            NotesScreen(
                                config = config,
                                onBack = { showNotes = false }
                            )
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .displayCutoutPadding()
                                .statusBarsPadding()
                                .imePadding()
                        ) { page ->
                            val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                .coerceIn(-1f, 1f)
                            val absOff = abs(offset)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (!config.motion.reduceMotion) {
                                            when (config.motion.transitionStyle) {
                                                TransitionStyle.SLIDE -> Unit
                                                TransitionStyle.FADE -> alpha = 1f - absOff * 0.45f
                                                TransitionStyle.SCALE -> {
                                                    val s = 1f - absOff * 0.06f
                                                    scaleX = s; scaleY = s; alpha = 1f - absOff * 0.25f
                                                }
                                                TransitionStyle.ZOOM -> {
                                                    val s = 1f - absOff * 0.14f
                                                    scaleX = s; scaleY = s; alpha = 1f - absOff * 0.40f
                                                }
                                            }
                                        }
                                    }
                            ) {
                                when (page) {
                                    0 -> HomeScreen(
                                        config = config,
                                        onUpdateConfig = { config = it },
                                        onNavigate = navigateTo,
                                        onOpenNotes = { showNotes = true }
                                    )
                                    1 -> VaultScreen(
                                        config = config,
                                        onOpenSettings = { navigateTo(3) }
                                    )
                                    2 -> LabsScreen(
                                        config = config,
                                        onUpdateConfig = { config = it },
                                        onOpenSettings = { navigateTo(3) }
                                    )
                                    3 -> SettingsScreen(
                                        config = config,
                                        onUpdateConfig = { config = it }
                                    )
                                }
                            }
                        }

                        ElasticDock(
                            items = dockItems,
                            currentPage = pagerState.currentPage,
                            pagerOffsetFraction = pagerState.currentPageOffsetFraction,
                            config = config,
                            onSelect = navigateTo,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

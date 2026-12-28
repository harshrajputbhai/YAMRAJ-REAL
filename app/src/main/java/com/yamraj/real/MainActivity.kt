package com.yamraj.real

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.GpuTier
import com.yamraj.real.core.design.HapticsEngine
import com.yamraj.real.core.design.HeroAnimPreset
import com.yamraj.real.core.design.SoundEngine
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.ThemeStore
import com.yamraj.real.core.design.YamrajPresets
import com.yamraj.real.core.design.YamrajRealTheme
import com.yamraj.real.core.design.YamrajRootBackground
import com.yamraj.real.core.design.YamrajThemeController
import com.yamraj.real.core.hardware.BatterySnapshot
import com.yamraj.real.core.hardware.BatteryTelemetry
import com.yamraj.real.core.hardware.NetworkMonitor
import com.yamraj.real.core.hardware.NetworkSnapshot
import com.yamraj.real.core.hardware.TorchController
import com.yamraj.real.core.security.SafeBootGuard
import com.yamraj.real.ui.components.DockTab
import com.yamraj.real.ui.components.ElasticDock
import com.yamraj.real.ui.screens.BatteryScreen
import com.yamraj.real.ui.screens.HomeDestination
import com.yamraj.real.ui.screens.HomeScreen
import com.yamraj.real.ui.screens.LabsScreen
import com.yamraj.real.ui.screens.NetworkScreen
import com.yamraj.real.ui.screens.NotesScreen
import com.yamraj.real.ui.screens.SafeModeScreen
import com.yamraj.real.ui.screens.SettingsScreen
import com.yamraj.real.ui.screens.ToolsScreen
import com.yamraj.real.ui.screens.TorchScreen
import com.yamraj.real.ui.screens.VaultScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private sealed class AppRoute {
    data class Tab(val tab: DockTab) : AppRoute()
    data object Notes : AppRoute()
    data object Torch : AppRoute()
    data object Battery : AppRoute()
    data object Network : AppRoute()
    data object Tools : AppRoute()
}

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SafeBootGuard.install(this)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = AndroidColor.TRANSPARENT
                window.navigationBarColor = AndroidColor.TRANSPARENT
            }
        }

        val initialConfig = ThemeStore.loadActive(this)
        val safeState = SafeBootGuard.readState(this)
        val db = YamrajDb.getInstance(this)
        val haptics = HapticsEngine(this)
        soundEngine = SoundEngine(this)
        val torchController = TorchController(this)

        setContent {
            var inSafeMode by remember { mutableStateOf(safeState.safeModeTriggered) }
            var startConfig by remember { mutableStateOf(initialConfig) }

            if (inSafeMode) {
                SafeModeScreen(
                    state = safeState,
                    onDisableShadersAndContinue = {
                        val safe = startConfig.copy(
                            glass = startConfig.glass.copy(gpuTier = GpuTier.LITE, agslShaderEnabled = false, customAgslEnabled = false),
                            anim = startConfig.anim.copy(heroPreset = HeroAnimPreset.NONE)
                        ).sanitized()
                        ThemeStore.saveActive(this, safe)
                        SafeBootGuard.markHealthy(this)
                        startConfig = safe
                        inSafeMode = false
                    },
                    onResetThemeAndContinue = {
                        ThemeStore.saveActive(this, YamrajPresets.CyberKernel)
                        SafeBootGuard.markHealthy(this)
                        startConfig = YamrajPresets.CyberKernel
                        inSafeMode = false
                    },
                    onContinueUnchanged = {
                        SafeBootGuard.markHealthy(this)
                        inSafeMode = false
                    }
                )
            } else {
                YamrajAppRoot(
                    initialConfig = startConfig,
                    db = db,
                    haptics = haptics,
                    soundEngine = soundEngine,
                    torchController = torchController,
                    onApplySystemBarAppearance = { bgArgb ->
                        val lightBars = ColorMath.isLightColor(bgArgb)
                        WindowInsetsControllerCompat(window, window.decorView).apply {
                            isAppearanceLightStatusBars = lightBars
                            isAppearanceLightNavigationBars = lightBars
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        if (::soundEngine.isInitialized) soundEngine.release()
        super.onDestroy()
    }
}

@Composable
private fun YamrajAppRoot(
    initialConfig: ThemeConfig,
    db: YamrajDb,
    haptics: HapticsEngine,
    soundEngine: SoundEngine,
    torchController: TorchController,
    onApplySystemBarAppearance: (Int) -> Unit
) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(initialConfig) }
    var route by remember { mutableStateOf<AppRoute>(AppRoute.Tab(DockTab.HOME)) }

    var notesCount by remember { mutableIntStateOf(0) }
    var vaultCount by remember { mutableIntStateOf(0) }
    var battery by remember { mutableStateOf(BatterySnapshot()) }
    var network by remember { mutableStateOf(NetworkSnapshot()) }
    var torch by remember { mutableStateOf(torchController.initialState()) }

    val controller = remember(haptics, soundEngine, context) {
        YamrajThemeController(
            updateConfig = { transform ->
                val next = transform(config).sanitized()
                config = next
                ThemeStore.saveActive(context, next)
            },
            replaceConfig = { nextRaw ->
                val next = nextRaw.sanitized()
                config = next
                ThemeStore.saveActive(context, next)
            },
            haptic = { kind -> haptics.play(kind, config.motion.hapticStrength) },
            sound = { event -> soundEngine.play(event, config.sound) },
            hapticsEngine = haptics,
            soundEngine = soundEngine,
            notifyToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
        )
    }

    LaunchedEffect(config.bgColor) {
        onApplySystemBarAppearance(ThemeConfig.enforceOpaque(config.bgColor))
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { soundEngine.ensureGeneratedOnBackground() }
        notesCount = withContext(Dispatchers.IO) { db.countNotes() }
        vaultCount = withContext(Dispatchers.IO) { db.countVaultItems() }
        battery = BatteryTelemetry.readSnapshot(context)
        network = NetworkMonitor.readSnapshot(context)
        // Mark boot healthy only after initial UI & background init survive 3.5 seconds
        delay(3500L)
        SafeBootGuard.markHealthy(context)
    }

    DisposableEffect(context) {
        val batteryReceiver = BatteryTelemetry.registerReceiver(context) { snap -> battery = snap }
        val networkCallback = NetworkMonitor.registerCallback(context) { snap -> network = snap }
        val torchCallback = torchController.registerCallback { enabled -> torch = torch.copy(isOn = enabled) }
        onDispose {
            runCatching { context.unregisterReceiver(batteryReceiver) }
            NetworkMonitor.unregisterCallback(context, networkCallback)
            torchController.unregisterCallback(torchCallback)
        }
    }

    BackHandler(enabled = route != AppRoute.Tab(DockTab.HOME)) {
        route = AppRoute.Tab(DockTab.HOME)
    }

    fun toggleTorch(nextOn: Boolean? = null, level: Int = torch.currentLevel) {
        val target = nextOn ?: !torch.isOn
        torchController.setTorch(target, level)
            .onSuccess { updated -> torch = updated }
            .onFailure { err ->
                torch = torch.copy(error = err.localizedMessage ?: "Torch busy or unavailable")
                controller.notifyToast("Torch unavailable: ${err.localizedMessage ?: "busy"}")
            }
    }

    val activeDockTab = when (val r = route) {
        is AppRoute.Tab -> r.tab
        else -> DockTab.HOME
    }

    YamrajRealTheme(config = config, controller = controller) {
        YamrajRootBackground(config = config) {
            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        val dur = config.motion.effectiveDuration(220)
                        if (config.motion.reduceMotion) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                        else (fadeIn(tween(dur)) + slideInHorizontally(tween(dur)) { it / 14 }) togetherWith
                            (fadeOut(tween(dur / 2)) + slideOutHorizontally(tween(dur)) { -it / 20 })
                    },
                    label = "root_route"
                ) { current ->
                    when (current) {
                        is AppRoute.Tab -> when (current.tab) {
                            DockTab.HOME -> HomeScreen(
                                db = db,
                                notesCount = notesCount,
                                vaultCount = vaultCount,
                                battery = battery,
                                network = network,
                                torch = torch,
                                onToggleTorchQuick = { toggleTorch() },
                                onNavigate = { dest ->
                                    route = when (dest) {
                                        HomeDestination.NOTES -> AppRoute.Notes
                                        HomeDestination.VAULT -> AppRoute.Tab(DockTab.VAULT)
                                        HomeDestination.TORCH -> AppRoute.Torch
                                        HomeDestination.BATTERY -> AppRoute.Battery
                                        HomeDestination.NETWORK -> AppRoute.Network
                                        HomeDestination.TOOLS -> AppRoute.Tools
                                        HomeDestination.STUDIO -> AppRoute.Tab(DockTab.STUDIO)
                                        HomeDestination.LABS -> AppRoute.Tab(DockTab.LABS)
                                    }
                                }
                            )
                            DockTab.VAULT -> VaultScreen(db = db, onCountChanged = { vaultCount = it })
                            DockTab.LABS -> LabsScreen(db = db)
                            DockTab.STUDIO -> SettingsScreen(db = db)
                        }
                        AppRoute.Notes -> NotesScreen(db = db, onBack = { route = AppRoute.Tab(DockTab.HOME) }, onCountChanged = { notesCount = it })
                        AppRoute.Torch -> TorchScreen(torch, { toggleTorch() }, { lvl -> torch = torch.copy(currentLevel = lvl); if (torch.isOn) toggleTorch(true, lvl) }, { route = AppRoute.Tab(DockTab.HOME) })
                        AppRoute.Battery -> BatteryScreen(battery, { route = AppRoute.Tab(DockTab.HOME) })
                        AppRoute.Network -> NetworkScreen(network, { route = AppRoute.Tab(DockTab.HOME) })
                        AppRoute.Tools -> ToolsScreen({ route = AppRoute.Tab(DockTab.HOME) })
                    }
                }

                ElasticDock(
                    selectedTab = activeDockTab,
                    onSelect = { tab -> route = AppRoute.Tab(tab) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

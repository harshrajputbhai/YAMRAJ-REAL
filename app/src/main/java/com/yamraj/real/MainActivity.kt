package com.yamraj.real

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import com.yamraj.real.core.design.glass.LocalBackdropState
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.BgMode
import com.yamraj.real.core.design.ColorMath
import com.yamraj.real.core.design.DockTabId
import com.yamraj.real.core.design.FontManager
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
import com.yamraj.real.core.hardware.findLifecycleOwner
import com.yamraj.real.core.security.SafeBootGuard
import com.yamraj.real.core.security.AppSecuritySession
import com.yamraj.real.core.security.SecurityRegistry
import com.yamraj.real.core.security.VaultCrypto
import androidx.compose.runtime.collectAsState
import com.yamraj.real.ui.components.YamrajAppLockOverlay
import com.yamraj.real.ui.boot.LaunchPrefs
import com.yamraj.real.ui.boot.YamrajLaunchHost
import android.view.WindowManager
import com.yamraj.real.core.hardware.findActivity
import com.yamraj.real.ui.components.ElasticDock
import com.yamraj.real.ui.screens.BatteryScreen
import com.yamraj.real.ui.screens.HomeScreen
import androidx.compose.foundation.background
import com.yamraj.real.ui.components.YamrajAuthModal
import com.yamraj.real.ui.components.YamrajProtectedGate
import com.yamraj.real.ui.screens.LabsScreen
import com.yamraj.real.ui.screens.LabsToolsScreen
import com.yamraj.real.ui.screens.NetworkScreen
import com.yamraj.real.ui.screens.NotesScreen
import com.yamraj.real.ui.screens.SafeModeScreen
import com.yamraj.real.ui.screens.SettingsDestination
import com.yamraj.real.ui.screens.SettingsPillar
import com.yamraj.real.ui.screens.SettingsScreen
import com.yamraj.real.ui.screens.ToolsScreen
import com.yamraj.real.ui.screens.TorchScreen
import com.yamraj.real.ui.screens.VaultScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed class AppRoute {
    data class Tab(val tab: DockTabId) : AppRoute()
    data object Vault : AppRoute()
    data object LabsTools : AppRoute()
    data object Notes : AppRoute()
    data object Torch : AppRoute()
    data object Battery : AppRoute()
    data object Network : AppRoute()
    data object Tools : AppRoute()
}

private val AppRouteSaver: Saver<AppRoute, String> = Saver(
    save = { r ->
        when (r) {
            is AppRoute.Tab -> "TAB:${r.tab.name}"
            AppRoute.Vault -> "VAULT"
            AppRoute.LabsTools -> "LABS_TOOLS"
            AppRoute.Notes -> "NOTES"
            AppRoute.Torch -> "TORCH"
            AppRoute.Battery -> "BATTERY"
            AppRoute.Network -> "NETWORK"
            AppRoute.Tools -> "TOOLS"
        }
    },
    restore = { raw ->
        when {
            raw.startsWith("TAB:") -> {
                val t = runCatching { DockTabId.valueOf(raw.removePrefix("TAB:")) }.getOrDefault(DockTabId.HOME)
                AppRoute.Tab(t)
            }
            raw == "VAULT" -> AppRoute.Vault
            raw == "LABS_TOOLS" -> AppRoute.LabsTools
            raw == "NOTES" -> AppRoute.Notes
            raw == "TORCH" -> AppRoute.Torch
            raw == "BATTERY" -> AppRoute.Battery
            raw == "NETWORK" -> AppRoute.Network
            raw == "TOOLS" -> AppRoute.Tools
            else -> AppRoute.Tab(DockTabId.HOME)
        }
    }
)

private val BackStackSaver: Saver<SnapshotStateList<AppRoute>, Any> = listSaver(
    save = { stack -> stack.map { route -> with(AppRouteSaver) { save(route)!! } } },
    restore = { saved -> saved.mapNotNull { AppRouteSaver.restore(it) }.toMutableStateList() }
)

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SafeBootGuard.install(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val initialConfig = ThemeStore.loadActive(this)
        val safeState = SafeBootGuard.readState(this)
        val safeFontFamily = FontManager.resolveSafeFallbackFamily(this)
        val db = YamrajDb.getInstance(this)
        val haptics = HapticsEngine(this)
        soundEngine = SoundEngine(this)
        val torchController = TorchController(this)

        setContent {
            var inSafeMode by remember { mutableStateOf(safeState.safeModeTriggered) }
            var startConfig by remember { mutableStateOf(initialConfig) }

            if (inSafeMode) {
                val safeTypo = remember(safeFontFamily) {
                    FontManager.buildTypography(safeFontFamily, YamrajPresets.IosMidnight)
                }
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        background = Color(0xFF060908),
                        surface = Color(0xFF111815),
                        primary = Color(0xFF0A84FF),
                        onPrimary = Color.White,
                        onBackground = Color.White,
                        onSurface = Color.White
                    ),
                    typography = safeTypo
                ) {
                    SafeModeScreen(
                        state = safeState,
                        safeFontFamily = safeFontFamily,
                        onDisableShadersAndContinue = {
                            val safe = startConfig.copy(
                                glass = startConfig.glass.copy(gpuTier = GpuTier.LITE, agslShaderEnabled = false, customAgslEnabled = false),
                                anim = startConfig.anim.copy(heroPreset = HeroAnimPreset.NONE)
                            ).sanitized()
                            ThemeStore.saveActive(this, safe)
                            SafeBootGuard.armBootWatch(this)
                            startConfig = safe
                            inSafeMode = false
                        },
                        onResetThemeAndContinue = {
                            ThemeStore.saveActive(this, YamrajPresets.IosMidnight)
                            SafeBootGuard.armBootWatch(this)
                            startConfig = YamrajPresets.IosMidnight
                            inSafeMode = false
                        },
                        onContinueUnchanged = {
                            SafeBootGuard.armBootWatch(this)
                            inSafeMode = false
                        }
                    )
                }
            } else {
                YamrajAppRoot(
                    isColdStart = (savedInstanceState == null),
                    initialConfig = startConfig,
                    db = db,
                    haptics = haptics,
                    soundEngine = soundEngine,
                    torchController = torchController,
                    onApplySystemBars = { cfg, hideStatusBar ->
                        val bgOpaque = ThemeConfig.enforceOpaque(cfg.bgColor)
                        val lightBars = if (cfg.bgMode == BgMode.WALLPAPER && cfg.wallpaperDim >= 0.45f) {
                            ColorMath.isLightColor(bgOpaque)
                        } else {
                            ColorMath.isLightColor(bgOpaque) && !cfg.isDark
                        }
                        val style = if (lightBars) {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        }
                        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            window.isNavigationBarContrastEnforced = false
                        }
                        val ctrl = WindowInsetsControllerCompat(window, window.decorView)
                        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (hideStatusBar) {
                            ctrl.hide(WindowInsetsCompat.Type.statusBars())
                        } else {
                            ctrl.show(WindowInsetsCompat.Type.statusBars())
                        }
                    }
                )
            }
        }
    }

    // Every ActivityResult launcher (file/document pickers) passes through here.
    @Deprecated("Deprecated in Java")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        if (requestCode >= 0) AppSecuritySession.expectExternalResult()
        @Suppress("DEPRECATION")
        super.startActivityForResult(intent, requestCode, options)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        AppSecuritySession.onExternalResultDelivered()
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onStop() {
        SafeBootGuard.markCleanExit(this)
        super.onStop()
    }

    override fun onDestroy() {
        SafeBootGuard.markCleanExit(this)
        if (::soundEngine.isInitialized) soundEngine.release()
        super.onDestroy()
    }
}

@Composable
private fun YamrajAppRoot(
    isColdStart: Boolean,
    initialConfig: ThemeConfig,
    db: YamrajDb,
    haptics: HapticsEngine,
    soundEngine: SoundEngine,
    torchController: TorchController,
    onApplySystemBars: (ThemeConfig, Boolean) -> Unit
) {
    val context = LocalContext.current
    val ioScope = rememberCoroutineScope()
    var config by remember { mutableStateOf(initialConfig) }
    val latestConfig by rememberUpdatedState(config)
    var route by rememberSaveable(stateSaver = AppRouteSaver) {
        mutableStateOf<AppRoute>(AppRoute.Tab(DockTabId.HOME))
    }
            val backStack = rememberSaveable(saver = BackStackSaver) { mutableStateListOf<AppRoute>() }
            // Nested destinations live here so they survive route changes and drive back labels.
            var labsRoom by rememberSaveable { mutableStateOf("hub") }
            var settingsPillar by rememberSaveable { mutableStateOf<SettingsPillar?>(null) }
            var lastSettingsSection by remember { mutableStateOf("HUB") }
            val settingsBackLabel = settingsPillar?.title ?: config.brand.labelFor(DockTabId.SETTINGS)
            fun navigateTo(next: AppRoute) {
                if (next != route) {
                    backStack.add(route)
                    route = next
                }
            }
            fun navigateBack(fallback: AppRoute) {
                route = if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex) else fallback
            }
            // Dock tabs are top level: Back goes to Home, never through tab history.
            fun selectTab(tab: DockTabId) {
                val next = AppRoute.Tab(tab)
                if (route == next) {
                    if (tab == DockTabId.LABS) labsRoom = "hub"
                    if (tab == DockTabId.SETTINGS) settingsPillar = null
                    return
                }
                backStack.clear()
                if (tab != DockTabId.HOME) backStack.add(AppRoute.Tab(DockTabId.HOME))
                route = next
            }
            fun backLabelFor(fallback: String = config.brand.labelFor(DockTabId.SETTINGS)): String {
                val prev = backStack.lastOrNull() ?: return fallback
                return when (prev) {
                    is AppRoute.Tab -> when (prev.tab) {
                        DockTabId.HOME -> config.brand.labelFor(DockTabId.HOME)
                        DockTabId.LABS -> config.brand.labelFor(DockTabId.LABS)
                        DockTabId.SETTINGS -> settingsBackLabel
                    }
                    AppRoute.Vault -> "Vault"
                    AppRoute.LabsTools -> "Motion & Lab"
                    AppRoute.Notes -> "Notes"
                    AppRoute.Torch -> "Torch"
                    AppRoute.Battery -> "Battery"
                    AppRoute.Network -> "Network"
                    AppRoute.Tools -> "Tools"
                }
            }

    var notesCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { SecurityRegistry.ensureLoaded(context); AppSecuritySession.init(context) }
    val allowScreenshots by SecurityRegistry.allowScreenshots.collectAsState()
    var appLocked by remember { mutableStateOf(VaultCrypto.isAppLockEnabled(context)) }
    var lastStoppedAtMs by remember { mutableStateOf(0L) }
    var vaultCount by remember { mutableIntStateOf(0) }
    var battery by remember { mutableStateOf(BatterySnapshot()) }
    var network by remember { mutableStateOf(NetworkSnapshot()) }
    var torch by remember { mutableStateOf(torchController.initialState()) }
    var skipFirstSave by remember { mutableStateOf(true) }

    val controller = remember(haptics, soundEngine) {
        YamrajThemeController(
            updateConfig = { transform -> config = transform(config).sanitized() },
            replaceConfig = { nextRaw -> config = nextRaw.sanitized() },
            haptic = { kind -> haptics.play(kind, latestConfig.motion.hapticStrength) },
            sound = { event -> soundEngine.play(event, latestConfig.sound) },
            hapticsEngine = haptics,
            soundEngine = soundEngine,
            notifyToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
        )
    }

    val shouldHideStatusBar = config.brand.hideStatusBarEverywhere ||
        (route == AppRoute.Tab(DockTabId.HOME) && config.brand.hideHomeStatusBar)

    LaunchedEffect(config) {
        if (skipFirstSave) {
            skipFirstSave = false
            return@LaunchedEffect
        }
        delay(250L)
        withContext(Dispatchers.IO) { ThemeStore.saveActive(context, config) }
    }

    LaunchedEffect(config.bgColor, config.isDark, config.bgMode, config.wallpaperDim, shouldHideStatusBar) {
        onApplySystemBars(config, shouldHideStatusBar)
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            soundEngine.ensureGeneratedOnBackground(initialConfig.sound.customClickPath)
        }
        notesCount = withContext(Dispatchers.IO) { db.countNotes() }
        vaultCount = withContext(Dispatchers.IO) { db.countVaultItems() }
        delay(3500L)
        SafeBootGuard.markHealthy(context)
    }

    DisposableEffect(context) {
        var batteryReceiver: android.content.BroadcastReceiver? = null
        var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null
        var torchCallback: android.hardware.camera2.CameraManager.TorchCallback? = null

        fun startListeners() {
            battery = BatteryTelemetry.readSnapshot(context)
            network = NetworkMonitor.readSnapshot(context)
            if (batteryReceiver == null) {
                batteryReceiver = BatteryTelemetry.registerReceiver(context) { snap -> battery = snap }
            }
            if (networkCallback == null) {
                networkCallback = NetworkMonitor.registerCallback(context) { snap -> network = snap }
            }
            if (torchCallback == null) {
                torchCallback = torchController.registerCallback(
                    onModeChanged = { enabled -> torch = torch.copy(isOn = enabled) },
                    onStrengthChanged = { level -> torch = torch.copy(currentLevel = level) }
                )
            }
        }

        fun stopListeners() {
            batteryReceiver?.let { runCatching { context.unregisterReceiver(it) } }
            batteryReceiver = null
            NetworkMonitor.unregisterCallback(context, networkCallback)
            networkCallback = null
            torchController.unregisterCallback(torchCallback)
            torchCallback = null
        }

        startListeners()
        val lc = context.findLifecycleOwner()?.lifecycle
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    startListeners()
                    val expired = AppSecuritySession.onAppForegrounded()
                    if (expired) {
                        VaultCrypto.lockSession()
                        if (VaultCrypto.isAppLockEnabled(context)) {
                            appLocked = true
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    lastStoppedAtMs = android.os.SystemClock.elapsedRealtime()
                    AppSecuritySession.onAppBackgrounded()
                    stopListeners()
                    val snapshot = latestConfig
                    ioScope.launch(Dispatchers.IO) { ThemeStore.saveActive(context, snapshot) }
                }
                else -> Unit
            }
        }
        lc?.addObserver(obs)
        onDispose {
            lc?.removeObserver(obs)
            stopListeners()
        }
    }

    // Smart Back navigation: sub-screens inside Settings return to Settings; tabs return to Home!
    BackHandler(enabled = route != AppRoute.Tab(DockTabId.HOME)) {
        val fallbackTab = when (route) {
            is AppRoute.Tab -> DockTabId.HOME
            AppRoute.Vault -> DockTabId.SETTINGS
            AppRoute.Notes, AppRoute.Torch, AppRoute.Battery, AppRoute.Network, AppRoute.Tools, AppRoute.LabsTools -> DockTabId.LABS
        }
        navigateBack(AppRoute.Tab(fallbackTab))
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

    val activeScreenKey = when (val r = route) {
        is AppRoute.Tab -> if (r.tab == DockTabId.LABS && labsRoom == "jarvis") "jarvis_room" else r.tab.name.lowercase()
        else -> r::class.simpleName
            ?.replace(Regex("(?<!^)(?=[A-Z])"), "_")
            ?.lowercase()
            ?: "all"
    }
    val activeDockTab = when (val r = route) {
        is AppRoute.Tab -> r.tab
        AppRoute.Vault -> DockTabId.SETTINGS
        AppRoute.Notes, AppRoute.Torch, AppRoute.Battery, AppRoute.Network, AppRoute.Tools, AppRoute.LabsTools -> DockTabId.LABS
    }

    YamrajRealTheme(config = config, controller = controller) {
        YamrajRootBackground(config = config, screenKey = activeScreenKey) {
            DisposableEffect(allowScreenshots) {
                val w = context.findActivity()?.window
                if (allowScreenshots) w?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else w?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                onDispose { }
            }
            val rootMod = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .let { mod -> if (shouldHideStatusBar) mod else mod.statusBarsPadding() }
        if (com.yamraj.real.ui.components.LockBackdropState.activeCount.intValue > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(config.bgColor).copy(alpha = 0.98f))
            )
        }

            val unlockAnimEnabled = remember { LaunchPrefs.isUnlockAnimationEnabled(context) }
            YamrajLaunchHost(
                appLockEnabled = VaultCrypto.isAppLockEnabled(context),
                isAuthenticated = !appLocked,
                playBootIntroOnColdStart = isColdStart,
                playUnlockMorph = unlockAnimEnabled,
                reduceMotion = config.motion.reduceMotion,
                lockContent = { onUnlockSuccess ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(config.bgColor))
                            .pointerInput(Unit) { detectTapGestures { } }
                            .displayCutoutPadding()
                            .statusBarsPadding(),
                        contentAlignment = Alignment.Center
                    ) {
                        BackHandler { (context.findActivity())?.moveTaskToBack(true) }
                        YamrajAuthModal(
                            isSetup = false,
                            titleOverride = "Unlock App",
                            showCancel = false,
                            onAuthenticated = {
                                AppSecuritySession.markAppUnlocked()
                                onUnlockSuccess()
                                appLocked = false
                            }
                        )
                    }
                },
                homeContent = { _ ->
            Box(modifier = rootMod) {
                val backdropState = LocalBackdropState.current
                val contentCaptureLayer = rememberGraphicsLayer()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            backdropState.contentCoords = coords
                            if (backdropState.contentLayer !== contentCaptureLayer) {
                                backdropState.contentLayer = contentCaptureLayer
                            }
                        }
                        .drawWithContent {
                            val w = size.width.toInt()
                            val h = size.height.toInt()
                            if (w > 0 && h > 0) {
                                contentCaptureLayer.record(
                                    density = this,
                                    layoutDirection = layoutDirection,
                                    size = IntSize(w, h)
                                ) {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(contentCaptureLayer)
                            } else {
                                drawContent()
                            }
                        }
                ) {
                val showMotionOverlay = config.anim.heroPreset.name !in setOf("OFF", "NONE") && (
                    config.anim.overlayTarget == "ALL" ||
                    (config.anim.overlayTarget == "HOME" && route == AppRoute.Tab(DockTabId.HOME))
                )
                if (showMotionOverlay) {
                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = config.anim.overlayOpacity }
                    ) {
                        val w = config.anim.overlaySizeDp.dp
                    val h = config.anim.overlayHeightDp.dp
                    val xOff = if (w <= maxWidth) (maxWidth - w) * config.anim.overlayPosX else (maxWidth - w) / 2f
                    val yOff = if (h <= maxHeight) (maxHeight - h) * config.anim.overlayPosY else (maxHeight - h) / 2f
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .offset(x = xOff, y = yOff)
                            .size(width = w, height = h)
                    ) {
                        com.yamraj.real.ui.components.MotionStageCard(
                            preset = config.anim.heroPreset,
                            height = h,
                                speed = config.anim.speed,
                                paused = config.anim.paused
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        val dur = config.motion.effectiveDuration(220)
                        if (config.motion.reduceMotion) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                        else (fadeIn(tween(dur, delayMillis = dur / 3)) + slideInHorizontally(tween(dur)) { it / 16 }) togetherWith
                            fadeOut(tween(dur / 3))
                    },
                    label = "root_route"
                ) { current ->
                    // Frozen per screen: an outgoing screen keeps its label during the fade.
                    val backLabel = remember(current, config.brand, settingsBackLabel.takeIf { current !is AppRoute.Tab }) {
                        backLabelFor(
                            if (current is AppRoute.Tab) config.brand.labelFor(DockTabId.HOME) else settingsBackLabel
                        )
                    }
                    // Ignores taps on a screen that is already animating out (double pop).
                    fun goBack(fallback: DockTabId) {
                        if (current == route) navigateBack(AppRoute.Tab(fallback))
                    }
                    val (targetId, targetTitle) = when (current) {
                        is AppRoute.Tab -> current.tab.name.lowercase() to config.brand.labelFor(current.tab)
                        AppRoute.Vault -> "vault" to "Vault"
                        AppRoute.Notes -> "notes" to "Notes"
                        AppRoute.LabsTools -> "labs_tools" to "Motion Stage"
                        AppRoute.Torch -> "torch" to "Torch"
                        AppRoute.Battery -> "battery" to "Battery"
                        AppRoute.Network -> "network" to "Network"
                        AppRoute.Tools -> "tools" to "Tools"
                    }
                    YamrajProtectedGate(
                        id = targetId,
                        title = targetTitle,
                        subtitle = "Protected area",
                        defaultLocked = false,
                        onOpenSecuritySettings = {
                            selectTab(DockTabId.SETTINGS)
                            settingsPillar = SettingsPillar.SECURITY
                        }
                    ) {
 when (current) {
                        is AppRoute.Tab -> when (current.tab) {
                            DockTabId.HOME -> HomeScreen()
                            DockTabId.LABS -> LabsScreen(
                                activeRoom = labsRoom,
                                onRoomChange = { labsRoom = it },
                                onBack = { goBack(DockTabId.HOME) },
                                backLabel = backLabel,
                                navEnabled = current == route,
                                notesCount = notesCount,
                                battery = battery,
                                network = network,
                                torch = torch,
                                onOpenNotes = { navigateTo(AppRoute.Notes) },
                                onOpenTorch = { navigateTo(AppRoute.Torch) },
                                onOpenBattery = { navigateTo(AppRoute.Battery) },
                                onOpenNetwork = { navigateTo(AppRoute.Network) },
                                onOpenTools = { navigateTo(AppRoute.Tools) },
                                onOpenMotionStage = { navigateTo(AppRoute.LabsTools) }
                            )
                            DockTabId.SETTINGS -> SettingsScreen(
                    onBack = { goBack(DockTabId.HOME) },
                    backLabel = backLabel,
                    activePillar = settingsPillar,
                    onActivePillarChange = { settingsPillar = it },
                    navEnabled = current == route,
                    initialSection = lastSettingsSection,
                    onSectionChanged = { lastSettingsSection = it },
                                db = db,
                                notesCount = notesCount,
                                vaultCount = vaultCount,
                                battery = battery,
                                network = network,
                                torch = torch,
                                onOpenDestination = { dest ->
                                    when (dest) {
                                        SettingsDestination.VAULT -> navigateTo(AppRoute.Vault)
                                        SettingsDestination.LABS_TOOLS -> navigateTo(AppRoute.LabsTools)
                                        SettingsDestination.NOTES -> navigateTo(AppRoute.Notes)
                                        SettingsDestination.TORCH -> navigateTo(AppRoute.Torch)
                                        SettingsDestination.BATTERY -> navigateTo(AppRoute.Battery)
                                        SettingsDestination.NETWORK -> navigateTo(AppRoute.Network)
                                        SettingsDestination.TOOLS -> navigateTo(AppRoute.Tools)
                                    }
                                }
                            )
                        }
                        AppRoute.Vault -> VaultScreen(
                            db = db,
                            onCountChanged = { vaultCount = it },
                            onBack = { goBack(DockTabId.SETTINGS) },
                    backLabel = backLabel
                        )
                        AppRoute.LabsTools -> LabsToolsScreen(
                            db = db,
                            onBack = { goBack(DockTabId.LABS) },
                            backLabel = backLabel
                        )
                        AppRoute.Notes -> NotesScreen(
                            db = db,
                            onBack = { goBack(DockTabId.LABS) },
                            backLabel = backLabel,
                            onCountChanged = { notesCount = it }
                        )
                        AppRoute.Torch -> TorchScreen(
                            torch = torch,
                            onToggle = { toggleTorch() },
                            onSetLevel = { lvl ->
                                if (lvl != torch.currentLevel) {
                                    torch = torch.copy(currentLevel = lvl)
                                    if (torch.isOn) toggleTorch(true, lvl)
                                }
                            },
                            onBack = { goBack(DockTabId.LABS) },
                            backLabel = backLabel
                        )
                        AppRoute.Battery -> BatteryScreen(battery, { goBack(DockTabId.LABS) }, backLabel)
                        AppRoute.Network -> NetworkScreen(network, { goBack(DockTabId.LABS) }, backLabel)
                        AppRoute.Tools -> ToolsScreen({ goBack(DockTabId.LABS) }, backLabel)
                    }
                
                    }
                }

                }

                ElasticDock(
                    selectedTab = activeDockTab,
                    onSelect = { tab -> selectTab(tab) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            
            }
                }
            )
        }
    }
}

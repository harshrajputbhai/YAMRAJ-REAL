// Wire inside your existing MainActivity.kt (keeping your SafeBootGuard, SoundEngine, TorchController, and v1.0.1 theme logic):
//
// 1. Load brand state alongside ThemeConfig:
//      var brand by remember { mutableStateOf(BrandStore.load(this)) }
//      fun updateBrand(transform: (BrandConfig) -> BrandConfig) {
//          brand = transform(brand).sanitized()
//          BrandStore.save(this, brand)
//      }
//
// 2. Replace DockTab (4 tabs) with DockTabId (HOME, LABS, SETTINGS):
//      private sealed class AppRoute {
//          data class Tab(val tab: DockTabId) : AppRoute()
//          data object Vault : AppRoute()
//          data object LabsTools : AppRoute()
//          data object DesignStudio : AppRoute()
//      }
//
// 3. Apply full-bleed status bar hiding ONLY on Home:
//      val onHomeFullBleed = (route == AppRoute.Tab(DockTabId.HOME)) && brand.hideHomeStatusBar
//      LaunchedEffect(onHomeFullBleed) {
//          val ctrl = WindowInsetsControllerCompat(window, window.decorView)
//          if (onHomeFullBleed) {
//              ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
//              ctrl.hide(WindowInsetsCompat.Type.statusBars())
//          } else {
//              ctrl.show(WindowInsetsCompat.Type.statusBars())
//          }
//      }
//
// 4. Inside YamrajAppRoot route switch:
//      AppRoute.Tab(DockTabId.HOME)     -> MinimalHomeScreen(brand = brand)
//      AppRoute.Tab(DockTabId.LABS)     -> LockedEmptyLabsScreen(lockEnabled = brand.labsLockEnabled)
//      AppRoute.Tab(DockTabId.SETTINGS) -> SettingsHubScreen(
//          db = db,
//          brand = brand,
//          onUpdateBrand = ::updateBrand,
//          onOpenVault = { route = AppRoute.Vault },
//          onOpenLabsTools = { route = AppRoute.LabsTools },
//          onOpenDesignStudio = { route = AppRoute.DesignStudio }
//      )
//      AppRoute.Vault        -> VaultScreen(db = db, onCountChanged = { vaultCount = it })
//      AppRoute.LabsTools    -> LabsScreen(db = db)
//      AppRoute.DesignStudio -> SettingsScreen(db = db, onBack = { route = AppRoute.Tab(DockTabId.SETTINGS) })
//
// 5. Render the 3-tab dock at the bottom:
//      ThreeTabIosDock(
//          selectedTab = activeDockTab,
//          brand = brand,
//          onSelect = { tab -> route = AppRoute.Tab(tab) },
//          modifier = Modifier.align(Alignment.BottomCenter)
//      )

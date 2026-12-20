package com.nounish.launcher

import android.app.WallpaperManager
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.lifecycleScope
import com.nounish.launcher.coordinator.SwipeLeftTarget
import com.nounish.launcher.coordinator.resolveSwipeLeftTarget
import com.nounish.launcher.model.DEFAULT_PASSIVE_NOTES
import com.nounish.launcher.util.LauncherHaptic
import com.nounish.launcher.ui.DailyWallpaperBackground
import com.nounish.launcher.ui.DrawerScreen
import com.nounish.launcher.ui.GovernanceScreen
import com.nounish.launcher.ui.HomeScreen
import com.nounish.launcher.ui.home.HomeAction
import com.nounish.launcher.ui.home.HomeUiState
import com.nounish.launcher.ui.LilDigestScreen
import com.nounish.launcher.ui.LilGovernanceScreen
import com.nounish.launcher.ui.SettingsScreen
import com.nounish.launcher.ui.settings.SettingsAction
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.ui.theme.NounishLauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen {
    Home,
    Governance,
    LilGovernance,
    LilDigest,
    Drawer,
    Settings
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    // Track active screen (restored on process recreation)
    private val currentScreenState = mutableStateOf(Screen.Home)

    private val exportSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            try {
                contentResolver.openOutputStream(it)?.use { stream ->
                    val json = viewModel.exportSettingsJson()
                    stream.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, "Settings exported successfully", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Failed to export settings", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            lifecycleScope.launch {
                try {
                    val json = contentResolver.openInputStream(it)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                    if (json != null && viewModel.importSettingsJson(json)) {
                        Toast.makeText(this@MainActivity, "Settings restored successfully", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@MainActivity, "Failed to parse settings backup file", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Error importing settings", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val wallpaperManager = WallpaperManager.getInstance(this@MainActivity)
                    try {
                        val cropIntent = wallpaperManager.getCropAndSetWallpaperIntent(it)
                        startActivity(cropIntent)
                    } catch (_: Exception) {
                        contentResolver.openInputStream(it)?.use { stream ->
                            wallpaperManager.setStream(stream)
                        }
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@MainActivity, "Wallpaper updated", Toast.LENGTH_SHORT).show()
                        }
                    }
                    if (viewModel.settings.value.enableDailyWallpaper) {
                        viewModel.setEnableDailyWallpaper(false)
                    }
                    if (!viewModel.settings.value.showWallpaper) {
                        viewModel.setShowWallpaper(true)
                    }
                } catch (_: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Failed to set wallpaper", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun openSystemWallpaperPicker() {
        try {
            val intent = Intent(Intent.ACTION_SET_WALLPAPER)
            startActivity(Intent.createChooser(intent, "Set Wallpaper"))
            if (viewModel.settings.value.enableDailyWallpaper) {
                viewModel.setEnableDailyWallpaper(false)
            }
            if (!viewModel.settings.value.showWallpaper) {
                viewModel.setShowWallpaper(true)
            }
        } catch (_: Exception) {
            try {
                pickWallpaperLauncher.launch("image/*")
            } catch (_: Exception) {
                Toast.makeText(this, "No wallpaper app found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openGalleryWallpaperPicker() {
        try {
            pickWallpaperLauncher.launch("image/*")
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open gallery", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        window.setFormat(PixelFormat.TRANSLUCENT)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Process-death recovery
        if (savedInstanceState != null) {
            val screenName = savedInstanceState.getString("KEY_CURRENT_SCREEN")
            if (screenName != null) {
                try {
                    currentScreenState.value = Screen.valueOf(screenName)
                } catch (_: Exception) {}
            }
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            val allApps by viewModel.allApps.collectAsState()
            val pinnedApps by viewModel.pinnedApps.collectAsState()
            val recentApps by viewModel.recentApps.collectAsState()
            val filteredApps by viewModel.filteredApps.collectAsState()
            val searchQuery by viewModel.searchQuery.collectAsState()
            val usdRateState by viewModel.usdRateState.collectAsState()
            val homeCryptoList by viewModel.homeCryptoList.collectAsState()
            val homeIdxList by viewModel.homeIdxList.collectAsState()
            val homeIdxCategories by viewModel.homeIdxCategories.collectAsState()
            val homeNounsList by viewModel.homeNounsList.collectAsState()
            val homeNounsCandidatesList by viewModel.homeNounsCandidatesList.collectAsState()
            val governanceProposalsList by viewModel.governanceProposalsList.collectAsState()
            val governanceCandidatesList by viewModel.governanceCandidatesList.collectAsState()
            val lilGovernanceProposalsList by viewModel.lilGovernanceProposalsList.collectAsState()
            val lilDigestEventsList by viewModel.lilDigestEventsList.collectAsState()
            val isLoadingOlderProposals by viewModel.isLoadingOlderProposals.collectAsState()
            val isLoadingOlderCandidates by viewModel.isLoadingOlderCandidates.collectAsState()
            val isLoadingOlderLilProposals by viewModel.isLoadingOlderLilProposals.collectAsState()
            val isLoadingOlderLilDigest by viewModel.isLoadingOlderLilDigest.collectAsState()
            val hasMoreProposals by viewModel.hasMoreProposals.collectAsState()
            val hasMoreCandidates by viewModel.hasMoreCandidates.collectAsState()
            val hasMoreLilProposals by viewModel.hasMoreLilProposals.collectAsState()
            val hasMoreLilDigest by viewModel.hasMoreLilDigest.collectAsState()
            val homeNounsAuction by viewModel.homeNounsAuction.collectAsState()
            val isRefreshingData by viewModel.isRefreshingData.collectAsState()
            val dailyWallpaperState by viewModel.dailyWallpaperState.collectAsState()

            var currentScreen by remember { currentScreenState }

            // Sync daily WebP wallpaper when enabled or offset changes
            LaunchedEffect(settings.enableDailyWallpaper, settings.dailyWallpaperOffset) {
                if (settings.enableDailyWallpaper) {
                    viewModel.syncDailyWallpaper()
                }
            }

            // Wallpaper window flag synchronization
            LaunchedEffect(settings.showWallpaper) {
                if (settings.showWallpaper) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    window.setFormat(PixelFormat.TRANSLUCENT)
                    window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
                }
            }

            // Full-screen gesture navigation mode (hide system navigation bars)
            LaunchedEffect(settings.fullScreenGestureMode) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                if (settings.fullScreenGestureMode) {
                    insetsController.hide(WindowInsetsCompat.Type.navigationBars())
                    insetsController.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    insetsController.show(WindowInsetsCompat.Type.navigationBars())
                }
            }

            // Manage feed refresh lifecycle uniformly across Home, Governance, Digest, and Drawer
            LaunchedEffect(currentScreen, settings.cryptoPriceEnabled, settings.showHomeCrypto, settings.showHomeIdx, settings.showHomeNouns, settings.showNounsAuction, settings.enableGovernanceScreen, settings.enableLilGovernanceScreen, settings.enableLilDigestScreen, settings.useWebSocketOnHome, settings.swipeDownAction, settings.swipeDownToRefresh) {
                viewModel.syncRefreshForScreen(currentScreen)
            }

            val activeDailyWallpaperFile = if (settings.enableDailyWallpaper) dailyWallpaperState.file else null
            val hasVisibleWallpaper = settings.showWallpaper || activeDailyWallpaperFile != null
            var isHomeWidgetsHidden by remember { mutableStateOf(false) }
            val haptic = LocalHapticFeedback.current

            LaunchedEffect(settings.doubleTapHideWidgets) {
                if (!settings.doubleTapHideWidgets) {
                    isHomeWidgetsHidden = false
                }
            }

            NounishLauncherTheme(
                isLightTheme = settings.isLightTheme,
                useMonospace = settings.useMonospace,
                fontSize = settings.fontSize,
                showWallpaper = hasVisibleWallpaper,
                wallpaperDimLevel = settings.wallpaperDimLevel,
                accentColor = settings.accentColor
            ) {
                val surfaceColor by animateColorAsState(
                    targetValue = if (currentScreen == Screen.Home && isHomeWidgetsHidden && hasVisibleWallpaper) {
                        Color.Transparent
                    } else {
                        LauncherTheme.colors.background
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "SurfaceBackgroundColor"
                )
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activeDailyWallpaperFile != null) {
                        DailyWallpaperBackground(
                            file = activeDailyWallpaperFile,
                            scaleMode = settings.dailyWallpaperScaleMode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = surfaceColor
                    ) {
                        val horizontalPages = remember(
                            settings.enableLilDigestScreen,
                            settings.enableGovernanceScreen,
                            settings.enableLilGovernanceScreen
                        ) {
                            buildList {
                                if (settings.enableLilDigestScreen) add(Screen.LilDigest)
                                add(Screen.Home)
                                if (settings.enableGovernanceScreen) add(Screen.Governance)
                                if (settings.enableLilGovernanceScreen) add(Screen.LilGovernance)
                            }
                        }
                        var lastSpaceScreen by remember {
                            mutableStateOf(
                                if (currentScreen in horizontalPages) currentScreen else Screen.Home
                            )
                        }
                        val pagerState = rememberPagerState(
                            initialPage = horizontalPages.indexOf(
                                if (lastSpaceScreen in horizontalPages) lastSpaceScreen else Screen.Home
                            ).coerceAtLeast(0),
                            pageCount = { horizontalPages.size }
                        )

                        // Keep pager anchored on last active space whenever horizontal pages toggle in Settings
                        LaunchedEffect(horizontalPages) {
                            val targetSpace = if (lastSpaceScreen in horizontalPages) lastSpaceScreen else Screen.Home
                            lastSpaceScreen = targetSpace
                            val targetIdx = horizontalPages.indexOf(targetSpace).coerceAtLeast(0)
                            if (pagerState.currentPage != targetIdx) {
                                pagerState.scrollToPage(targetIdx)
                            }
                            if (currentScreen !in listOf(Screen.Drawer, Screen.Settings) && currentScreen != targetSpace) {
                                currentScreen = targetSpace
                            }
                        }

                        // Pager swipe -> update currentScreen & feed lifecycle
                        LaunchedEffect(pagerState, horizontalPages) {
                            snapshotFlow { pagerState.settledPage }
                                .distinctUntilChanged()
                                .collect { settledIdx ->
                                    val settledScreen = horizontalPages.getOrNull(settledIdx) ?: Screen.Home
                                    lastSpaceScreen = settledScreen
                                    if (currentScreen !in listOf(Screen.Drawer, Screen.Settings)) {
                                        currentScreen = settledScreen
                                    }
                                }
                        }

                        // Programmatic navigation (Back, nav dots, Home button) -> animate pager to target space
                        LaunchedEffect(currentScreen) {
                            if (currentScreen !in listOf(Screen.Drawer, Screen.Settings)) {
                                val targetSpace = if (currentScreen in horizontalPages) currentScreen else Screen.Home
                                lastSpaceScreen = targetSpace
                                val targetIdx = horizontalPages.indexOf(targetSpace).coerceAtLeast(0)
                                if (pagerState.currentPage != targetIdx) {
                                    pagerState.animateScrollToPage(targetIdx)
                                }
                            }
                        }

                        // Back button handling
                        BackHandler(enabled = currentScreen != Screen.Home) {
                            when (currentScreen) {
                                Screen.Drawer -> {
                                    if (searchQuery.isNotEmpty()) {
                                        viewModel.onSearchQueryChanged("")
                                    } else {
                                        currentScreen = lastSpaceScreen
                                    }
                                }
                                Screen.Settings -> currentScreen = lastSpaceScreen
                                Screen.LilGovernance -> {
                                    currentScreen = if (Screen.Governance in horizontalPages) Screen.Governance else Screen.Home
                                }
                                Screen.Governance, Screen.LilDigest -> currentScreen = Screen.Home
                                Screen.Home -> Unit
                            }
                        }

                        val isOverlayOpen = currentScreen == Screen.Drawer || currentScreen == Screen.Settings

                        Box(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                userScrollEnabled = !isOverlayOpen,
                                key = { index -> horizontalPages[index].name },
                                modifier = Modifier.fillMaxSize()
                            ) { pageIndex ->
                                when (horizontalPages[pageIndex]) {
                                    Screen.Home -> {
                                        HomeScreen(
                                            state = HomeUiState(
                                                settings = settings,
                                                pinnedApps = pinnedApps,
                                                cryptoCoins = homeCryptoList,
                                                idxStocks = homeIdxList,
                                                idxCategories = homeIdxCategories,
                                                nounsAuction = homeNounsAuction,
                                                nounsProposals = homeNounsList,
                                                nounsCandidates = homeNounsCandidatesList,
                                                hideWidgets = isHomeWidgetsHidden,
                                                isRefreshing = isRefreshingData,
                                                hasVisibleWallpaper = hasVisibleWallpaper
                                            ),
                                            onAction = { action ->
                                                when (action) {
                                                    is HomeAction.AppClick -> {
                                                        viewModel.recordRecentApp(action.app)
                                                        viewModel.appRepository.launchApp(action.app)
                                                    }
                                                    is HomeAction.AppInfoClick -> viewModel.appRepository.openAppInfo(action.app)
                                                    is HomeAction.UnpinApp -> viewModel.unpinApp(action.app)
                                                    is HomeAction.RenameApp -> viewModel.setAppCustomLabel(action.app, action.newLabel)
                                                    is HomeAction.ShortcutClick -> viewModel.appRepository.launchShortcut(action.shortcut)
                                                    HomeAction.NextNote -> viewModel.nextHomeScreenNote(DEFAULT_PASSIVE_NOTES.size)
                                                    HomeAction.OpenDrawer -> {
                                                        viewModel.onSearchQueryChanged("")
                                                        currentScreen = Screen.Drawer
                                                    }
                                                    HomeAction.OpenSettings -> currentScreen = Screen.Settings
                                                    HomeAction.SwipeLeft -> {
                                                        when (val target = resolveSwipeLeftTarget(settings)) {
                                                            SwipeLeftTarget.Governance -> currentScreen = Screen.Governance
                                                            SwipeLeftTarget.LilGovernance -> currentScreen = Screen.LilGovernance
                                                            is SwipeLeftTarget.LaunchApp -> viewModel.appRepository.launchPackage(target.packageOrKey)
                                                            SwipeLeftTarget.None -> Unit
                                                        }
                                                    }
                                                    HomeAction.SwipeRight -> {
                                                        if (settings.enableLilDigestScreen) {
                                                            currentScreen = Screen.LilDigest
                                                        } else {
                                                            settings.swipeRightPackage?.let { pkg ->
                                                                viewModel.appRepository.launchPackage(pkg)
                                                            }
                                                        }
                                                    }
                                                    HomeAction.DoubleTap -> {
                                                        if (settings.doubleTapHideWidgets) {
                                                            LauncherHaptic.performTick(haptic, settings.hapticFeedbackLevel)
                                                            isHomeWidgetsHidden = !isHomeWidgetsHidden
                                                        }
                                                    }
                                                    HomeAction.ManualRefresh -> viewModel.refreshMarketAndNounsData()
                                                }
                                            },
                                            onLoadShortcuts = { app ->
                                                viewModel.appRepository.loadShortcuts(app)
                                            }
                                        )
                                    }

                                    Screen.Governance -> {
                                        GovernanceScreen(
                                            proposals = governanceProposalsList,
                                            candidates = governanceCandidatesList,
                                            isRefreshing = isRefreshingData,
                                            isLoadingOlderProposals = isLoadingOlderProposals,
                                            isLoadingOlderCandidates = isLoadingOlderCandidates,
                                            hasMoreProposals = hasMoreProposals,
                                            hasMoreCandidates = hasMoreCandidates,
                                            enableLilGovernance = settings.enableLilGovernanceScreen,
                                            hapticFeedbackLevel = settings.hapticFeedbackLevel,
                                            onRefresh = { viewModel.refreshMarketAndNounsData() },
                                            onLoadOlderProposals = { viewModel.loadOlderProposals() },
                                            onLoadOlderCandidates = { viewModel.loadOlderCandidates() },
                                            onNavigateToLilGovernance = {
                                                if (settings.enableLilGovernanceScreen) {
                                                    currentScreen = Screen.LilGovernance
                                                }
                                            },
                                            onBack = { currentScreen = Screen.Home },
                                            onOpenSettings = { currentScreen = Screen.Settings },
                                            onDoubleTap = {}
                                        )
                                    }

                                    Screen.LilGovernance -> {
                                        LilGovernanceScreen(
                                            proposals = lilGovernanceProposalsList,
                                            isRefreshing = isRefreshingData,
                                            isLoadingOlderProposals = isLoadingOlderLilProposals,
                                            hasMoreProposals = hasMoreLilProposals,
                                            enableNounsGovernance = settings.enableGovernanceScreen,
                                            hapticFeedbackLevel = settings.hapticFeedbackLevel,
                                            onRefresh = { viewModel.refreshMarketAndNounsData() },
                                            onLoadOlderProposals = { viewModel.loadOlderLilProposals() },
                                            onBack = {
                                                currentScreen = if (settings.enableGovernanceScreen) {
                                                    Screen.Governance
                                                } else {
                                                    Screen.Home
                                                }
                                            },
                                            onBackHome = { currentScreen = Screen.Home },
                                            onNavigateToNounsGovernance = {
                                                if (settings.enableGovernanceScreen) {
                                                    currentScreen = Screen.Governance
                                                }
                                            },
                                            onOpenSettings = { currentScreen = Screen.Settings },
                                            onDoubleTap = {}
                                        )
                                    }

                                    Screen.LilDigest -> {
                                        LilDigestScreen(
                                            events = lilDigestEventsList,
                                            isRefreshing = isRefreshingData,
                                            isLoadingOlder = isLoadingOlderLilDigest,
                                            hasMore = hasMoreLilDigest,
                                            hapticFeedbackLevel = settings.hapticFeedbackLevel,
                                            onRefresh = { viewModel.refreshMarketAndNounsData() },
                                            onLoadOlder = { viewModel.loadOlderLilDigest() },
                                            onBack = { currentScreen = Screen.Home },
                                            onOpenSettings = { currentScreen = Screen.Settings },
                                            onDoubleTap = {}
                                        )
                                    }

                                    Screen.Drawer, Screen.Settings -> Unit
                                }
                            }

                            AnimatedVisibility(
                                visible = currentScreen == Screen.Drawer,
                                enter = slideInVertically(
                                    initialOffsetY = { it / 5 },
                                    animationSpec = tween(durationMillis = 190)
                                ) + fadeIn(animationSpec = tween(durationMillis = 150)),
                                exit = slideOutVertically(
                                    targetOffsetY = { it / 5 },
                                    animationSpec = tween(durationMillis = 150)
                                ) + fadeOut(animationSpec = tween(durationMillis = 130)),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(LauncherTheme.colors.background)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {}
                                        )
                                ) {
                                    DrawerScreen(
                                        apps = filteredApps,
                                        searchQuery = searchQuery,
                                        recentApps = recentApps,
                                        pinnedPackages = settings.pinnedApps,
                                        hiddenPackages = settings.hiddenApps,
                                        usdRateState = usdRateState,
                                        cryptoPriceEnabled = settings.cryptoPriceEnabled && settings.showDrawerUsdRate,
                                        autoLaunchSingleMatch = settings.autoLaunchSingleMatch,
                                        alphabetIndexOnRight = settings.alphabetIndexOnRight,
                                        enableIndexAnimation = settings.enableIndexAnimation,
                                        showAppIcons = settings.showAppIcons,
                                        monochromeIcons = settings.monochromeIcons,
                                        fontSize = settings.fontSize,
                                        searchBarAtBottom = settings.searchBarAtBottom,
                                        autoFocusSearch = settings.autoFocusSearch,
                                        hapticFeedbackLevel = settings.hapticFeedbackLevel,
                                        onSearchQueryChange = { query ->
                                            viewModel.onSearchQueryChanged(query)
                                        },
                                        onAppClick = { app ->
                                            viewModel.recordRecentApp(app)
                                            viewModel.appRepository.launchApp(app)
                                            viewModel.onSearchQueryChanged("")
                                            currentScreen = Screen.Home
                                        },
                                        onTogglePinApp = { app ->
                                            val isPinned = settings.pinnedApps.any { app.matchesStoredId(it) }
                                            if (isPinned) {
                                                viewModel.unpinApp(app)
                                            } else {
                                                if (!viewModel.pinApp(app)) {
                                                    Toast.makeText(this@MainActivity, "Maximum 8 pinned apps reached. Unpin an app first.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        onToggleHideApp = { app ->
                                            viewModel.toggleHideApp(app)
                                        },
                                        onRenameApp = { app, newLabel ->
                                            viewModel.setAppCustomLabel(app, newLabel)
                                        },
                                        onAppInfoClick = { app ->
                                            viewModel.appRepository.openAppInfo(app)
                                        },
                                        onUninstallClick = { app ->
                                            viewModel.appRepository.uninstallApp(app)
                                        },
                                        onRefreshUsdRate = {
                                            viewModel.refreshUsdRate()
                                        },
                                        onCloseDrawer = {
                                            viewModel.onSearchQueryChanged("")
                                            currentScreen = lastSpaceScreen
                                        },
                                        onLoadShortcuts = { app ->
                                            viewModel.appRepository.loadShortcuts(app)
                                        },
                                        onShortcutClick = { shortcut ->
                                            viewModel.appRepository.launchShortcut(shortcut)
                                        }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = currentScreen == Screen.Settings,
                                enter = fadeIn(animationSpec = tween(durationMillis = 150)),
                                exit = fadeOut(animationSpec = tween(durationMillis = 120)),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(LauncherTheme.colors.background)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {}
                                        )
                                ) {
                                    SettingsScreen(
                                        settings = settings,
                                        allApps = allApps,
                                        dailyWallpaperStatus = if (dailyWallpaperState.totalCount > 0) {
                                            "Active: #${dailyWallpaperState.activeIndex + 1}/${dailyWallpaperState.totalCount} (${dailyWallpaperState.activeEntry?.id ?: ""}) · Tap to switch"
                                        } else {
                                            "Tap to fetch & switch wallpaper"
                                        },
                                        onAction = { action ->
                                            when (action) {
                                                SettingsAction.ChangeWallpaperSystem -> openSystemWallpaperPicker()
                                                SettingsAction.ChangeWallpaperGallery -> openGalleryWallpaperPicker()
                                                SettingsAction.ExportSettings -> exportSettingsLauncher.launch("nounish_launcher_backup.json")
                                                SettingsAction.ImportSettings -> importSettingsLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                                SettingsAction.CloseSettings -> currentScreen = lastSpaceScreen
                                                else -> viewModel.handleSettingsAction(action)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("KEY_CURRENT_SCREEN", currentScreenState.value.name)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while launcher is running: return home
        currentScreenState.value = Screen.Home
        viewModel.onSearchQueryChanged("")
    }

    override fun onResume() {
        super.onResume()
        // App list is kept in memory and refreshed strictly via LauncherApps.Callback.
        val settings = viewModel.settings.value
        if (settings.enableDailyWallpaper) {
            viewModel.syncDailyWallpaper()
        }
        viewModel.syncRefreshForScreen(currentScreenState.value)
    }

    override fun onPause() {
        super.onPause()
        // Immediately terminate WebSocket/polling and flush feed cache when paused or asleep
        viewModel.onAppPaused()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && viewModel.settings.value.fullScreenGestureMode) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.hide(WindowInsetsCompat.Type.navigationBars())
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

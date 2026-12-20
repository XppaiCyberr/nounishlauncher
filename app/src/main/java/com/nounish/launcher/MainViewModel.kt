package com.nounish.launcher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.nounish.launcher.coordinator.DailyWallpaperCoordinator
import com.nounish.launcher.coordinator.GovernanceCoordinator
import com.nounish.launcher.coordinator.MarketFeedCoordinator
import com.nounish.launcher.coordinator.RefreshMode
import com.nounish.launcher.coordinator.resolveRefreshMode
import com.nounish.launcher.data.AppRepository
import com.nounish.launcher.data.DailyWallpaperRepository
import com.nounish.launcher.data.DailyWallpaperState
import com.nounish.launcher.data.FeedCacheStore
import com.nounish.launcher.data.IdxItemUi
import com.nounish.launcher.data.IdxRepository
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.data.LilDigestEventUi
import com.nounish.launcher.data.LilNounsRepository
import com.nounish.launcher.data.NounsAuctionUi
import com.nounish.launcher.data.NounsCandidateUi
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.data.NounsRepository
import com.nounish.launcher.data.PriceUiState
import com.nounish.launcher.data.SettingsStore
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.ui.settings.SettingsAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoinTickerUi(
    val symbol: String,
    val price: String,
    val changeText: String,
    val changePercent: Double,
    val highPrice: String = "",
    val lowPrice: String = "",
    val isStale: Boolean = false,
    val ageMarker: String = "",
    val sparkline: String = ""
)

data class IdxCategoryUi(
    val categoryId: String,
    val label: String,
    val items: List<IdxItemUi>
)

class MainViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val feedCacheStore = FeedCacheStore(application, viewModelScope)
    val appRepository = AppRepository(application, viewModelScope)

    val settings: StateFlow<LauncherSettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherSettings()
    )

    private val governanceCoordinator = GovernanceCoordinator(
        scope = viewModelScope,
        settingsFlow = settings,
        cacheStore = feedCacheStore
    )

    private val marketCoordinator = MarketFeedCoordinator(
        application = application,
        scope = viewModelScope,
        settingsFlow = settings,
        cacheStore = feedCacheStore,
        onRefreshGovernance = { governanceCoordinator.fetchAllActive() }
    )

    private val wallpaperCoordinator = DailyWallpaperCoordinator(
        scope = viewModelScope,
        settingsFlow = settings,
        settingsStore = settingsStore,
        repository = DailyWallpaperRepository(application)
    )

    val idxRepository: IdxRepository get() = marketCoordinator.idxRepository
    val nounsRepository: NounsRepository get() = governanceCoordinator.nounsRepository
    val lilNounsRepository: LilNounsRepository get() = governanceCoordinator.lilNounsRepository
    val dailyWallpaperRepository: DailyWallpaperRepository get() = wallpaperCoordinator.repository

    // Only re-sort apps when installed apps or custom labels actually change
    val allApps: StateFlow<List<AppItem>> = combine(
        appRepository.apps,
        settings.map { it.customAppLabels }.distinctUntilChanged()
    ) { apps, customLabels ->
        apps.map { app ->
            val custom = customLabels[app.key]
                ?: if (!app.isWorkProfile) customLabels[app.packageName] else null
            if (custom != null) app.copy(customLabel = custom) else app
        }.sortedWith(AppItem.COMPARATOR)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Process-death safe search query state
    val searchQuery: StateFlow<String> = savedStateHandle.getStateFlow("search_query", "")

    private data class PinnedPrefsSlice(
        val pinnedApps: List<String>,
        val pinnedAppLabels: Map<String, String>,
        val customAppLabels: Map<String, String>
    )

    val pinnedApps: StateFlow<List<AppItem>> = combine(
        allApps,
        settings.map { PinnedPrefsSlice(it.pinnedApps, it.pinnedAppLabels, it.customAppLabels) }.distinctUntilChanged()
    ) { apps, slice ->
        slice.pinnedApps.mapNotNull { pinnedId ->
            val fullApp = findMatchingApp(apps, pinnedId)
            if (fullApp != null) {
                fullApp
            } else if (apps.isEmpty()) {
                val basePkg = pinnedId.substringBefore("/").substringBefore("#")
                val label = slice.pinnedAppLabels[pinnedId] ?: slice.pinnedAppLabels[basePkg] ?: pinnedId
                val custom = slice.customAppLabels[pinnedId] ?: slice.customAppLabels[basePkg]
                AppItem(
                    label = label,
                    packageName = basePkg,
                    activityName = pinnedId.substringAfter("/").substringBefore("#").takeIf { it.isNotBlank() },
                    customLabel = custom,
                    isWorkProfile = pinnedId.contains("#work")
                )
            } else {
                null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private data class RecentPrefsSlice(
        val showRecentApps: Boolean,
        val recentApps: List<String>,
        val hiddenApps: Set<String>
    )

    val recentApps: StateFlow<List<AppItem>> = combine(
        allApps,
        settings.map { RecentPrefsSlice(it.showRecentApps, it.recentApps, it.hiddenApps) }.distinctUntilChanged()
    ) { apps, slice ->
        if (!slice.showRecentApps) {
            emptyList()
        } else {
            slice.recentApps.mapNotNull { key -> findMatchingApp(apps, key) }
                .filter { app -> !isAppHidden(app, slice.hiddenApps) }
                .take(5)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredApps: StateFlow<List<AppItem>> = combine(
        allApps,
        settings.map { it.hiddenApps }.distinctUntilChanged(),
        searchQuery
    ) { apps, hiddenApps, query ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            apps.filter { !isAppHidden(it, hiddenApps) }
        } else {
            apps.filter { app ->
                val matches = app.displayLabel.contains(trimmed, ignoreCase = true) ||
                    app.label.contains(trimmed, ignoreCase = true) ||
                    app.packageName.contains(trimmed, ignoreCase = true)
                if (isAppHidden(app, hiddenApps)) {
                    app.displayLabel.equals(trimmed, ignoreCase = true) ||
                        app.label.equals(trimmed, ignoreCase = true) ||
                        app.packageName.equals(trimmed, ignoreCase = true)
                } else {
                    matches
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Delegated coordinator StateFlows
    val priceState: StateFlow<PriceUiState> get() = marketCoordinator.priceState
    val usdRateState: StateFlow<PriceUiState> get() = marketCoordinator.usdRateState
    val homeCryptoList: StateFlow<List<CoinTickerUi>> get() = marketCoordinator.homeCryptoList
    val homeIdxList: StateFlow<List<IdxItemUi>> get() = marketCoordinator.homeIdxList
    val homeIdxCategories: StateFlow<List<IdxCategoryUi>> get() = marketCoordinator.homeIdxCategories

    val homeNounsList: StateFlow<List<NounsProposalUi>> get() = governanceCoordinator.homeNounsList
    val homeNounsCandidatesList: StateFlow<List<NounsCandidateUi>> get() = governanceCoordinator.homeNounsCandidatesList
    val homeNounsAuction: StateFlow<NounsAuctionUi?> get() = governanceCoordinator.homeNounsAuction
    val governanceProposalsList: StateFlow<List<NounsProposalUi>> get() = governanceCoordinator.governanceProposalsList
    val governanceCandidatesList: StateFlow<List<NounsCandidateUi>> get() = governanceCoordinator.governanceCandidatesList
    val lilGovernanceProposalsList: StateFlow<List<NounsProposalUi>> get() = governanceCoordinator.lilGovernanceProposalsList
    val lilDigestEventsList: StateFlow<List<LilDigestEventUi>> get() = governanceCoordinator.lilDigestEventsList

    val isLoadingOlderProposals: StateFlow<Boolean> get() = governanceCoordinator.isLoadingOlderProposals
    val isLoadingOlderCandidates: StateFlow<Boolean> get() = governanceCoordinator.isLoadingOlderCandidates
    val isLoadingOlderLilProposals: StateFlow<Boolean> get() = governanceCoordinator.isLoadingOlderLilProposals
    val isLoadingOlderLilDigest: StateFlow<Boolean> get() = governanceCoordinator.isLoadingOlderLilDigest
    val hasMoreProposals: StateFlow<Boolean> get() = governanceCoordinator.hasMoreProposals
    val hasMoreCandidates: StateFlow<Boolean> get() = governanceCoordinator.hasMoreCandidates
    val hasMoreLilProposals: StateFlow<Boolean> get() = governanceCoordinator.hasMoreLilProposals
    val hasMoreLilDigest: StateFlow<Boolean> get() = governanceCoordinator.hasMoreLilDigest

    val dailyWallpaperState: StateFlow<DailyWallpaperState> get() = wallpaperCoordinator.state

    private val _isRefreshingData = MutableStateFlow(false)
    val isRefreshingData: StateFlow<Boolean> = _isRefreshingData.asStateFlow()

    init {
        // Cache pinned app labels and prune uninstalled entries whenever installed apps change
        viewModelScope.launch(Dispatchers.IO) {
            allApps.collect { appsList ->
                if (appsList.isNotEmpty()) {
                    val pref = settings.value

                    if (!pref.hasInitializedPinned && pref.pinnedApps.isEmpty()) {
                        val defaults = findDefaultPinnedApps(appsList)
                        if (defaults.isNotEmpty()) {
                            settingsStore.reorderPinnedApps(defaults.map { it.key })
                            settingsStore.updatePinnedAppLabels(defaults.associate { it.key to it.label })
                        }
                        settingsStore.setHasInitializedPinned(true)
                    }

                    val currentPinned = pref.pinnedApps
                    val validPinned = currentPinned.filter { pinnedId -> findMatchingApp(appsList, pinnedId) != null }
                    if (validPinned.size != currentPinned.size) {
                        settingsStore.reorderPinnedApps(validPinned)
                    }

                    val newLabels = pref.pinnedAppLabels.toMutableMap()
                    var changed = false
                    appsList.forEach { app ->
                        if (validPinned.any { app.matchesStoredId(it) }) {
                            if (newLabels[app.key] != app.label) {
                                newLabels[app.key] = app.label
                                changed = true
                            }
                        }
                    }
                    if (changed) {
                        settingsStore.updatePinnedAppLabels(newLabels)
                    }
                }
            }
        }
    }

    private fun findDefaultPinnedApps(apps: List<AppItem>): List<AppItem> {
        if (apps.size <= 4) return apps
        val defaults = mutableListOf<AppItem>()
        apps.find { it.packageName.contains("dialer") || it.packageName.contains("phone") }?.let { defaults.add(it) }
        apps.find { it.packageName.contains("messaging") || it.packageName.contains("mms") || it.packageName.contains("sms") }
            ?.takeIf { it !in defaults }?.let { defaults.add(it) }
        apps.find { it.packageName.contains("chrome") || it.packageName.contains("browser") }
            ?.takeIf { it !in defaults }?.let { defaults.add(it) }
        apps.find { it.packageName.contains("camera") }
            ?.takeIf { it !in defaults }?.let { defaults.add(it) }

        for (app in apps) {
            if (defaults.size >= 4) break
            if (app !in defaults) defaults.add(app)
        }
        return defaults.take(4)
    }

    private fun findMatchingApp(apps: List<AppItem>, pinnedId: String): AppItem? =
        AppItem.findByStoredId(apps, pinnedId)

    private fun isAppHidden(app: AppItem, hiddenSet: Set<String>): Boolean =
        hiddenSet.any { app.matchesStoredId(it) }

    fun onSearchQueryChanged(newQuery: String) {
        savedStateHandle["search_query"] = newQuery
    }

    // Lifecycle-synchronized refresh control
    fun syncRefreshForScreen(screen: Screen) {
        when (resolveRefreshMode(screen, settings.value)) {
            RefreshMode.HOME_OR_GOVERNANCE -> marketCoordinator.startRefresh(isHomeActive = true)
            RefreshMode.DRAWER -> marketCoordinator.startRefresh(isHomeActive = false)
            RefreshMode.STOP -> marketCoordinator.stopAll()
        }
    }

    fun startPriceRefresh(isHomeActive: Boolean = false) = marketCoordinator.startRefresh(isHomeActive)
    fun stopAllPriceUpdates() = marketCoordinator.stopAll()

    fun onAppPaused() {
        marketCoordinator.stopAll()
        feedCacheStore.flushToDisk()
    }

    fun refreshUsdRate() {
        viewModelScope.launch(Dispatchers.IO) { marketCoordinator.fetchUsdRate() }
    }

    fun refreshIdxPrices() {
        viewModelScope.launch(Dispatchers.IO) { marketCoordinator.fetchIdxPrices() }
    }

    fun refreshNounsProposals() {
        governanceCoordinator.resetPagination()
        viewModelScope.launch(Dispatchers.IO) {
            coroutineScope {
                launch { governanceCoordinator.fetchNounsAuction() }
                launch { governanceCoordinator.fetchNounsProposals() }
                launch { governanceCoordinator.fetchNounsCandidates() }
            }
        }
    }

    fun loadOlderProposals() = governanceCoordinator.loadOlderProposals()
    fun loadOlderCandidates() = governanceCoordinator.loadOlderCandidates()
    fun refreshLilProposals() = governanceCoordinator.refreshLilProposals()
    fun loadOlderLilProposals() = governanceCoordinator.loadOlderLilProposals()
    fun refreshLilDigest() = governanceCoordinator.refreshLilDigest()
    fun loadOlderLilDigest() = governanceCoordinator.loadOlderLilDigest()

    fun refreshMarketAndNounsData() {
        if (_isRefreshingData.value) return
        governanceCoordinator.resetPagination()
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshingData.value = true
            val startTime = System.currentTimeMillis()
            try {
                coroutineScope {
                    val currentSettings = settings.value
                    if (currentSettings.cryptoPriceEnabled) {
                        launch { marketCoordinator.fetchUsdRate() }
                        launch { marketCoordinator.fetchCryptoPrices(forceSparklines = true) }
                    }
                    if (currentSettings.showHomeIdx) {
                        launch { marketCoordinator.fetchIdxPrices() }
                    }
                    launch { governanceCoordinator.fetchAllActive() }
                }
                feedCacheStore.flushToDisk()
            } catch (_: Exception) {
            } finally {
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed < 1100L) delay(1100L - elapsed)
                _isRefreshingData.value = false
            }
        }
    }

    fun cycleNextCryptoCoin() {
        val currentSettings = settings.value
        val symbols = currentSettings.cryptoSymbols
        if (symbols.isEmpty()) return
        val nextIndex = (currentSettings.currentCryptoIndex + 1) % symbols.size
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.setCurrentCryptoIndex(nextIndex)
            marketCoordinator.updatePriceDisplayForIndex(symbols, nextIndex)
            marketCoordinator.fetchCryptoPrices(forceSparklines = false)
        }
    }

    // Daily wallpaper controls
    fun syncDailyWallpaper(forceManifestRefresh: Boolean = false) =
        wallpaperCoordinator.sync(forceManifestRefresh = forceManifestRefresh)
    fun cycleDailyWallpaper() = wallpaperCoordinator.cycle()
    fun randomizeDailyWallpaper() = wallpaperCoordinator.randomize()

    // App management
    fun pinApp(item: AppItem): Boolean {
        val alreadyPinned = settings.value.pinnedApps.any { item.matchesStoredId(it) }
        if (!alreadyPinned && settings.value.pinnedApps.size >= 8) return false
        viewModelScope.launch(Dispatchers.IO) { settingsStore.pinApp(item.key, item.label) }
        return true
    }

    fun unpinApp(item: AppItem) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.unpinApp(item.key)
            if (!item.isWorkProfile && settings.value.pinnedApps.contains(item.packageName)) {
                settingsStore.unpinApp(item.packageName)
            }
        }
    }

    fun unpinAppById(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.unpinApp(id)
        }
    }

    fun reorderPinnedApps(list: List<String>) {
        viewModelScope.launch(Dispatchers.IO) { settingsStore.reorderPinnedApps(list) }
    }

    fun toggleHideApp(item: AppItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentHidden = settings.value.hiddenApps
            val isHidden = isAppHidden(item, currentHidden)
            settingsStore.setAppHidden(item.key, !isHidden)
            // Clean up legacy bare-package entry when unhiding a personal app without ever poisoning sibling/Work profiles
            if (isHidden && !item.isWorkProfile && currentHidden.contains(item.packageName)) {
                settingsStore.setAppHidden(item.packageName, false)
            }
        }
    }

    fun unhideAppById(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.setAppHidden(id, false)
        }
    }

    fun setAppCustomLabel(item: AppItem, customLabel: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.setAppCustomLabel(item.key, customLabel)
            if (!item.isWorkProfile && settings.value.customAppLabels.containsKey(item.packageName)) {
                settingsStore.setAppCustomLabel(item.packageName, null)
            }
        }
    }

    fun exportSettingsJson(): String = settingsStore.exportSettingsJson(settings.value)
    suspend fun importSettingsJson(json: String): Boolean = settingsStore.importSettingsJson(json)

    // Preference mutations
    fun setSwipeLeft(keyOrPackage: String?) = launchIo { settingsStore.setSwipeLeftPackage(keyOrPackage) }
    fun setSwipeRight(keyOrPackage: String?) = launchIo { settingsStore.setSwipeRightPackage(keyOrPackage) }
    fun setDoubleTapHideWidgets(enabled: Boolean) = launchIo { settingsStore.setDoubleTapHideWidgets(enabled) }
    fun setShowClock(enabled: Boolean) = launchIo { settingsStore.setShowClock(enabled) }
    fun setClockTimeFormat(format: String) = launchIo { settingsStore.setClockTimeFormat(format) }
    fun setShowClockSeconds(show: Boolean) = launchIo { settingsStore.setShowClockSeconds(show) }
    fun setShowDate(enabled: Boolean) = launchIo { settingsStore.setShowDate(enabled) }
    fun setDateFormatPattern(pattern: String) = launchIo { settingsStore.setDateFormatPattern(pattern) }
    fun setShowHomeCrypto(enabled: Boolean) = launchIo { settingsStore.setShowHomeCrypto(enabled) }
    fun setAutoLaunchSingleMatch(enabled: Boolean) = launchIo { settingsStore.setAutoLaunchSingleMatch(enabled) }
    fun setUseWebSocketOnHome(enabled: Boolean) = launchIo { settingsStore.setUseWebSocketOnHome(enabled) }
    fun setLightTheme(enabled: Boolean) = launchIo { settingsStore.setLightTheme(enabled) }
    fun setUseMonospace(enabled: Boolean) = launchIo { settingsStore.setUseMonospace(enabled) }
    fun setFontSize(size: String) = launchIo { settingsStore.setFontSize(size) }
    fun setShowAppIcons(enabled: Boolean) = launchIo { settingsStore.setShowAppIcons(enabled) }
    fun setMonochromeIcons(enabled: Boolean) = launchIo { settingsStore.setMonochromeIcons(enabled) }
    fun setShowWallpaper(enabled: Boolean) = launchIo { settingsStore.setShowWallpaper(enabled) }
    fun setWallpaperDimLevel(level: Float) = launchIo { settingsStore.setWallpaperDimLevel(level) }
    fun setDailyWallpaperScaleMode(mode: String) = launchIo { settingsStore.setDailyWallpaperScaleMode(mode) }
    fun setAccentColor(color: String) = launchIo { settingsStore.setAccentColor(color) }
    fun setHapticFeedbackLevel(level: String) = launchIo { settingsStore.setHapticFeedbackLevel(level) }
    fun setShowRecentApps(enabled: Boolean) = launchIo { settingsStore.setShowRecentApps(enabled) }
    fun recordRecentApp(app: AppItem) = launchIo { settingsStore.recordRecentApp(app.key) }
    fun clearRecentApps() = launchIo { settingsStore.clearRecentApps() }
    fun setAlphabetIndexOnRight(onRight: Boolean) = launchIo { settingsStore.setAlphabetIndexOnRight(onRight) }
    fun setIndexAnimationEnabled(enabled: Boolean) = launchIo { settingsStore.setIndexAnimationEnabled(enabled) }
    fun setSearchBarAtBottom(atBottom: Boolean) = launchIo { settingsStore.setSearchBarAtBottom(atBottom) }
    fun setShowDrawerUsdRate(show: Boolean) = launchIo { settingsStore.setShowDrawerUsdRate(show) }
    fun setIdxAutoRotateInterval(seconds: Int) = launchIo { settingsStore.setIdxAutoRotateInterval(seconds) }
    fun setMarketCarouselAutoRotate(enabled: Boolean) = launchIo { settingsStore.setMarketCarouselAutoRotate(enabled) }
    fun setMarketCarouselInterval(seconds: Int) = launchIo { settingsStore.setMarketCarouselInterval(seconds) }
    fun setMarketCarouselTransition(transition: String) = launchIo { settingsStore.setMarketCarouselTransition(transition) }
    fun setSeparateMarketViews(separate: Boolean) = launchIo { settingsStore.setSeparateMarketViews(separate) }
    fun setSeparatedMarketLayout(layout: String) = launchIo { settingsStore.setSeparatedMarketLayout(layout) }
    fun setShowCornerText(show: Boolean) = launchIo { settingsStore.setShowCornerText(show) }
    fun setCornerText(text: String) = launchIo { settingsStore.setCornerText(text) }
    fun setMarketCurrencyFormat(format: String) = launchIo { settingsStore.setMarketCurrencyFormat(format) }
    fun setHomeScreenNotePosition(position: String) = launchIo { settingsStore.setHomeScreenNotePosition(position) }
    fun dismissHomeScreenNote() = launchIo { settingsStore.setHomeScreenNoteDismissed(true) }
    fun setNounsMaxDisplayCount(count: Int) = launchIo { settingsStore.setNounsMaxDisplayCount(count) }
    fun setShowNounsAuctionImage(show: Boolean) = launchIo { settingsStore.setShowNounsAuctionImage(show) }
    fun setTopRightCard(card: String) = launchIo { settingsStore.setTopRightCard(card) }
    fun setNounsAuctionPosition(position: String) = launchIo { settingsStore.setNounsAuctionPosition(position) }
    fun setFullScreenGestureMode(enable: Boolean) = launchIo { settingsStore.setFullScreenGestureMode(enable) }
    fun setAutoFocusSearch(enable: Boolean) = launchIo { settingsStore.setAutoFocusSearch(enable) }
    fun setCustomEthereumRpcUrl(url: String) = launchIo {
        settingsStore.setCustomEthereumRpcUrl(url)
        governanceCoordinator.fetchAllActive()
    }
    fun setDailyWallpaperManifestUrl(url: String) = launchIo {
        settingsStore.setDailyWallpaperManifestUrl(url)
        if (settings.value.enableDailyWallpaper) {
            wallpaperCoordinator.sync(forceManifestRefresh = true)
        }
    }

    fun setSwipeDownAction(action: String) = launchIo {
        settingsStore.setSwipeDownAction(action)
        if (action == "refresh") marketCoordinator.stopAll() else marketCoordinator.startRefresh(isHomeActive = true)
    }

    fun setSwipeDownToRefresh(enabled: Boolean) = launchIo {
        settingsStore.setSwipeDownToRefresh(enabled)
        if (enabled) marketCoordinator.stopAll() else marketCoordinator.startRefresh(isHomeActive = true)
    }

    fun setCryptoPriceEnabled(enabled: Boolean) = launchIo {
        settingsStore.setCryptoPriceEnabled(enabled)
        if (enabled) {
            marketCoordinator.startRefresh(isHomeActive = false)
        } else {
            marketCoordinator.clearPriceState()
        }
    }

    fun setCryptoSymbols(symbols: List<String>) = launchIo {
        settingsStore.setCryptoSymbols(symbols)
        marketCoordinator.fetchCryptoPrices(forceSparklines = false)
    }

    fun setCryptoQuoteCurrency(quote: String) = launchIo {
        settingsStore.setCryptoQuoteCurrency(quote)
        marketCoordinator.fetchCryptoPrices(forceSparklines = false)
    }

    fun setEnableDailyWallpaper(enabled: Boolean) = launchIo {
        settingsStore.setEnableDailyWallpaper(enabled)
        if (enabled) wallpaperCoordinator.sync(forceManifestRefresh = false)
    }

    fun setShowHomeIdx(show: Boolean) = launchIo {
        settingsStore.setShowHomeIdx(show)
        if (show) marketCoordinator.fetchIdxPrices()
    }

    fun setIdxDisplayMode(mode: String) = launchIo {
        settingsStore.setIdxDisplayMode(mode)
        marketCoordinator.fetchIdxPrices()
    }

    fun setIdxSymbols(symbols: List<String>) = launchIo {
        settingsStore.setIdxSymbols(symbols)
        marketCoordinator.fetchIdxPrices()
    }

    fun setShowHomeScreenNote(show: Boolean) = launchIo {
        settingsStore.setShowHomeScreenNote(show)
        if (show) settingsStore.setHomeScreenNoteDismissed(false)
    }

    fun nextHomeScreenNote(totalNotes: Int) {
        if (totalNotes <= 0) return
        launchIo {
            val nextIndex = (settings.value.homeScreenNoteIndex + 1) % totalNotes
            settingsStore.setHomeScreenNoteIndex(nextIndex)
        }
    }

    fun setShowHomeNouns(show: Boolean) = launchIo {
        settingsStore.setShowHomeNouns(show)
        if (show) {
            coroutineScope {
                launch { governanceCoordinator.fetchNounsProposals() }
                launch { governanceCoordinator.fetchNounsCandidates() }
            }
        }
    }

    fun setShowNounsAuction(show: Boolean) = launchIo {
        settingsStore.setShowNounsAuction(show)
        if (show) governanceCoordinator.fetchNounsAuction()
    }

    fun setNounsStatusFilter(filter: String) = launchIo {
        settingsStore.setNounsStatusFilter(filter)
        governanceCoordinator.fetchNounsProposals()
    }

    fun setNounsDisplayMode(mode: String) = launchIo {
        settingsStore.setNounsDisplayMode(mode)
        governanceCoordinator.fetchNounsAuction()
        if (mode != "candidates") governanceCoordinator.fetchNounsProposals()
        if (mode != "proposals") governanceCoordinator.fetchNounsCandidates()
    }

    fun setEnableGovernanceScreen(enable: Boolean) = launchIo {
        settingsStore.setEnableGovernanceScreen(enable)
        if (enable) governanceCoordinator.fetchAllActive()
    }

    fun setEnableLilGovernanceScreen(enable: Boolean) = launchIo {
        settingsStore.setEnableLilGovernanceScreen(enable)
        if (enable) governanceCoordinator.fetchLilProposals()
    }

    fun setEnableLilDigestScreen(enable: Boolean) = launchIo {
        settingsStore.setEnableLilDigestScreen(enable)
        if (enable) governanceCoordinator.fetchLilDigest()
    }

    fun setSwipeLeftGovernance(enable: Boolean) = launchIo {
        if (enable) {
            settingsStore.setEnableGovernanceScreen(true)
            governanceCoordinator.fetchAllActive()
        } else {
            settingsStore.setEnableGovernanceScreen(false)
            settingsStore.setEnableLilGovernanceScreen(false)
        }
    }

    fun handleSettingsAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.ToggleShowClock -> setShowClock(action.enabled)
            is SettingsAction.UpdateClockTimeFormat -> setClockTimeFormat(action.format)
            is SettingsAction.ToggleClockSeconds -> setShowClockSeconds(action.enabled)
            is SettingsAction.ToggleShowDate -> setShowDate(action.enabled)
            is SettingsAction.UpdateDateFormatPattern -> setDateFormatPattern(action.pattern)
            is SettingsAction.ToggleShowCornerText -> setShowCornerText(action.enabled)
            is SettingsAction.UpdateCornerText -> setCornerText(action.text)
            is SettingsAction.ToggleShowHomeScreenNote -> setShowHomeScreenNote(action.enabled)
            is SettingsAction.UpdateHomeScreenNotePosition -> setHomeScreenNotePosition(action.position)
            is SettingsAction.ToggleAutoLaunch -> setAutoLaunchSingleMatch(action.enabled)
            is SettingsAction.SelectSwipeLeftApp -> setSwipeLeft(action.packageOrKey)
            is SettingsAction.SelectSwipeRightApp -> setSwipeRight(action.packageOrKey)
            is SettingsAction.UpdateSwipeDownAction -> setSwipeDownAction(action.action)
            is SettingsAction.ToggleFullScreenGestureMode -> setFullScreenGestureMode(action.enabled)
            is SettingsAction.ToggleDoubleTapHideWidgets -> setDoubleTapHideWidgets(action.enabled)
            is SettingsAction.ToggleShowRecentApps -> setShowRecentApps(action.enabled)
            SettingsAction.ClearRecentApps -> clearRecentApps()
            is SettingsAction.ToggleIndexOnRight -> setAlphabetIndexOnRight(action.onRight)
            is SettingsAction.ToggleIndexAnimation -> setIndexAnimationEnabled(action.enabled)
            is SettingsAction.ToggleSearchBarAtBottom -> setSearchBarAtBottom(action.atBottom)
            is SettingsAction.ToggleAutoFocusSearch -> setAutoFocusSearch(action.enabled)
            is SettingsAction.ToggleSwipeLeftGovernance -> setSwipeLeftGovernance(action.enabled)
            is SettingsAction.ToggleCryptoEnabled -> setCryptoPriceEnabled(action.enabled)
            is SettingsAction.ToggleShowHomeCrypto -> setShowHomeCrypto(action.enabled)
            is SettingsAction.ToggleShowDrawerUsdRate -> setShowDrawerUsdRate(action.enabled)
            is SettingsAction.ToggleWebSocketOnHome -> setUseWebSocketOnHome(action.enabled)
            is SettingsAction.UpdateCryptoSymbols -> setCryptoSymbols(action.symbols)
            is SettingsAction.UpdateCryptoQuote -> setCryptoQuoteCurrency(action.quote)
            is SettingsAction.ToggleShowHomeIdx -> setShowHomeIdx(action.enabled)
            is SettingsAction.UpdateIdxDisplayMode -> setIdxDisplayMode(action.mode)
            is SettingsAction.UpdateIdxSymbols -> setIdxSymbols(action.symbols)
            is SettingsAction.UpdateIdxAutoRotateInterval -> setIdxAutoRotateInterval(action.seconds)
            is SettingsAction.ToggleShowHomeNouns -> setShowHomeNouns(action.enabled)
            is SettingsAction.ToggleShowNounsAuction -> setShowNounsAuction(action.enabled)
            is SettingsAction.ToggleEnableGovernanceScreen -> setEnableGovernanceScreen(action.enabled)
            is SettingsAction.ToggleEnableLilGovernanceScreen -> setEnableLilGovernanceScreen(action.enabled)
            is SettingsAction.ToggleEnableLilDigestScreen -> setEnableLilDigestScreen(action.enabled)
            is SettingsAction.ToggleShowNounsAuctionImage -> setShowNounsAuctionImage(action.enabled)
            is SettingsAction.UpdateNounsAuctionPosition -> setNounsAuctionPosition(action.position)
            is SettingsAction.UpdateNounsDisplayMode -> setNounsDisplayMode(action.mode)
            is SettingsAction.UpdateNounsMaxDisplayCount -> setNounsMaxDisplayCount(action.count)
            is SettingsAction.UpdateNounsStatusFilter -> setNounsStatusFilter(action.filter)
            is SettingsAction.UpdateCustomEthereumRpcUrl -> setCustomEthereumRpcUrl(action.url)
            is SettingsAction.ToggleMarketCarouselAutoRotate -> setMarketCarouselAutoRotate(action.enabled)
            is SettingsAction.UpdateMarketCarouselInterval -> setMarketCarouselInterval(action.seconds)
            is SettingsAction.UpdateMarketCarouselTransition -> setMarketCarouselTransition(action.transition)
            is SettingsAction.ToggleSeparateMarketViews -> setSeparateMarketViews(action.separate)
            is SettingsAction.UpdateSeparatedMarketLayout -> setSeparatedMarketLayout(action.layout)
            is SettingsAction.UpdateMarketCurrencyFormat -> setMarketCurrencyFormat(action.format)
            is SettingsAction.ToggleLightTheme -> setLightTheme(action.enabled)
            is SettingsAction.ToggleShowWallpaper -> setShowWallpaper(action.enabled)
            is SettingsAction.ToggleEnableDailyWallpaper -> setEnableDailyWallpaper(action.enabled)
            is SettingsAction.UpdateDailyWallpaperManifestUrl -> setDailyWallpaperManifestUrl(action.url)
            SettingsAction.CycleDailyWallpaper -> cycleDailyWallpaper()
            SettingsAction.RandomizeDailyWallpaper -> randomizeDailyWallpaper()
            is SettingsAction.UpdateDailyWallpaperScaleMode -> setDailyWallpaperScaleMode(action.mode)
            is SettingsAction.UpdateWallpaperDimLevel -> setWallpaperDimLevel(action.level)
            is SettingsAction.UpdateAccentColor -> setAccentColor(action.color)
            is SettingsAction.UpdateHapticFeedbackLevel -> setHapticFeedbackLevel(action.level)
            is SettingsAction.ToggleMonospace -> setUseMonospace(action.enabled)
            is SettingsAction.UpdateFontSize -> setFontSize(action.size)
            is SettingsAction.ToggleShowAppIcons -> setShowAppIcons(action.enabled)
            is SettingsAction.ToggleMonochromeIcons -> setMonochromeIcons(action.enabled)
            is SettingsAction.ReorderPinnedApps -> reorderPinnedApps(action.list)
            is SettingsAction.UnpinApp -> unpinAppById(action.id)
            is SettingsAction.UnhideApp -> unhideAppById(action.id)
            SettingsAction.ChangeWallpaperSystem,
            SettingsAction.ChangeWallpaperGallery,
            SettingsAction.ExportSettings,
            SettingsAction.ImportSettings,
            SettingsAction.CloseSettings -> Unit
        }
    }

    private fun launchIo(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { block() }
    }

    override fun onCleared() {
        super.onCleared()
        appRepository.close()
        marketCoordinator.stopAll()
        feedCacheStore.flushBlocking()
    }
}

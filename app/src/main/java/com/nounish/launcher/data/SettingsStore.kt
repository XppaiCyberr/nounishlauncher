package com.nounish.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "launcher_settings")

data class LauncherSettings(
    val pinnedApps: List<String> = emptyList(),
    val pinnedAppLabels: Map<String, String> = emptyMap(),
    val hiddenApps: Set<String> = emptySet(),
    val customAppLabels: Map<String, String> = emptyMap(),
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val clockTimeFormat: String = "system", // "system", "24h", "12h", "12h_no_am_pm"
    val showClockSeconds: Boolean = false,
    val dateFormatPattern: String = "EEEE, d MMMM",
    val showHomeCrypto: Boolean = true,
    val autoLaunchSingleMatch: Boolean = false,
    val swipeLeftPackage: String? = null,
    val swipeRightPackage: String? = null,
    val swipeDownAction: String = "refresh", // "refresh", "notifications", "drawer", "none"
    val swipeDownToRefresh: Boolean = true,
    val doubleTapHideWidgets: Boolean = true,
    val showRecentApps: Boolean = true,
    val recentApps: List<String> = emptyList(),
    val showWallpaper: Boolean = false,
    val enableDailyWallpaper: Boolean = false,
    val dailyWallpaperOffset: Int = 0,
    val dailyWallpaperScaleMode: String = "center_crop", // "center_crop", "fit_center", "fit_xy"
    val wallpaperDimLevel: Float = 0.80f,
    val accentColor: String = "monochrome", // "monochrome", "nounish_red", "warm_amber", "mint_green", "slate_blue", "lavender"
    val hapticFeedbackLevel: String = "standard", // "standard", "subtle", "firm", "off"
    val cryptoPriceEnabled: Boolean = true,
    val cryptoSymbols: List<String> = listOf("BTC", "ETH", "SOL"),
    val cryptoQuoteCurrency: String = "USDT",
    val useWebSocketOnHome: Boolean = false,
    val isLightTheme: Boolean = false,
    val useMonospace: Boolean = false,
    val fontSize: String = "medium", // "micro", "extra_small", "small", "compact", "medium", "large", "extra_large"
    val showAppIcons: Boolean = true,
    val monochromeIcons: Boolean = true,
    val hasInitializedPinned: Boolean = false,
    val showDrawerUsdRate: Boolean = true,
    val showHomeIdx: Boolean = true,
    val idxDisplayMode: String = "auto_rotate", // "auto_rotate", "watchlist", "indices", "gainers", "losers"
    val idxSymbols: List<String> = listOf("IHSG", "BBCA", "BBRI", "BMRI"),
    val idxAutoRotateIntervalSeconds: Int = 6,
    val marketCarouselAutoRotate: Boolean = true,
    val marketCarouselIntervalSeconds: Int = 7,
    val marketCarouselTransition: String = "slide", // "slide", "crossfade"
    val separateMarketViews: Boolean = true,
    val separatedMarketLayout: String = "stacked", // "stacked", "side_by_side"
    val currentCryptoIndex: Int = 0,
    val alphabetIndexOnRight: Boolean = false,
    val enableIndexAnimation: Boolean = true,
    val searchBarAtBottom: Boolean = false,
    val showCornerText: Boolean = true,
    val cornerText: String = "⌐◨-◨",
    val marketCurrencyFormat: String = "suffix", // "suffix", "prefix", "none"
    val showHomeScreenNote: Boolean = true,
    val homeScreenNoteDismissed: Boolean = false,
    val homeScreenNoteIndex: Int = 0,
    val showHomeNouns: Boolean = true,
    val showNounsAuction: Boolean = true,
    val nounsStatusFilter: String = "All",
    val nounsDisplayMode: String = "auto_rotate", // "auto_rotate", "proposals", "candidates"
    val nounsMaxDisplayCount: Int = 3,
    val showNounsAuctionImage: Boolean = true,
    val topRightCard: String = "auction",
    val nounsAuctionPosition: String = "top_right", // "top_right", "below_clock"
    val homeScreenNotePosition: String = "top_right", // "top_right", "bottom_right"
    val enableGovernanceScreen: Boolean = true,
    val enableLilGovernanceScreen: Boolean = true,
    val enableLilDigestScreen: Boolean = true,
    val fullScreenGestureMode: Boolean = false,
    val autoFocusSearch: Boolean = false,
    val customEthereumRpcUrl: String = "",
    val dailyWallpaperManifestUrl: String = ""
)

class SettingsStore(private val context: Context) {

    companion object {
        private val KEY_PINNED_APPS = stringPreferencesKey("pinned_apps")
        private val KEY_PINNED_APP_LABELS = stringPreferencesKey("pinned_app_labels")
        private val KEY_HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        private val KEY_CUSTOM_LABELS = stringPreferencesKey("custom_app_labels")
        private val KEY_SHOW_CLOCK = booleanPreferencesKey("show_clock")
        private val KEY_SHOW_DATE = booleanPreferencesKey("show_date")
        private val KEY_CLOCK_TIME_FORMAT = stringPreferencesKey("clock_time_format")
        private val KEY_SHOW_CLOCK_SECONDS = booleanPreferencesKey("show_clock_seconds")
        private val KEY_DATE_FORMAT_PATTERN = stringPreferencesKey("date_format_pattern")
        private val KEY_SHOW_HOME_CRYPTO = booleanPreferencesKey("show_home_crypto")
        private val KEY_AUTO_LAUNCH = booleanPreferencesKey("auto_launch_single_match")
        private val KEY_SWIPE_LEFT = stringPreferencesKey("swipe_left_package")
        private val KEY_SWIPE_RIGHT = stringPreferencesKey("swipe_right_package")
        private val KEY_SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        private val KEY_SWIPE_DOWN_TO_REFRESH = booleanPreferencesKey("swipe_down_to_refresh")
        private val KEY_DOUBLE_TAP_HIDE_WIDGETS = booleanPreferencesKey("double_tap_hide_widgets")
        private val KEY_CRYPTO_ENABLED = booleanPreferencesKey("crypto_price_enabled")
        private val KEY_CRYPTO_SYMBOLS = stringPreferencesKey("crypto_symbols")
        private val KEY_CRYPTO_QUOTE = stringPreferencesKey("crypto_quote_currency")
        private val KEY_USE_WEBSOCKET_ON_HOME = booleanPreferencesKey("use_websocket_on_home")
        private val KEY_LIGHT_THEME = booleanPreferencesKey("is_light_theme")
        private val KEY_SHOW_WALLPAPER = booleanPreferencesKey("show_wallpaper")
        private val KEY_ENABLE_DAILY_WALLPAPER = booleanPreferencesKey("enable_daily_wallpaper")
        private val KEY_DAILY_WALLPAPER_OFFSET = intPreferencesKey("daily_wallpaper_offset")
        private val KEY_DAILY_WALLPAPER_SCALE_MODE = stringPreferencesKey("daily_wallpaper_scale_mode")
        private val KEY_WALLPAPER_DIM_LEVEL = floatPreferencesKey("wallpaper_dim_level")
        private val KEY_ACCENT_COLOR = stringPreferencesKey("accent_color")
        private val KEY_HAPTIC_FEEDBACK_LEVEL = stringPreferencesKey("haptic_feedback_level")
        private val KEY_SHOW_RECENT_APPS = booleanPreferencesKey("show_recent_apps")
        private val KEY_RECENT_APPS = stringPreferencesKey("recent_apps")
        private val KEY_USE_MONOSPACE = booleanPreferencesKey("use_monospace")
        private val KEY_FONT_SIZE = stringPreferencesKey("font_size")
        private val KEY_SHOW_APP_ICONS = booleanPreferencesKey("show_app_icons")
        private val KEY_MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        private val KEY_INITIALIZED_PINNED = booleanPreferencesKey("has_initialized_pinned")
        private val KEY_SHOW_DRAWER_USD_RATE = booleanPreferencesKey("show_drawer_usd_rate")
        private val KEY_CRYPTO_INDEX = intPreferencesKey("current_crypto_index")
        private val KEY_INDEX_ON_RIGHT = booleanPreferencesKey("alphabet_index_on_right")
        private val KEY_ENABLE_INDEX_ANIMATION = booleanPreferencesKey("enable_index_animation")
        private val KEY_SEARCH_BAR_AT_BOTTOM = booleanPreferencesKey("search_bar_at_bottom")
        private val KEY_SHOW_HOME_IDX = booleanPreferencesKey("show_home_idx")
        private val KEY_IDX_DISPLAY_MODE = stringPreferencesKey("idx_display_mode")
        private val KEY_IDX_SYMBOLS = stringPreferencesKey("idx_symbols")
        private val KEY_IDX_AUTO_ROTATE_INTERVAL = intPreferencesKey("idx_auto_rotate_interval")
        private val KEY_MARKET_CAROUSEL_AUTO_ROTATE = booleanPreferencesKey("market_carousel_auto_rotate")
        private val KEY_MARKET_CAROUSEL_INTERVAL = intPreferencesKey("market_carousel_interval")
        private val KEY_MARKET_CAROUSEL_TRANSITION = stringPreferencesKey("market_carousel_transition")
        private val KEY_SEPARATE_MARKET_VIEWS = booleanPreferencesKey("separate_market_views")
        private val KEY_SEPARATED_MARKET_LAYOUT = stringPreferencesKey("separated_market_layout")
        private val KEY_SHOW_CORNER_TEXT = booleanPreferencesKey("show_corner_text")
        private val KEY_CORNER_TEXT = stringPreferencesKey("corner_text")
        private val KEY_MARKET_CURRENCY_FORMAT = stringPreferencesKey("market_currency_format")
        private val KEY_SHOW_HOME_NOTE = booleanPreferencesKey("show_home_note")
        private val KEY_HOME_NOTE_DISMISSED = booleanPreferencesKey("home_note_dismissed")
        private val KEY_HOME_NOTE_INDEX = intPreferencesKey("home_note_index")
        private val KEY_SHOW_HOME_NOUNS = booleanPreferencesKey("show_home_nouns")
        private val KEY_SHOW_NOUNS_AUCTION = booleanPreferencesKey("show_nouns_auction")
        private val KEY_NOUNS_STATUS_FILTER = stringPreferencesKey("nouns_status_filter")
        private val KEY_NOUNS_DISPLAY_MODE = stringPreferencesKey("nouns_display_mode")
        private val KEY_NOUNS_MAX_DISPLAY_COUNT = intPreferencesKey("nouns_max_display_count")
        private val KEY_SHOW_NOUNS_AUCTION_IMAGE = booleanPreferencesKey("show_nouns_auction_image")
        private val KEY_TOP_RIGHT_CARD = stringPreferencesKey("top_right_card")
        private val KEY_NOUNS_AUCTION_POSITION = stringPreferencesKey("nouns_auction_position")
        private val KEY_HOME_SCREEN_NOTE_POSITION = stringPreferencesKey("home_screen_note_position")
        private val KEY_ENABLE_GOVERNANCE_SCREEN = booleanPreferencesKey("enable_governance_screen")
        private val KEY_ENABLE_LIL_GOVERNANCE_SCREEN = booleanPreferencesKey("enable_lil_governance_screen")
        private val KEY_ENABLE_LIL_DIGEST_SCREEN = booleanPreferencesKey("enable_lil_digest_screen")
        private val KEY_FULL_SCREEN_GESTURE_MODE = booleanPreferencesKey("full_screen_gesture_mode")
        private val KEY_AUTO_FOCUS_SEARCH = booleanPreferencesKey("auto_focus_search")
        private val KEY_CUSTOM_ETHEREUM_RPC_URL = stringPreferencesKey("custom_ethereum_rpc_url")
        private val KEY_DAILY_WALLPAPER_MANIFEST_URL = stringPreferencesKey("daily_wallpaper_manifest_url")

        /**
         * Normalizes user-entered HTTP/HTTPS endpoint URLs; returns "" when empty or invalid.
         */
        fun normalizeHttpUrl(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return ""
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
            return try {
                val uri = java.net.URI(withScheme)
                if (uri.host.isNullOrBlank()) "" else withScheme
            } catch (_: Exception) {
                ""
            }
        }
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val pinnedRaw = prefs[KEY_PINNED_APPS] ?: ""
        val pinnedList = if (pinnedRaw.isBlank()) {
            emptyList()
        } else {
            pinnedRaw.split(",").filter { it.isNotBlank() }
        }

        val savedSwipeDownAction = prefs[KEY_SWIPE_DOWN_ACTION]
        val legacySwipeDownToRefresh = prefs[KEY_SWIPE_DOWN_TO_REFRESH]
        val swipeDownAction = when {
            savedSwipeDownAction != null -> savedSwipeDownAction
            legacySwipeDownToRefresh != null -> if (legacySwipeDownToRefresh) "refresh" else "notifications"
            else -> "refresh"
        }

        val symbolsRaw = prefs[KEY_CRYPTO_SYMBOLS] ?: "BTC,ETH,SOL"
        val symbolsList = symbolsRaw.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("BTC", "ETH", "SOL") }

        val idxSymbolsRaw = prefs[KEY_IDX_SYMBOLS] ?: "IHSG,BBCA,BBRI,BMRI"
        val idxSymbols = idxSymbolsRaw.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("IHSG", "BBCA", "BBRI", "BMRI") }

        val recentAppsRaw = prefs[KEY_RECENT_APPS] ?: ""
        val recentApps = recentAppsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }

        LauncherSettings(
            pinnedApps = pinnedList,
            pinnedAppLabels = parseLabelsMap(prefs[KEY_PINNED_APP_LABELS] ?: ""),
            hiddenApps = prefs[KEY_HIDDEN_APPS] ?: emptySet(),
            customAppLabels = parseLabelsMap(prefs[KEY_CUSTOM_LABELS] ?: ""),
            showClock = prefs[KEY_SHOW_CLOCK] ?: true,
            showDate = prefs[KEY_SHOW_DATE] ?: true,
            clockTimeFormat = prefs[KEY_CLOCK_TIME_FORMAT] ?: "system",
            showClockSeconds = prefs[KEY_SHOW_CLOCK_SECONDS] ?: false,
            dateFormatPattern = prefs[KEY_DATE_FORMAT_PATTERN] ?: "EEEE, d MMMM",
            showHomeCrypto = prefs[KEY_SHOW_HOME_CRYPTO] ?: true,
            autoLaunchSingleMatch = prefs[KEY_AUTO_LAUNCH] ?: false,
            swipeLeftPackage = prefs[KEY_SWIPE_LEFT]?.takeIf { it.isNotBlank() },
            swipeRightPackage = prefs[KEY_SWIPE_RIGHT]?.takeIf { it.isNotBlank() },
            swipeDownAction = swipeDownAction,
            swipeDownToRefresh = (swipeDownAction == "refresh"),
            doubleTapHideWidgets = prefs[KEY_DOUBLE_TAP_HIDE_WIDGETS] ?: true,
            showRecentApps = prefs[KEY_SHOW_RECENT_APPS] ?: true,
            recentApps = recentApps,
            showWallpaper = prefs[KEY_SHOW_WALLPAPER] ?: false,
            enableDailyWallpaper = prefs[KEY_ENABLE_DAILY_WALLPAPER] ?: false,
            dailyWallpaperOffset = prefs[KEY_DAILY_WALLPAPER_OFFSET] ?: 0,
            dailyWallpaperScaleMode = prefs[KEY_DAILY_WALLPAPER_SCALE_MODE] ?: "center_crop",
            wallpaperDimLevel = prefs[KEY_WALLPAPER_DIM_LEVEL] ?: 0.80f,
            accentColor = prefs[KEY_ACCENT_COLOR] ?: "monochrome",
            hapticFeedbackLevel = prefs[KEY_HAPTIC_FEEDBACK_LEVEL] ?: "standard",
            cryptoPriceEnabled = prefs[KEY_CRYPTO_ENABLED] ?: true,
            cryptoSymbols = symbolsList,
            cryptoQuoteCurrency = prefs[KEY_CRYPTO_QUOTE] ?: "USDT",
            useWebSocketOnHome = prefs[KEY_USE_WEBSOCKET_ON_HOME] ?: false,
            isLightTheme = prefs[KEY_LIGHT_THEME] ?: false,
            useMonospace = prefs[KEY_USE_MONOSPACE] ?: false,
            fontSize = prefs[KEY_FONT_SIZE] ?: "medium",
            showAppIcons = prefs[KEY_SHOW_APP_ICONS] ?: true,
            monochromeIcons = prefs[KEY_MONOCHROME_ICONS] ?: true,
            hasInitializedPinned = prefs[KEY_INITIALIZED_PINNED] ?: false,
            showDrawerUsdRate = prefs[KEY_SHOW_DRAWER_USD_RATE] ?: true,
            showHomeIdx = prefs[KEY_SHOW_HOME_IDX] ?: true,
            idxDisplayMode = prefs[KEY_IDX_DISPLAY_MODE] ?: "auto_rotate",
            idxSymbols = idxSymbols,
            idxAutoRotateIntervalSeconds = prefs[KEY_IDX_AUTO_ROTATE_INTERVAL] ?: 6,
            marketCarouselAutoRotate = prefs[KEY_MARKET_CAROUSEL_AUTO_ROTATE] ?: true,
            marketCarouselIntervalSeconds = prefs[KEY_MARKET_CAROUSEL_INTERVAL] ?: 7,
            marketCarouselTransition = prefs[KEY_MARKET_CAROUSEL_TRANSITION] ?: "slide",
            separateMarketViews = prefs[KEY_SEPARATE_MARKET_VIEWS] ?: true,
            separatedMarketLayout = prefs[KEY_SEPARATED_MARKET_LAYOUT] ?: "stacked",
            currentCryptoIndex = prefs[KEY_CRYPTO_INDEX] ?: 0,
            alphabetIndexOnRight = prefs[KEY_INDEX_ON_RIGHT] ?: false,
            enableIndexAnimation = prefs[KEY_ENABLE_INDEX_ANIMATION] ?: true,
            searchBarAtBottom = prefs[KEY_SEARCH_BAR_AT_BOTTOM] ?: false,
            showCornerText = prefs[KEY_SHOW_CORNER_TEXT] ?: true,
            cornerText = prefs[KEY_CORNER_TEXT] ?: "⌐◨-◨",
            marketCurrencyFormat = prefs[KEY_MARKET_CURRENCY_FORMAT] ?: "suffix",
            showHomeScreenNote = prefs[KEY_SHOW_HOME_NOTE] ?: true,
            homeScreenNoteDismissed = prefs[KEY_HOME_NOTE_DISMISSED] ?: false,
            homeScreenNoteIndex = prefs[KEY_HOME_NOTE_INDEX] ?: 0,
            showHomeNouns = prefs[KEY_SHOW_HOME_NOUNS] ?: true,
            showNounsAuction = prefs[KEY_SHOW_NOUNS_AUCTION] ?: true,
            nounsStatusFilter = prefs[KEY_NOUNS_STATUS_FILTER] ?: "All",
            nounsDisplayMode = prefs[KEY_NOUNS_DISPLAY_MODE] ?: "auto_rotate",
            nounsMaxDisplayCount = prefs[KEY_NOUNS_MAX_DISPLAY_COUNT] ?: 3,
            showNounsAuctionImage = prefs[KEY_SHOW_NOUNS_AUCTION_IMAGE] ?: true,
            topRightCard = prefs[KEY_TOP_RIGHT_CARD] ?: "auction",
            nounsAuctionPosition = prefs[KEY_NOUNS_AUCTION_POSITION] ?: "top_right",
            homeScreenNotePosition = prefs[KEY_HOME_SCREEN_NOTE_POSITION] ?: "top_right",
            enableGovernanceScreen = prefs[KEY_ENABLE_GOVERNANCE_SCREEN] ?: true,
            enableLilGovernanceScreen = prefs[KEY_ENABLE_LIL_GOVERNANCE_SCREEN] ?: true,
            enableLilDigestScreen = prefs[KEY_ENABLE_LIL_DIGEST_SCREEN] ?: true,
            fullScreenGestureMode = prefs[KEY_FULL_SCREEN_GESTURE_MODE] ?: false,
            autoFocusSearch = prefs[KEY_AUTO_FOCUS_SEARCH] ?: false,
            customEthereumRpcUrl = prefs[KEY_CUSTOM_ETHEREUM_RPC_URL] ?: "",
            dailyWallpaperManifestUrl = prefs[KEY_DAILY_WALLPAPER_MANIFEST_URL] ?: ""
        )
    }

    suspend fun pinApp(packageName: String, label: String? = null) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PINNED_APPS] ?: "").split(",").filter { it.isNotBlank() }.toMutableList()
            if (!current.contains(packageName)) {
                current.add(packageName)
                prefs[KEY_PINNED_APPS] = current.joinToString(",")
            }
            if (!label.isNullOrBlank()) {
                val currentLabels = parseLabelsMap(prefs[KEY_PINNED_APP_LABELS] ?: "").toMutableMap()
                currentLabels[packageName] = label.trim()
                prefs[KEY_PINNED_APP_LABELS] = JSONObject(currentLabels as Map<*, *>).toString()
            }
        }
    }

    suspend fun unpinApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PINNED_APPS] ?: "").split(",").filter { it.isNotBlank() }.toMutableList()
            if (current.remove(packageName)) {
                prefs[KEY_PINNED_APPS] = current.joinToString(",")
            }
            val currentLabels = parseLabelsMap(prefs[KEY_PINNED_APP_LABELS] ?: "").toMutableMap()
            if (currentLabels.remove(packageName) != null) {
                prefs[KEY_PINNED_APP_LABELS] = JSONObject(currentLabels as Map<*, *>).toString()
            }
        }
    }

    suspend fun updatePinnedAppLabels(labels: Map<String, String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PINNED_APP_LABELS] = JSONObject(labels as Map<*, *>).toString()
        }
    }

    suspend fun reorderPinnedApps(newOrder: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PINNED_APPS] = newOrder.joinToString(",")
        }
    }

    suspend fun setAppHidden(packageName: String, hidden: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_HIDDEN_APPS] ?: emptySet()).toMutableSet()
            if (hidden) current.add(packageName) else current.remove(packageName)
            prefs[KEY_HIDDEN_APPS] = current
        }
    }

    suspend fun setAppCustomLabel(packageName: String, customLabel: String?) {
        context.dataStore.edit { prefs ->
            val current = parseLabelsMap(prefs[KEY_CUSTOM_LABELS] ?: "").toMutableMap()
            if (customLabel.isNullOrBlank()) {
                current.remove(packageName)
            } else {
                current[packageName] = customLabel.trim()
            }
            prefs[KEY_CUSTOM_LABELS] = JSONObject(current as Map<*, *>).toString()
        }
    }

    suspend fun setShowClock(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_CLOCK] = show } }
    suspend fun setShowDate(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_DATE] = show } }
    suspend fun setClockTimeFormat(format: String) { context.dataStore.edit { it[KEY_CLOCK_TIME_FORMAT] = format } }
    suspend fun setShowClockSeconds(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_CLOCK_SECONDS] = show } }
    suspend fun setDateFormatPattern(pattern: String) { context.dataStore.edit { it[KEY_DATE_FORMAT_PATTERN] = pattern } }
    suspend fun setShowHomeCrypto(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_HOME_CRYPTO] = show } }
    suspend fun setAutoLaunchSingleMatch(enabled: Boolean) { context.dataStore.edit { it[KEY_AUTO_LAUNCH] = enabled } }
    suspend fun setSwipeLeftPackage(packageName: String?) { context.dataStore.edit { it[KEY_SWIPE_LEFT] = packageName ?: "" } }
    suspend fun setSwipeRightPackage(packageName: String?) { context.dataStore.edit { it[KEY_SWIPE_RIGHT] = packageName ?: "" } }

    suspend fun setSwipeDownAction(action: String) {
        context.dataStore.edit {
            it[KEY_SWIPE_DOWN_ACTION] = action
            it[KEY_SWIPE_DOWN_TO_REFRESH] = (action == "refresh")
        }
    }

    suspend fun setSwipeDownToRefresh(enabled: Boolean) {
        context.dataStore.edit {
            it[KEY_SWIPE_DOWN_TO_REFRESH] = enabled
            it[KEY_SWIPE_DOWN_ACTION] = if (enabled) "refresh" else "notifications"
        }
    }

    suspend fun setDoubleTapHideWidgets(enabled: Boolean) { context.dataStore.edit { it[KEY_DOUBLE_TAP_HIDE_WIDGETS] = enabled } }
    suspend fun setCryptoPriceEnabled(enabled: Boolean) { context.dataStore.edit { it[KEY_CRYPTO_ENABLED] = enabled } }
    suspend fun setCryptoSymbols(symbols: List<String>) { context.dataStore.edit { it[KEY_CRYPTO_SYMBOLS] = symbols.joinToString(",") } }
    suspend fun setCryptoQuoteCurrency(quote: String) { context.dataStore.edit { it[KEY_CRYPTO_QUOTE] = quote.trim().uppercase() } }
    suspend fun setUseWebSocketOnHome(enabled: Boolean) { context.dataStore.edit { it[KEY_USE_WEBSOCKET_ON_HOME] = enabled } }
    suspend fun setLightTheme(enabled: Boolean) { context.dataStore.edit { it[KEY_LIGHT_THEME] = enabled } }
    suspend fun setShowWallpaper(enabled: Boolean) { context.dataStore.edit { it[KEY_SHOW_WALLPAPER] = enabled } }
    suspend fun setEnableDailyWallpaper(enabled: Boolean) { context.dataStore.edit { it[KEY_ENABLE_DAILY_WALLPAPER] = enabled } }

    suspend fun incrementDailyWallpaperOffset(): Int {
        var nextOffset = 1
        context.dataStore.edit { prefs ->
            nextOffset = (prefs[KEY_DAILY_WALLPAPER_OFFSET] ?: 0) + 1
            prefs[KEY_DAILY_WALLPAPER_OFFSET] = nextOffset
        }
        return nextOffset
    }

    suspend fun setDailyWallpaperOffset(offset: Int) { context.dataStore.edit { it[KEY_DAILY_WALLPAPER_OFFSET] = offset } }

    suspend fun setDailyWallpaperScaleMode(mode: String) {
        val normalized = when (mode) {
            "fit_center", "fit_xy" -> mode
            else -> "center_crop"
        }
        context.dataStore.edit { it[KEY_DAILY_WALLPAPER_SCALE_MODE] = normalized }
    }

    suspend fun setWallpaperDimLevel(level: Float) { context.dataStore.edit { it[KEY_WALLPAPER_DIM_LEVEL] = level.coerceIn(0.2f, 0.98f) } }
    suspend fun setAccentColor(color: String) { context.dataStore.edit { it[KEY_ACCENT_COLOR] = color } }
    suspend fun setHapticFeedbackLevel(level: String) { context.dataStore.edit { it[KEY_HAPTIC_FEEDBACK_LEVEL] = level } }
    suspend fun setShowRecentApps(enabled: Boolean) { context.dataStore.edit { it[KEY_SHOW_RECENT_APPS] = enabled } }

    suspend fun recordRecentApp(appKeyOrPackage: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_APPS]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            val updated = (listOf(appKeyOrPackage) + current.filter { it != appKeyOrPackage }).take(8)
            prefs[KEY_RECENT_APPS] = updated.joinToString(",")
        }
    }

    suspend fun clearRecentApps() { context.dataStore.edit { it[KEY_RECENT_APPS] = "" } }
    suspend fun setUseMonospace(enabled: Boolean) { context.dataStore.edit { it[KEY_USE_MONOSPACE] = enabled } }
    suspend fun setFontSize(size: String) { context.dataStore.edit { it[KEY_FONT_SIZE] = size } }
    suspend fun setShowAppIcons(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_APP_ICONS] = show } }
    suspend fun setMonochromeIcons(mono: Boolean) { context.dataStore.edit { it[KEY_MONOCHROME_ICONS] = mono } }
    suspend fun setHasInitializedPinned(initialized: Boolean) { context.dataStore.edit { it[KEY_INITIALIZED_PINNED] = initialized } }
    suspend fun setShowDrawerUsdRate(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_DRAWER_USD_RATE] = show } }
    suspend fun setShowHomeIdx(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_HOME_IDX] = show } }
    suspend fun setIdxDisplayMode(mode: String) { context.dataStore.edit { it[KEY_IDX_DISPLAY_MODE] = mode } }
    suspend fun setIdxSymbols(symbols: List<String>) { context.dataStore.edit { it[KEY_IDX_SYMBOLS] = symbols.joinToString(",") } }
    suspend fun setIdxAutoRotateInterval(seconds: Int) { context.dataStore.edit { it[KEY_IDX_AUTO_ROTATE_INTERVAL] = seconds } }
    suspend fun setMarketCarouselAutoRotate(enabled: Boolean) { context.dataStore.edit { it[KEY_MARKET_CAROUSEL_AUTO_ROTATE] = enabled } }
    suspend fun setMarketCarouselInterval(seconds: Int) { context.dataStore.edit { it[KEY_MARKET_CAROUSEL_INTERVAL] = seconds } }
    suspend fun setMarketCarouselTransition(transition: String) { context.dataStore.edit { it[KEY_MARKET_CAROUSEL_TRANSITION] = transition } }
    suspend fun setSeparateMarketViews(separate: Boolean) { context.dataStore.edit { it[KEY_SEPARATE_MARKET_VIEWS] = separate } }
    suspend fun setSeparatedMarketLayout(layout: String) { context.dataStore.edit { it[KEY_SEPARATED_MARKET_LAYOUT] = layout } }
    suspend fun setAlphabetIndexOnRight(onRight: Boolean) { context.dataStore.edit { it[KEY_INDEX_ON_RIGHT] = onRight } }
    suspend fun setIndexAnimationEnabled(enabled: Boolean) { context.dataStore.edit { it[KEY_ENABLE_INDEX_ANIMATION] = enabled } }
    suspend fun setSearchBarAtBottom(atBottom: Boolean) { context.dataStore.edit { it[KEY_SEARCH_BAR_AT_BOTTOM] = atBottom } }
    suspend fun setShowCornerText(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_CORNER_TEXT] = show } }
    suspend fun setCornerText(text: String) { context.dataStore.edit { it[KEY_CORNER_TEXT] = text } }
    suspend fun setMarketCurrencyFormat(format: String) { context.dataStore.edit { it[KEY_MARKET_CURRENCY_FORMAT] = format } }

    suspend fun setShowHomeScreenNote(show: Boolean) {
        context.dataStore.edit {
            it[KEY_SHOW_HOME_NOTE] = show
            if (show) it[KEY_HOME_NOTE_DISMISSED] = false
        }
    }

    suspend fun setHomeScreenNoteDismissed(dismissed: Boolean) { context.dataStore.edit { it[KEY_HOME_NOTE_DISMISSED] = dismissed } }
    suspend fun setHomeScreenNoteIndex(index: Int) { context.dataStore.edit { it[KEY_HOME_NOTE_INDEX] = index } }
    suspend fun setHomeScreenNotePosition(position: String) { context.dataStore.edit { it[KEY_HOME_SCREEN_NOTE_POSITION] = position } }
    suspend fun setEnableGovernanceScreen(enable: Boolean) { context.dataStore.edit { it[KEY_ENABLE_GOVERNANCE_SCREEN] = enable } }
    suspend fun setEnableLilGovernanceScreen(enable: Boolean) { context.dataStore.edit { it[KEY_ENABLE_LIL_GOVERNANCE_SCREEN] = enable } }
    suspend fun setEnableLilDigestScreen(enable: Boolean) { context.dataStore.edit { it[KEY_ENABLE_LIL_DIGEST_SCREEN] = enable } }
    suspend fun setFullScreenGestureMode(enable: Boolean) { context.dataStore.edit { it[KEY_FULL_SCREEN_GESTURE_MODE] = enable } }
    suspend fun setAutoFocusSearch(enable: Boolean) { context.dataStore.edit { it[KEY_AUTO_FOCUS_SEARCH] = enable } }
    suspend fun setCustomEthereumRpcUrl(url: String) {
        context.dataStore.edit { it[KEY_CUSTOM_ETHEREUM_RPC_URL] = normalizeHttpUrl(url) }
    }
    suspend fun setDailyWallpaperManifestUrl(url: String) {
        context.dataStore.edit { it[KEY_DAILY_WALLPAPER_MANIFEST_URL] = normalizeHttpUrl(url) }
    }
    suspend fun setShowHomeNouns(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_HOME_NOUNS] = show } }
    suspend fun setShowNounsAuction(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_NOUNS_AUCTION] = show } }
    suspend fun setNounsStatusFilter(filter: String) { context.dataStore.edit { it[KEY_NOUNS_STATUS_FILTER] = filter } }
    suspend fun setNounsDisplayMode(mode: String) { context.dataStore.edit { it[KEY_NOUNS_DISPLAY_MODE] = mode } }
    suspend fun setNounsMaxDisplayCount(count: Int) { context.dataStore.edit { it[KEY_NOUNS_MAX_DISPLAY_COUNT] = count } }
    suspend fun setShowNounsAuctionImage(show: Boolean) { context.dataStore.edit { it[KEY_SHOW_NOUNS_AUCTION_IMAGE] = show } }
    suspend fun setTopRightCard(card: String) { context.dataStore.edit { it[KEY_TOP_RIGHT_CARD] = card } }
    suspend fun setNounsAuctionPosition(position: String) { context.dataStore.edit { it[KEY_NOUNS_AUCTION_POSITION] = position } }
    suspend fun setCurrentCryptoIndex(index: Int) { context.dataStore.edit { it[KEY_CRYPTO_INDEX] = index } }

    fun exportSettingsJson(settings: LauncherSettings): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("timestamp", System.currentTimeMillis())

        root.put("pinnedApps", JSONArray(settings.pinnedApps))
        root.put("pinnedAppLabels", JSONObject(settings.pinnedAppLabels))
        root.put("hiddenApps", JSONArray(settings.hiddenApps))
        root.put("customAppLabels", JSONObject(settings.customAppLabels))

        root.put("showClock", settings.showClock)
        root.put("showDate", settings.showDate)
        root.put("clockTimeFormat", settings.clockTimeFormat)
        root.put("showClockSeconds", settings.showClockSeconds)
        root.put("dateFormatPattern", settings.dateFormatPattern)
        root.put("showHomeCrypto", settings.showHomeCrypto)
        root.put("autoLaunchSingleMatch", settings.autoLaunchSingleMatch)

        root.put("swipeLeftPackage", settings.swipeLeftPackage ?: "")
        root.put("swipeRightPackage", settings.swipeRightPackage ?: "")
        root.put("swipeDownAction", settings.swipeDownAction)
        root.put("swipeDownToRefresh", settings.swipeDownToRefresh)
        root.put("doubleTapHideWidgets", settings.doubleTapHideWidgets)

        root.put("cryptoPriceEnabled", settings.cryptoPriceEnabled)
        root.put("showDrawerUsdRate", settings.showDrawerUsdRate)
        root.put("showHomeIdx", settings.showHomeIdx)
        root.put("idxDisplayMode", settings.idxDisplayMode)
        root.put("idxSymbols", JSONArray(settings.idxSymbols))
        root.put("idxAutoRotateIntervalSeconds", settings.idxAutoRotateIntervalSeconds)
        root.put("marketCarouselAutoRotate", settings.marketCarouselAutoRotate)
        root.put("marketCarouselIntervalSeconds", settings.marketCarouselIntervalSeconds)
        root.put("marketCarouselTransition", settings.marketCarouselTransition)
        root.put("separateMarketViews", settings.separateMarketViews)
        root.put("separatedMarketLayout", settings.separatedMarketLayout)
        root.put("cryptoSymbols", JSONArray(settings.cryptoSymbols))
        root.put("cryptoQuoteCurrency", settings.cryptoQuoteCurrency)
        root.put("useWebSocketOnHome", settings.useWebSocketOnHome)

        root.put("isLightTheme", settings.isLightTheme)
        root.put("showWallpaper", settings.showWallpaper)
        root.put("enableDailyWallpaper", settings.enableDailyWallpaper)
        root.put("dailyWallpaperOffset", settings.dailyWallpaperOffset)
        root.put("dailyWallpaperScaleMode", settings.dailyWallpaperScaleMode)
        root.put("wallpaperDimLevel", settings.wallpaperDimLevel.toDouble())
        root.put("accentColor", settings.accentColor)
        root.put("hapticFeedbackLevel", settings.hapticFeedbackLevel)
        root.put("showRecentApps", settings.showRecentApps)
        root.put("recentApps", JSONArray(settings.recentApps))
        root.put("useMonospace", settings.useMonospace)
        root.put("fontSize", settings.fontSize)
        root.put("showAppIcons", settings.showAppIcons)
        root.put("monochromeIcons", settings.monochromeIcons)
        root.put("alphabetIndexOnRight", settings.alphabetIndexOnRight)
        root.put("enableIndexAnimation", settings.enableIndexAnimation)
        root.put("searchBarAtBottom", settings.searchBarAtBottom)
        root.put("showCornerText", settings.showCornerText)
        root.put("cornerText", settings.cornerText)
        root.put("marketCurrencyFormat", settings.marketCurrencyFormat)
        root.put("showHomeScreenNote", settings.showHomeScreenNote)
        root.put("homeScreenNoteDismissed", settings.homeScreenNoteDismissed)
        root.put("homeScreenNoteIndex", settings.homeScreenNoteIndex)
        root.put("showHomeNouns", settings.showHomeNouns)
        root.put("showNounsAuction", settings.showNounsAuction)
        root.put("nounsStatusFilter", settings.nounsStatusFilter)
        root.put("nounsDisplayMode", settings.nounsDisplayMode)
        root.put("nounsMaxDisplayCount", settings.nounsMaxDisplayCount)
        root.put("showNounsAuctionImage", settings.showNounsAuctionImage)
        root.put("topRightCard", settings.topRightCard)
        root.put("nounsAuctionPosition", settings.nounsAuctionPosition)
        root.put("homeScreenNotePosition", settings.homeScreenNotePosition)
        root.put("enableGovernanceScreen", settings.enableGovernanceScreen)
        root.put("enableLilGovernanceScreen", settings.enableLilGovernanceScreen)
        root.put("enableLilDigestScreen", settings.enableLilDigestScreen)
        root.put("fullScreenGestureMode", settings.fullScreenGestureMode)
        root.put("autoFocusSearch", settings.autoFocusSearch)
        root.put("customEthereumRpcUrl", settings.customEthereumRpcUrl)
        root.put("dailyWallpaperManifestUrl", settings.dailyWallpaperManifestUrl)

        return root.toString(2)
    }

    suspend fun importSettingsJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)

            context.dataStore.edit { prefs ->
                if (root.has("pinnedApps")) {
                    val arr = root.getJSONArray("pinnedApps")
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) list.add(arr.getString(i))
                    prefs[KEY_PINNED_APPS] = list.joinToString(",")
                }

                if (root.has("pinnedAppLabels")) {
                    prefs[KEY_PINNED_APP_LABELS] = root.getJSONObject("pinnedAppLabels").toString()
                }

                if (root.has("hiddenApps")) {
                    val arr = root.getJSONArray("hiddenApps")
                    val set = mutableSetOf<String>()
                    for (i in 0 until arr.length()) set.add(arr.getString(i))
                    prefs[KEY_HIDDEN_APPS] = set
                }

                if (root.has("customAppLabels")) {
                    prefs[KEY_CUSTOM_LABELS] = root.getJSONObject("customAppLabels").toString()
                }

                if (root.has("showClock")) prefs[KEY_SHOW_CLOCK] = root.getBoolean("showClock")
                if (root.has("showDate")) prefs[KEY_SHOW_DATE] = root.getBoolean("showDate")
                if (root.has("clockTimeFormat")) prefs[KEY_CLOCK_TIME_FORMAT] = root.getString("clockTimeFormat")
                if (root.has("showClockSeconds")) prefs[KEY_SHOW_CLOCK_SECONDS] = root.getBoolean("showClockSeconds")
                if (root.has("dateFormatPattern")) prefs[KEY_DATE_FORMAT_PATTERN] = root.getString("dateFormatPattern")
                if (root.has("showHomeCrypto")) prefs[KEY_SHOW_HOME_CRYPTO] = root.getBoolean("showHomeCrypto")
                if (root.has("autoLaunchSingleMatch")) prefs[KEY_AUTO_LAUNCH] = root.getBoolean("autoLaunchSingleMatch")

                if (root.has("swipeLeftPackage")) prefs[KEY_SWIPE_LEFT] = root.getString("swipeLeftPackage")
                if (root.has("swipeRightPackage")) prefs[KEY_SWIPE_RIGHT] = root.getString("swipeRightPackage")
                if (root.has("swipeDownAction")) {
                    val action = root.getString("swipeDownAction")
                    prefs[KEY_SWIPE_DOWN_ACTION] = action
                    prefs[KEY_SWIPE_DOWN_TO_REFRESH] = (action == "refresh")
                } else if (root.has("swipeDownToRefresh")) {
                    val isRefresh = root.getBoolean("swipeDownToRefresh")
                    prefs[KEY_SWIPE_DOWN_TO_REFRESH] = isRefresh
                    prefs[KEY_SWIPE_DOWN_ACTION] = if (isRefresh) "refresh" else "notifications"
                }
                if (root.has("doubleTapHideWidgets")) prefs[KEY_DOUBLE_TAP_HIDE_WIDGETS] = root.getBoolean("doubleTapHideWidgets")

                if (root.has("cryptoPriceEnabled")) prefs[KEY_CRYPTO_ENABLED] = root.getBoolean("cryptoPriceEnabled")
                if (root.has("showDrawerUsdRate")) prefs[KEY_SHOW_DRAWER_USD_RATE] = root.getBoolean("showDrawerUsdRate")
                if (root.has("showHomeIdx")) prefs[KEY_SHOW_HOME_IDX] = root.getBoolean("showHomeIdx")
                if (root.has("idxDisplayMode")) prefs[KEY_IDX_DISPLAY_MODE] = root.getString("idxDisplayMode")
                if (root.has("idxSymbols")) {
                    val arr = root.getJSONArray("idxSymbols")
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) list.add(arr.getString(i))
                    prefs[KEY_IDX_SYMBOLS] = list.joinToString(",")
                }
                if (root.has("idxAutoRotateIntervalSeconds")) prefs[KEY_IDX_AUTO_ROTATE_INTERVAL] = root.getInt("idxAutoRotateIntervalSeconds")
                if (root.has("marketCarouselAutoRotate")) prefs[KEY_MARKET_CAROUSEL_AUTO_ROTATE] = root.getBoolean("marketCarouselAutoRotate")
                if (root.has("marketCarouselIntervalSeconds")) prefs[KEY_MARKET_CAROUSEL_INTERVAL] = root.getInt("marketCarouselIntervalSeconds")
                if (root.has("marketCarouselTransition")) prefs[KEY_MARKET_CAROUSEL_TRANSITION] = root.getString("marketCarouselTransition")
                if (root.has("separateMarketViews")) prefs[KEY_SEPARATE_MARKET_VIEWS] = root.getBoolean("separateMarketViews")
                if (root.has("separatedMarketLayout")) prefs[KEY_SEPARATED_MARKET_LAYOUT] = root.getString("separatedMarketLayout")
                if (root.has("cryptoSymbols")) {
                    val arr = root.getJSONArray("cryptoSymbols")
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) list.add(arr.getString(i))
                    prefs[KEY_CRYPTO_SYMBOLS] = list.joinToString(",")
                }
                if (root.has("cryptoQuoteCurrency")) prefs[KEY_CRYPTO_QUOTE] = root.getString("cryptoQuoteCurrency")
                if (root.has("useWebSocketOnHome")) prefs[KEY_USE_WEBSOCKET_ON_HOME] = root.getBoolean("useWebSocketOnHome")

                if (root.has("isLightTheme")) prefs[KEY_LIGHT_THEME] = root.getBoolean("isLightTheme")
                if (root.has("showWallpaper")) prefs[KEY_SHOW_WALLPAPER] = root.getBoolean("showWallpaper")
                if (root.has("enableDailyWallpaper")) prefs[KEY_ENABLE_DAILY_WALLPAPER] = root.getBoolean("enableDailyWallpaper")
                if (root.has("dailyWallpaperOffset")) prefs[KEY_DAILY_WALLPAPER_OFFSET] = root.getInt("dailyWallpaperOffset")
                if (root.has("dailyWallpaperScaleMode")) prefs[KEY_DAILY_WALLPAPER_SCALE_MODE] = root.getString("dailyWallpaperScaleMode")
                if (root.has("wallpaperDimLevel")) prefs[KEY_WALLPAPER_DIM_LEVEL] = root.getDouble("wallpaperDimLevel").toFloat()
                if (root.has("accentColor")) prefs[KEY_ACCENT_COLOR] = root.getString("accentColor")
                if (root.has("hapticFeedbackLevel")) prefs[KEY_HAPTIC_FEEDBACK_LEVEL] = root.getString("hapticFeedbackLevel")
                if (root.has("showRecentApps")) prefs[KEY_SHOW_RECENT_APPS] = root.getBoolean("showRecentApps")
                if (root.has("recentApps")) {
                    val arr = root.getJSONArray("recentApps")
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) list.add(arr.getString(i))
                    prefs[KEY_RECENT_APPS] = list.joinToString(",")
                }
                if (root.has("useMonospace")) prefs[KEY_USE_MONOSPACE] = root.getBoolean("useMonospace")
                if (root.has("fontSize")) prefs[KEY_FONT_SIZE] = root.getString("fontSize")
                if (root.has("showAppIcons")) prefs[KEY_SHOW_APP_ICONS] = root.getBoolean("showAppIcons")
                if (root.has("monochromeIcons")) prefs[KEY_MONOCHROME_ICONS] = root.getBoolean("monochromeIcons")
                if (root.has("alphabetIndexOnRight")) prefs[KEY_INDEX_ON_RIGHT] = root.getBoolean("alphabetIndexOnRight")
                if (root.has("enableIndexAnimation")) prefs[KEY_ENABLE_INDEX_ANIMATION] = root.getBoolean("enableIndexAnimation")
                if (root.has("searchBarAtBottom")) prefs[KEY_SEARCH_BAR_AT_BOTTOM] = root.getBoolean("searchBarAtBottom")
                if (root.has("showCornerText")) prefs[KEY_SHOW_CORNER_TEXT] = root.getBoolean("showCornerText")
                if (root.has("cornerText")) prefs[KEY_CORNER_TEXT] = root.getString("cornerText")
                if (root.has("marketCurrencyFormat")) prefs[KEY_MARKET_CURRENCY_FORMAT] = root.getString("marketCurrencyFormat")
                if (root.has("showHomeScreenNote")) prefs[KEY_SHOW_HOME_NOTE] = root.getBoolean("showHomeScreenNote")
                if (root.has("homeScreenNoteDismissed")) prefs[KEY_HOME_NOTE_DISMISSED] = root.getBoolean("homeScreenNoteDismissed")
                if (root.has("homeScreenNoteIndex")) prefs[KEY_HOME_NOTE_INDEX] = root.getInt("homeScreenNoteIndex")
                if (root.has("showHomeNouns")) prefs[KEY_SHOW_HOME_NOUNS] = root.getBoolean("showHomeNouns")
                if (root.has("showNounsAuction")) prefs[KEY_SHOW_NOUNS_AUCTION] = root.getBoolean("showNounsAuction")
                if (root.has("nounsStatusFilter")) prefs[KEY_NOUNS_STATUS_FILTER] = root.getString("nounsStatusFilter")
                if (root.has("nounsDisplayMode")) prefs[KEY_NOUNS_DISPLAY_MODE] = root.getString("nounsDisplayMode")
                if (root.has("nounsMaxDisplayCount")) prefs[KEY_NOUNS_MAX_DISPLAY_COUNT] = root.getInt("nounsMaxDisplayCount")
                if (root.has("showNounsAuctionImage")) prefs[KEY_SHOW_NOUNS_AUCTION_IMAGE] = root.getBoolean("showNounsAuctionImage")
                if (root.has("topRightCard")) prefs[KEY_TOP_RIGHT_CARD] = root.getString("topRightCard")
                if (root.has("nounsAuctionPosition")) prefs[KEY_NOUNS_AUCTION_POSITION] = root.getString("nounsAuctionPosition")
                if (root.has("homeScreenNotePosition")) prefs[KEY_HOME_SCREEN_NOTE_POSITION] = root.getString("homeScreenNotePosition")
                if (root.has("enableGovernanceScreen")) prefs[KEY_ENABLE_GOVERNANCE_SCREEN] = root.getBoolean("enableGovernanceScreen")
                if (root.has("enableLilGovernanceScreen")) prefs[KEY_ENABLE_LIL_GOVERNANCE_SCREEN] = root.getBoolean("enableLilGovernanceScreen")
                if (root.has("enableLilDigestScreen")) prefs[KEY_ENABLE_LIL_DIGEST_SCREEN] = root.getBoolean("enableLilDigestScreen")
                if (root.has("fullScreenGestureMode")) prefs[KEY_FULL_SCREEN_GESTURE_MODE] = root.getBoolean("fullScreenGestureMode")
                if (root.has("autoFocusSearch")) prefs[KEY_AUTO_FOCUS_SEARCH] = root.getBoolean("autoFocusSearch")
                if (root.has("customEthereumRpcUrl")) {
                    prefs[KEY_CUSTOM_ETHEREUM_RPC_URL] = normalizeHttpUrl(root.optString("customEthereumRpcUrl", ""))
                }
                if (root.has("dailyWallpaperManifestUrl")) {
                    prefs[KEY_DAILY_WALLPAPER_MANIFEST_URL] = normalizeHttpUrl(root.optString("dailyWallpaperManifestUrl", ""))
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun parseLabelsMap(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.getString(k)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }
}

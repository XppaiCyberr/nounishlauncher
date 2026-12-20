package com.nounish.launcher.ui.settings

import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.ui.SettingsCategory

data class SettingsSearchEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val category: SettingsCategory,
    val isBooleanToggle: ((LauncherSettings) -> Boolean)? = null,
    val onToggle: ((Boolean) -> SettingsAction)? = null
)

val ALL_SETTINGS_SEARCH_ENTRIES: List<SettingsSearchEntry> = listOf(
    // General
    SettingsSearchEntry(
        key = "default_launcher",
        title = "Set as default launcher",
        subtitle = "Set Nounish Launcher as your home app",
        keywords = "home default app launcher",
        category = SettingsCategory.GENERAL
    ),
    SettingsSearchEntry(
        key = "show_clock",
        title = "Show clock",
        subtitle = "Display clock on the home screen",
        keywords = "time clock header",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.showClock },
        onToggle = { SettingsAction.ToggleShowClock(it) }
    ),
    SettingsSearchEntry(
        key = "clock_format",
        title = "Clock format",
        subtitle = "12-hour, 24-hour, or system default",
        keywords = "am pm 24h 12h time format",
        category = SettingsCategory.GENERAL
    ),
    SettingsSearchEntry(
        key = "show_seconds",
        title = "Show seconds",
        subtitle = "Include :ss in home clock",
        keywords = "seconds time clock",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.showClockSeconds },
        onToggle = { SettingsAction.ToggleClockSeconds(it) }
    ),
    SettingsSearchEntry(
        key = "show_date",
        title = "Show date",
        subtitle = "Display date below the clock",
        keywords = "calendar day month year",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.showDate },
        onToggle = { SettingsAction.ToggleShowDate(it) }
    ),
    SettingsSearchEntry(
        key = "date_format",
        title = "Date format",
        subtitle = "Preset or custom SimpleDateFormat pattern",
        keywords = "iso date format pattern",
        category = SettingsCategory.GENERAL
    ),
    SettingsSearchEntry(
        key = "corner_text",
        title = "Corner text",
        subtitle = "Show noggles or custom text on bottom right",
        keywords = "noggles bottom right text emoji",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.showCornerText },
        onToggle = { SettingsAction.ToggleShowCornerText(it) }
    ),
    SettingsSearchEntry(
        key = "passive_note",
        title = "Passive learning note",
        subtitle = "Show rotating Nounish philosophy notes on Home",
        keywords = "notes card quote passive top right bottom right",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.showHomeScreenNote },
        onToggle = { SettingsAction.ToggleShowHomeScreenNote(it) }
    ),
    SettingsSearchEntry(
        key = "swipe_down",
        title = "Swipe down action",
        subtitle = "Refresh data, notification shade, or app drawer",
        keywords = "gesture pull refresh notification drawer",
        category = SettingsCategory.GENERAL
    ),
    SettingsSearchEntry(
        key = "swipe_left",
        title = "Swipe left",
        subtitle = "Nouns Governance or custom app shortcut",
        keywords = "gesture swipe left governance app",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.enableGovernanceScreen || it.enableLilGovernanceScreen },
        onToggle = { SettingsAction.ToggleSwipeLeftGovernance(it) }
    ),
    SettingsSearchEntry(
        key = "swipe_right",
        title = "Swipe right",
        subtitle = "Lil Nouns Digest or custom app shortcut",
        keywords = "gesture swipe right digest app",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.enableLilDigestScreen },
        onToggle = { SettingsAction.ToggleEnableLilDigestScreen(it) }
    ),
    SettingsSearchEntry(
        key = "double_tap",
        title = "Double tap to hide / show widgets",
        subtitle = "Toggle Home screen widgets with double tap",
        keywords = "zen wallpaper double tap hide",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.doubleTapHideWidgets },
        onToggle = { SettingsAction.ToggleDoubleTapHideWidgets(it) }
    ),
    SettingsSearchEntry(
        key = "system_nav",
        title = "System navigation (Gestures / Buttons)",
        subtitle = "Full-screen gestures and Xiaomi/HyperOS guide",
        keywords = "xiaomi miui hyperos pixel buttons bar",
        category = SettingsCategory.GENERAL
    ),
    SettingsSearchEntry(
        key = "fullscreen_gesture",
        title = "Full screen gesture mode",
        subtitle = "Hide system navigation bar edge-to-edge",
        keywords = "immersive navbar hide bars",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.fullScreenGestureMode },
        onToggle = { SettingsAction.ToggleFullScreenGestureMode(it) }
    ),
    SettingsSearchEntry(
        key = "recent_apps",
        title = "Show recent apps",
        subtitle = "Recent app strip at top of the app drawer",
        keywords = "drawer history recent",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.showRecentApps },
        onToggle = { SettingsAction.ToggleShowRecentApps(it) }
    ),
    SettingsSearchEntry(
        key = "auto_focus_search",
        title = "Auto-open keyboard in drawer",
        subtitle = "Automatically focus search bar when opening drawer",
        keywords = "keyboard ime focus search drawer",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.autoFocusSearch },
        onToggle = { SettingsAction.ToggleAutoFocusSearch(it) }
    ),
    SettingsSearchEntry(
        key = "auto_launch",
        title = "Auto-launch on single match",
        subtitle = "Open app automatically when search leaves 1 result",
        keywords = "drawer instant open search",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.autoLaunchSingleMatch },
        onToggle = { SettingsAction.ToggleAutoLaunch(it) }
    ),
    SettingsSearchEntry(
        key = "search_bar_bottom",
        title = "Search bar at bottom",
        subtitle = "Move drawer search bar for one-handed reach",
        keywords = "drawer thumb bottom top search",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.searchBarAtBottom },
        onToggle = { SettingsAction.ToggleSearchBarAtBottom(it) }
    ),
    SettingsSearchEntry(
        key = "alphabet_right",
        title = "Alphabet index on right",
        subtitle = "Place A-Z scrubber on left or right side",
        keywords = "drawer niagara scrubber letters index",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.alphabetIndexOnRight },
        onToggle = { SettingsAction.ToggleIndexOnRight(it) }
    ),
    SettingsSearchEntry(
        key = "alphabet_animation",
        title = "Alphabet index animation",
        subtitle = "Fluid wave animation while scrubbing A-Z",
        keywords = "drawer wave curve animation",
        category = SettingsCategory.GENERAL,
        isBooleanToggle = { it.enableIndexAnimation },
        onToggle = { SettingsAction.ToggleIndexAnimation(it) }
    ),

    // Crypto
    SettingsSearchEntry(
        key = "crypto_enabled",
        title = "Enable crypto price label",
        subtitle = "Fetch live prices from Binance while active",
        keywords = "bitcoin btc eth ticker price network",
        category = SettingsCategory.CRYPTO,
        isBooleanToggle = { it.cryptoPriceEnabled },
        onToggle = { SettingsAction.ToggleCryptoEnabled(it) }
    ),
    SettingsSearchEntry(
        key = "show_home_crypto",
        title = "Show crypto on home screen",
        subtitle = "Display watchlist prices and 24h sparklines",
        keywords = "home crypto ticker sparkline",
        category = SettingsCategory.CRYPTO,
        isBooleanToggle = { it.showHomeCrypto },
        onToggle = { SettingsAction.ToggleShowHomeCrypto(it) }
    ),
    SettingsSearchEntry(
        key = "drawer_usd_rate",
        title = "Show USD/IDR rate in app drawer",
        subtitle = "Live US Dollar to Rupiah rate in drawer header",
        keywords = "idr rupiah usd dollar fx",
        category = SettingsCategory.CRYPTO,
        isBooleanToggle = { it.showDrawerUsdRate },
        onToggle = { SettingsAction.ToggleShowDrawerUsdRate(it) }
    ),
    SettingsSearchEntry(
        key = "websocket_home",
        title = "Live WebSocket for Home screen",
        subtitle = "Stream tick-by-tick Binance updates while Home is visible",
        keywords = "realtime stream socket wss",
        category = SettingsCategory.CRYPTO,
        isBooleanToggle = { it.useWebSocketOnHome },
        onToggle = { SettingsAction.ToggleWebSocketOnHome(it) }
    ),
    SettingsSearchEntry(
        key = "crypto_coins",
        title = "Coins",
        subtitle = "Edit tracked crypto symbols (BTC, ETH, SOL, PEPE)",
        keywords = "symbols tokens watchlist pairs",
        category = SettingsCategory.CRYPTO
    ),
    SettingsSearchEntry(
        key = "crypto_quote",
        title = "Quote currency",
        subtitle = "Select USDT, USDC, EUR, BIDR, BTC, etc.",
        keywords = "usdt usdc bidr pair quote",
        category = SettingsCategory.CRYPTO
    ),

    // IDX
    SettingsSearchEntry(
        key = "show_home_idx",
        title = "Show IDX stocks on home screen",
        subtitle = "Display Indonesian stock exchange quotes on Home",
        keywords = "ihsg lq45 indonesia saham idx stock",
        category = SettingsCategory.IDX,
        isBooleanToggle = { it.showHomeIdx },
        onToggle = { SettingsAction.ToggleShowHomeIdx(it) }
    ),
    SettingsSearchEntry(
        key = "idx_display_mode",
        title = "IDX display mode",
        subtitle = "Auto Rotate, Market Indices, Gainers, Losers, Watchlist",
        keywords = "gainers losers indices ihsg lq45",
        category = SettingsCategory.IDX
    ),
    SettingsSearchEntry(
        key = "idx_watchlist",
        title = "IDX Watchlist",
        subtitle = "Edit Indonesian stock tickers (BBCA, BBRI, BMRI)",
        keywords = "bbca bbri bmri tlkm saham tickers",
        category = SettingsCategory.IDX
    ),

    // Nouns & RPC
    SettingsSearchEntry(
        key = "nouns_auction",
        title = "Show Nouns live auction",
        subtitle = "Current Noun bid, bidder, and countdown timer",
        keywords = "eth bid timer auction noun",
        category = SettingsCategory.NOUNS,
        isBooleanToggle = { it.showNounsAuction },
        onToggle = { SettingsAction.ToggleShowNounsAuction(it) }
    ),
    SettingsSearchEntry(
        key = "nouns_auction_position",
        title = "Auction widget position",
        subtitle = "Top right or below clock",
        keywords = "placement layout auction",
        category = SettingsCategory.NOUNS
    ),
    SettingsSearchEntry(
        key = "nouns_auction_image",
        title = "Show Noun auction image",
        subtitle = "Pixel art avatar from noun.pics",
        keywords = "avatar pfp picture pixel",
        category = SettingsCategory.NOUNS,
        isBooleanToggle = { it.showNounsAuctionImage },
        onToggle = { SettingsAction.ToggleShowNounsAuctionImage(it) }
    ),
    SettingsSearchEntry(
        key = "show_home_nouns",
        title = "Show Nouns DAO feed",
        subtitle = "Proposals and candidates widget on Home",
        keywords = "dao governance proposals candidates",
        category = SettingsCategory.NOUNS,
        isBooleanToggle = { it.showHomeNouns },
        onToggle = { SettingsAction.ToggleShowHomeNouns(it) }
    ),
    SettingsSearchEntry(
        key = "nouns_display_mode",
        title = "Nouns display mode",
        subtitle = "Auto Rotate, Auction, Proposals, or Candidates",
        keywords = "proposals candidates auction rotate",
        category = SettingsCategory.NOUNS
    ),
    SettingsSearchEntry(
        key = "nouns_status_filter",
        title = "Proposal status filter",
        subtitle = "All, Active, or Executed",
        keywords = "active executed voting filter",
        category = SettingsCategory.NOUNS
    ),
    SettingsSearchEntry(
        key = "gov_screen",
        title = "Second home screen (Governance)",
        subtitle = "Fullscreen Nouns DAO proposals and candidates page",
        keywords = "nouns dao page swipe left",
        category = SettingsCategory.NOUNS,
        isBooleanToggle = { it.enableGovernanceScreen },
        onToggle = { SettingsAction.ToggleEnableGovernanceScreen(it) }
    ),
    SettingsSearchEntry(
        key = "lil_gov_screen",
        title = "Third home screen (Lil Nouns DAO)",
        subtitle = "Fullscreen Lil Nouns governance page",
        keywords = "lil nouns dao page",
        category = SettingsCategory.NOUNS,
        isBooleanToggle = { it.enableLilGovernanceScreen },
        onToggle = { SettingsAction.ToggleEnableLilGovernanceScreen(it) }
    ),
    SettingsSearchEntry(
        key = "lil_digest_screen",
        title = "Swipe right gesture (Lil Nouns Digest)",
        subtitle = "Live Lil Nouns votes, delegations, and proposals timeline",
        keywords = "digest timeline lil nouns swipe right",
        category = SettingsCategory.NOUNS,
        isBooleanToggle = { it.enableLilDigestScreen },
        onToggle = { SettingsAction.ToggleEnableLilDigestScreen(it) }
    ),
    SettingsSearchEntry(
        key = "custom_rpc_url",
        title = "Ethereum RPC URL",
        subtitle = "Configure custom Mainnet JSON-RPC node endpoint",
        keywords = "rpc url mainnet node alchemy infura endpoint custom",
        category = SettingsCategory.NOUNS
    ),

    // Theme & Wallpaper
    SettingsSearchEntry(
        key = "light_theme",
        title = "Light theme",
        subtitle = "Switch between AMOLED Black and Light mode",
        keywords = "dark black white mode amoled",
        category = SettingsCategory.THEME,
        isBooleanToggle = { it.isLightTheme },
        onToggle = { SettingsAction.ToggleLightTheme(it) }
    ),
    SettingsSearchEntry(
        key = "show_wallpaper",
        title = "Show system wallpaper",
        subtitle = "Show device wallpaper behind a dark scrim",
        keywords = "background picture static",
        category = SettingsCategory.THEME,
        isBooleanToggle = { it.showWallpaper },
        onToggle = { SettingsAction.ToggleShowWallpaper(it) }
    ),
    SettingsSearchEntry(
        key = "daily_wallpaper",
        title = "Daily animated wallpaper",
        subtitle = "Auto-rotating daily WebP wallpaper",
        keywords = "webp animated background rotate",
        category = SettingsCategory.THEME,
        isBooleanToggle = { it.enableDailyWallpaper },
        onToggle = { SettingsAction.ToggleEnableDailyWallpaper(it) }
    ),
    SettingsSearchEntry(
        key = "daily_wallpaper_url",
        title = "Daily wallpaper manifest URL",
        subtitle = "Configure custom JSON manifest feed URL",
        keywords = "wallpaper url manifest json endpoint pip.xpp.wtf custom",
        category = SettingsCategory.THEME
    ),
    SettingsSearchEntry(
        key = "wallpaper_scrim",
        title = "Wallpaper dark scrim level",
        subtitle = "Adjust dark overlay opacity (20%–98%)",
        keywords = "dim overlay brightness transparency",
        category = SettingsCategory.THEME
    ),
    SettingsSearchEntry(
        key = "change_wallpaper",
        title = "Change wallpaper",
        subtitle = "Choose from Gallery or System wallpaper picker",
        keywords = "gallery photos picker image",
        category = SettingsCategory.THEME
    ),
    SettingsSearchEntry(
        key = "accent_color",
        title = "Accent color",
        subtitle = "Monochrome, Nounish Red, Amber, Mint, Slate, Lavender",
        keywords = "theme color red green amber blue",
        category = SettingsCategory.THEME
    ),
    SettingsSearchEntry(
        key = "haptics",
        title = "Haptic feedback intensity",
        subtitle = "Standard, Subtle, Firm, or Off",
        keywords = "vibration touch feedback",
        category = SettingsCategory.THEME
    ),
    SettingsSearchEntry(
        key = "monospace",
        title = "Monospace font",
        subtitle = "Use monospace font across all screens",
        keywords = "typography code font terminal",
        category = SettingsCategory.THEME,
        isBooleanToggle = { it.useMonospace },
        onToggle = { SettingsAction.ToggleMonospace(it) }
    ),
    SettingsSearchEntry(
        key = "font_size",
        title = "Font size",
        subtitle = "Scale text from 65% Micro to 130% Extra Large",
        keywords = "text size scale zoom micro large",
        category = SettingsCategory.THEME
    ),
    SettingsSearchEntry(
        key = "show_app_icons",
        title = "Show app icons",
        subtitle = "Toggle icons vs pure text-only launcher",
        keywords = "icons minimal text only",
        category = SettingsCategory.THEME,
        isBooleanToggle = { it.showAppIcons },
        onToggle = { SettingsAction.ToggleShowAppIcons(it) }
    ),
    SettingsSearchEntry(
        key = "monochrome_icons",
        title = "Monochrome icons",
        subtitle = "Grayscale minimalist app icons",
        keywords = "grayscale color icons",
        category = SettingsCategory.THEME,
        isBooleanToggle = { it.monochromeIcons },
        onToggle = { SettingsAction.ToggleMonochromeIcons(it) }
    ),

    // Market Layout
    SettingsSearchEntry(
        key = "separate_market",
        title = "Separate home widgets",
        subtitle = "Display widgets side-by-side/stacked vs rotating carousel",
        keywords = "layout split carousel home",
        category = SettingsCategory.MARKET_LAYOUT,
        isBooleanToggle = { it.separateMarketViews },
        onToggle = { SettingsAction.ToggleSeparateMarketViews(it) }
    ),
    SettingsSearchEntry(
        key = "currency_format",
        title = "Currency format",
        subtitle = "Prefix, suffix, or raw numbers only",
        keywords = "usdt idr prefix suffix",
        category = SettingsCategory.MARKET_LAYOUT
    ),

    // Apps & Backup
    SettingsSearchEntry(
        key = "export_json",
        title = "Export settings (JSON)",
        subtitle = "Save offline backup of pinned apps, labels, and config",
        keywords = "backup json save restore export",
        category = SettingsCategory.APPS_BACKUP
    ),
    SettingsSearchEntry(
        key = "import_json",
        title = "Import settings (JSON)",
        subtitle = "Restore configuration from JSON backup file",
        keywords = "restore backup json import",
        category = SettingsCategory.APPS_BACKUP
    ),
    SettingsSearchEntry(
        key = "pinned_apps",
        title = "Pinned Apps",
        subtitle = "Reorder or remove Home screen shortcuts",
        keywords = "shortcuts home favorites order",
        category = SettingsCategory.APPS_BACKUP
    ),
    SettingsSearchEntry(
        key = "hidden_apps",
        title = "Hidden Apps",
        subtitle = "Unhide apps hidden from the app drawer",
        keywords = "unhide visible drawer",
        category = SettingsCategory.APPS_BACKUP
    )
)

fun filterSettingsEntries(
    query: String,
    entries: List<SettingsSearchEntry> = ALL_SETTINGS_SEARCH_ENTRIES
): List<SettingsSearchEntry> {
    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    return entries.filter { entry ->
        val haystack = "${entry.title} ${entry.subtitle} ${entry.keywords} ${entry.category.title}".lowercase()
        tokens.all { token -> haystack.contains(token) }
    }
}

package com.nounish.launcher.ui.settings

sealed interface SettingsAction {
    // Clock & Date
    data class ToggleShowClock(val enabled: Boolean) : SettingsAction
    data class UpdateClockTimeFormat(val format: String) : SettingsAction
    data class ToggleClockSeconds(val enabled: Boolean) : SettingsAction
    data class ToggleShowDate(val enabled: Boolean) : SettingsAction
    data class UpdateDateFormatPattern(val pattern: String) : SettingsAction

    // Home Details
    data class ToggleShowCornerText(val enabled: Boolean) : SettingsAction
    data class UpdateCornerText(val text: String) : SettingsAction
    data class ToggleShowHomeScreenNote(val enabled: Boolean) : SettingsAction
    data class UpdateHomeScreenNotePosition(val position: String) : SettingsAction

    // Gestures & Drawer
    data class ToggleAutoLaunch(val enabled: Boolean) : SettingsAction
    data class SelectSwipeLeftApp(val packageOrKey: String?) : SettingsAction
    data class SelectSwipeRightApp(val packageOrKey: String?) : SettingsAction
    data class UpdateSwipeDownAction(val action: String) : SettingsAction
    data class ToggleFullScreenGestureMode(val enabled: Boolean) : SettingsAction
    data class ToggleDoubleTapHideWidgets(val enabled: Boolean) : SettingsAction
    data class ToggleShowRecentApps(val enabled: Boolean) : SettingsAction
    data object ClearRecentApps : SettingsAction
    data class ToggleIndexOnRight(val onRight: Boolean) : SettingsAction
    data class ToggleIndexAnimation(val enabled: Boolean) : SettingsAction
    data class ToggleSearchBarAtBottom(val atBottom: Boolean) : SettingsAction
    data class ToggleAutoFocusSearch(val enabled: Boolean) : SettingsAction
    data class ToggleSwipeLeftGovernance(val enabled: Boolean) : SettingsAction

    // Crypto
    data class ToggleCryptoEnabled(val enabled: Boolean) : SettingsAction
    data class ToggleShowHomeCrypto(val enabled: Boolean) : SettingsAction
    data class ToggleShowDrawerUsdRate(val enabled: Boolean) : SettingsAction
    data class ToggleWebSocketOnHome(val enabled: Boolean) : SettingsAction
    data class UpdateCryptoSymbols(val symbols: List<String>) : SettingsAction
    data class UpdateCryptoQuote(val quote: String) : SettingsAction

    // IDX
    data class ToggleShowHomeIdx(val enabled: Boolean) : SettingsAction
    data class UpdateIdxDisplayMode(val mode: String) : SettingsAction
    data class UpdateIdxSymbols(val symbols: List<String>) : SettingsAction
    data class UpdateIdxAutoRotateInterval(val seconds: Int) : SettingsAction

    // Nouns & Lil Nouns
    data class ToggleShowHomeNouns(val enabled: Boolean) : SettingsAction
    data class ToggleShowNounsAuction(val enabled: Boolean) : SettingsAction
    data class ToggleEnableGovernanceScreen(val enabled: Boolean) : SettingsAction
    data class ToggleEnableLilGovernanceScreen(val enabled: Boolean) : SettingsAction
    data class ToggleEnableLilDigestScreen(val enabled: Boolean) : SettingsAction
    data class ToggleShowNounsAuctionImage(val enabled: Boolean) : SettingsAction
    data class UpdateNounsAuctionPosition(val position: String) : SettingsAction
    data class UpdateNounsDisplayMode(val mode: String) : SettingsAction
    data class UpdateNounsMaxDisplayCount(val count: Int) : SettingsAction
    data class UpdateNounsStatusFilter(val filter: String) : SettingsAction
    data class UpdateCustomEthereumRpcUrl(val url: String) : SettingsAction

    // Market Layout
    data class ToggleMarketCarouselAutoRotate(val enabled: Boolean) : SettingsAction
    data class UpdateMarketCarouselInterval(val seconds: Int) : SettingsAction
    data class UpdateMarketCarouselTransition(val transition: String) : SettingsAction
    data class ToggleSeparateMarketViews(val separate: Boolean) : SettingsAction
    data class UpdateSeparatedMarketLayout(val layout: String) : SettingsAction
    data class UpdateMarketCurrencyFormat(val format: String) : SettingsAction

    // Theme & Wallpaper
    data class ToggleLightTheme(val enabled: Boolean) : SettingsAction
    data class ToggleShowWallpaper(val enabled: Boolean) : SettingsAction
    data class ToggleEnableDailyWallpaper(val enabled: Boolean) : SettingsAction
    data class UpdateDailyWallpaperManifestUrl(val url: String) : SettingsAction
    data object CycleDailyWallpaper : SettingsAction
    data object RandomizeDailyWallpaper : SettingsAction
    data class UpdateDailyWallpaperScaleMode(val mode: String) : SettingsAction
    data class UpdateWallpaperDimLevel(val level: Float) : SettingsAction
    data class UpdateAccentColor(val color: String) : SettingsAction
    data class UpdateHapticFeedbackLevel(val level: String) : SettingsAction
    data object ChangeWallpaperSystem : SettingsAction
    data object ChangeWallpaperGallery : SettingsAction
    data class ToggleMonospace(val enabled: Boolean) : SettingsAction
    data class UpdateFontSize(val size: String) : SettingsAction
    data class ToggleShowAppIcons(val enabled: Boolean) : SettingsAction
    data class ToggleMonochromeIcons(val enabled: Boolean) : SettingsAction

    // Apps & Backup
    data class ReorderPinnedApps(val list: List<String>) : SettingsAction
    data class UnpinApp(val id: String) : SettingsAction
    data class UnhideApp(val id: String) : SettingsAction
    data object ExportSettings : SettingsAction
    data object ImportSettings : SettingsAction
    data object CloseSettings : SettingsAction
}

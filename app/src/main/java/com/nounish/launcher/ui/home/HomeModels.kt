package com.nounish.launcher.ui.home

import com.nounish.launcher.CoinTickerUi
import com.nounish.launcher.IdxCategoryUi
import com.nounish.launcher.data.IdxItemUi
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.data.NounsAuctionUi
import com.nounish.launcher.data.NounsCandidateUi
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.model.AppShortcut

data class HomeUiState(
    val settings: LauncherSettings,
    val pinnedApps: List<AppItem>,
    val cryptoCoins: List<CoinTickerUi>,
    val idxStocks: List<IdxItemUi>,
    val idxCategories: List<IdxCategoryUi>,
    val nounsAuction: NounsAuctionUi?,
    val nounsProposals: List<NounsProposalUi>,
    val nounsCandidates: List<NounsCandidateUi>,
    val hideWidgets: Boolean,
    val isRefreshing: Boolean,
    val hasVisibleWallpaper: Boolean = false
)

sealed interface HomeAction {
    data class AppClick(val app: AppItem) : HomeAction
    data class AppInfoClick(val app: AppItem) : HomeAction
    data class UnpinApp(val app: AppItem) : HomeAction
    data class RenameApp(val app: AppItem, val newLabel: String?) : HomeAction
    data class ShortcutClick(val shortcut: AppShortcut) : HomeAction
    data object NextNote : HomeAction
    data object OpenDrawer : HomeAction
    data object OpenSettings : HomeAction
    data object SwipeLeft : HomeAction
    data object SwipeRight : HomeAction
    data object DoubleTap : HomeAction
    data object ManualRefresh : HomeAction
}

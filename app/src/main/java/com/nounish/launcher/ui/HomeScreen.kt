package com.nounish.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.IdxCategoryUi
import com.nounish.launcher.data.AppIcon
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.model.AppShortcut
import com.nounish.launcher.model.DEFAULT_PASSIVE_NOTES
import com.nounish.launcher.service.NotificationHelper
import com.nounish.launcher.ui.home.CryptoMarketList
import com.nounish.launcher.ui.home.HomeAction
import com.nounish.launcher.ui.home.HomeClockAndDate
import com.nounish.launcher.ui.home.HomeUiState
import com.nounish.launcher.ui.home.IdxWaveMarketList
import com.nounish.launcher.ui.home.IntegratedNounsAuction
import com.nounish.launcher.ui.home.NounishRefreshIndicator
import com.nounish.launcher.ui.home.NounsSectionContent
import com.nounish.launcher.ui.home.PassiveNoteCard
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.ui.theme.getFontScale
import com.nounish.launcher.util.LauncherHaptic
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: HomeUiState,
    onAction: (HomeAction) -> Unit,
    onLoadShortcuts: suspend (AppItem) -> List<AppShortcut> = { emptyList() }
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings = state.settings

    val showCrypto = settings.cryptoPriceEnabled && settings.showHomeCrypto
    val showIdx = settings.showHomeIdx

    var selectedAppForDialog by remember { mutableStateOf<AppItem?>(null) }
    var homeShortcuts by remember(selectedAppForDialog) { mutableStateOf<List<AppShortcut>>(emptyList()) }
    var appToRename by remember { mutableStateOf<AppItem?>(null) }
    var renameInputText by remember { mutableStateOf("") }

    LaunchedEffect(selectedAppForDialog) {
        val app = selectedAppForDialog
        homeShortcuts = if (app != null) {
            try {
                onLoadShortcuts(app)
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    var pullDistancePx by remember { mutableFloatStateOf(0f) }

    val hasLeftPagerPage = settings.enableGovernanceScreen || settings.enableLilGovernanceScreen
    val hasRightPagerPage = settings.enableLilDigestScreen
    var showHiddenWidgetsHint by remember { mutableStateOf(false) }

    LaunchedEffect(state.hideWidgets, state.hasVisibleWallpaper) {
        if (state.hideWidgets && !state.hasVisibleWallpaper) {
            showHiddenWidgetsHint = true
            delay(2500L)
            showHiddenWidgetsHint = false
        } else {
            showHiddenWidgetsHint = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .launcherGestures(
                onSwipeUp = { onAction(HomeAction.OpenDrawer) },
                onSwipeDown = {
                    when (settings.swipeDownAction) {
                        "notifications" -> NotificationHelper.expandNotificationShade(context)
                        "refresh" -> {
                            LauncherHaptic.performStrong(haptic, settings.hapticFeedbackLevel)
                            onAction(HomeAction.ManualRefresh)
                        }
                        "drawer" -> onAction(HomeAction.OpenDrawer)
                        "none" -> Unit
                    }
                },
                onSwipeLeft = { onAction(HomeAction.SwipeLeft) },
                onSwipeRight = { onAction(HomeAction.SwipeRight) },
                onDoubleTap = if (settings.doubleTapHideWidgets) {
                    { onAction(HomeAction.DoubleTap) }
                } else {
                    null
                },
                onLongPress = { onAction(HomeAction.OpenSettings) },
                onPullDownDelta = { delta ->
                    if (settings.swipeDownAction == "refresh") {
                        pullDistancePx = delta
                    }
                },
                onPullDownRelease = { pullDistancePx = 0f },
                enableSwipeLeftGesture = !hasLeftPagerPage && !settings.swipeLeftPackage.isNullOrBlank(),
                enableSwipeRightGesture = !hasRightPagerPage && !settings.swipeRightPackage.isNullOrBlank()
            )
            .padding(horizontal = 24.dp)
    ) {
        AnimatedVisibility(
            visible = !state.hideWidgets,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (settings.swipeDownAction == "refresh") {
                    NounishRefreshIndicator(
                        isRefreshing = state.isRefreshing,
                        pullDistancePx = pullDistancePx
                    )
                }

                val currentNote = remember(settings.homeScreenNoteIndex) {
                    DEFAULT_PASSIVE_NOTES.getOrNull(
                        settings.homeScreenNoteIndex.coerceIn(0, DEFAULT_PASSIVE_NOTES.size - 1)
                    ) ?: DEFAULT_PASSIVE_NOTES.first()
                }

                val topAuction = if (settings.showNounsAuction) state.nounsAuction else null
                val isAuctionBelowClock = (settings.nounsAuctionPosition == "below_clock")
                val isAuctionTopVisible = !isAuctionBelowClock && topAuction != null
                val isAuctionBelowClockVisible = isAuctionBelowClock && topAuction != null
                val isNoteTopVisible = settings.showHomeScreenNote && (settings.homeScreenNotePosition == "top_right")

                if (settings.showClock || settings.showDate || isAuctionBelowClockVisible || isAuctionTopVisible || isNoteTopVisible) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (settings.showClock || settings.showDate || isAuctionBelowClockVisible) {
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = 12.dp)
                            ) {
                                if (settings.showClock || settings.showDate) {
                                    HomeClockAndDate(
                                        showClock = settings.showClock,
                                        showDate = settings.showDate,
                                        clockTimeFormat = settings.clockTimeFormat,
                                        showClockSeconds = settings.showClockSeconds,
                                        dateFormatPattern = settings.dateFormatPattern,
                                        onLongClick = { onAction(HomeAction.OpenSettings) }
                                    )
                                }

                                if (isAuctionBelowClockVisible) {
                                    if (settings.showClock || settings.showDate) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                    IntegratedNounsAuction(
                                        auction = topAuction,
                                        showImage = settings.showNounsAuctionImage,
                                        alignment = Alignment.Start
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        if (isAuctionTopVisible || isNoteTopVisible) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isAuctionTopVisible) {
                                    IntegratedNounsAuction(
                                        auction = topAuction,
                                        showImage = settings.showNounsAuctionImage,
                                        alignment = Alignment.End
                                    )
                                }
                                if (isNoteTopVisible) {
                                    PassiveNoteCard(
                                        note = currentNote,
                                        onClick = { onAction(HomeAction.NextNote) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Middle market / DAO section
                HomeMiddleMarketArea(
                    state = state,
                    showCrypto = showCrypto,
                    showIdx = showIdx,
                    isAuctionTopVisible = isAuctionTopVisible,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                // Bottom row: Pinned shortcuts + Bottom-right note / corner text
                val fontScale = getFontScale(settings.fontSize)
                val iconSize = (24 * fontScale).coerceIn(16f, 32f).dp
                val isNoteBottomVisible = settings.showHomeScreenNote && (settings.homeScreenNotePosition == "bottom_right")
                val hasCornerText = settings.showCornerText && settings.cornerText.isNotBlank()
                val hasBottomRight = isNoteBottomVisible || hasCornerText

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (state.pinnedApps.isEmpty()) {
                            Text(
                                text = "Swipe up for all apps\nLong-press an app to pin here",
                                style = typography.drawerItem,
                                color = colors.textSecondary
                            )
                        } else {
                            state.pinnedApps.take(8).forEach { app ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .combinedClickable(
                                            onClick = { onAction(HomeAction.AppClick(app)) },
                                            onLongClick = { selectedAppForDialog = app }
                                        )
                                        .padding(vertical = 2.dp)
                                ) {
                                    if (settings.showAppIcons) {
                                        AppIcon(
                                            item = app,
                                            modifier = Modifier.size(iconSize),
                                            isMonochrome = settings.monochromeIcons
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                    }
                                    Text(
                                        text = app.displayLabel,
                                        style = typography.homeShortcut,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (hasBottomRight) {
                        Column(
                            modifier = Modifier.widthIn(max = 205.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isNoteBottomVisible) {
                                PassiveNoteCard(
                                    note = currentNote,
                                    onClick = { onAction(HomeAction.NextNote) }
                                )
                            }
                            if (hasCornerText) {
                                Text(
                                    text = settings.cornerText,
                                    style = typography.clock,
                                    color = colors.textSecondary.copy(alpha = 0.5f),
                                    modifier = Modifier.clickable { onAction(HomeAction.OpenSettings) }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showHiddenWidgetsHint,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(450)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Widgets hidden · Double-tap to show",
                style = typography.settingsDescription,
                color = colors.textSecondary.copy(alpha = 0.65f)
            )
        }
    }

    // App action dialog
    selectedAppForDialog?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedAppForDialog = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = app.displayLabel,
                    style = typography.settingsHeading,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (homeShortcuts.isNotEmpty()) {
                        homeShortcuts.forEach { shortcut ->
                            Text(
                                text = shortcut.label,
                                style = typography.settingsItem,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAction(HomeAction.ShortcutClick(shortcut))
                                        selectedAppForDialog = null
                                    }
                                    .padding(vertical = 12.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .height(0.5.dp)
                                .background(colors.border)
                        )
                    }

                    Text(
                        text = "Rename",
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                renameInputText = app.customLabel ?: app.label
                                appToRename = app
                                selectedAppForDialog = null
                            }
                            .padding(vertical = 12.dp)
                    )
                    Text(
                        text = "Unpin from home",
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAction(HomeAction.UnpinApp(app))
                                selectedAppForDialog = null
                            }
                            .padding(vertical = 12.dp)
                    )
                    Text(
                        text = "App info",
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAction(HomeAction.AppInfoClick(app))
                                selectedAppForDialog = null
                            }
                            .padding(vertical = 12.dp)
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { selectedAppForDialog = null }) {
                    Text("Close", color = colors.textSecondary)
                }
            }
        )
    }

    // Rename dialog
    appToRename?.let { app ->
        AlertDialog(
            onDismissRequest = { appToRename = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Rename app",
                    style = typography.settingsHeading,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Original name: ${app.label}",
                        style = typography.settingsDescription,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BasicTextField(
                        value = renameInputText,
                        onValueChange = { renameInputText = it },
                        textStyle = typography.settingsItem.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.textPrimary),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background)
                            .padding(12.dp)
                    )
                }
            },
            confirmButton = {
                Row {
                    if (app.customLabel != null) {
                        TextButton(onClick = {
                            onAction(HomeAction.RenameApp(app, null))
                            appToRename = null
                        }) {
                            Text("Reset", color = colors.textSecondary)
                        }
                    }
                    TextButton(onClick = {
                        val trimmed = renameInputText.trim()
                        onAction(HomeAction.RenameApp(app, if (trimmed == app.label) null else trimmed))
                        appToRename = null
                    }) {
                        Text("Save", color = colors.textPrimary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { appToRename = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun HomeMiddleMarketArea(
    state: HomeUiState,
    showCrypto: Boolean,
    showIdx: Boolean,
    isAuctionTopVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val settings = state.settings

    val hasCrypto = showCrypto && state.cryptoCoins.isNotEmpty()
    val hasIdx = showIdx && (state.idxCategories.isNotEmpty() || state.idxStocks.isNotEmpty())
    val hasNouns = settings.showHomeNouns && (
        state.nounsAuction != null || state.nounsProposals.isNotEmpty() || state.nounsCandidates.isNotEmpty()
    )

    val activeViews = remember(hasCrypto, hasIdx, hasNouns) {
        buildList {
            if (hasCrypto) add("crypto")
            if (hasIdx) add("idx")
            if (hasNouns) add("nouns")
        }
    }

    var currentViewIndex by remember { mutableIntStateOf(0) }
    val isIdxAutoRotate = settings.idxDisplayMode == "auto_rotate"
    var currentIdxCategoryIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(isIdxAutoRotate, state.idxCategories.size, settings.idxAutoRotateIntervalSeconds, hasIdx) {
        if (isIdxAutoRotate && hasIdx && state.idxCategories.size > 1) {
            val intervalMs = settings.idxAutoRotateIntervalSeconds.coerceIn(3, 20) * 1000L
            while (true) {
                delay(intervalMs)
                currentIdxCategoryIndex = (currentIdxCategoryIndex + 1) % state.idxCategories.size
            }
        }
    }

    val isNounsAutoRotate = settings.nounsDisplayMode == "auto_rotate"
    val availableNounsSubs = remember(
        state.nounsAuction, state.nounsProposals, state.nounsCandidates,
        settings.nounsDisplayMode, isAuctionTopVisible
    ) {
        when (settings.nounsDisplayMode) {
            "auction" -> if (state.nounsAuction != null) listOf("auction") else emptyList()
            "proposals" -> if (state.nounsProposals.isNotEmpty()) listOf("proposals") else emptyList()
            "candidates" -> if (state.nounsCandidates.isNotEmpty()) listOf("candidates") else emptyList()
            else -> buildList {
                if (isAuctionTopVisible && (state.nounsProposals.isNotEmpty() || state.nounsCandidates.isNotEmpty())) {
                    if (state.nounsProposals.isNotEmpty()) add("proposals")
                    if (state.nounsCandidates.isNotEmpty()) add("candidates")
                } else {
                    if (state.nounsAuction != null) add("auction")
                    if (state.nounsProposals.isNotEmpty()) add("proposals")
                    if (state.nounsCandidates.isNotEmpty()) add("candidates")
                }
            }
        }
    }
    var currentNounsSubIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(isNounsAutoRotate, availableNounsSubs.size) {
        if (isNounsAutoRotate && availableNounsSubs.size > 1) {
            while (true) {
                delay(7000L)
                currentNounsSubIndex = (currentNounsSubIndex + 1) % availableNounsSubs.size
            }
        }
    }

    val activeNounsSub = if (availableNounsSubs.isNotEmpty()) {
        availableNounsSubs[currentNounsSubIndex.coerceIn(0, availableNounsSubs.size - 1)]
    } else {
        when (settings.nounsDisplayMode) {
            "auction" -> "auction"
            "candidates" -> "candidates"
            else -> "proposals"
        }
    }

    val activeIdxCategory = remember(state.idxCategories, currentIdxCategoryIndex, settings.idxDisplayMode, state.idxStocks) {
        when {
            state.idxCategories.isEmpty() -> {
                if (state.idxStocks.isNotEmpty()) IdxCategoryUi("watchlist", "Watchlist", state.idxStocks) else null
            }
            settings.idxDisplayMode == "auto_rotate" -> {
                state.idxCategories.getOrNull(currentIdxCategoryIndex.coerceIn(0, state.idxCategories.size - 1))
                    ?: state.idxCategories.firstOrNull()
            }
            settings.idxDisplayMode == "indices" -> state.idxCategories.find { it.categoryId == "indices" } ?: state.idxCategories.firstOrNull()
            settings.idxDisplayMode == "gainers" -> state.idxCategories.find { it.categoryId == "gainers" } ?: state.idxCategories.firstOrNull()
            settings.idxDisplayMode == "losers" -> state.idxCategories.find { it.categoryId == "losers" } ?: state.idxCategories.firstOrNull()
            else -> state.idxCategories.find { it.categoryId == "watchlist" } ?: state.idxCategories.firstOrNull()
        }
    }

    val cryptoHeaderLabel = remember(settings.cryptoQuoteCurrency, settings.marketCurrencyFormat) {
        if (settings.marketCurrencyFormat != "none") "CRYPTO (${settings.cryptoQuoteCurrency})" else "CRYPTO"
    }

    val idxHeaderLabel = remember(activeIdxCategory, isIdxAutoRotate, settings.marketCurrencyFormat) {
        val base = if (settings.marketCurrencyFormat != "none") "IDX SAHAM (IDR)" else "IDX SAHAM"
        if (activeIdxCategory != null) "$base | ${activeIdxCategory.label}" else base
    }

    val nounsHeaderLabel = remember(activeNounsSub, isNounsAutoRotate, availableNounsSubs.size) {
        val subLabel = when (activeNounsSub) {
            "auction" -> "Nouns Auction"
            "candidates" -> "Candidates"
            "proposals" -> "Proposals"
            else -> ""
        }
        when {
            subLabel == "Nouns Auction" -> "Nouns Auction"
            subLabel.isNotEmpty() && (isNounsAutoRotate || availableNounsSubs.size > 1) -> "NOUNS DAO | $subLabel"
            else -> "NOUNS DAO"
        }
    }

    LaunchedEffect(settings.marketCarouselAutoRotate, settings.marketCarouselIntervalSeconds, activeViews.size, settings.separateMarketViews) {
        if (!settings.separateMarketViews && settings.marketCarouselAutoRotate && activeViews.size > 1) {
            val intervalMs = settings.marketCarouselIntervalSeconds.coerceIn(3, 30) * 1000L
            while (true) {
                delay(intervalMs)
                currentViewIndex = (currentViewIndex + 1) % activeViews.size
            }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        if (activeViews.isEmpty()) return@Box

        if (activeViews.size > 1 && settings.separateMarketViews) {
            val isSideBySide = settings.separatedMarketLayout == "side_by_side"
            val renderCrypto: @Composable (Modifier) -> Unit = { mod ->
                Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(if (isSideBySide) 8.dp else 6.dp)) {
                    Text(
                        text = cryptoHeaderLabel,
                        style = typography.clock,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary.copy(alpha = 0.45f),
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    CryptoMarketList(
                        cryptoCoins = state.cryptoCoins,
                        compact = isSideBySide,
                        currency = settings.cryptoQuoteCurrency,
                        currencyFormat = settings.marketCurrencyFormat
                    )
                }
            }
            val renderIdx: @Composable (Modifier) -> Unit = { mod ->
                Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(if (isSideBySide) 8.dp else 6.dp)) {
                    AnimatedFeedHeader(
                        label = idxHeaderLabel,
                        clickable = isIdxAutoRotate && state.idxCategories.size > 1,
                        onClick = { currentIdxCategoryIndex = (currentIdxCategoryIndex + 1) % state.idxCategories.size }
                    )
                    IdxWaveMarketList(
                        category = activeIdxCategory,
                        categoryIndex = currentIdxCategoryIndex,
                        compact = isSideBySide,
                        currency = "IDR",
                        currencyFormat = settings.marketCurrencyFormat
                    )
                }
            }
            val renderNouns: @Composable (Modifier) -> Unit = { mod ->
                Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(if (isSideBySide) 8.dp else 6.dp)) {
                    AnimatedFeedHeader(
                        label = nounsHeaderLabel,
                        clickable = isNounsAutoRotate && availableNounsSubs.size > 1,
                        onClick = { currentNounsSubIndex = (currentNounsSubIndex + 1) % availableNounsSubs.size }
                    )
                    NounsSectionContent(
                        activeNounsSub = activeNounsSub,
                        auction = state.nounsAuction,
                        showAuctionImage = settings.showNounsAuctionImage,
                        proposals = state.nounsProposals,
                        candidates = state.nounsCandidates,
                        maxCount = settings.nounsMaxDisplayCount,
                        compact = isSideBySide
                    )
                }
            }

            if (isSideBySide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (hasCrypto) renderCrypto(Modifier.weight(1f))
                    if (hasIdx) renderIdx(Modifier.weight(1f))
                    if (hasNouns) renderNouns(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (hasCrypto) renderCrypto(Modifier)
                    if (hasIdx) renderIdx(Modifier)
                    if (hasNouns) renderNouns(Modifier)
                }
            }
        } else {
            Column {
                if (activeViews.size > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        activeViews.forEachIndexed { i, viewKey ->
                            if (i > 0) {
                                Text(
                                    text = "·",
                                    style = typography.clock,
                                    color = colors.textSecondary.copy(alpha = 0.35f)
                                )
                            }
                            val label = when (viewKey) {
                                "crypto" -> cryptoHeaderLabel
                                "idx" -> idxHeaderLabel
                                "nouns" -> nounsHeaderLabel
                                else -> ""
                            }
                            val isSelected = (currentViewIndex % activeViews.size) == i
                            Text(
                                text = label,
                                style = typography.clock,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) colors.accent else colors.textSecondary.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .clickable {
                                        if (isSelected && viewKey == "nouns" && isNounsAutoRotate && availableNounsSubs.size > 1) {
                                            currentNounsSubIndex = (currentNounsSubIndex + 1) % availableNounsSubs.size
                                        } else {
                                            currentViewIndex = i
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }

                val activeViewKey = activeViews.getOrNull(currentViewIndex % activeViews.size) ?: activeViews.first()

                AnimatedContent(
                    targetState = activeViewKey,
                    transitionSpec = {
                        if (settings.marketCarouselTransition == "crossfade") {
                            fadeIn(animationSpec = tween(350)) togetherWith fadeOut(animationSpec = tween(350))
                        } else {
                            (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(250)))
                                .togetherWith(slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it } + fadeOut(tween(200)))
                        }
                    },
                    label = "marketCarouselTransition"
                ) { targetView ->
                    when (targetView) {
                        "crypto" -> CryptoMarketList(
                            cryptoCoins = state.cryptoCoins,
                            compact = false,
                            currency = settings.cryptoQuoteCurrency,
                            currencyFormat = settings.marketCurrencyFormat
                        )
                        "idx" -> IdxWaveMarketList(
                            category = activeIdxCategory,
                            categoryIndex = currentIdxCategoryIndex,
                            compact = false,
                            currency = "IDR",
                            currencyFormat = settings.marketCurrencyFormat
                        )
                        "nouns" -> NounsSectionContent(
                            activeNounsSub = activeNounsSub,
                            auction = state.nounsAuction,
                            showAuctionImage = settings.showNounsAuctionImage,
                            proposals = state.nounsProposals,
                            candidates = state.nounsCandidates,
                            maxCount = settings.nounsMaxDisplayCount,
                            compact = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedFeedHeader(
    label: String,
    clickable: Boolean,
    onClick: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    AnimatedContent(
        targetState = label,
        transitionSpec = {
            (slideInHorizontally(tween(250)) { it / 3 } + fadeIn(tween(200)))
                .togetherWith(slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(150)))
        },
        label = "feedHeaderLabel"
    ) { labelText ->
        Text(
            text = labelText,
            style = typography.clock,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary.copy(alpha = 0.45f),
            letterSpacing = 1.sp,
            modifier = Modifier
                .clickable(enabled = clickable, onClick = onClick)
                .padding(bottom = 2.dp)
        )
    }
}

package com.nounish.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.ui.governance.GovernanceEmptyState
import com.nounish.launcher.ui.governance.GovernanceFilterChipRow
import com.nounish.launcher.ui.governance.GovernanceListEndFooter
import com.nounish.launcher.ui.governance.GovernancePillButton
import com.nounish.launcher.ui.governance.GovernanceProposalCard
import com.nounish.launcher.ui.governance.NogglesLoadingIndicator
import com.nounish.launcher.ui.governance.NogglesRefreshButton
import com.nounish.launcher.ui.governance.ProposalActionLink
import com.nounish.launcher.ui.governance.filterGovernanceProposals
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.util.LauncherHaptic

@Composable
fun LilGovernanceScreen(
    proposals: List<NounsProposalUi>,
    isRefreshing: Boolean = false,
    isLoadingOlderProposals: Boolean = false,
    hasMoreProposals: Boolean = true,
    enableNounsGovernance: Boolean = true,
    hapticFeedbackLevel: String = "standard",
    onRefresh: () -> Unit,
    onLoadOlderProposals: () -> Unit = {},
    onBack: () -> Unit,
    onBackHome: () -> Unit,
    onNavigateToNounsGovernance: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val haptic = LocalHapticFeedback.current

    var proposalFilter by remember { mutableStateOf("All") }
    val proposalsListState = rememberLazyListState()

    val shouldLoadMoreProposals by remember(proposalsListState, isLoadingOlderProposals, hasMoreProposals) {
        derivedStateOf {
            val total = proposalsListState.layoutInfo.totalItemsCount
            val lastVisible = proposalsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 2 && !isLoadingOlderProposals && hasMoreProposals
        }
    }
    LaunchedEffect(shouldLoadMoreProposals) {
        if (shouldLoadMoreProposals) onLoadOlderProposals()
    }

    BackHandler(onBack = onBack)

    val filteredProposals = remember(proposals, proposalFilter) {
        filterGovernanceProposals(proposals, proposalFilter)
    }

    var lastAutoPagedFilter by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(proposalFilter, proposals.size, filteredProposals.isEmpty(), hasMoreProposals, isLoadingOlderProposals) {
        if (proposals.isNotEmpty() &&
            filteredProposals.isEmpty() &&
            hasMoreProposals &&
            !isLoadingOlderProposals &&
            lastAutoPagedFilter != proposalFilter
        ) {
            lastAutoPagedFilter = proposalFilter
            onLoadOlderProposals()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .launcherGestures(
                onSwipeDown = {
                    LauncherHaptic.performStrong(haptic, hapticFeedbackLevel)
                    onRefresh()
                },
                onDoubleTap = null,
                onLongPress = onOpenSettings,
                enableSwipeLeftGesture = false,
                enableSwipeRightGesture = false
            )
            .padding(horizontal = 20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                            onBack()
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = if (enableNounsGovernance) "<- Nouns" else "<- Home",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(color = colors.textSecondary.copy(alpha = 0.35f), shape = CircleShape)
                            .clickable {
                                LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                                onBackHome()
                            }
                    )
                    if (enableNounsGovernance) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(color = colors.textSecondary.copy(alpha = 0.35f), shape = CircleShape)
                                .clickable {
                                    LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                                    onNavigateToNounsGovernance()
                                }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(color = colors.accent, shape = CircleShape)
                    )
                }

                NogglesRefreshButton(
                    isRefreshing = isRefreshing,
                    hapticFeedbackLevel = hapticFeedbackLevel,
                    onRefresh = onRefresh
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "LIL NOUNS GOVERNANCE",
                style = typography.clock,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                fontSize = 22.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "On-chain DAO Proposals · Lil Nouns Subgraph & Ethereum Mainnet",
                style = typography.priceLabel,
                color = colors.textSecondary.copy(alpha = 0.65f)
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (enableNounsGovernance) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GovernancePillButton(
                        label = "NOUNS DAO",
                        selected = false,
                        hapticFeedbackLevel = hapticFeedbackLevel,
                        onClick = onNavigateToNounsGovernance
                    )
                    GovernancePillButton(label = "LIL NOUNS", selected = true, hapticFeedbackLevel = hapticFeedbackLevel)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            GovernanceFilterChipRow(
                filters = listOf("All", "Active", "Defeated", "Executed"),
                selected = proposalFilter,
                hapticFeedbackLevel = hapticFeedbackLevel,
                onSelect = { proposalFilter = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredProposals.isEmpty()) {
                GovernanceEmptyState(
                    title = when {
                        isLoadingOlderProposals -> "Searching older proposals"
                        proposals.isEmpty() -> "No Lil Nouns proposals loaded"
                        else -> "No proposals match \"$proposalFilter\""
                    },
                    subtitle = "Swipe down to refresh from Lil Nouns Subgraph",
                    modifier = Modifier.weight(1f),
                    isLoading = isLoadingOlderProposals,
                    actionLabel = if (proposals.isNotEmpty() && hasMoreProposals && !isLoadingOlderProposals) {
                        "Load older proposals ->"
                    } else {
                        null
                    },
                    onAction = onLoadOlderProposals
                )
            } else {
                LazyColumn(
                    state = proposalsListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredProposals, key = { "lil_prop_${it.id}" }) { prop ->
                        GovernanceProposalCard(
                            prop = prop,
                            actionLinks = listOf(
                                ProposalActionLink("Vote on lilnouns.wtf ->", "https://lilnouns.wtf/vote/${prop.id}", isPrimary = true),
                                ProposalActionLink("lilnouns.wtf ->", "https://lilnouns.wtf/vote/${prop.id}")
                            ),
                            hapticFeedbackLevel = hapticFeedbackLevel
                        )
                    }

                    if (isLoadingOlderProposals) {
                        item(key = "loading_lil_proposals_indicator") {
                            NogglesLoadingIndicator(
                                label = "Loading older proposals",
                                accentColor = colors.accent,
                                textColor = colors.textSecondary
                            )
                        }
                    } else if (!hasMoreProposals && proposals.isNotEmpty()) {
                        item(key = "end_lil_proposals_indicator") {
                            GovernanceListEndFooter("All Lil Nouns proposals loaded · ⌐◨-◨")
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

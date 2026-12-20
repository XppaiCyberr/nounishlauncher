package com.nounish.launcher.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.data.NounsCandidateUi
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.data.NounsRepository
import com.nounish.launcher.ui.governance.GovernanceEmptyState
import com.nounish.launcher.ui.governance.GovernanceFilterChipRow
import com.nounish.launcher.ui.governance.GovernanceListEndFooter
import com.nounish.launcher.ui.governance.GovernancePillButton
import com.nounish.launcher.ui.governance.GovernanceProposalCard
import com.nounish.launcher.ui.governance.NogglesLoadingIndicator
import com.nounish.launcher.ui.governance.NogglesRefreshButton
import com.nounish.launcher.ui.governance.ProposalActionLink
import com.nounish.launcher.ui.governance.filterGovernanceProposals
import com.nounish.launcher.ui.governance.openExternalUrl
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.util.LauncherHaptic

@Composable
fun GovernanceScreen(
    proposals: List<NounsProposalUi>,
    candidates: List<NounsCandidateUi>,
    isRefreshing: Boolean = false,
    isLoadingOlderProposals: Boolean = false,
    isLoadingOlderCandidates: Boolean = false,
    hasMoreProposals: Boolean = true,
    hasMoreCandidates: Boolean = true,
    enableLilGovernance: Boolean = false,
    hapticFeedbackLevel: String = "standard",
    onRefresh: () -> Unit,
    onLoadOlderProposals: () -> Unit = {},
    onLoadOlderCandidates: () -> Unit = {},
    onNavigateToLilGovernance: () -> Unit = {},
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var selectedTab by remember { mutableStateOf("proposals") }
    var proposalFilter by remember { mutableStateOf("All") }

    val proposalsListState = rememberLazyListState()
    val candidatesListState = rememberLazyListState()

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

    val shouldLoadMoreCandidates by remember(candidatesListState, isLoadingOlderCandidates, hasMoreCandidates) {
        derivedStateOf {
            val total = candidatesListState.layoutInfo.totalItemsCount
            val lastVisible = candidatesListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 2 && !isLoadingOlderCandidates && hasMoreCandidates
        }
    }
    LaunchedEffect(shouldLoadMoreCandidates) {
        if (shouldLoadMoreCandidates) onLoadOlderCandidates()
    }

    BackHandler(onBack = onBack)

    val filteredProposals = remember(proposals, proposalFilter) {
        filterGovernanceProposals(proposals, proposalFilter)
    }

    var lastAutoPagedFilter by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedTab, proposalFilter, proposals.size, filteredProposals.isEmpty(), hasMoreProposals, isLoadingOlderProposals) {
        if (selectedTab == "proposals" &&
            proposals.isNotEmpty() &&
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
                        text = "<- Home",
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
                                onBack()
                            }
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(color = colors.accent, shape = CircleShape)
                    )
                    if (enableLilGovernance) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(color = colors.textSecondary.copy(alpha = 0.35f), shape = CircleShape)
                                .clickable {
                                    LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                                    onNavigateToLilGovernance()
                                }
                        )
                    }
                }

                NogglesRefreshButton(
                    isRefreshing = isRefreshing,
                    hapticFeedbackLevel = hapticFeedbackLevel,
                    onRefresh = onRefresh
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "NOUNS GOVERNANCE",
                style = typography.clock,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                fontSize = 22.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "On-chain DAO Proposals & Candidates · Ethereum Mainnet",
                style = typography.priceLabel,
                color = colors.textSecondary.copy(alpha = 0.65f)
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (enableLilGovernance) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GovernancePillButton(label = "NOUNS DAO", selected = true, hapticFeedbackLevel = hapticFeedbackLevel)
                    GovernancePillButton(
                        label = "LIL NOUNS",
                        selected = false,
                        hapticFeedbackLevel = hapticFeedbackLevel,
                        onClick = onNavigateToLilGovernance
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GovernancePillButton(
                    label = "Proposals (${proposals.size})",
                    selected = selectedTab == "proposals",
                    hapticFeedbackLevel = hapticFeedbackLevel,
                    onClick = { selectedTab = "proposals" }
                )
                GovernancePillButton(
                    label = "Candidates (${candidates.size})",
                    selected = selectedTab == "candidates",
                    hapticFeedbackLevel = hapticFeedbackLevel,
                    onClick = { selectedTab = "candidates" }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == "proposals" && proposals.isNotEmpty()) {
                GovernanceFilterChipRow(
                    filters = listOf("All", "Active", "Defeated", "Executed"),
                    selected = proposalFilter,
                    hapticFeedbackLevel = hapticFeedbackLevel,
                    onSelect = { proposalFilter = it }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (selectedTab == "proposals") {
                if (filteredProposals.isEmpty()) {
                    GovernanceEmptyState(
                        title = when {
                            isLoadingOlderProposals -> "Searching older proposals"
                            proposals.isEmpty() -> "Loading on-chain proposals..."
                            else -> "No proposals match filter '$proposalFilter'"
                        },
                        subtitle = "Swipe down to refresh from Ethereum Mainnet",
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
                        items(filteredProposals, key = { "prop_${it.id}" }) { prop ->
                            GovernanceProposalCard(
                                prop = prop,
                                actionLinks = listOf(
                                    ProposalActionLink("Vote on nouns.wtf ->", "https://nouns.wtf/vote/${prop.id}", isPrimary = true),
                                    ProposalActionLink("nouncil.club ->", "https://nouncil.club/proposal/${prop.id}"),
                                    ProposalActionLink("nouns.game ->", "https://nouns.game/proposals/${prop.id}")
                                ),
                                hapticFeedbackLevel = hapticFeedbackLevel
                            )
                        }

                        if (isLoadingOlderProposals) {
                            item(key = "loading_proposals_indicator") {
                                NogglesLoadingIndicator(
                                    label = "Loading older proposals",
                                    accentColor = colors.accent,
                                    textColor = colors.textSecondary
                                )
                            }
                        } else if (!hasMoreProposals && filteredProposals.isNotEmpty()) {
                            item(key = "end_proposals_indicator") {
                                GovernanceListEndFooter("All on-chain proposals loaded · ⌐◨-◨")
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            } else {
                if (candidates.isEmpty()) {
                    GovernanceEmptyState(
                        title = "No candidate proposals found",
                        subtitle = "Swipe down to refresh from Ethereum Mainnet",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        state = candidatesListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(candidates, key = { "cand_${it.slug}" }) { cand ->
                            GovernanceCandidateCard(cand = cand, context = context)
                        }

                        if (isLoadingOlderCandidates) {
                            item(key = "loading_candidates_indicator") {
                                NogglesLoadingIndicator(
                                    label = "Loading older candidates",
                                    accentColor = colors.accent,
                                    textColor = colors.textSecondary
                                )
                            }
                        } else if (!hasMoreCandidates && candidates.isNotEmpty()) {
                            item(key = "end_candidates_indicator") {
                                GovernanceListEndFooter("All candidate proposals loaded · ⌐◨-◨")
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GovernanceCandidateCard(
    cand: NounsCandidateUi,
    context: Context
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = colors.surface.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                width = 0.5.dp,
                color = colors.border.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Candidate",
                    style = typography.settingsItem,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                if (cand.isStale && cand.ageMarker.isNotEmpty()) {
                    Text(
                        text = cand.ageMarker,
                        style = typography.clock,
                        color = colors.textSecondary.copy(alpha = 0.5f)
                    )
                }
            }

            Text(
                text = cand.title,
                style = typography.settingsItem,
                color = colors.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            val shortProposer = if (cand.proposerFormatted.isNotBlank()) {
                cand.proposerFormatted
            } else if (cand.proposer.length >= 10) {
                "${cand.proposer.take(6)}...${cand.proposer.takeLast(4)}"
            } else cand.proposer

            if (shortProposer.isNotBlank()) {
                Text(
                    text = "Proposer: $shortProposer",
                    style = typography.clock,
                    color = colors.textSecondary.copy(alpha = 0.65f)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "View Candidate on nouns.wtf ->",
                style = typography.clock,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                modifier = Modifier.clickable {
                    openExternalUrl(context, NounsRepository.buildCandidateUrl(cand.proposer, cand.slug))
                }
            )
        }
    }
}

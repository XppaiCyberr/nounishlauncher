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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.data.LilDigestEventUi
import com.nounish.launcher.ui.governance.GovernanceEmptyState
import com.nounish.launcher.ui.governance.GovernanceFilterChipRow
import com.nounish.launcher.ui.governance.GovernanceListEndFooter
import com.nounish.launcher.ui.governance.NogglesLoadingIndicator
import com.nounish.launcher.ui.governance.NogglesRefreshButton
import com.nounish.launcher.ui.governance.openExternalUrl
import com.nounish.launcher.ui.theme.CryptoGreen
import com.nounish.launcher.ui.theme.CryptoRed
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.util.LauncherHaptic
import java.util.Locale

@Composable
fun LilDigestScreen(
    events: List<LilDigestEventUi>,
    isRefreshing: Boolean = false,
    isLoadingOlder: Boolean = false,
    hasMore: Boolean = true,
    hapticFeedbackLevel: String = "standard",
    onRefresh: () -> Unit,
    onLoadOlder: () -> Unit = {},
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var selectedFilter by remember { mutableStateOf("All") } // "All", "Votes", "Proposals", "Delegations"
    val listState = rememberLazyListState()

    val shouldLoadMore by remember(listState, isLoadingOlder, hasMore) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 2 && !isLoadingOlder && hasMore
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadOlder()
        }
    }

    BackHandler(onBack = onBack)

    val filteredEvents = remember(events, selectedFilter) {
        when (selectedFilter) {
            "All" -> events
            "Votes" -> events.filter { it.kind.equals("vote", ignoreCase = true) }
            "Proposals" -> events.filter {
                it.kind.equals("proposal-created", ignoreCase = true) ||
                    it.kind.equals("voting-started", ignoreCase = true) ||
                    it.kind.equals("closing-soon", ignoreCase = true)
            }
            "Delegations" -> events.filter { it.kind.equals("delegate", ignoreCase = true) }
            else -> events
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
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(8.dp))

            // Navigation Bar with Back Button, Title, and Refresh Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back to Home
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                            onBack()
                        }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = "<- Home",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Digest indicator dot
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            color = colors.accent,
                            shape = CircleShape
                        )
                )

                NogglesRefreshButton(
                    isRefreshing = isRefreshing,
                    hapticFeedbackLevel = hapticFeedbackLevel,
                    onRefresh = onRefresh,
                    compact = true
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact Title + External Link Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIL NOUNS DIGEST",
                    style = typography.clock,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    fontSize = 18.sp
                )

                Text(
                    text = "lilnouns.wtf/digest ↗",
                    style = typography.clock.copy(
                        fontSize = typography.clock.fontSize * 0.82f,
                        lineHeight = typography.clock.lineHeight * 0.82f
                    ),
                    color = colors.accent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable {
                            LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                            openExternalUrl(context, "https://lilnouns.wtf/digest")
                        }
                        .padding(vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact Filter Chips
            GovernanceFilterChipRow(
                filters = listOf("All", "Votes", "Proposals", "Delegations"),
                selected = selectedFilter,
                hapticFeedbackLevel = hapticFeedbackLevel,
                onSelect = { selectedFilter = it },
                compact = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Events Timeline List
            if (filteredEvents.isEmpty()) {
                GovernanceEmptyState(
                    title = if (events.isEmpty()) "No Lil Nouns digest events loaded" else "No events match \"$selectedFilter\"",
                    subtitle = "Swipe down to refresh from Lil Nouns Digest",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredEvents, key = { "digest_${it.id}" }) { event ->
                        LilDigestEventCard(
                            event = event,
                            context = context,
                            hapticFeedbackLevel = hapticFeedbackLevel
                        )
                    }

                    if (isLoadingOlder) {
                        item(key = "loading_older_digest") {
                            NogglesLoadingIndicator(
                                label = "Loading older digest events",
                                accentColor = colors.accent,
                                textColor = colors.textSecondary
                            )
                        }
                    } else if (!hasMore && events.isNotEmpty()) {
                        item(key = "end_digest_indicator") {
                            GovernanceListEndFooter("All Lil Nouns digest events loaded · ⌐◨-◨")
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LilDigestEventCard(
    event: LilDigestEventUi,
    context: Context,
    hapticFeedbackLevel: String
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val haptic = LocalHapticFeedback.current

    val metaStyle = typography.clock.copy(
        fontSize = typography.clock.fontSize * 0.80f,
        lineHeight = typography.clock.lineHeight * 0.80f
    )
    val titleStyle = typography.clock.copy(
        fontSize = typography.clock.fontSize * 0.93f,
        lineHeight = typography.clock.lineHeight * 0.88f
    )

    val (badgeText, badgeColor) = when (event.kind.lowercase(Locale.US)) {
        "vote" -> {
            val supportText = when (event.support) {
                1 -> "FOR"
                0 -> "AGAINST"
                2 -> "ABSTAIN"
                else -> "VOTE"
            }
            val color = when (event.support) {
                1 -> CryptoGreen
                0 -> CryptoRed
                else -> colors.textSecondary
            }
            supportText to color
        }
        "proposal-created" -> "NEW PROP" to CryptoGreen
        "voting-started" -> "ACTIVE" to colors.accent
        "closing-soon" -> "CLOSING" to CryptoRed.copy(alpha = 0.85f)
        "proposal-concluded" -> "CONCLUDED" to colors.textSecondary
        "delegate" -> {
            if (event.undelegated) "UNDELEGATE" to CryptoRed
            else "DELEGATE" to colors.accent
        }
        "auction-bid", "auction-created", "auction-settled" -> "AUCTION" to colors.accent
        else -> event.kind.uppercase(Locale.US) to colors.textSecondary
    }

    val targetUrl = when {
        event.href.isNotBlank() && event.href.startsWith("http") -> event.href
        event.href.isNotBlank() && event.href.startsWith("/") -> "https://lilnouns.wtf${event.href}"
        event.proposalId.isNotBlank() -> "https://lilnouns.wtf/vote/${event.proposalId}"
        else -> "https://lilnouns.wtf/digest"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                color = colors.surface.copy(alpha = 0.50f),
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = 0.5.dp,
                color = colors.border.copy(alpha = 0.35f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable {
                LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                openExternalUrl(context, targetUrl)
            }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Row 1: Compact Badge + Weight/Tokens + Time ↗
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = badgeColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(4.dp)
                            )
                            .border(
                                width = 0.5.dp,
                                color = badgeColor.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = metaStyle,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }

                    if (event.voteWeight != null && event.voteWeight > 0) {
                        Text(
                            text = "${event.voteWeight} votes",
                            style = metaStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = if (event.support == 1) CryptoGreen else if (event.support == 0) CryptoRed else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (event.nounIdsCount > 0) {
                        val nounTokenText = if (event.nounIds.isNotEmpty()) {
                            if (event.nounIds.size <= 3) {
                                "Lil #${event.nounIds.joinToString(", #")}"
                            } else {
                                "Lil #${event.nounIds.take(2).joinToString(", #")} +${event.nounIds.size - 2}"
                            }
                        } else {
                            "${event.nounIdsCount} Lil ${if (event.nounIdsCount == 1) "Noun" else "Nouns"}"
                        }
                        Text(
                            text = nounTokenText,
                            style = metaStyle,
                            color = colors.textSecondary.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val timeRight = if (event.timeAgoFormatted.isNotEmpty()) "${event.timeAgoFormatted} ↗" else "↗"
                Text(
                    text = timeRight,
                    style = metaStyle,
                    color = colors.textSecondary.copy(alpha = 0.55f),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            // Row 2: Proposal Title (single compact line)
            if (event.proposalTitle.isNotBlank()) {
                val fullTitle = if (event.proposalId.isNotBlank() && !event.proposalTitle.startsWith("#")) {
                    "#${event.proposalId} ${event.proposalTitle}"
                } else event.proposalTitle

                Text(
                    text = fullTitle,
                    style = titleStyle,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Row 3: Single-line Identity / From -> To
            val fromActor = if (event.actorFormatted.isNotBlank()) event.actorFormatted
                else if (event.actor.length >= 10) "${event.actor.take(6)}...${event.actor.takeLast(4)}"
                else event.actor

            val toCounterpart = if (event.counterpartFormatted.isNotBlank()) event.counterpartFormatted
                else if (event.counterpart.length >= 10) "${event.counterpart.take(6)}...${event.counterpart.takeLast(4)}"
                else event.counterpart

            val identityText = when (event.kind.lowercase(Locale.US)) {
                "delegate" -> buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                        append("From ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.SemiBold)) {
                        append(fromActor)
                    }
                    if (event.undelegated) {
                        withStyle(SpanStyle(color = CryptoRed, fontWeight = FontWeight.Medium)) {
                            append(" -> Undelegated")
                        }
                        if (toCounterpart.isNotBlank()) {
                            withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.65f))) {
                                append(" ($toCounterpart)")
                            }
                        }
                    } else if (toCounterpart.isNotBlank()) {
                        withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                            append(" -> ")
                        }
                        withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.SemiBold)) {
                            append(toCounterpart)
                        }
                    }
                }
                "vote" -> if (fromActor.isNotBlank()) buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                        append("Voter: ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                        append(fromActor)
                    }
                } else null
                "proposal-created" -> if (fromActor.isNotBlank()) buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                        append("Proposer: ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                        append(fromActor)
                    }
                } else null
                "transfer" -> if (fromActor.isNotBlank()) buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                        append(fromActor)
                    }
                    if (toCounterpart.isNotBlank()) {
                        withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                            append(" -> ")
                        }
                        withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                            append(toCounterpart)
                        }
                    }
                } else null
                "sale" -> if (fromActor.isNotBlank()) buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                        append("Buyer: ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                        append(fromActor)
                    }
                } else null
                "mint" -> if (fromActor.isNotBlank()) buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                        append("Minter: ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                        append(fromActor)
                    }
                } else null
                else -> if (fromActor.isNotBlank()) buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary.copy(alpha = 0.6f))) {
                        append("Account: ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                        append(fromActor)
                    }
                } else null
            }

            if (identityText != null) {
                Text(
                    text = identityText,
                    style = metaStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

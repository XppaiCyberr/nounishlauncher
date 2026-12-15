package com.nounish.launcher.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.data.NounsAuctionUi
import com.nounish.launcher.data.NounsAvatar
import com.nounish.launcher.data.NounsCandidateUi
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.data.NounsRepository
import com.nounish.launcher.model.PassiveNote
import com.nounish.launcher.ui.theme.CryptoGreen
import com.nounish.launcher.ui.theme.CryptoRed
import com.nounish.launcher.ui.theme.LauncherTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@Composable
fun PassiveNoteCard(
    note: PassiveNote,
    onClick: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    Column(
        modifier = Modifier
            .widthIn(max = 205.dp)
            .clickable { onClick() },
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = note.title,
            style = typography.clock,
            fontWeight = FontWeight.Bold,
            color = colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = note.body,
            style = typography.clock,
            color = colors.textSecondary.copy(alpha = 0.7f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        if (note.attribution.isNotEmpty()) {
            Text(
                text = note.attribution,
                style = typography.clock.copy(fontSize = 10.sp),
                color = colors.textSecondary.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun NounsSectionContent(
    activeNounsSub: String,
    auction: NounsAuctionUi?,
    showAuctionImage: Boolean = true,
    proposals: List<NounsProposalUi>,
    candidates: List<NounsCandidateUi>,
    maxCount: Int,
    compact: Boolean
) {
    AnimatedContent(
        targetState = activeNounsSub,
        transitionSpec = {
            (slideInHorizontally(tween(250)) { it / 3 } + fadeIn(tween(200)))
                .togetherWith(slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(150)))
        },
        label = "nounsSubContentTransition"
    ) { sub ->
        when (sub) {
            "auction" -> {
                if (auction != null) {
                    NounsAuctionCard(
                        auction = auction,
                        showImage = showAuctionImage,
                        compact = compact
                    )
                } else {
                    NounsProposalList(
                        proposals = proposals,
                        maxCount = maxCount,
                        compact = compact
                    )
                }
            }
            "candidates" -> {
                NounsCandidateList(
                    candidates = candidates,
                    maxCount = maxCount,
                    compact = compact
                )
            }
            else -> {
                NounsProposalList(
                    proposals = proposals,
                    maxCount = maxCount,
                    compact = compact
                )
            }
        }
    }
}

@Composable
private fun NounsAuctionCard(
    auction: NounsAuctionUi,
    showImage: Boolean = true,
    compact: Boolean = false
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    var showDetails by remember { mutableStateOf(false) }
    var currentClient by remember(auction.nounId) {
        mutableStateOf(NounsRepository.getRandomAuctionClient())
    }

    val liveTimeLeft = rememberAuctionTimeLeft(auction.endTime, auction.settled)

    Column(
        modifier = Modifier
            .clickable {
                showDetails = !showDetails
                if (showDetails) {
                    currentClient = NounsRepository.getRandomAuctionClient()
                }
            }
            .graphicsLayer {
                alpha = if (auction.isStale) 0.55f else 1.0f
            }
            .padding(vertical = 1.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            if (showImage) {
                NounsAvatar(
                    nounId = auction.nounId,
                    size = if (compact) 28.dp else 34.dp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Noun #${auction.nounId}",
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )

                    Text(
                        text = auction.amountFormatted,
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        color = if (auction.amountEth > 0.0) CryptoGreen else colors.textSecondary
                    )
                }

                val timeColor = if (auction.settled || liveTimeLeft == "Auction ended") {
                    CryptoRed.copy(alpha = 0.8f)
                } else {
                    colors.textSecondary.copy(alpha = 0.7f)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = liveTimeLeft,
                        style = typography.clock.copy(fontSize = 10.sp),
                        fontWeight = if (!auction.settled && liveTimeLeft != "Auction ended") FontWeight.Medium else FontWeight.Normal,
                        color = timeColor
                    )

                    if (auction.isStale && auction.ageMarker.isNotEmpty()) {
                        Text(
                            text = auction.ageMarker,
                            style = typography.clock.copy(fontSize = 9.sp),
                            color = colors.textSecondary.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }

        if (showDetails) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp, start = if (showImage) (if (compact) 34.dp else 40.dp) else 0.dp)
            ) {
                if (showImage) {
                    NounsAvatar(
                        nounId = auction.nounId,
                        size = if (compact) 44.dp else 52.dp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "High Bidder: ${auction.bidderFormatted}",
                        style = typography.clock,
                        color = colors.textSecondary.copy(alpha = 0.6f)
                    )

                    Text(
                        text = "Bid on ${currentClient.name} ↗",
                        style = typography.clock,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.clickable {
                            try {
                                val uri = Uri.parse(currentClient.buildUrl(auction.nounId))
                                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NounsProposalList(
    proposals: List<NounsProposalUi>,
    maxCount: Int = 3,
    compact: Boolean = false
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current

    val limit = if (compact) (maxCount - 1).coerceAtLeast(2) else maxCount

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        proposals.take(limit).forEach { prop ->
            var showDetails by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .clickable { showDetails = !showDetails }
                    .graphicsLayer {
                        alpha = if (prop.isStale) 0.55f else 1.0f
                    }
                    .padding(vertical = 1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
                ) {
                    Text(
                        text = "#${prop.id}",
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )

                    Text(
                        text = prop.title,
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    val statusColor = when (prop.statusLabel.lowercase(Locale.US)) {
                        "active", "executed" -> CryptoGreen
                        "defeated", "canceled", "vetoed" -> CryptoRed.copy(alpha = 0.7f)
                        "succeeded", "queued" -> colors.textPrimary
                        else -> colors.textSecondary.copy(alpha = 0.6f)
                    }

                    Text(
                        text = prop.statusLabel,
                        style = typography.priceLabel,
                        fontWeight = if (prop.statusLabel.equals("Active", ignoreCase = true)) FontWeight.Bold else FontWeight.Normal,
                        color = statusColor
                    )

                    if (prop.isStale && prop.ageMarker.isNotEmpty()) {
                        Text(
                            text = prop.ageMarker,
                            style = typography.priceLabel,
                            color = colors.textSecondary.copy(alpha = 0.6f)
                        )
                    }
                }

                if (showDetails) {
                    val shortProposer = if (prop.proposerFormatted.isNotBlank()) {
                        prop.proposerFormatted
                    } else if (prop.proposer.length >= 10) {
                        "${prop.proposer.take(6)}...${prop.proposer.takeLast(4)}"
                    } else prop.proposer

                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (shortProposer.isNotBlank()) {
                            Text(
                                text = "By: $shortProposer",
                                style = typography.clock,
                                color = colors.textSecondary.copy(alpha = 0.6f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "For: ${prop.forVotes}  ·  Against: ${prop.againstVotes}  ·  Quorum: ${prop.quorum}",
                                style = typography.clock,
                                color = colors.textSecondary.copy(alpha = 0.6f)
                            )

                            Text(
                                text = "Vote ↗",
                                style = typography.clock,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                modifier = Modifier.clickable {
                                    try {
                                        val uri = Uri.parse("https://nouns.wtf/vote/${prop.id}")
                                        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NounsCandidateList(
    candidates: List<NounsCandidateUi>,
    maxCount: Int = 3,
    compact: Boolean = false
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current

    val limit = if (compact) (maxCount - 1).coerceAtLeast(2) else maxCount

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        candidates.take(limit).forEach { cand ->
            var showDetails by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .clickable { showDetails = !showDetails }
                    .graphicsLayer {
                        alpha = if (cand.isStale) 0.55f else 1.0f
                    }
                    .padding(vertical = 1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
                ) {
                    Text(
                        text = "Draft",
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary.copy(alpha = 0.7f)
                    )

                    Text(
                        text = cand.title,
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Text(
                        text = "Candidate",
                        style = typography.priceLabel,
                        color = colors.textSecondary.copy(alpha = 0.6f)
                    )

                    if (cand.isStale && cand.ageMarker.isNotEmpty()) {
                        Text(
                            text = cand.ageMarker,
                            style = typography.priceLabel,
                            color = colors.textSecondary.copy(alpha = 0.6f)
                        )
                    }
                }

                if (showDetails) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        val shortProposer = if (cand.proposerFormatted.isNotBlank()) {
                            cand.proposerFormatted
                        } else if (cand.proposer.length >= 10) {
                            "${cand.proposer.take(6)}...${cand.proposer.takeLast(4)}"
                        } else cand.proposer

                        Text(
                            text = "By: $shortProposer",
                            style = typography.clock,
                            color = colors.textSecondary.copy(alpha = 0.6f)
                        )

                        Text(
                            text = "Candidate ↗",
                            style = typography.clock,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            modifier = Modifier.clickable {
                                try {
                                    val url = "https://nouns.wtf/candidates/${cand.proposer.lowercase(Locale.US)}-${cand.slug}"
                                    val uri = Uri.parse(url)
                                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NounishRefreshIndicator(
    isRefreshing: Boolean,
    pullDistancePx: Float,
    pullThresholdPx: Float = 160f,
    modifier: Modifier = Modifier
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    var showUpdatedState by remember { mutableStateOf(false) }
    var prevRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && prevRefreshing) {
            showUpdatedState = true
            delay(400L)
            showUpdatedState = false
        }
        prevRefreshing = isRefreshing
    }

    val pullProgress = (pullDistancePx / pullThresholdPx).coerceIn(0f, 1f)

    val targetHeight = when {
        isRefreshing || showUpdatedState -> 56.dp
        pullDistancePx > 0f -> (pullProgress * 56f).dp
        else -> 0.dp
    }

    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "refreshHeight"
    )

    if (animatedHeight > 2.dp) {
        val infiniteTransition = rememberInfiniteTransition(label = "RefreshBreathing")
        val breathScale by infiniteTransition.animateFloat(
            initialValue = 0.93f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathScale"
        )
        val breathAlpha by infiniteTransition.animateFloat(
            initialValue = 0.60f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathAlpha"
        )

        var typingIndex by remember { mutableIntStateOf(3) }
        var dotCount by remember { mutableIntStateOf(0) }

        LaunchedEffect(isRefreshing) {
            if (isRefreshing) {
                while (isActive) {
                    for (i in 0..3) {
                        typingIndex = i
                        delay(100L)
                    }
                    for (d in 0..2) {
                        dotCount = (dotCount + 1) % 4
                        delay(220L)
                    }
                }
            } else {
                typingIndex = 3
                dotCount = 0
            }
        }

        val glassesText = when {
            showUpdatedState -> "⌐◨-◨"
            isRefreshing -> when (typingIndex) {
                0 -> "⌐"
                1 -> "⌐◨"
                2 -> "⌐◨-"
                else -> "⌐◨-◨"
            }
            pullProgress < 0.25f -> "⌐"
            pullProgress < 0.50f -> "⌐◨"
            pullProgress < 0.75f -> "⌐◨-"
            else -> "⌐◨-◨"
        }

        val subText = when {
            showUpdatedState -> "updated"
            isRefreshing -> "refreshing${".".repeat(dotCount)}"
            pullProgress >= 1.0f -> "release to refresh"
            else -> "pull to refresh"
        }

        val currentScale = if (isRefreshing) breathScale else (0.75f + pullProgress * 0.25f)
        val currentAlpha = if (isRefreshing) breathAlpha else (0.3f + pullProgress * 0.7f)

        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .padding(top = 6.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = glassesText,
                    style = typography.drawerItem.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    ),
                    color = colors.accent,
                    modifier = Modifier.graphicsLayer {
                        scaleX = currentScale
                        scaleY = currentScale
                        alpha = currentAlpha
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subText,
                    style = typography.clock.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = if (showUpdatedState) CryptoGreen else colors.textSecondary.copy(alpha = 0.75f)
                )
            }
        }
    }
}

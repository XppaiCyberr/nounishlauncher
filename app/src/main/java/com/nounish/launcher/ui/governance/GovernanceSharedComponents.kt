package com.nounish.launcher.ui.governance

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.ui.theme.CryptoGreen
import com.nounish.launcher.ui.theme.CryptoRed
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.util.LauncherHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

data class ProposalActionLink(
    val label: String,
    val url: String,
    val isPrimary: Boolean = false
)

fun filterGovernanceProposals(
    proposals: List<NounsProposalUi>,
    filter: String
): List<NounsProposalUi> = when (filter) {
    "All" -> proposals
    "Active" -> proposals.filter { it.statusLabel.equals("Active", ignoreCase = true) }
    "Defeated" -> proposals.filter {
        it.statusLabel.equals("Defeated", ignoreCase = true) ||
            it.statusLabel.equals("Canceled", ignoreCase = true) ||
            it.statusLabel.equals("Vetoed", ignoreCase = true)
    }
    "Executed" -> proposals.filter { it.statusLabel.equals("Executed", ignoreCase = true) }
    else -> proposals
}

fun openExternalUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

@Composable
fun NogglesRefreshButton(
    isRefreshing: Boolean,
    hapticFeedbackLevel: String,
    onRefresh: () -> Unit,
    compact: Boolean = false
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val haptic = LocalHapticFeedback.current
    val spacing = if (compact) 4.dp else 5.dp
    val vPad = if (compact) 2.dp else 4.dp

    if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "NogglesRefreshBreathing")
        val breathAlpha by infiniteTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "refreshBreathAlpha"
        )

        var typingIndex by remember { mutableIntStateOf(3) }
        LaunchedEffect(Unit) {
            while (isActive) {
                for (i in 0..3) {
                    typingIndex = i
                    delay(120L)
                }
                delay(300L)
            }
        }

        val glasses = when (typingIndex) {
            0 -> "⌐"
            1 -> "⌐◨"
            2 -> "⌐◨-"
            else -> "⌐◨-◨"
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.padding(vertical = vPad, horizontal = 2.dp)
        ) {
            Text(
                text = "Syncing...",
                style = typography.priceLabel,
                color = colors.accent,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = glasses,
                style = typography.priceLabel,
                color = colors.accent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer { alpha = breathAlpha }
            )
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                    onRefresh()
                }
                .padding(vertical = vPad, horizontal = 2.dp)
        ) {
            Text(
                text = "Refresh",
                style = typography.priceLabel,
                color = colors.textSecondary.copy(alpha = 0.85f),
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "⌐◨-◨",
                style = typography.priceLabel,
                color = colors.accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun NogglesLoadingIndicator(
    label: String,
    accentColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "nogglesLoading")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nogglesBreathScale"
    )
    val breathAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nogglesBreathAlpha"
    )

    var typingIndex by remember { mutableIntStateOf(3) }
    var dotCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (isActive) {
            for (i in 0..3) {
                typingIndex = i
                delay(110L)
            }
            for (d in 0..3) {
                dotCount = (dotCount + 1) % 4
                delay(220L)
            }
        }
    }

    val glassesText = when (typingIndex) {
        0 -> "⌐"
        1 -> "⌐◨"
        2 -> "⌐◨-"
        else -> "⌐◨-◨"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = glassesText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                modifier = Modifier.graphicsLayer {
                    scaleX = breathScale
                    scaleY = breathScale
                    alpha = breathAlpha
                }
            )
            Text(
                text = "$label${".".repeat(dotCount)}",
                fontSize = 13.sp,
                color = textColor.copy(alpha = 0.75f),
                fontWeight = FontWeight.Normal
            )
        }
    }
}

@Composable
fun GovernancePillButton(
    label: String,
    selected: Boolean,
    hapticFeedbackLevel: String,
    onClick: (() -> Unit)? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .background(
                color = if (selected) colors.accent.copy(alpha = 0.15f) else colors.surface.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp)
            )
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) colors.accent else colors.border.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp)
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable {
                        LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = typography.priceLabel,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) colors.textPrimary else colors.textSecondary
        )
    }
}

@Composable
fun GovernanceFilterChipRow(
    filters: List<String>,
    selected: String,
    hapticFeedbackLevel: String,
    onSelect: (String) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val haptic = LocalHapticFeedback.current
    val chipStyle = if (compact) {
        typography.clock.copy(
            fontSize = typography.clock.fontSize * 0.82f,
            lineHeight = typography.clock.lineHeight * 0.82f
        )
    } else {
        typography.clock
    }
    val shape = RoundedCornerShape(if (compact) 6.dp else 8.dp)

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(filters) { filter ->
            val isSelected = (selected == filter)
            Box(
                modifier = Modifier
                    .background(
                        color = if (isSelected) colors.textPrimary.copy(alpha = 0.12f) else Color.Transparent,
                        shape = shape
                    )
                    .border(
                        width = 0.5.dp,
                        color = if (isSelected) colors.textPrimary.copy(alpha = 0.4f) else colors.border.copy(alpha = 0.2f),
                        shape = shape
                    )
                    .clickable {
                        LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                        onSelect(filter)
                    }
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 3.dp else 4.dp)
            ) {
                Text(
                    text = filter,
                    style = chipStyle,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
fun GovernanceProposalCard(
    prop: NounsProposalUi,
    actionLinks: List<ProposalActionLink>,
    hapticFeedbackLevel: String
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val statusColor = when (prop.statusLabel.lowercase(Locale.US)) {
        "active", "executed" -> CryptoGreen
        "defeated", "canceled", "vetoed" -> CryptoRed.copy(alpha = 0.85f)
        "succeeded", "queued" -> colors.textPrimary
        else -> colors.textSecondary.copy(alpha = 0.7f)
    }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "#${prop.id}",
                        style = typography.settingsItem,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )

                    Box(
                        modifier = Modifier
                            .background(
                                color = statusColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .border(
                                width = 0.5.dp,
                                color = statusColor.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = prop.statusLabel,
                            style = typography.clock,
                            fontWeight = if (prop.statusLabel.equals("Active", ignoreCase = true)) FontWeight.Bold else FontWeight.Medium,
                            color = statusColor
                        )
                    }
                }

                if (prop.isStale && prop.ageMarker.isNotEmpty()) {
                    Text(
                        text = prop.ageMarker,
                        style = typography.clock,
                        color = colors.textSecondary.copy(alpha = 0.5f)
                    )
                }
            }

            Text(
                text = prop.title,
                style = typography.settingsItem,
                color = colors.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            val shortProposer = if (prop.proposerFormatted.isNotBlank()) {
                prop.proposerFormatted
            } else if (prop.proposer.length >= 10) {
                "${prop.proposer.take(6)}...${prop.proposer.takeLast(4)}"
            } else prop.proposer

            if (shortProposer.isNotBlank()) {
                Text(
                    text = "Proposer: $shortProposer",
                    style = typography.clock,
                    color = colors.textSecondary.copy(alpha = 0.65f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "For: ${prop.forVotes}",
                    style = typography.clock,
                    fontWeight = FontWeight.SemiBold,
                    color = CryptoGreen
                )
                Text(
                    text = "Against: ${prop.againstVotes}",
                    style = typography.clock,
                    fontWeight = FontWeight.SemiBold,
                    color = CryptoRed
                )
                Text(
                    text = "Abstain: ${prop.abstainVotes}",
                    style = typography.clock,
                    color = colors.textSecondary.copy(alpha = 0.6f)
                )
                Text(
                    text = "Quorum: ${prop.quorum}",
                    style = typography.clock,
                    color = colors.textSecondary.copy(alpha = 0.6f)
                )
            }

            val totalVotes = (prop.forVotes + prop.againstVotes).coerceAtLeast(0)
            if (totalVotes > 0) {
                val forRatio = prop.forVotes.toFloat() / totalVotes.toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(CryptoRed.copy(alpha = 0.4f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(forRatio)
                            .height(3.5.dp)
                            .background(CryptoGreen)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actionLinks.forEach { link ->
                    Text(
                        text = link.label,
                        style = typography.clock,
                        fontWeight = if (link.isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (link.isPrimary) colors.accent else colors.textSecondary.copy(alpha = 0.75f),
                        modifier = Modifier.clickable {
                            LauncherHaptic.performTick(haptic, hapticFeedbackLevel)
                            openExternalUrl(context, link.url)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun GovernanceEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isLoading) {
                NogglesLoadingIndicator(
                    label = title,
                    accentColor = colors.accent,
                    textColor = colors.textSecondary
                )
            } else {
                Text(text = title, style = typography.drawerItem, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = subtitle, style = typography.priceLabel, color = colors.textSecondary.copy(alpha = 0.5f))
                if (actionLabel != null && onAction != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = actionLabel,
                        style = typography.priceLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        modifier = Modifier
                            .border(
                                width = 0.5.dp,
                                color = colors.accent.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable(onClick = onAction)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GovernanceListEndFooter(text: String) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = typography.priceLabel,
            color = colors.textSecondary.copy(alpha = 0.5f)
        )
    }
}

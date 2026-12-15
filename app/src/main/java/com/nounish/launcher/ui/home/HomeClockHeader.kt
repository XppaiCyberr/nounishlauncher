package com.nounish.launcher.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.NounsAuctionUi
import com.nounish.launcher.data.NounsAvatar
import com.nounish.launcher.data.NounsRepository
import com.nounish.launcher.ui.theme.CryptoRed
import com.nounish.launcher.ui.theme.LauncherTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Computes the exact delay until the next clock boundary so the clock only
 * recomposes once per minute when seconds are hidden (or once per second when shown).
 */
fun computeClockTickDelayMs(nowMillis: Long, showSeconds: Boolean): Long {
    val period = if (showSeconds) 1_000L else 60_000L
    val remainder = nowMillis % period
    val delayMs = period - remainder
    return delayMs.coerceIn(50L, period)
}

/**
 * Computes the optimal tick delay for an auction countdown:
 * - null when settled or ended (no unnecessary ticks)
 * - aligned to minute boundary when > 1 hour remains (`Xh Ym left`)
 * - aligned to 1 second when <= 1 hour remains (`Xm Ys left` / `Xs left`)
 */
fun computeAuctionTickDelayMs(endTimeSeconds: Long, settled: Boolean, nowMillis: Long): Long? {
    if (settled) return null
    val remainingMillis = (endTimeSeconds * 1_000L) - nowMillis
    if (remainingMillis <= 0L) return null

    val remainingSeconds = remainingMillis / 1_000L
    return if (remainingSeconds > 3_600L) {
        val untilOneHourMark = remainingMillis - 3_600_000L
        val untilMinuteFlip = (remainingMillis % 60_000L) + 1_000L
        minOf(untilOneHourMark, untilMinuteFlip).coerceIn(1_000L, 60_000L)
    } else {
        (1_000L - (nowMillis % 1_000L)).coerceIn(50L, 1_000L)
    }
}

@Composable
fun rememberAuctionTimeLeft(endTimeSeconds: Long, settled: Boolean): String {
    var nowMillis by remember(endTimeSeconds, settled) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(endTimeSeconds, settled) {
        while (isActive) {
            val now = System.currentTimeMillis()
            nowMillis = now
            val nextDelay = computeAuctionTickDelayMs(endTimeSeconds, settled, now) ?: break
            delay(nextDelay)
        }
    }

    return remember(endTimeSeconds, settled, nowMillis) {
        NounsRepository.formatTimeLeft(endTimeSeconds, settled, nowMillis)
    }
}

/**
 * Isolated clock & date composable so time ticks never trigger recomposition
 * of the surrounding HomeScreen market lists or pinned apps.
 */
@Composable
fun HomeClockAndDate(
    showClock: Boolean,
    showDate: Boolean,
    clockTimeFormat: String,
    showClockSeconds: Boolean,
    dateFormatPattern: String,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val locale = Locale.getDefault()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(showClock, showDate, showClockSeconds) {
        if (!showClock && !showDate) return@LaunchedEffect
        while (isActive) {
            val now = System.currentTimeMillis()
            nowMillis = now
            delay(computeClockTickDelayMs(now, showClockSeconds))
        }
    }

    val timePattern = remember(clockTimeFormat, showClockSeconds, context) {
        val is24 = when (clockTimeFormat) {
            "24h" -> true
            "12h", "12h_no_am_pm" -> false
            else -> android.text.format.DateFormat.is24HourFormat(context)
        }
        when {
            is24 && showClockSeconds -> "HH:mm:ss"
            is24 -> "HH:mm"
            clockTimeFormat == "12h_no_am_pm" && showClockSeconds -> "h:mm:ss"
            clockTimeFormat == "12h_no_am_pm" -> "h:mm"
            showClockSeconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
    }

    val timeFormatter = remember(timePattern, locale) {
        SimpleDateFormat(timePattern, locale)
    }

    val dateFormatter = remember(dateFormatPattern, locale) {
        try {
            SimpleDateFormat(dateFormatPattern, locale)
        } catch (_: Exception) {
            SimpleDateFormat("EEEE, d MMMM", locale)
        }
    }

    val dateObj = remember(nowMillis) { Date(nowMillis) }
    val formattedTime = remember(dateObj, timeFormatter) { timeFormatter.format(dateObj) }
    val formattedDate = remember(dateObj, dateFormatter) { dateFormatter.format(dateObj) }

    Column(
        modifier = modifier.combinedClickable(
            onClick = {
                try {
                    val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(clockIntent)
                } catch (_: Exception) {}
            },
            onLongClick = onLongClick
        )
    ) {
        if (showClock) {
            Text(
                text = formattedTime,
                style = typography.clock,
                color = colors.textSecondary
            )
        }
        if (showDate) {
            Text(
                text = formattedDate,
                style = typography.clock,
                color = colors.textSecondary.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun IntegratedNounsAuction(
    auction: NounsAuctionUi,
    showImage: Boolean = true,
    alignment: Alignment.Horizontal = Alignment.End
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val density = LocalDensity.current
    val lineHeightDp = with(density) { typography.clock.lineHeight.toDp() }
    val avatarSizeDp = with(density) { typography.clock.fontSize.toDp().coerceAtLeast(14.dp) }
    var showBidderDetails by remember { mutableStateOf(false) }
    var currentClient by remember(auction.nounId) {
        mutableStateOf(NounsRepository.getRandomAuctionClient())
    }

    val liveTimeLeft = rememberAuctionTimeLeft(auction.endTime, auction.settled)

    val timeColor = if (auction.settled || liveTimeLeft == "Auction ended") {
        CryptoRed.copy(alpha = 0.85f)
    } else {
        colors.textSecondary.copy(alpha = 0.7f)
    }

    Column(
        modifier = Modifier.clickable {
            showBidderDetails = !showBidderDetails
            if (showBidderDetails) {
                currentClient = NounsRepository.getRandomAuctionClient()
            }
        },
        horizontalAlignment = alignment
    ) {
        Row(
            modifier = Modifier.height(lineHeightDp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (alignment == Alignment.End) Arrangement.End else Arrangement.Start
        ) {
            if (showImage && alignment == Alignment.Start) {
                NounsAvatar(
                    nounId = auction.nounId,
                    size = avatarSizeDp,
                    showBorder = false
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            Text(
                text = "Noun #${auction.nounId} · ${auction.amountFormatted}",
                style = typography.clock,
                color = colors.textSecondary
            )

            if (showImage && alignment == Alignment.End) {
                Spacer(modifier = Modifier.width(6.dp))
                NounsAvatar(
                    nounId = auction.nounId,
                    size = avatarSizeDp,
                    showBorder = false
                )
            }
        }

        Row(
            modifier = Modifier.height(lineHeightDp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (alignment == Alignment.End) Arrangement.End else Arrangement.Start
        ) {
            Text(
                text = liveTimeLeft,
                style = typography.clock,
                color = timeColor
            )

            if (auction.isStale && auction.ageMarker.isNotEmpty()) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "· ${auction.ageMarker}",
                    style = typography.clock,
                    color = colors.textSecondary.copy(alpha = 0.5f)
                )
            }
        }

        if (showBidderDetails) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Bidder: ${auction.bidderFormatted}",
                style = typography.clock,
                color = colors.textSecondary.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(1.dp))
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

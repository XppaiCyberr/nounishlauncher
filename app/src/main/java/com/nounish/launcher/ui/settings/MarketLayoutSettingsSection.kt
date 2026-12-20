package com.nounish.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.LauncherSettings

@Composable
fun MarketLayoutSettingsSection(
    settings: LauncherSettings,
    onAction: (SettingsAction) -> Unit,
    focusItemKey: String? = null
) {
    val listState = rememberLazyListState()
    var showCurrencyFormatDialog by remember { mutableStateOf(false) }
    val tracker = SettingsFocusTracker(focusItemKey)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tracker.track("separate_market")
        item {
            SettingsSwitchRow(
                title = "Separate home widgets",
                subtitle = if (settings.separateMarketViews) "Display active widgets simultaneously (maximize screen space)" else "Rotate between widgets in a single carousel",
                checked = settings.separateMarketViews,
                onCheckedChange = { onAction(SettingsAction.ToggleSeparateMarketViews(it)) }
            )
        }

        if (settings.separateMarketViews) {
            tracker.track("separated_layout")
            item {
                SettingsActionRow(
                    title = "Separated widget layout",
                    subtitle = if (settings.separatedMarketLayout == "side_by_side") "Multi-column (Side by side)" else "Stacked vertically",
                    onClick = {
                        val next = if (settings.separatedMarketLayout == "side_by_side") "stacked" else "side_by_side"
                        onAction(SettingsAction.UpdateSeparatedMarketLayout(next))
                    }
                )
            }
        } else {
            tracker.track("carousel_rotate")
            item {
                SettingsSwitchRow(
                    title = "Auto-rotate market carousel",
                    subtitle = if (settings.marketCarouselAutoRotate) "Slideshow alternates between active widgets" else "Manual tap to switch",
                    checked = settings.marketCarouselAutoRotate,
                    onCheckedChange = { onAction(SettingsAction.ToggleMarketCarouselAutoRotate(it)) }
                )
            }

            tracker.track("carousel_transition")
            item {
                SettingsActionRow(
                    title = "Carousel transition",
                    subtitle = if (settings.marketCarouselTransition == "slide") "Slide transition" else "Crossfade transition",
                    onClick = {
                        val next = if (settings.marketCarouselTransition == "slide") "crossfade" else "slide"
                        onAction(SettingsAction.UpdateMarketCarouselTransition(next))
                    }
                )
            }

            tracker.track("carousel_interval")
            item {
                SettingsActionRow(
                    title = "Carousel slide interval",
                    subtitle = "${settings.marketCarouselIntervalSeconds} seconds",
                    onClick = {
                        val next = when (settings.marketCarouselIntervalSeconds) {
                            5 -> 7
                            7 -> 10
                            10 -> 15
                            else -> 5
                        }
                        onAction(SettingsAction.UpdateMarketCarouselInterval(next))
                    }
                )
            }
        }

        tracker.track("currency_format")
        item {
            val currencyFormatLabel = when (settings.marketCurrencyFormat) {
                "prefix" -> "Prefix (USDT 68,450 · IDR 9,850)"
                "none" -> "None (Raw numbers only)"
                else -> "Suffix (68,450 USDT · 9,850 IDR)"
            }
            SettingsActionRow(
                title = "Currency format",
                subtitle = currencyFormatLabel,
                onClick = { showCurrencyFormatDialog = true }
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    LaunchedEffect(focusItemKey, tracker.targetIndex) {
        if (focusItemKey != null && tracker.targetIndex >= 0) {
            listState.animateScrollToItem(tracker.targetIndex)
        }
    }

    if (showCurrencyFormatDialog) {
        SettingsOptionDialog(
            title = "Currency Format",
            options = listOf(
                "suffix" to "Suffix (68,450 USDT · 9,850 IDR)",
                "prefix" to "Prefix (USDT 68,450 · IDR 9,850)",
                "none" to "None (Raw numbers only)"
            ),
            isSelected = { it == settings.marketCurrencyFormat },
            onSelect = { onAction(SettingsAction.UpdateMarketCurrencyFormat(it)) },
            onDismiss = { showCurrencyFormatDialog = false },
            listHeight = 180.dp
        )
    }
}

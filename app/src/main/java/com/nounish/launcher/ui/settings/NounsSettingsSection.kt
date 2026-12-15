package com.nounish.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.LauncherSettings

@Composable
fun NounsSettingsSection(
    settings: LauncherSettings,
    onAction: (SettingsAction) -> Unit
) {
    var showAuctionPositionDialog by remember { mutableStateOf(false) }
    var showDisplayModeDialog by remember { mutableStateOf(false) }
    var showMaxCountDialog by remember { mutableStateOf(false) }
    var showStatusFilterDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            SettingsSwitchRow(
                title = "Show Nouns live auction",
                subtitle = if (settings.showNounsAuction) "Display live auction, bid, and countdown on Home" else "Disabled",
                checked = settings.showNounsAuction,
                onCheckedChange = { onAction(SettingsAction.ToggleShowNounsAuction(it)) }
            )
        }

        if (settings.showNounsAuction) {
            item {
                val posLabel = if (settings.nounsAuctionPosition == "below_clock") "Below clock" else "Top right (Default)"
                SettingsActionRow(
                    title = "Auction widget position",
                    subtitle = posLabel,
                    onClick = { showAuctionPositionDialog = true }
                )
            }

            item {
                SettingsSwitchRow(
                    title = "Show Noun auction image",
                    subtitle = if (settings.showNounsAuctionImage) "Display pixel art avatar from noun.pics" else "Text only",
                    checked = settings.showNounsAuctionImage,
                    onCheckedChange = { onAction(SettingsAction.ToggleShowNounsAuctionImage(it)) }
                )
            }
        }

        item {
            SettingsSwitchRow(
                title = "Show Nouns DAO feed",
                subtitle = if (settings.showHomeNouns) "Display live governance proposals and candidates on Home" else "Disabled",
                checked = settings.showHomeNouns,
                onCheckedChange = { onAction(SettingsAction.ToggleShowHomeNouns(it)) }
            )
        }

        if (settings.showHomeNouns) {
            item {
                val modeLabel = when (settings.nounsDisplayMode) {
                    "auction" -> "Auction only"
                    "proposals" -> "Proposals only"
                    "candidates" -> "Candidates only"
                    else -> "Auto Rotate (Auction, Proposals & Candidates)"
                }
                SettingsActionRow(
                    title = "Nouns display mode",
                    subtitle = modeLabel,
                    onClick = { showDisplayModeDialog = true }
                )
            }

            item {
                SettingsActionRow(
                    title = "Items to display",
                    subtitle = "${settings.nounsMaxDisplayCount} items",
                    onClick = { showMaxCountDialog = true }
                )
            }

            if (settings.nounsDisplayMode != "candidates" && settings.nounsDisplayMode != "auction") {
                item {
                    SettingsActionRow(
                        title = "Proposal status filter",
                        subtitle = settings.nounsStatusFilter,
                        onClick = { showStatusFilterDialog = true }
                    )
                }
            }
        }

        item {
            SettingsSwitchRow(
                title = "Second home screen (Governance)",
                subtitle = if (settings.enableGovernanceScreen) "Swipe left on Home to view full-screen proposals" else "Disabled",
                checked = settings.enableGovernanceScreen,
                onCheckedChange = { onAction(SettingsAction.ToggleEnableGovernanceScreen(it)) }
            )
        }

        item {
            SettingsSwitchRow(
                title = "Third home screen (Lil Nouns DAO)",
                subtitle = if (settings.enableLilGovernanceScreen) "Swipe left on Nouns Governance to view Lil Nouns proposals" else "Disabled",
                checked = settings.enableLilGovernanceScreen,
                onCheckedChange = { onAction(SettingsAction.ToggleEnableLilGovernanceScreen(it)) }
            )
        }

        item {
            SettingsSwitchRow(
                title = "Swipe right gesture (Lil Nouns Digest)",
                subtitle = if (settings.enableLilDigestScreen) "Swipe right on Home to view live Lil Nouns activity timeline" else "Disabled",
                checked = settings.enableLilDigestScreen,
                onCheckedChange = { onAction(SettingsAction.ToggleEnableLilDigestScreen(it)) }
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showAuctionPositionDialog) {
        SettingsOptionDialog(
            title = "Auction Widget Position",
            options = listOf("top_right" to "Top right (Default)", "below_clock" to "Below clock"),
            isSelected = { it == settings.nounsAuctionPosition },
            onSelect = { onAction(SettingsAction.UpdateNounsAuctionPosition(it)) },
            onDismiss = { showAuctionPositionDialog = false },
            listHeight = 130.dp
        )
    }

    if (showDisplayModeDialog) {
        SettingsOptionDialog(
            title = "Nouns Display Mode",
            options = listOf(
                "auto_rotate" to "Auto Rotate (Auction, Proposals & Candidates)",
                "auction" to "Auction only",
                "proposals" to "Proposals only",
                "candidates" to "Candidates only"
            ),
            isSelected = { it == settings.nounsDisplayMode },
            onSelect = { onAction(SettingsAction.UpdateNounsDisplayMode(it)) },
            onDismiss = { showDisplayModeDialog = false },
            listHeight = 230.dp
        )
    }

    if (showMaxCountDialog) {
        SettingsOptionDialog(
            title = "Items to Display",
            options = listOf(2, 3, 4, 5, 6).map { it to "$it items" },
            isSelected = { it == settings.nounsMaxDisplayCount },
            onSelect = { onAction(SettingsAction.UpdateNounsMaxDisplayCount(it)) },
            onDismiss = { showMaxCountDialog = false }
        )
    }

    if (showStatusFilterDialog) {
        SettingsOptionDialog(
            title = "Proposal Status Filter",
            options = listOf("All", "Active", "Executed").map { it to it },
            isSelected = { it == settings.nounsStatusFilter },
            onSelect = { onAction(SettingsAction.UpdateNounsStatusFilter(it)) },
            onDismiss = { showStatusFilterDialog = false },
            listHeight = 180.dp
        )
    }
}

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
fun IdxSettingsSection(
    settings: LauncherSettings,
    onAction: (SettingsAction) -> Unit
) {
    var showIdxModeDialog by remember { mutableStateOf(false) }
    var showIdxSymbolsDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            SettingsSwitchRow(
                title = "Show IDX stocks on home screen",
                subtitle = "Display live Indonesian stock exchange quotes on Home",
                checked = settings.showHomeIdx,
                onCheckedChange = { onAction(SettingsAction.ToggleShowHomeIdx(it)) }
            )
        }

        if (settings.showHomeIdx) {
            item {
                val modeLabel = when (settings.idxDisplayMode) {
                    "auto_rotate" -> "Auto Rotate (Indices, Gainers, Losers, Watchlist)"
                    "indices" -> "Market Indices (IHSG, LQ45)"
                    "gainers" -> "Top Gainers"
                    "losers" -> "Top Losers"
                    else -> "Watchlist (${settings.idxSymbols.joinToString(", ")})"
                }
                SettingsActionRow(
                    title = "IDX display mode",
                    subtitle = modeLabel,
                    onClick = { showIdxModeDialog = true }
                )
            }

            if (settings.idxDisplayMode == "auto_rotate") {
                item {
                    SettingsActionRow(
                        title = "IDX rotation interval",
                        subtitle = "${settings.idxAutoRotateIntervalSeconds} seconds",
                        onClick = {
                            val next = when (settings.idxAutoRotateIntervalSeconds) {
                                5 -> 6
                                6 -> 8
                                8 -> 10
                                10 -> 15
                                else -> 5
                            }
                            onAction(SettingsAction.UpdateIdxAutoRotateInterval(next))
                        }
                    )
                }
            }

            if (settings.idxDisplayMode == "watchlist" || settings.idxDisplayMode == "auto_rotate") {
                item {
                    SettingsActionRow(
                        title = "IDX Watchlist",
                        subtitle = settings.idxSymbols.joinToString(", "),
                        onClick = { showIdxSymbolsDialog = true }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showIdxModeDialog) {
        SettingsOptionDialog(
            title = "IDX Display Mode",
            options = listOf(
                "auto_rotate" to "Auto Rotate (Indices, Gainers, Losers, Watchlist)",
                "indices" to "Market Indices (IHSG, LQ45)",
                "gainers" to "Top Gainers",
                "losers" to "Top Losers",
                "watchlist" to "Custom Watchlist"
            ),
            isSelected = { it == settings.idxDisplayMode },
            onSelect = { onAction(SettingsAction.UpdateIdxDisplayMode(it)) },
            onDismiss = { showIdxModeDialog = false },
            listHeight = 250.dp
        )
    }

    if (showIdxSymbolsDialog) {
        SettingsTextInputDialog(
            title = "IDX Watchlist Symbols",
            description = "Enter Indonesian stock tickers separated by commas (e.g. IHSG, BBCA, BBRI, BMRI, TLKM, ASII, GOTO):",
            initialValue = settings.idxSymbols.joinToString(", "),
            singleLine = false,
            onConfirm = { raw ->
                val parsed = raw.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
                if (parsed.isNotEmpty()) onAction(SettingsAction.UpdateIdxSymbols(parsed))
            },
            onDismiss = { showIdxSymbolsDialog = false }
        )
    }
}

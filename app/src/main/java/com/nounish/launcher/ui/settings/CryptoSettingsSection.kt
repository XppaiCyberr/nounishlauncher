package com.nounish.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.ui.theme.LauncherTheme

@Composable
fun CryptoSettingsSection(
    settings: LauncherSettings,
    onAction: (SettingsAction) -> Unit,
    focusItemKey: String? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val listState = rememberLazyListState()
    var showEditCoinsDialog by remember { mutableStateOf(false) }
    var showEditQuoteDialog by remember { mutableStateOf(false) }

    val tracker = SettingsFocusTracker(focusItemKey)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tracker.track("crypto_enabled")
        item {
            SettingsSwitchRow(
                title = "Enable crypto price label",
                subtitle = if (settings.cryptoPriceEnabled) "Fetches from Binance while active" else "Disabled (Zero crypto network usage)",
                checked = settings.cryptoPriceEnabled,
                onCheckedChange = { onAction(SettingsAction.ToggleCryptoEnabled(it)) }
            )
        }

        if (settings.cryptoPriceEnabled) {
            tracker.track("show_home_crypto")
            item {
                SettingsSwitchRow(
                    title = "Show crypto on home screen",
                    subtitle = "Display live market prices in the home screen space",
                    checked = settings.showHomeCrypto,
                    onCheckedChange = { onAction(SettingsAction.ToggleShowHomeCrypto(it)) }
                )
            }

            tracker.track("drawer_usd_rate")
            item {
                SettingsSwitchRow(
                    title = "Show USD/IDR rate in app drawer",
                    subtitle = "Display live USD to IDR rate at the top right of the drawer",
                    checked = settings.showDrawerUsdRate,
                    onCheckedChange = { onAction(SettingsAction.ToggleShowDrawerUsdRate(it)) }
                )
            }

            tracker.track("websocket_home")
            item {
                SettingsSwitchRow(
                    title = "Live WebSocket for Home screen",
                    subtitle = if (settings.useWebSocketOnHome) "Stream live tick-by-tick prices on Home (closed on pause)" else "Disabled (Standard polling with backoff)",
                    checked = settings.useWebSocketOnHome,
                    onCheckedChange = { onAction(SettingsAction.ToggleWebSocketOnHome(it)) }
                )
            }

            tracker.track("crypto_coins")
            item {
                SettingsActionRow(
                    title = "Coins",
                    subtitle = settings.cryptoSymbols.joinToString(", "),
                    onClick = { showEditCoinsDialog = true }
                )
            }

            tracker.track("crypto_quote")
            item {
                SettingsActionRow(
                    title = "Quote currency",
                    subtitle = settings.cryptoQuoteCurrency,
                    onClick = { showEditQuoteDialog = true }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    LaunchedEffect(focusItemKey, tracker.targetIndex) {
        if (focusItemKey != null && tracker.targetIndex >= 0) {
            listState.animateScrollToItem(tracker.targetIndex)
        }
    }

    if (showEditCoinsDialog) {
        SettingsTextInputDialog(
            title = "Edit Coins",
            description = "Enter Binance symbols or pairs separated by commas (e.g. BTC, ETH, SOL, PEPE, BTCUSDT):",
            initialValue = settings.cryptoSymbols.joinToString(", "),
            singleLine = false,
            onConfirm = { raw ->
                val parsed = raw.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
                if (parsed.isNotEmpty()) onAction(SettingsAction.UpdateCryptoSymbols(parsed))
            },
            onDismiss = { showEditCoinsDialog = false }
        )
    }

    if (showEditQuoteDialog) {
        val popularQuotes = listOf("USDT", "USDC", "EUR", "BIDR", "TRY", "BRL", "GBP", "AUD", "BTC")
        var customQuoteInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEditQuoteDialog = false },
            containerColor = colors.surface,
            title = { Text("Select Quote Currency", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                Column {
                    Text(
                        text = "Common Pairs:",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyColumn(modifier = Modifier.height(200.dp)) {
                        items(popularQuotes) { quote ->
                            val isSelected = quote.equals(settings.cryptoQuoteCurrency, ignoreCase = true)
                            Text(
                                text = if (quote == "BIDR") "BIDR (Indonesian Rupiah)" else quote,
                                style = typography.settingsItem.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAction(SettingsAction.UpdateCryptoQuote(quote))
                                        showEditQuoteDialog = false
                                    }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Custom Quote Currency:",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    BasicTextField(
                        value = customQuoteInput,
                        onValueChange = { customQuoteInput = it.uppercase() },
                        textStyle = typography.searchInput.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.textPrimary),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background, RoundedCornerShape(8.dp))
                            .border(1.dp, colors.textSecondary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = customQuoteInput.trim().uppercase()
                    if (clean.isNotEmpty()) onAction(SettingsAction.UpdateCryptoQuote(clean))
                    showEditQuoteDialog = false
                }) { Text("Apply", color = colors.textPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showEditQuoteDialog = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }
}

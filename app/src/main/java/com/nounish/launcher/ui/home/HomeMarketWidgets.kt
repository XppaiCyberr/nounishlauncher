package com.nounish.launcher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nounish.launcher.CoinTickerUi
import com.nounish.launcher.IdxCategoryUi
import com.nounish.launcher.data.IdxItemUi
import com.nounish.launcher.ui.theme.CryptoGreen
import com.nounish.launcher.ui.theme.CryptoRed
import com.nounish.launcher.ui.theme.LauncherTheme

@Composable
fun CryptoMarketList(
    cryptoCoins: List<CoinTickerUi>,
    compact: Boolean = false,
    currency: String = "USDT",
    currencyFormat: String = "suffix"
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        cryptoCoins.forEach { coin ->
            var showDetails by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .clickable { showDetails = !showDetails }
                    .graphicsLayer {
                        alpha = if (coin.isStale) 0.55f else 1.0f
                    }
                    .padding(vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                ) {
                    Text(
                        text = coin.symbol,
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )

                    Text(
                        text = formatPriceWithCurrency(coin.price, currency, currencyFormat),
                        style = if (compact) typography.priceLabel else typography.drawerItem,
                        color = colors.textSecondary
                    )

                    if (coin.changeText.isNotEmpty()) {
                        val changeColor = if (coin.changePercent >= 0.0) CryptoGreen else CryptoRed
                        Text(
                            text = coin.changeText,
                            style = typography.priceLabel,
                            color = changeColor
                        )
                    }

                    if (!compact && coin.sparkline.isNotEmpty()) {
                        val sparkColor = if (coin.changePercent >= 0.0) CryptoGreen.copy(alpha = 0.85f) else CryptoRed.copy(alpha = 0.85f)
                        Text(
                            text = coin.sparkline,
                            style = typography.priceLabel,
                            color = sparkColor
                        )
                    }

                    if (coin.isStale && coin.ageMarker.isNotEmpty()) {
                        Text(
                            text = coin.ageMarker,
                            style = typography.priceLabel,
                            color = colors.textSecondary.copy(alpha = 0.6f)
                        )
                    }
                }

                if (showDetails && coin.highPrice.isNotEmpty() && coin.lowPrice.isNotEmpty()) {
                    Text(
                        text = formatRangeWithCurrency(coin.highPrice, coin.lowPrice, currency, currencyFormat),
                        style = typography.clock,
                        color = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun IdxWaveMarketList(
    category: IdxCategoryUi?,
    categoryIndex: Int,
    compact: Boolean = false,
    currency: String = "IDR",
    currencyFormat: String = "suffix"
) {
    if (category == null || category.items.isEmpty()) return

    AnimatedContent(
        targetState = categoryIndex,
        transitionSpec = {
            fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(150))
        },
        label = "idxWaveAnimatedContent"
    ) { _ ->
        Column(
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            category.items.forEachIndexed { index, stock ->
                val slideDelay = index * 50

                Box(
                    modifier = Modifier.animateEnterExit(
                        enter = slideInHorizontally(
                            animationSpec = tween(
                                durationMillis = 320,
                                delayMillis = slideDelay,
                                easing = FastOutSlowInEasing
                            )
                        ) { fullWidth -> fullWidth } + fadeIn(
                            animationSpec = tween(
                                durationMillis = 260,
                                delayMillis = slideDelay
                            )
                        ),
                        exit = slideOutHorizontally(
                            animationSpec = tween(
                                durationMillis = 280,
                                delayMillis = slideDelay,
                                easing = FastOutLinearInEasing
                            )
                        ) { fullWidth -> -fullWidth } + fadeOut(
                            animationSpec = tween(
                                durationMillis = 220,
                                delayMillis = slideDelay
                            )
                        )
                    )
                ) {
                    IdxStockItemRow(
                        stock = stock,
                        compact = compact,
                        currency = currency,
                        currencyFormat = currencyFormat
                    )
                }
            }
        }
    }
}

@Composable
private fun IdxStockItemRow(
    stock: IdxItemUi,
    compact: Boolean = false,
    currency: String = "IDR",
    currencyFormat: String = "suffix"
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    var showDetails by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .clickable { showDetails = !showDetails }
            .graphicsLayer {
                alpha = if (stock.isStale) 0.55f else 1.0f
            }
            .padding(vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            Text(
                text = stock.symbol,
                style = if (compact) typography.priceLabel else typography.drawerItem,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )

            Text(
                text = formatPriceWithCurrency(stock.priceText, currency, currencyFormat),
                style = if (compact) typography.priceLabel else typography.drawerItem,
                color = colors.textSecondary
            )

            if (stock.changeText.isNotEmpty()) {
                val changeColor = if (stock.changePercent >= 0.0) CryptoGreen else CryptoRed
                Text(
                    text = stock.changeText,
                    style = typography.priceLabel,
                    color = changeColor
                )
            }

            if (stock.isStale && stock.ageMarker.isNotEmpty()) {
                Text(
                    text = stock.ageMarker,
                    style = typography.priceLabel,
                    color = colors.textSecondary.copy(alpha = 0.6f)
                )
            }
        }

        if (showDetails) {
            val details = mutableListOf<String>()
            if (stock.highPrice.isNotEmpty() && stock.lowPrice.isNotEmpty()) {
                details.add(formatRangeWithCurrency(stock.highPrice, stock.lowPrice, currency, currencyFormat))
            }
            if (stock.volumeText.isNotEmpty()) {
                details.add("Vol: ${stock.volumeText}")
            }
            if (stock.name.isNotEmpty() && !stock.name.equals(stock.symbol, ignoreCase = true)) {
                details.add(stock.name)
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString("  ·  "),
                    style = typography.clock,
                    color = colors.textSecondary.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

internal fun formatPriceWithCurrency(price: String, currency: String, format: String): String {
    if (price.isBlank() || price == "--" || format == "none" || currency.isBlank()) {
        return price
    }
    return when (format) {
        "prefix" -> "$currency $price"
        else -> "$price $currency"
    }
}

internal fun formatRangeWithCurrency(high: String, low: String, currency: String, format: String): String {
    val h = formatPriceWithCurrency(high, currency, format)
    val l = formatPriceWithCurrency(low, currency, format)
    return "24h H: $h  ·  L: $l"
}

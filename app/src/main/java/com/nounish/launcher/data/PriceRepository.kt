package com.nounish.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale

data class CoinTicker(
    val price: String,
    val changePercent: Double,
    val formattedChange: String,
    val highPrice: String = "",
    val lowPrice: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val sparkline: String = ""
)

data class UsdRate(
    val rate: Double,
    val formattedRate: String,
    val changePercent: Double,
    val formattedChange: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PriceUiState(
    val coinSymbol: String = "",
    val priceText: String = "",
    val changeText: String = "",
    val changePercent: Double = 0.0,
    val isStale: Boolean = false,
    val ageMarker: String = "",
    val isLoading: Boolean = false,
    val sparkline: String = ""
) {
    val isNotEmpty: Boolean
        get() = coinSymbol.isNotEmpty() && priceText.isNotEmpty()
}

class RateLimitException(val retryAfterSeconds: Long = 60L) : RuntimeException("Rate limit reached (HTTP 429)")

class PriceRepository {

    private val hosts = listOf(
        "data-api.binance.vision",
        "api.binance.com",
        "api.binance.me"
    )

    private val commonQuotes = listOf(
        "USDT", "USDC", "BUSD", "BIDR", "IDR", "EUR", "TRY", "BRL", "GBP", "AUD", "BTC", "ETH", "BNB"
    )

    fun resolvePair(symbol: String, quoteCurrency: String): String {
        val clean = symbol.trim().uppercase(Locale.US)
        val cleanQuote = quoteCurrency.trim().uppercase(Locale.US).ifEmpty { "USDT" }
        return if (commonQuotes.any { clean.endsWith(it) && clean.length > it.length }) {
            clean
        } else if (clean == cleanQuote) {
            val safeQuote = if (clean == "USDT") "USDC" else "USDT"
            "$clean$safeQuote"
        } else {
            "$clean$cleanQuote"
        }
    }

    private fun parseTickerObject(
        item: JSONObject,
        pairMap: Map<String, String>,
        cachedSparklines: Map<String, String>,
        now: Long,
        targetMap: MutableMap<String, CoinTicker>
    ) {
        val pair = item.optString("symbol")
        if (pair.isBlank()) return
        val priceRaw = item.optString("lastPrice", item.optString("price", "0")).toDoubleOrNull() ?: 0.0
        val changePercentRaw = item.optString("priceChangePercent", "0").toDoubleOrNull() ?: 0.0
        val highRaw = item.optString("highPrice", "0").toDoubleOrNull() ?: 0.0
        val lowRaw = item.optString("lowPrice", "0").toDoubleOrNull() ?: 0.0

        val formattedPrice = formatPrice(priceRaw)
        val formattedChange = formatPercent(changePercentRaw)
        val formattedHigh = formatPrice(highRaw)
        val formattedLow = formatPrice(lowRaw)

        pairMap.filter { it.value == pair }.forEach { (origSym, _) ->
            val cleanSym = origSym.trim().uppercase(Locale.US)
            val sparkline = cachedSparklines[cleanSym] ?: ""
            targetMap[cleanSym] = CoinTicker(
                price = formattedPrice,
                changePercent = changePercentRaw,
                formattedChange = formattedChange,
                highPrice = formattedHigh,
                lowPrice = formattedLow,
                timestamp = now,
                sparkline = sparkline
            )
        }
    }

    private suspend fun attachSparklines(
        tradingPairs: List<String>,
        pairMap: Map<String, String>,
        priceMap: MutableMap<String, CoinTicker>
    ) {
        if (tradingPairs.isEmpty() || priceMap.isEmpty()) return
        try {
            coroutineScope {
                val klineJobs = tradingPairs.map { pair ->
                    async { pair to fetchKlines(pair) }
                }.awaitAll()

                for ((pair, klinePrices) in klineJobs) {
                    val spark = generateSparkline(klinePrices)
                    pairMap.filter { it.value == pair }.forEach { (origSym, _) ->
                        val cleanSym = origSym.trim().uppercase(Locale.US)
                        priceMap[cleanSym]?.let { current ->
                            priceMap[cleanSym] = current.copy(sparkline = spark)
                        }
                    }
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun fetchPrices(
        symbols: List<String>,
        quoteCurrency: String,
        cachedSparklines: Map<String, String> = emptyMap(),
        fetchSparklines: Boolean = false
    ): Result<Map<String, CoinTicker>> = withContext(Dispatchers.IO) {
        if (symbols.isEmpty()) return@withContext Result.success(emptyMap())

        // Map original symbol to Binance pair
        val pairMap = symbols.associateWith { sym ->
            resolvePair(sym, quoteCurrency)
        }

        val tradingPairs = pairMap.values.distinct()
        val symbolsJson = JSONArray(tradingPairs).toString()
        val encodedSymbols = URLEncoder.encode(symbolsJson, "UTF-8")

        var lastException: Exception? = null

        for (host in hosts) {
            val urlString = "https://$host/api/v3/ticker/24hr?symbols=$encodedSymbols"
            try {
                val httpResp = SimpleHttpClient.get(urlString, connectTimeoutMs = 5_000, readTimeoutMs = 5_000)
                if (httpResp == null) {
                    lastException = RuntimeException("Network error")
                    continue
                }
                val responseCode = httpResp.code
                if (responseCode == 429 || responseCode == 418) {
                    throw RateLimitException(httpResp.retryAfterSeconds ?: 60L)
                }

                // If one bad user symbol fails the whole batch (HTTP 400), query valid symbols individually
                if (responseCode == 400 && tradingPairs.size > 1) {
                    val individualMap = mutableMapOf<String, CoinTicker>()
                    val now = System.currentTimeMillis()
                    coroutineScope {
                        val jobs = tradingPairs.map { pair ->
                            async {
                                val singleUrl = "https://$host/api/v3/ticker/24hr?symbol=${URLEncoder.encode(pair, "UTF-8")}"
                                SimpleHttpClient.get(singleUrl, connectTimeoutMs = 4_000, readTimeoutMs = 4_000)
                            }
                        }.awaitAll()
                        jobs.forEach { singleResp ->
                            if (singleResp != null && singleResp.code in 200..299 && !singleResp.body.isNullOrBlank()) {
                                runCatching {
                                    parseTickerObject(JSONObject(singleResp.body), pairMap, cachedSparklines, now, individualMap)
                                }
                            }
                        }
                    }
                    if (individualMap.isNotEmpty()) {
                        if (fetchSparklines) {
                            val resolvedPairs = individualMap.keys.mapNotNull { pairMap[it] }.distinct()
                            attachSparklines(resolvedPairs, pairMap, individualMap)
                        }
                        return@withContext Result.success(individualMap)
                    }
                    lastException = RuntimeException("HTTP 400")
                    continue
                }

                val response = httpResp.body
                if (responseCode in 200..299 && !response.isNullOrBlank()) {
                    val jsonArray = JSONArray(response)
                    val priceMap = mutableMapOf<String, CoinTicker>()
                    val now = System.currentTimeMillis()

                    for (i in 0 until jsonArray.length()) {
                        parseTickerObject(jsonArray.getJSONObject(i), pairMap, cachedSparklines, now, priceMap)
                    }

                    if (fetchSparklines) {
                        attachSparklines(tradingPairs, pairMap, priceMap)
                    }

                    return@withContext Result.success(priceMap)
                } else {
                    lastException = RuntimeException("HTTP $responseCode")
                }
            } catch (rle: RateLimitException) {
                return@withContext Result.failure(rle)
            } catch (e: Exception) {
                lastException = e
            }
        }

        Result.failure(lastException ?: RuntimeException("Network error"))
    }

    suspend fun fetchUsdIdrRate(): Result<UsdRate> = withContext(Dispatchers.IO) {
        // 1. Try Binance hosts with USDTIDR, then USDTBIDR
        val symbolsToTry = listOf("USDTIDR", "USDTBIDR")
        for (sym in symbolsToTry) {
            for (host in hosts) {
                val urlString = "https://$host/api/v3/ticker/24hr?symbol=$sym"
                try {
                    val body = SimpleHttpClient.getString(urlString, connectTimeoutMs = 4_000, readTimeoutMs = 4_000)
                    if (!body.isNullOrBlank()) {
                        val json = JSONObject(body)
                        val priceRaw = json.optString("lastPrice", json.optString("price", "0")).toDoubleOrNull() ?: 0.0
                        val changePercentRaw = json.optString("priceChangePercent", "0").toDoubleOrNull() ?: 0.0

                        if (priceRaw > 0.0) {
                            val formattedPrice = formatPrice(priceRaw)
                            val formattedChange = formatPercent(changePercentRaw)
                            return@withContext Result.success(
                                UsdRate(
                                    rate = priceRaw,
                                    formattedRate = formattedPrice,
                                    changePercent = changePercentRaw,
                                    formattedChange = formattedChange,
                                    timestamp = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                } catch (_: Exception) {
                    // Try next host / symbol
                }
            }
        }

        // 2. Fallback to open.er-api.com
        try {
            val body = SimpleHttpClient.getString("https://open.er-api.com/v6/latest/USD", connectTimeoutMs = 4_000, readTimeoutMs = 4_000)
            if (!body.isNullOrBlank()) {
                val json = JSONObject(body)
                val rates = json.optJSONObject("rates")
                val idrRate = rates?.optDouble("IDR", 0.0) ?: 0.0
                if (idrRate > 0.0) {
                    val formattedPrice = formatPrice(idrRate)
                    return@withContext Result.success(
                        UsdRate(
                            rate = idrRate,
                            formattedRate = formattedPrice,
                            changePercent = 0.0,
                            formattedChange = "",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Fallback failed
        }

        Result.failure(RuntimeException("Failed to fetch USD/IDR rate"))
    }

    suspend fun fetchKlines(pair: String): List<Double> = withContext(Dispatchers.IO) {
        val encodedPair = URLEncoder.encode(pair, "UTF-8")
        for (host in hosts) {
            val urlString = "https://$host/api/v3/klines?symbol=$encodedPair&interval=2h&limit=12"
            try {
                val body = SimpleHttpClient.getString(urlString, connectTimeoutMs = 4_000, readTimeoutMs = 4_000)
                if (!body.isNullOrBlank()) {
                    val json = JSONArray(body)
                    val closes = mutableListOf<Double>()
                    for (i in 0 until json.length()) {
                        val bar = json.getJSONArray(i)
                        val closePrice = bar.getString(4).toDoubleOrNull() ?: 0.0
                        closes.add(closePrice)
                    }
                    if (closes.isNotEmpty()) return@withContext closes
                }
            } catch (_: Exception) {
                // Try next Binance host
            }
        }
        emptyList()
    }

    companion object {
        fun formatPrice(price: Double): String {
            if (!price.isFinite() || price <= 0.0) return "0.00"
            return when {
                price >= 1000.0 -> {
                    NumberFormat.getIntegerInstance(Locale.US).format(kotlin.math.round(price).toLong())
                }
                price >= 100.0 -> {
                    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
                        minimumFractionDigits = 2
                        maximumFractionDigits = 2
                    }
                    nf.format(price)
                }
                price >= 1.0 -> String.format(Locale.US, "%.2f", price)
                price >= 0.01 -> String.format(Locale.US, "%.4f", price)
                price >= 0.0001 -> String.format(Locale.US, "%.6f", price)
                else -> {
                    val raw = String.format(Locale.US, "%.8f", price)
                    raw.trimEnd('0').let { if (it.endsWith('.')) "${it}00" else it }
                }
            }
        }

        fun formatPercent(percent: Double): String {
            val sign = if (percent > 0) "+" else ""
            return "$sign${String.format(Locale.US, "%.2f", percent)}%"
        }

        fun formatAgeMarker(timestamp: Long): String {
            if (timestamp <= 0L) return ""
            val ageMs = (System.currentTimeMillis() - timestamp).coerceAtLeast(0)
            val mins = ageMs / (60 * 1000)
            return when {
                mins < 1 -> "·now"
                mins < 60 -> "·${mins}m"
                mins < 1440 -> "·${mins / 60}h"
                else -> "·${mins / 1440}d"
            }
        }

        /**
         * Generates an 8-level text sparkline from numerical price points:
         * Block characters: ' ', '▂', '▃', '▄', '▅', '▆', '▇', '█'
         */
        fun generateSparkline(prices: List<Double>): String {
            if (prices.isEmpty()) return ""
            val min = prices.minOrNull() ?: return ""
            val max = prices.maxOrNull() ?: return ""
            val blocks = charArrayOf(' ', '▂', '▃', '▄', '▅', '▆', '▇', '█')
            val range = max - min
            return prices.map { p ->
                if (range <= 0.0) {
                    '▄'
                } else {
                    val ratio = ((p - min) / range).coerceIn(0.0, 1.0)
                    val index = (ratio * (blocks.size - 1)).toInt().coerceIn(0, blocks.size - 1)
                    blocks[index]
                }
            }.joinToString("")
        }
    }
}

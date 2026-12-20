package com.nounish.launcher.coordinator

import android.app.Application
import com.nounish.launcher.CoinTickerUi
import com.nounish.launcher.IdxCategoryUi
import com.nounish.launcher.Screen
import com.nounish.launcher.data.BinanceWebSocketClient
import com.nounish.launcher.data.CachedCoinPrice
import com.nounish.launcher.data.CachedIdxQuote
import com.nounish.launcher.data.CoinTicker
import com.nounish.launcher.data.FeedCacheStore
import com.nounish.launcher.data.IdxItemUi
import com.nounish.launcher.data.IdxRepository
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.data.NetworkHelper
import com.nounish.launcher.data.PriceRepository
import com.nounish.launcher.data.PriceUiState
import com.nounish.launcher.data.RateLimitException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class RefreshMode {
    STOP,
    HOME_OR_GOVERNANCE,
    DRAWER
}

/**
 * Single source of truth for screen refresh lifecycle, shared by
 * MainActivity's LaunchedEffect and onResume() so Governance / LilGovernance / LilDigest
 * screens are never downgraded to Drawer mode on resume.
 */
fun resolveRefreshMode(screen: Screen, settings: LauncherSettings): RefreshMode {
    val anyFeedEnabled = settings.cryptoPriceEnabled ||
        settings.showHomeIdx ||
        settings.showHomeNouns ||
        settings.showNounsAuction ||
        settings.enableGovernanceScreen ||
        settings.enableLilGovernanceScreen ||
        settings.enableLilDigestScreen

    if (!anyFeedEnabled) return RefreshMode.STOP

    val hasActiveHomeOrGovFeed = (settings.cryptoPriceEnabled && settings.showHomeCrypto) ||
        settings.showHomeIdx ||
        settings.showHomeNouns ||
        settings.showNounsAuction ||
        settings.enableGovernanceScreen ||
        settings.enableLilGovernanceScreen ||
        settings.enableLilDigestScreen

    return when (screen) {
        Screen.Home, Screen.Governance, Screen.LilGovernance, Screen.LilDigest -> {
            if (hasActiveHomeOrGovFeed) RefreshMode.HOME_OR_GOVERNANCE else RefreshMode.STOP
        }
        Screen.Drawer -> {
            if (settings.cryptoPriceEnabled) RefreshMode.DRAWER else RefreshMode.STOP
        }
        Screen.Settings -> RefreshMode.STOP
    }
}

sealed class SwipeLeftTarget {
    object Governance : SwipeLeftTarget()
    object LilGovernance : SwipeLeftTarget()
    data class LaunchApp(val packageOrKey: String) : SwipeLeftTarget()
    object None : SwipeLeftTarget()
}

fun resolveSwipeLeftTarget(settings: LauncherSettings): SwipeLeftTarget {
    return when {
        settings.enableGovernanceScreen -> SwipeLeftTarget.Governance
        settings.enableLilGovernanceScreen -> SwipeLeftTarget.LilGovernance
        !settings.swipeLeftPackage.isNullOrBlank() -> SwipeLeftTarget.LaunchApp(settings.swipeLeftPackage)
        else -> SwipeLeftTarget.None
    }
}

internal data class PollPlan(
    val fetchCrypto: Boolean,
    val fetchUsd: Boolean,
    val fetchIdx: Boolean,
    val fetchGovernance: Boolean
)

internal fun buildPollPlan(settings: LauncherSettings): PollPlan {
    return PollPlan(
        fetchCrypto = settings.cryptoPriceEnabled && settings.cryptoSymbols.isNotEmpty(),
        fetchUsd = settings.cryptoPriceEnabled,
        fetchIdx = settings.showHomeIdx,
        fetchGovernance = settings.showNounsAuction ||
            settings.showHomeNouns ||
            settings.enableGovernanceScreen ||
            settings.enableLilGovernanceScreen ||
            settings.enableLilDigestScreen
    )
}

internal fun resolveIdxDisplayQuotes(
    displayMode: String,
    idxSymbols: List<String>,
    categoriesMap: Map<String, List<CachedIdxQuote>>,
    flatQuotesMap: Map<String, CachedIdxQuote>
): List<CachedIdxQuote> {
    val modeLower = displayMode.lowercase(Locale.US)
    return when (modeLower) {
        "gainers", "losers" -> categoriesMap[modeLower].orEmpty().take(5)
        "indices" -> categoriesMap["indices"].takeIf { !it.isNullOrEmpty() }
            ?: listOf("IHSG", "LQ45").mapNotNull { flatQuotesMap[it] }
        else -> {
            val watchlistBySymbol = categoriesMap["watchlist"].orEmpty()
                .associateBy { it.symbol.trim().uppercase(Locale.US).removeSuffix(".JK") }
            idxSymbols.mapNotNull { sym ->
                val clean = sym.trim().uppercase(Locale.US).removeSuffix(".JK")
                watchlistBySymbol[clean] ?: flatQuotesMap[clean]
            }
        }
    }
}

class MarketFeedCoordinator(
    private val application: Application,
    private val scope: CoroutineScope,
    private val settingsFlow: StateFlow<LauncherSettings>,
    private val cacheStore: FeedCacheStore,
    val priceRepository: PriceRepository = PriceRepository(),
    val idxRepository: IdxRepository = IdxRepository(),
    private val onRefreshGovernance: suspend () -> Unit
) {
    private val _priceState = MutableStateFlow(PriceUiState())
    val priceState: StateFlow<PriceUiState> = _priceState.asStateFlow()

    private val _usdRateState = MutableStateFlow(PriceUiState())
    val usdRateState: StateFlow<PriceUiState> = _usdRateState.asStateFlow()

    val homeCryptoList: StateFlow<List<CoinTickerUi>> = combine(
        settingsFlow.map { it.cryptoSymbols }.distinctUntilChanged(),
        cacheStore.cache.map { it.cryptoPrices }.distinctUntilChanged()
    ) { symbols, cachedPrices ->
        val now = System.currentTimeMillis()
        symbols.map { sym ->
            val cleanSym = sym.trim().uppercase(Locale.US)
            val cached = cachedPrices[cleanSym]
            val timestamp = cached?.timestamp ?: 0L
            val isStale = timestamp <= 0L || (now - timestamp) > 60_000L
            val ageMarker = if (cached != null && isStale) PriceRepository.formatAgeMarker(timestamp) else ""
            CoinTickerUi(
                symbol = cleanSym,
                price = cached?.price ?: "--",
                changeText = cached?.changeText ?: "",
                changePercent = cached?.changePercent ?: 0.0,
                highPrice = cached?.highPrice ?: "",
                lowPrice = cached?.lowPrice ?: "",
                isStale = isStale,
                ageMarker = ageMarker,
                sparkline = cached?.sparkline ?: ""
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val homeIdxList: StateFlow<List<IdxItemUi>> = combine(
        settingsFlow.map { it.idxDisplayMode to it.idxSymbols }.distinctUntilChanged(),
        cacheStore.cache.map { Triple(it.idxCategories, it.idxQuotes, it.idxTimestamp) }.distinctUntilChanged()
    ) { (displayMode, idxSymbols), (categoriesMap, cachedMap, timestamp) ->
        val now = System.currentTimeMillis()
        val modeLower = displayMode.lowercase(Locale.US)
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""

        if (modeLower in listOf("gainers", "losers")) {
            resolveIdxDisplayQuotes(displayMode, idxSymbols, categoriesMap, cachedMap).map { quote ->
                quote.toUi(isStale, ageMarker)
            }
        } else {
            val symbolsToDisplay = when (modeLower) {
                "indices" -> listOf("IHSG", "LQ45")
                else -> idxSymbols
            }
            val catBySymbol = categoriesMap[modeLower].orEmpty()
                .associateBy { it.symbol.trim().uppercase(Locale.US).removeSuffix(".JK") }
            symbolsToDisplay.map { sym ->
                val clean = sym.trim().uppercase(Locale.US).removeSuffix(".JK")
                val quote = catBySymbol[clean] ?: cachedMap[clean]
                if (quote != null) {
                    quote.toUi(isStale, ageMarker, overrideSymbol = clean)
                } else {
                    IdxItemUi(
                        symbol = clean,
                        name = clean,
                        priceText = "--",
                        changeText = "",
                        changePercent = 0.0,
                        isStale = isStale,
                        ageMarker = ageMarker
                    )
                }
            }
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val homeIdxCategories: StateFlow<List<IdxCategoryUi>> = combine(
        settingsFlow.map { it.idxSymbols }.distinctUntilChanged(),
        cacheStore.cache.map { Triple(it.idxCategories, it.idxQuotes, it.idxTimestamp) }.distinctUntilChanged()
    ) { idxSymbols, (categoriesMap, cachedMap, timestamp) ->
        val now = System.currentTimeMillis()
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""

        val result = mutableListOf<IdxCategoryUi>()

        val indicesList = categoriesMap["indices"] ?: listOf("IHSG", "LQ45").mapNotNull { cachedMap[it] }
        if (indicesList.isNotEmpty()) {
            result.add(IdxCategoryUi("indices", "Market Indices", indicesList.map { it.toUi(isStale, ageMarker) }))
        }

        categoriesMap["gainers"]?.takeIf { it.isNotEmpty() }?.let { list ->
            result.add(IdxCategoryUi("gainers", "Top Gainers", list.map { it.toUi(isStale, ageMarker) }))
        }

        categoriesMap["losers"]?.takeIf { it.isNotEmpty() }?.let { list ->
            result.add(IdxCategoryUi("losers", "Top Losers", list.map { it.toUi(isStale, ageMarker) }))
        }

        val watchlistList = categoriesMap["watchlist"] ?: idxSymbols.mapNotNull { sym ->
            val clean = sym.trim().uppercase(Locale.US).removeSuffix(".JK")
            cachedMap[clean]
        }
        if (watchlistList.isNotEmpty()) {
            result.add(IdxCategoryUi("watchlist", "Watchlist", watchlistList.map { it.toUi(isStale, ageMarker) }))
        }

        if (result.isEmpty() && cachedMap.isNotEmpty()) {
            result.add(IdxCategoryUi("watchlist", "Watchlist", cachedMap.values.map { it.toUi(isStale, ageMarker) }))
        }

        result
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private var priceJob: Job? = null
    private var wsSecondaryPollJob: Job? = null
    private var webSocketClient: BinanceWebSocketClient? = null
    private var consecutiveFailures = 0
    private var lastKlineFetchTime = 0L

    fun startRefresh(isHomeActive: Boolean = false) {
        val currentSettings = settingsFlow.value
        val plan = buildPollPlan(currentSettings)
        val hasActiveFeed = plan.fetchCrypto || plan.fetchUsd || plan.fetchIdx || plan.fetchGovernance
        if (!hasActiveFeed) {
            stopAll()
            _priceState.value = PriceUiState()
            _usdRateState.value = PriceUiState()
            return
        }

        updatePriceDisplayFromCache(currentSettings)
        updateUsdRateDisplayFromCache()

        // When swipe down to refresh is enabled, automatic background polling is turned off on Home.
        if (isHomeActive && currentSettings.swipeDownToRefresh) {
            stopAll()
            return
        }

        if (isHomeActive && currentSettings.cryptoPriceEnabled && currentSettings.useWebSocketOnHome && currentSettings.showHomeCrypto) {
            stopPolling()
            startHomeWebSocket(currentSettings)
        } else {
            stopHomeWebSocket()
            startPolling()
        }
    }

    fun stopAll() {
        stopPolling()
        stopHomeWebSocket()
    }

    private fun startPolling() {
        val currentSettings = settingsFlow.value
        if (currentSettings.swipeDownToRefresh) return
        if (priceJob?.isActive == true) return

        priceJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                fetchFreshFeeds()

                val baseInterval = NetworkHelper.getBasePollIntervalMs(application)
                val backoffMultiplier = (1 shl consecutiveFailures.coerceIn(0, 4))
                val delayTime = (baseInterval * backoffMultiplier).coerceIn(15_000L, 240_000L)
                delay(delayTime)
            }
        }
    }

    private fun stopPolling() {
        priceJob?.cancel()
        priceJob = null
    }

    private fun startHomeWebSocket(currentSettings: LauncherSettings) {
        if (currentSettings.swipeDownToRefresh) return
        if (webSocketClient != null) return

        val pairs = currentSettings.cryptoSymbols.map { sym ->
            priceRepository.resolvePair(sym, currentSettings.cryptoQuoteCurrency)
        }.distinct()

        val client = BinanceWebSocketClient(
            scope = scope,
            pairs = pairs,
            onTickerUpdate = { sym, price, changePercent, changeText, high, low ->
                handleWebSocketTicker(sym, price, changePercent, changeText, high, low)
            },
            onError = {
                stopHomeWebSocket()
                consecutiveFailures++
                startPolling()
            }
        )

        webSocketClient = client
        client.start()

        scope.launch(Dispatchers.IO) {
            fetchSparklinesOnly(currentSettings)
        }

        wsSecondaryPollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val pref = settingsFlow.value
                val plan = buildPollPlan(pref)
                if (plan.fetchUsd) fetchUsdRate()
                if (plan.fetchIdx) fetchIdxPrices()
                if (plan.fetchGovernance) onRefreshGovernance()
                delay(60_000L)
            }
        }
    }

    private fun stopHomeWebSocket() {
        webSocketClient?.close()
        webSocketClient = null
        wsSecondaryPollJob?.cancel()
        wsSecondaryPollJob = null
    }

    private fun handleWebSocketTicker(
        tradingPair: String,
        price: String,
        changePercent: Double,
        changeText: String,
        high: String,
        low: String
    ) {
        val currentSettings = settingsFlow.value
        val now = System.currentTimeMillis()
        val existingMap = cacheStore.cache.value.cryptoPrices
        val updatedCache = existingMap.toMutableMap()

        currentSettings.cryptoSymbols.forEach { origSym ->
            val resolved = priceRepository.resolvePair(origSym, currentSettings.cryptoQuoteCurrency)
            val cleanOrig = origSym.trim().uppercase(Locale.US)
            if (resolved.equals(tradingPair, ignoreCase = true)) {
                val existingSpark = updatedCache[cleanOrig]?.sparkline ?: ""
                updatedCache[cleanOrig] = CachedCoinPrice(
                    price = price,
                    changeText = changeText,
                    changePercent = changePercent,
                    highPrice = high,
                    lowPrice = low,
                    timestamp = now,
                    sparkline = existingSpark
                )
            }
        }

        // Pure in-memory StateFlow update + throttled disk persist (zero DataStore I/O!)
        cacheStore.updateCryptoPrices(updatedCache, immediatePersist = false)
        consecutiveFailures = 0

        val symbols = currentSettings.cryptoSymbols
        val index = currentSettings.currentCryptoIndex.coerceIn(0, (symbols.size - 1).coerceAtLeast(0))
        val currentSymbol = (symbols.getOrNull(index) ?: symbols.firstOrNull() ?: "BTC").trim().uppercase(Locale.US)
        val resolvedCurrent = priceRepository.resolvePair(currentSymbol, currentSettings.cryptoQuoteCurrency)

        if (resolvedCurrent.equals(tradingPair, ignoreCase = true)) {
            _priceState.value = PriceUiState(
                coinSymbol = currentSymbol,
                priceText = price,
                changeText = changeText,
                changePercent = changePercent,
                isStale = false,
                ageMarker = "",
                isLoading = false,
                sparkline = updatedCache[currentSymbol]?.sparkline ?: ""
            )
        }
    }

    private suspend fun fetchSparklinesOnly(currentSettings: LauncherSettings) {
        val now = System.currentTimeMillis()
        if (lastKlineFetchTime > 0L && now - lastKlineFetchTime < 300_000L) return
        lastKlineFetchTime = now

        val updatedCache = cacheStore.cache.value.cryptoPrices.toMutableMap()
        var hasChanges = false

        for (sym in currentSettings.cryptoSymbols) {
            val clean = sym.trim().uppercase(Locale.US)
            val pair = priceRepository.resolvePair(clean, currentSettings.cryptoQuoteCurrency)
            val klines = priceRepository.fetchKlines(pair)
            if (klines.isNotEmpty()) {
                val spark = PriceRepository.generateSparkline(klines)
                val curr = updatedCache[clean]
                if (curr != null) {
                    updatedCache[clean] = curr.copy(sparkline = spark)
                    hasChanges = true
                }
            }
        }

        if (hasChanges) {
            cacheStore.updateCryptoPrices(updatedCache, immediatePersist = false)
        }
    }

    /**
     * Fetches all enabled feeds cleanly without allowing cryptoPriceEnabled=false
     * to block IDX, Nouns DAO, or Lil Nouns DAO background updates.
     */
    suspend fun fetchFreshFeeds() {
        val currentSettings = settingsFlow.value
        val plan = buildPollPlan(currentSettings)

        if (plan.fetchUsd) fetchUsdRate()
        if (plan.fetchIdx) fetchIdxPrices()
        if (plan.fetchGovernance) onRefreshGovernance()
        if (plan.fetchCrypto) fetchCryptoPrices(forceSparklines = false)
    }

    suspend fun fetchCryptoPrices(forceSparklines: Boolean = false) {
        val currentSettings = settingsFlow.value
        if (!currentSettings.cryptoPriceEnabled || currentSettings.cryptoSymbols.isEmpty()) return

        _priceState.value = _priceState.value.copy(isLoading = true)

        val now = System.currentTimeMillis()
        val shouldFetchKlines = forceSparklines || (lastKlineFetchTime == 0L || now - lastKlineFetchTime > 300_000L)
        if (shouldFetchKlines) {
            lastKlineFetchTime = now
        }

        val currentCache = cacheStore.cache.value.cryptoPrices
        val cachedSparks = currentCache.mapValues { it.value.sparkline }

        val result = priceRepository.fetchPrices(
            symbols = currentSettings.cryptoSymbols,
            quoteCurrency = currentSettings.cryptoQuoteCurrency,
            cachedSparklines = cachedSparks,
            fetchSparklines = shouldFetchKlines
        )

        result.onSuccess { newPrices ->
            consecutiveFailures = 0

            val updatedCache = cacheStore.cache.value.cryptoPrices.toMutableMap()
            newPrices.forEach { (sym, ticker) ->
                updatedCache[sym] = CachedCoinPrice(
                    price = ticker.price,
                    changeText = ticker.formattedChange,
                    changePercent = ticker.changePercent,
                    highPrice = ticker.highPrice,
                    lowPrice = ticker.lowPrice,
                    timestamp = ticker.timestamp,
                    sparkline = ticker.sparkline
                )
            }
            cacheStore.updateCryptoPrices(updatedCache, immediatePersist = forceSparklines)

            val symbols = currentSettings.cryptoSymbols
            val index = currentSettings.currentCryptoIndex.coerceIn(0, (symbols.size - 1).coerceAtLeast(0))
            val currentSymbol = (symbols.getOrNull(index) ?: symbols.firstOrNull() ?: "BTC").trim().uppercase(Locale.US)
            val ticker = newPrices[currentSymbol] ?: updatedCache[currentSymbol]?.let {
                CoinTicker(it.price, it.changePercent, it.changeText, it.highPrice, it.lowPrice, it.timestamp, it.sparkline)
            }

            _priceState.value = PriceUiState(
                coinSymbol = currentSymbol,
                priceText = ticker?.price ?: "--",
                changeText = ticker?.formattedChange ?: "",
                changePercent = ticker?.changePercent ?: 0.0,
                isStale = false,
                ageMarker = "",
                isLoading = false,
                sparkline = ticker?.sparkline ?: ""
            )
        }.onFailure { err ->
            consecutiveFailures++
            if (err is RateLimitException) {
                consecutiveFailures = maxOf(consecutiveFailures, 2)
            }

            val symbols = currentSettings.cryptoSymbols
            val index = currentSettings.currentCryptoIndex.coerceIn(0, (symbols.size - 1).coerceAtLeast(0))
            val currentSymbol = (symbols.getOrNull(index) ?: symbols.firstOrNull() ?: "BTC").trim().uppercase(Locale.US)
            val cached = cacheStore.cache.value.cryptoPrices[currentSymbol]
            val ageMarker = PriceRepository.formatAgeMarker(cached?.timestamp ?: 0L)

            _priceState.value = PriceUiState(
                coinSymbol = currentSymbol,
                priceText = cached?.price ?: "--",
                changeText = cached?.changeText ?: "",
                changePercent = cached?.changePercent ?: 0.0,
                isStale = true,
                ageMarker = ageMarker,
                isLoading = false,
                sparkline = cached?.sparkline ?: ""
            )
        }
    }

    suspend fun fetchUsdRate() {
        val currentSettings = settingsFlow.value
        if (!currentSettings.cryptoPriceEnabled) return

        val result = priceRepository.fetchUsdIdrRate()
        result.onSuccess { usdRate ->
            _usdRateState.value = PriceUiState(
                coinSymbol = "USD",
                priceText = usdRate.formattedRate,
                changeText = usdRate.formattedChange,
                changePercent = usdRate.changePercent,
                isStale = false,
                ageMarker = "",
                isLoading = false
            )
            cacheStore.updateUsdRate(
                rate = usdRate.formattedRate,
                change = usdRate.formattedChange,
                changePercent = usdRate.changePercent,
                timestamp = usdRate.timestamp
            )
        }.onFailure {
            val snap = cacheStore.cache.value
            if (snap.usdRate.isNotEmpty()) {
                val ageMarker = PriceRepository.formatAgeMarker(snap.usdTimestamp)
                _usdRateState.value = PriceUiState(
                    coinSymbol = "USD",
                    priceText = snap.usdRate,
                    changeText = snap.usdChange,
                    changePercent = snap.usdChangePercent,
                    isStale = true,
                    ageMarker = ageMarker,
                    isLoading = false
                )
            }
        }
    }

    suspend fun fetchIdxPrices() {
        val currentSettings = settingsFlow.value
        if (!currentSettings.showHomeIdx) return

        if (currentSettings.idxDisplayMode == "auto_rotate") {
            val result = idxRepository.fetchAllCategories(currentSettings.idxSymbols)
            val categoriesMap = result.getOrNull()
            if (!categoriesMap.isNullOrEmpty()) {
                val now = System.currentTimeMillis()
                val cachedCategories = mutableMapOf<String, List<CachedIdxQuote>>()
                var latestUpstreamTs = 0L
                categoriesMap.forEach { (cat, list) ->
                    cachedCategories[cat] = list.map { q ->
                        if (q.timestamp > latestUpstreamTs) latestUpstreamTs = q.timestamp
                        CachedIdxQuote(
                            symbol = q.symbol,
                            name = q.name,
                            price = q.price,
                            change = q.change,
                            changePercent = q.changePercent,
                            volume = q.volume,
                            high = q.high,
                            low = q.low,
                            timestamp = q.timestamp.takeIf { it > 0L } ?: now
                        )
                    }
                }
                val effectiveTs = latestUpstreamTs.takeIf { it > 0L } ?: now
                cacheStore.updateIdxCategories(cachedCategories, effectiveTs)
            }
        } else {
            val result = idxRepository.fetchIdxData(
                displayMode = currentSettings.idxDisplayMode,
                symbols = currentSettings.idxSymbols
            )
            val quotes = result.getOrNull()
            if (!quotes.isNullOrEmpty()) {
                val now = System.currentTimeMillis()
                val effectiveTs = quotes.maxOfOrNull { it.timestamp }?.takeIf { it > 0L } ?: now
                val list = quotes.map { q ->
                    CachedIdxQuote(
                        symbol = q.symbol,
                        name = q.name,
                        price = q.price,
                        change = q.change,
                        changePercent = q.changePercent,
                        volume = q.volume,
                        high = q.high,
                        low = q.low,
                        timestamp = q.timestamp.takeIf { it > 0L } ?: effectiveTs
                    )
                }
                val mode = currentSettings.idxDisplayMode.lowercase(Locale.US)
                cacheStore.updateIdxCategories(mapOf(mode to list), effectiveTs)
            }
        }
    }

    fun updatePriceDisplayForIndex(symbols: List<String>, index: Int) {
        if (symbols.isEmpty()) return
        val safeIdx = index.coerceIn(0, symbols.size - 1)
        val symbol = symbols[safeIdx].trim().uppercase(Locale.US)
        val cached = cacheStore.cache.value.cryptoPrices[symbol]
        val now = System.currentTimeMillis()
        val isStale = (cached == null) || (now - cached.timestamp > 60_000L)
        val ageMarker = if (cached != null && isStale) PriceRepository.formatAgeMarker(cached.timestamp) else ""
        _priceState.value = _priceState.value.copy(
            coinSymbol = symbol,
            priceText = cached?.price ?: "--",
            changeText = cached?.changeText ?: "",
            changePercent = cached?.changePercent ?: 0.0,
            isStale = isStale,
            ageMarker = ageMarker,
            sparkline = cached?.sparkline ?: ""
        )
    }

    fun clearPriceState() {
        _priceState.value = PriceUiState()
    }

    private fun updatePriceDisplayFromCache(currentSettings: LauncherSettings) {
        val symbols = currentSettings.cryptoSymbols
        if (symbols.isEmpty()) return
        val index = currentSettings.currentCryptoIndex.coerceIn(0, symbols.size - 1)
        val symbol = symbols[index].trim().uppercase(Locale.US)
        val cached = cacheStore.cache.value.cryptoPrices[symbol]
        if (cached != null) {
            val now = System.currentTimeMillis()
            val isStale = (now - cached.timestamp) > 60_000L
            val ageMarker = if (isStale) PriceRepository.formatAgeMarker(cached.timestamp) else ""
            _priceState.value = PriceUiState(
                coinSymbol = symbol,
                priceText = cached.price,
                changeText = cached.changeText,
                changePercent = cached.changePercent,
                isStale = isStale,
                ageMarker = ageMarker,
                isLoading = false,
                sparkline = cached.sparkline
            )
        }
    }

    private fun updateUsdRateDisplayFromCache() {
        val snap = cacheStore.cache.value
        if (snap.usdRate.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val isStale = (now - snap.usdTimestamp) > 60_000L
            val ageMarker = if (isStale) PriceRepository.formatAgeMarker(snap.usdTimestamp) else ""
            _usdRateState.value = PriceUiState(
                coinSymbol = "USD",
                priceText = snap.usdRate,
                changeText = snap.usdChange,
                changePercent = snap.usdChangePercent,
                isStale = isStale,
                ageMarker = ageMarker,
                isLoading = false
            )
        }
    }

    private fun CachedIdxQuote.toUi(
        isStale: Boolean,
        ageMarker: String,
        overrideSymbol: String = symbol
    ): IdxItemUi = IdxItemUi(
        symbol = overrideSymbol,
        name = name,
        priceText = IdxRepository.formatPrice(overrideSymbol, price),
        changeText = IdxRepository.formatPercent(changePercent),
        changePercent = changePercent,
        highPrice = if (high > 0) IdxRepository.formatPrice(overrideSymbol, high) else "",
        lowPrice = if (low > 0) IdxRepository.formatPrice(overrideSymbol, low) else "",
        volumeText = IdxRepository.formatVolume(volume),
        isStale = isStale,
        ageMarker = ageMarker
    )
}

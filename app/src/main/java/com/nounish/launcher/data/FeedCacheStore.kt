package com.nounish.launcher.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class CachedCoinPrice(
    val price: String,
    val changeText: String = "",
    val changePercent: Double = 0.0,
    val highPrice: String = "",
    val lowPrice: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val sparkline: String = ""
)

data class CachedIdxQuote(
    val symbol: String,
    val name: String,
    val price: Double,
    val change: Double,
    val changePercent: Double,
    val volume: Long = 0L,
    val high: Double = 0.0,
    val low: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

data class CachedNounsProposal(
    val id: Int,
    val title: String,
    val statusLabel: String,
    val statusIndex: Int,
    val proposer: String,
    val forVotes: Int,
    val againstVotes: Int,
    val abstainVotes: Int = 0,
    val quorum: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

data class CachedNounsCandidate(
    val slug: String,
    val title: String,
    val proposer: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class CachedNounsAuction(
    val nounId: Int,
    val amountWei: String,
    val amountEth: Double,
    val startTime: Long,
    val endTime: Long,
    val bidder: String,
    val settled: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class CachedLilDigestEvent(
    val id: String,
    val kind: String,
    val proposalId: String = "",
    val proposalTitle: String = "",
    val actor: String = "",
    val counterpart: String = "",
    val undelegated: Boolean = false,
    val nounIds: List<String> = emptyList(),
    val support: Int? = null,
    val voteWeight: Int? = null,
    val timestamp: Long = 0L,
    val href: String = "",
    val endsAt: Long? = null,
    val nounIdsCount: Int = 0
)

/**
 * Volatile market, IDX, and DAO feed caches kept strictly separate from
 * user preferences DataStore so high-frequency ticks (e.g. Binance WebSocket)
 * never trigger DataStore rewrites or re-sort installed apps.
 */
data class FeedCacheSnapshot(
    val cryptoPrices: Map<String, CachedCoinPrice> = emptyMap(),
    val usdRate: String = "",
    val usdChange: String = "",
    val usdChangePercent: Double = 0.0,
    val usdTimestamp: Long = 0L,
    val idxQuotes: Map<String, CachedIdxQuote> = emptyMap(),
    val idxCategories: Map<String, List<CachedIdxQuote>> = emptyMap(),
    val idxTimestamp: Long = 0L,
    val nounsProposals: List<CachedNounsProposal> = emptyList(),
    val nounsTimestamp: Long = 0L,
    val nounsCandidates: List<CachedNounsCandidate> = emptyList(),
    val nounsCandidatesTimestamp: Long = 0L,
    val nounsAuction: CachedNounsAuction? = null,
    val nounsAuctionTimestamp: Long = 0L,
    val lilNounsProposals: List<CachedNounsProposal> = emptyList(),
    val lilNounsTimestamp: Long = 0L,
    val lilNounsDigest: List<CachedLilDigestEvent> = emptyList(),
    val lilNounsDigestTimestamp: Long = 0L
)

class FeedCacheStore(
    private val cacheFile: File,
    private val scope: CoroutineScope,
    private val throttleMs: Long = DEFAULT_THROTTLE_MS
) {
    constructor(context: Context, scope: CoroutineScope) : this(
        cacheFile = File(context.filesDir, CACHE_FILE_NAME),
        scope = scope
    )

    private val _cache = MutableStateFlow(loadSyncFromDisk())
    val cache: StateFlow<FeedCacheSnapshot> = _cache.asStateFlow()

    @Volatile
    private var isDirty = false
    private val writeLock = Any()
    private var scheduledWriteJob: Job? = null

    fun updateCryptoPrices(prices: Map<String, CachedCoinPrice>, immediatePersist: Boolean = false) {
        _cache.update { it.copy(cryptoPrices = prices) }
        schedulePersist(immediate = immediatePersist)
    }

    fun updateCryptoPrice(symbol: String, price: CachedCoinPrice, immediatePersist: Boolean = false) {
        _cache.update { current ->
            val updated = current.cryptoPrices.toMutableMap()
            updated[symbol] = price
            current.copy(cryptoPrices = updated)
        }
        schedulePersist(immediate = immediatePersist)
    }

    fun updateUsdRate(rate: String, change: String, changePercent: Double, timestamp: Long) {
        _cache.update {
            it.copy(
                usdRate = rate,
                usdChange = change,
                usdChangePercent = changePercent,
                usdTimestamp = timestamp
            )
        }
        schedulePersist(immediate = false)
    }

    fun updateIdxCategories(categories: Map<String, List<CachedIdxQuote>>, timestamp: Long) {
        val flatQuotes = mutableMapOf<String, CachedIdxQuote>()
        categories.values.forEach { list ->
            list.forEach { q ->
                flatQuotes[q.symbol.uppercase(Locale.US)] = q
            }
        }
        _cache.update { current ->
            current.copy(
                idxCategories = categories,
                idxQuotes = if (flatQuotes.isNotEmpty()) flatQuotes else current.idxQuotes,
                idxTimestamp = timestamp
            )
        }
        schedulePersist(immediate = false)
    }

    fun updateNounsAuction(auction: CachedNounsAuction?, timestamp: Long) {
        _cache.update {
            it.copy(
                nounsAuction = auction,
                nounsAuctionTimestamp = if (auction != null) timestamp else 0L
            )
        }
        schedulePersist(immediate = false)
    }

    fun updateNounsProposals(proposals: List<CachedNounsProposal>, timestamp: Long) {
        _cache.update {
            it.copy(
                nounsProposals = proposals,
                nounsTimestamp = timestamp
            )
        }
        schedulePersist(immediate = false)
    }

    fun updateNounsCandidates(candidates: List<CachedNounsCandidate>, timestamp: Long) {
        _cache.update {
            it.copy(
                nounsCandidates = candidates,
                nounsCandidatesTimestamp = timestamp
            )
        }
        schedulePersist(immediate = false)
    }

    fun updateLilNounsProposals(proposals: List<CachedNounsProposal>, timestamp: Long) {
        _cache.update {
            it.copy(
                lilNounsProposals = proposals,
                lilNounsTimestamp = timestamp
            )
        }
        schedulePersist(immediate = false)
    }

    fun updateLilNounsDigest(events: List<CachedLilDigestEvent>, timestamp: Long) {
        _cache.update {
            it.copy(
                lilNounsDigest = events,
                lilNounsDigestTimestamp = timestamp
            )
        }
        schedulePersist(immediate = false)
    }

    fun flushToDisk() {
        if (!isDirty) return
        scheduledWriteJob?.cancel()
        scheduledWriteJob = null
        scope.launch(Dispatchers.IO) {
            writeSnapshotToDisk(_cache.value)
        }
    }

    fun flushBlocking() {
        if (!isDirty) return
        scheduledWriteJob?.cancel()
        scheduledWriteJob = null
        writeSnapshotToDisk(_cache.value)
    }

    private fun schedulePersist(immediate: Boolean) {
        isDirty = true
        if (immediate) {
            scheduledWriteJob?.cancel()
            scheduledWriteJob = scope.launch(Dispatchers.IO) {
                writeSnapshotToDisk(_cache.value)
            }
            return
        }
        if (scheduledWriteJob?.isActive == true) return
        scheduledWriteJob = scope.launch(Dispatchers.IO) {
            delay(throttleMs)
            if (isDirty) {
                writeSnapshotToDisk(_cache.value)
            }
        }
    }

    private fun loadSyncFromDisk(): FeedCacheSnapshot {
        return try {
            if (!cacheFile.exists() || cacheFile.length() == 0L) {
                FeedCacheSnapshot()
            } else {
                decodeFromJson(cacheFile.readText(Charsets.UTF_8))
            }
        } catch (_: Exception) {
            FeedCacheSnapshot()
        }
    }

    private fun writeSnapshotToDisk(snapshot: FeedCacheSnapshot) {
        synchronized(writeLock) {
            try {
                cacheFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
                tmp.writeText(encodeToJson(snapshot), Charsets.UTF_8)
                if (cacheFile.exists()) cacheFile.delete()
                if (!tmp.renameTo(cacheFile)) {
                    cacheFile.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                    tmp.delete()
                }
                isDirty = false
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private const val CACHE_FILE_NAME = "feed_cache.json"
        const val DEFAULT_THROTTLE_MS = 30_000L

        fun encodeToJson(snapshot: FeedCacheSnapshot): String {
            val root = JSONObject()
            root.put("version", 1)

            // Crypto prices
            val cryptoObj = JSONObject()
            snapshot.cryptoPrices.forEach { (sym, c) ->
                cryptoObj.put(sym, JSONObject().apply {
                    put("price", c.price)
                    put("changeText", c.changeText)
                    put("changePercent", c.changePercent)
                    put("highPrice", c.highPrice)
                    put("lowPrice", c.lowPrice)
                    put("timestamp", c.timestamp)
                    put("sparkline", c.sparkline)
                })
            }
            root.put("cryptoPrices", cryptoObj)

            // USD rate
            root.put("usdRate", snapshot.usdRate)
            root.put("usdChange", snapshot.usdChange)
            root.put("usdChangePercent", snapshot.usdChangePercent)
            root.put("usdTimestamp", snapshot.usdTimestamp)

            // IDX quotes & categories
            val idxQuotesObj = JSONObject()
            snapshot.idxQuotes.forEach { (sym, q) ->
                idxQuotesObj.put(sym, encodeIdxQuote(q))
            }
            root.put("idxQuotes", idxQuotesObj)

            val idxCatsObj = JSONObject()
            snapshot.idxCategories.forEach { (cat, list) ->
                val arr = JSONArray()
                list.forEach { arr.put(encodeIdxQuote(it)) }
                idxCatsObj.put(cat, arr)
            }
            root.put("idxCategories", idxCatsObj)
            root.put("idxTimestamp", snapshot.idxTimestamp)

            // Nouns proposals
            root.put("nounsProposals", encodeProposals(snapshot.nounsProposals))
            root.put("nounsTimestamp", snapshot.nounsTimestamp)

            // Nouns candidates
            val candArr = JSONArray()
            snapshot.nounsCandidates.forEach { c ->
                candArr.put(JSONObject().apply {
                    put("slug", c.slug)
                    put("title", c.title)
                    put("proposer", c.proposer)
                    put("timestamp", c.timestamp)
                })
            }
            root.put("nounsCandidates", candArr)
            root.put("nounsCandidatesTimestamp", snapshot.nounsCandidatesTimestamp)

            // Nouns auction
            snapshot.nounsAuction?.let { a ->
                root.put("nounsAuction", JSONObject().apply {
                    put("nounId", a.nounId)
                    put("amountWei", a.amountWei)
                    put("amountEth", a.amountEth)
                    put("startTime", a.startTime)
                    put("endTime", a.endTime)
                    put("bidder", a.bidder)
                    put("settled", a.settled)
                    put("timestamp", a.timestamp)
                })
            }
            root.put("nounsAuctionTimestamp", snapshot.nounsAuctionTimestamp)

            // Lil Nouns proposals
            root.put("lilNounsProposals", encodeProposals(snapshot.lilNounsProposals))
            root.put("lilNounsTimestamp", snapshot.lilNounsTimestamp)

            // Lil Nouns digest
            val digestArr = JSONArray()
            snapshot.lilNounsDigest.forEach { e ->
                digestArr.put(JSONObject().apply {
                    put("id", e.id)
                    put("kind", e.kind)
                    put("proposalId", e.proposalId)
                    put("proposalTitle", e.proposalTitle)
                    put("actor", e.actor)
                    put("counterpart", e.counterpart)
                    put("undelegated", e.undelegated)
                    if (e.nounIds.isNotEmpty()) {
                        val nArr = JSONArray()
                        e.nounIds.forEach { nArr.put(it) }
                        put("nounIds", nArr)
                    }
                    e.support?.let { put("support", it) }
                    e.voteWeight?.let { put("voteWeight", it) }
                    put("timestamp", e.timestamp)
                    put("href", e.href)
                    e.endsAt?.let { put("endsAt", it) }
                    put("nounIdsCount", e.nounIdsCount)
                })
            }
            root.put("lilNounsDigest", digestArr)
            root.put("lilNounsDigestTimestamp", snapshot.lilNounsDigestTimestamp)

            return root.toString()
        }

        fun decodeFromJson(raw: String): FeedCacheSnapshot {
            if (raw.isBlank()) return FeedCacheSnapshot()
            return try {
                val root = JSONObject(raw)

                val cryptoPrices = mutableMapOf<String, CachedCoinPrice>()
                root.optJSONObject("cryptoPrices")?.let { obj ->
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val sym = keys.next()
                        val item = obj.optJSONObject(sym) ?: continue
                        cryptoPrices[sym] = CachedCoinPrice(
                            price = item.optString("price", ""),
                            changeText = item.optString("changeText", ""),
                            changePercent = item.optDouble("changePercent", 0.0),
                            highPrice = item.optString("highPrice", ""),
                            lowPrice = item.optString("lowPrice", ""),
                            timestamp = item.optLong("timestamp", 0L),
                            sparkline = item.optString("sparkline", "")
                        )
                    }
                }

                val idxQuotes = mutableMapOf<String, CachedIdxQuote>()
                root.optJSONObject("idxQuotes")?.let { obj ->
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val sym = keys.next()
                        val item = obj.optJSONObject(sym) ?: continue
                        idxQuotes[sym] = decodeIdxQuote(item)
                    }
                }

                val idxCategories = mutableMapOf<String, List<CachedIdxQuote>>()
                root.optJSONObject("idxCategories")?.let { obj ->
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val cat = keys.next()
                        val arr = obj.optJSONArray(cat) ?: continue
                        val list = ArrayList<CachedIdxQuote>(arr.length())
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { list.add(decodeIdxQuote(it)) }
                        }
                        idxCategories[cat] = list
                    }
                }

                val nounsProposals = decodeProposals(root.optJSONArray("nounsProposals"))

                val nounsCandidates = mutableListOf<CachedNounsCandidate>()
                root.optJSONArray("nounsCandidates")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        nounsCandidates.add(
                            CachedNounsCandidate(
                                slug = obj.optString("slug", ""),
                                title = obj.optString("title", ""),
                                proposer = obj.optString("proposer", ""),
                                timestamp = obj.optLong("timestamp", 0L)
                            )
                        )
                    }
                }

                val nounsAuction = root.optJSONObject("nounsAuction")?.let { obj ->
                    CachedNounsAuction(
                        nounId = obj.optInt("nounId", 0),
                        amountWei = obj.optString("amountWei", "0"),
                        amountEth = obj.optDouble("amountEth", 0.0),
                        startTime = obj.optLong("startTime", 0L),
                        endTime = obj.optLong("endTime", 0L),
                        bidder = obj.optString("bidder", ""),
                        settled = obj.optBoolean("settled", false),
                        timestamp = obj.optLong("timestamp", 0L)
                    )
                }

                val lilNounsProposals = decodeProposals(root.optJSONArray("lilNounsProposals"))

                val lilNounsDigest = mutableListOf<CachedLilDigestEvent>()
                root.optJSONArray("lilNounsDigest")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val nounIdsList = mutableListOf<String>()
                        obj.optJSONArray("nounIds")?.let { nArr ->
                            for (j in 0 until nArr.length()) {
                                val nId = nArr.optString(j, "").trim()
                                if (nId.isNotEmpty()) nounIdsList.add(nId)
                            }
                        }
                        lilNounsDigest.add(
                            CachedLilDigestEvent(
                                id = obj.optString("id", ""),
                                kind = obj.optString("kind", ""),
                                proposalId = obj.optString("proposalId", ""),
                                proposalTitle = obj.optString("proposalTitle", ""),
                                actor = obj.optString("actor", ""),
                                counterpart = obj.optString("counterpart", ""),
                                undelegated = obj.optBoolean("undelegated", false),
                                nounIds = nounIdsList,
                                support = if (obj.has("support")) obj.optInt("support") else null,
                                voteWeight = if (obj.has("voteWeight")) obj.optInt("voteWeight") else null,
                                timestamp = obj.optLong("timestamp", 0L),
                                href = obj.optString("href", ""),
                                endsAt = if (obj.has("endsAt")) obj.optLong("endsAt") else null,
                                nounIdsCount = obj.optInt("nounIdsCount", 0)
                            )
                        )
                    }
                }

                FeedCacheSnapshot(
                    cryptoPrices = cryptoPrices,
                    usdRate = root.optString("usdRate", ""),
                    usdChange = root.optString("usdChange", ""),
                    usdChangePercent = root.optDouble("usdChangePercent", 0.0),
                    usdTimestamp = root.optLong("usdTimestamp", 0L),
                    idxQuotes = idxQuotes,
                    idxCategories = idxCategories,
                    idxTimestamp = root.optLong("idxTimestamp", 0L),
                    nounsProposals = nounsProposals,
                    nounsTimestamp = root.optLong("nounsTimestamp", 0L),
                    nounsCandidates = nounsCandidates,
                    nounsCandidatesTimestamp = root.optLong("nounsCandidatesTimestamp", 0L),
                    nounsAuction = nounsAuction,
                    nounsAuctionTimestamp = root.optLong("nounsAuctionTimestamp", 0L),
                    lilNounsProposals = lilNounsProposals,
                    lilNounsTimestamp = root.optLong("lilNounsTimestamp", 0L),
                    lilNounsDigest = lilNounsDigest,
                    lilNounsDigestTimestamp = root.optLong("lilNounsDigestTimestamp", 0L)
                )
            } catch (_: Exception) {
                FeedCacheSnapshot()
            }
        }

        private fun encodeIdxQuote(q: CachedIdxQuote): JSONObject = JSONObject().apply {
            put("symbol", q.symbol)
            put("name", q.name)
            put("price", q.price)
            put("change", q.change)
            put("changePercent", q.changePercent)
            put("volume", q.volume)
            put("high", q.high)
            put("low", q.low)
            put("timestamp", q.timestamp)
        }

        private fun decodeIdxQuote(obj: JSONObject): CachedIdxQuote = CachedIdxQuote(
            symbol = obj.optString("symbol", ""),
            name = obj.optString("name", ""),
            price = obj.optDouble("price", 0.0),
            change = obj.optDouble("change", 0.0),
            changePercent = obj.optDouble("changePercent", 0.0),
            volume = obj.optLong("volume", 0L),
            high = obj.optDouble("high", 0.0),
            low = obj.optDouble("low", 0.0),
            timestamp = obj.optLong("timestamp", 0L)
        )

        private fun encodeProposals(proposals: List<CachedNounsProposal>): JSONArray {
            val arr = JSONArray()
            proposals.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("statusLabel", p.statusLabel)
                    put("statusIndex", p.statusIndex)
                    put("proposer", p.proposer)
                    put("forVotes", p.forVotes)
                    put("againstVotes", p.againstVotes)
                    put("abstainVotes", p.abstainVotes)
                    put("quorum", p.quorum)
                    put("timestamp", p.timestamp)
                })
            }
            return arr
        }

        private fun decodeProposals(arr: JSONArray?): List<CachedNounsProposal> {
            if (arr == null) return emptyList()
            val list = ArrayList<CachedNounsProposal>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    CachedNounsProposal(
                        id = obj.optInt("id", 0),
                        title = obj.optString("title", ""),
                        statusLabel = obj.optString("statusLabel", "Unknown"),
                        statusIndex = obj.optInt("statusIndex", 0),
                        proposer = obj.optString("proposer", ""),
                        forVotes = obj.optInt("forVotes", 0),
                        againstVotes = obj.optInt("againstVotes", 0),
                        abstainVotes = obj.optInt("abstainVotes", 0),
                        quorum = obj.optInt("quorum", 0),
                        timestamp = obj.optLong("timestamp", 0L)
                    )
                )
            }
            return list
        }
    }
}

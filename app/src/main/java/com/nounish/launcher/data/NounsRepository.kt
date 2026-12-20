package com.nounish.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale

data class NounsAuction(
    val nounId: Int,
    val amountWei: String,
    val amountEth: Double,
    val startTime: Long,
    val endTime: Long,
    val bidder: String,
    val settled: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class NounsAuctionUi(
    val nounId: Int,
    val amountWei: String,
    val amountEth: Double,
    val amountFormatted: String,
    val startTime: Long,
    val endTime: Long,
    val bidder: String,
    val bidderFormatted: String,
    val settled: Boolean,
    val timeLeftFormatted: String,
    val isStale: Boolean = false,
    val ageMarker: String = ""
)

data class NounsAuctionClient(
    val name: String,
    val urlTemplate: String
) {
    fun buildUrl(nounId: Int): String {
        return if (urlTemplate.contains("{id}")) {
            urlTemplate.replace("{id}", nounId.toString())
        } else {
            urlTemplate
        }
    }
}

data class NounsProposal(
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

data class NounsProposalUi(
    val id: Int,
    val title: String,
    val statusLabel: String,
    val statusIndex: Int,
    val proposer: String,
    val proposerFormatted: String = "",
    val forVotes: Int,
    val againstVotes: Int,
    val abstainVotes: Int = 0,
    val quorum: Int = 0,
    val isStale: Boolean = false,
    val ageMarker: String = ""
)

data class NounsCandidate(
    val slug: String,
    val title: String,
    val proposer: String,
    val statusLabel: String = "Candidate",
    val timestamp: Long = System.currentTimeMillis()
)

data class CandidatesPage(
    val candidates: List<NounsCandidate>,
    val nextPageKey: String?
)

data class NounsCandidateUi(
    val slug: String,
    val title: String,
    val proposer: String,
    val proposerFormatted: String = "",
    val statusLabel: String = "Candidate",
    val isStale: Boolean = false,
    val ageMarker: String = ""
)

data class RawProposalStruct(
    val id: Int,
    val proposer: String,
    val quorum: Int,
    val forVotes: Int,
    val againstVotes: Int,
    val abstainVotes: Int,
    val creationBlock: Long
)

class NounsRepository {

    suspend fun fetchProposals(
        limit: Int = 10,
        status: String = "All",
        beforeId: Int? = null,
        customRpcUrl: String? = null
    ): Result<List<NounsProposal>> = withContext(Dispatchers.IO) {
        val targetLimit = limit.coerceIn(1, 25)
        val isAllStatus = status.equals("All", ignoreCase = true)
        val batchWindow = if (isAllStatus) targetLimit else (targetLimit * 3).coerceIn(12, 30)

        if (beforeId != null && beforeId <= 0) {
            return@withContext Result.success(emptyList())
        }

        val endpoints = resolveRpcEndpoints(customRpcUrl)
        for (rpcUrl in endpoints) {
            try {
                val startId: Int
                if (beforeId != null) {
                    startId = beforeId
                } else {
                    // 1. Query proposalCount() -> selector 0xda35c664 on DAO Proxy
                    val countPayload = JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", 1)
                        put("method", "eth_call")
                        val callObj = JSONObject().apply {
                            put("to", DAO_PROXY_CONTRACT)
                            put("data", PROPOSAL_COUNT_SELECTOR)
                        }
                        put("params", org.json.JSONArray(listOf(callObj, "latest")))
                    }

                    val countRespStr = postJsonRpc(rpcUrl, countPayload.toString()) ?: continue
                    val countRoot = JSONObject(countRespStr)
                    val countHex = countRoot.optString("result", "").removePrefix("0x").trim()
                    if (countHex.isEmpty() || countHex.startsWith("null")) continue

                    val totalCount = BigInteger(countHex, 16).toInt()
                    if (totalCount <= 0) continue
                    startId = totalCount
                }

                val lowestId = (startId - batchWindow + 1).coerceAtLeast(1)
                if (startId < 1 || lowestId > startId) {
                    return@withContext Result.success(emptyList())
                }
                val ids = (startId downTo lowestId).toList()
                if (ids.isEmpty()) {
                    return@withContext Result.success(emptyList())
                }

                // 2. Batch query proposals(id) [0x013cf08b] and state(id) [0x3e4f49e6]
                val structBatch = org.json.JSONArray()
                ids.forEachIndexed { idx, propId ->
                    val paddedId = propId.toString(16).padStart(64, '0')
                    structBatch.put(JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", idx * 2 + 1)
                        put("method", "eth_call")
                        val pObj = JSONObject().apply {
                            put("to", DAO_PROXY_CONTRACT)
                            put("data", PROPOSALS_SELECTOR + paddedId)
                        }
                        put("params", org.json.JSONArray(listOf(pObj, "latest")))
                    })
                    structBatch.put(JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", idx * 2 + 2)
                        put("method", "eth_call")
                        val sObj = JSONObject().apply {
                            put("to", DAO_PROXY_CONTRACT)
                            put("data", PROPOSAL_STATE_SELECTOR + paddedId)
                        }
                        put("params", org.json.JSONArray(listOf(sObj, "latest")))
                    })
                }

                val batchRespStr = postJsonRpc(rpcUrl, structBatch.toString()) ?: continue
                val batchArr = org.json.JSONArray(batchRespStr)
                val resultById = HashMap<Int, String>(batchArr.length())
                for (i in 0 until batchArr.length()) {
                    val item = batchArr.optJSONObject(i) ?: continue
                    val rpcId = item.optInt("id", -1)
                    val res = item.optString("result", "")
                    if (rpcId != -1 && res.isNotBlank() && res != "0x") {
                        resultById[rpcId] = res
                    }
                }

                data class PendingProposal(
                    val struct: RawProposalStruct,
                    val statusIndex: Int,
                    val statusLabel: String
                )

                val matchedProposals = mutableListOf<PendingProposal>()
                for (idx in ids.indices) {
                    val propId = ids[idx]
                    val structHex = resultById[idx * 2 + 1] ?: continue
                    val stateHex = resultById[idx * 2 + 2] ?: continue

                    val struct = decodeProposalStruct(propId, structHex) ?: continue
                    val stateClean = stateHex.removePrefix("0x").trim()
                    val stateIndex = if (stateClean.isNotEmpty()) BigInteger(stateClean, 16).toInt() else 0
                    val stateLabel = stateLabelForIndex(stateIndex)

                    if (isAllStatus || stateLabel.equals(status, ignoreCase = true)) {
                        matchedProposals.add(PendingProposal(struct, stateIndex, stateLabel))
                        if (matchedProposals.size >= targetLimit) break
                    }
                }

                if (matchedProposals.isEmpty() && isAllStatus) continue

                // 3. Fetch missing proposal titles from ProposalCreated event logs at exact creationBlock
                val missingTitles = matchedProposals.filter { !proposalTitleCache.containsKey(it.struct.id) && it.struct.creationBlock > 0L }
                if (missingTitles.isNotEmpty()) {
                    val logsBatch = org.json.JSONArray()
                    for (pending in missingTitles) {
                        val blockHex = "0x" + pending.struct.creationBlock.toString(16)
                        logsBatch.put(JSONObject().apply {
                            put("jsonrpc", "2.0")
                            put("id", pending.struct.id)
                            put("method", "eth_getLogs")
                            val filterObj = JSONObject().apply {
                                put("address", DAO_PROXY_CONTRACT)
                                put("fromBlock", blockHex)
                                put("toBlock", blockHex)
                                put("topics", org.json.JSONArray(listOf(PROPOSAL_CREATED_TOPIC)))
                            }
                            put("params", org.json.JSONArray(listOf(filterObj)))
                        })
                    }

                    // Try current RPC first, fallback to remaining endpoints if eth_getLogs is restricted
                    var logsRespStr = postJsonRpc(rpcUrl, logsBatch.toString())
                    if (logsRespStr.isNullOrBlank() || !logsRespStr.trim().startsWith("[")) {
                        for (fallbackRpc in endpoints) {
                            if (fallbackRpc == rpcUrl) continue
                            val alt = postJsonRpc(fallbackRpc, logsBatch.toString())
                            if (!alt.isNullOrBlank() && alt.trim().startsWith("[")) {
                                logsRespStr = alt
                                break
                            }
                        }
                    }

                    if (logsRespStr != null && logsRespStr.trim().startsWith("[")) {
                        try {
                            val logsArr = org.json.JSONArray(logsRespStr)
                            for (i in 0 until logsArr.length()) {
                                val rpcItem = logsArr.optJSONObject(i) ?: continue
                                val propId = rpcItem.optInt("id", 0)
                                val logsResult = rpcItem.optJSONArray("result") ?: continue
                                for (j in 0 until logsResult.length()) {
                                    val logObj = logsResult.optJSONObject(j) ?: continue
                                    val dataHex = logObj.optString("data", "")
                                    val decoded = decodeProposalCreatedDescription(dataHex)
                                    if (decoded != null && (decoded.first == propId || logsResult.length() == 1)) {
                                        val title = extractProposalTitle(decoded.second, propId)
                                        proposalTitleCache[propId] = title
                                        break
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }

                val now = System.currentTimeMillis()
                val proposals = matchedProposals.map { pending ->
                    val id = pending.struct.id
                    NounsProposal(
                        id = id,
                        title = proposalTitleCache[id] ?: "Proposal #$id",
                        statusLabel = pending.statusLabel,
                        statusIndex = pending.statusIndex,
                        proposer = pending.struct.proposer,
                        forVotes = pending.struct.forVotes,
                        againstVotes = pending.struct.againstVotes,
                        abstainVotes = pending.struct.abstainVotes,
                        quorum = pending.struct.quorum,
                        timestamp = now
                    )
                }

                return@withContext Result.success(proposals)
            } catch (_: Exception) {
                // Try next RPC endpoint
            }
        }

        Result.failure(RuntimeException("Failed to fetch Nouns proposals from Ethereum RPC endpoints"))
    }

    suspend fun fetchCandidates(
        limit: Int = 10,
        customRpcUrl: String? = null
    ): Result<List<NounsCandidate>> = withContext(Dispatchers.IO) {
        val page = fetchCandidatesPageViaRpc(limit, null, customRpcUrl)
        if (page.candidates.isNotEmpty()) {
            Result.success(page.candidates)
        } else {
            Result.failure(RuntimeException("No candidates found on-chain"))
        }
    }

    suspend fun fetchCandidatesPage(
        limit: Int = 10,
        pageKey: String? = null,
        customRpcUrl: String? = null
    ): Result<CandidatesPage> = withContext(Dispatchers.IO) {
        try {
            val page = fetchCandidatesPageViaRpc(limit, pageKey, customRpcUrl)
            Result.success(page)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun postJsonRpc(rpcUrl: String, payloadJson: String, timeoutMs: Int = 7_000): String? =
        SimpleHttpClient.postJson(rpcUrl, payloadJson, connectTimeoutMs = timeoutMs, readTimeoutMs = timeoutMs)

    private fun fetchCandidatesPageViaRpc(
        limit: Int,
        pageKey: String? = null,
        customRpcUrl: String? = null
    ): CandidatesPage {
        val endpoints = resolveRpcEndpoints(customRpcUrl)
        val alchemyEndpoint = endpoints.firstOrNull { it.contains("alchemy.com", ignoreCase = true) }

        if (alchemyEndpoint != null && (pageKey == null || !pageKey.startsWith("block:"))) {
            val alchemyPage = fetchCandidatesViaAlchemy(alchemyEndpoint, limit, pageKey)
            if (alchemyPage != null) return alchemyPage
        }

        val startToBlock = pageKey
            ?.takeIf { it.startsWith("block:") }
            ?.removePrefix("block:")
            ?.toLongOrNull()
        return fetchCandidatesViaLogs(endpoints, limit, startToBlock)
    }

    private fun fetchCandidatesViaAlchemy(
        rpcUrl: String,
        limit: Int,
        pageKey: String?
    ): CandidatesPage? {
        val transferPayload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", "alchemy_getAssetTransfers")
            val paramsObj = JSONObject().apply {
                put("toAddress", CANDIDATE_CONTRACT)
                put("category", org.json.JSONArray(listOf("external")))
                put("excludeZeroValue", false)
                put("maxCount", "0x" + Integer.toHexString(limit * 2))
                put("order", "desc")
                if (!pageKey.isNullOrBlank()) {
                    put("pageKey", pageKey)
                }
            }
            put("params", org.json.JSONArray(listOf(paramsObj)))
        }

        val transfersJson = postJsonRpc(rpcUrl, transferPayload.toString(), timeoutMs = 7_000) ?: return null
        val transfersRoot = JSONObject(transfersJson)
        val resultObj = transfersRoot.optJSONObject("result") ?: return null
        val nextPageKey = resultObj.optString("pageKey", "").trim().takeIf { it.isNotEmpty() }
        val transfersArr = resultObj.optJSONArray("transfers") ?: return CandidatesPage(emptyList(), nextPageKey)

        val hashes = mutableListOf<String>()
        for (i in 0 until minOf(transfersArr.length(), limit * 2)) {
            val h = transfersArr.getJSONObject(i).optString("hash")
            if (h.isNotBlank()) hashes.add(h)
        }
        if (hashes.isEmpty()) return CandidatesPage(emptyList(), nextPageKey)

        val batchArr = org.json.JSONArray()
        hashes.forEachIndexed { idx, h ->
            batchArr.put(JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", idx + 1)
                put("method", "eth_getTransactionReceipt")
                put("params", org.json.JSONArray(listOf(h)))
            })
        }

        val batchJson = postJsonRpc(rpcUrl, batchArr.toString(), timeoutMs = 8_000) ?: return null
        val receiptsArr = org.json.JSONArray(batchJson)
        val candidates = mutableListOf<NounsCandidate>()
        val seenSlugs = mutableSetOf<String>()
        val now = System.currentTimeMillis()

        for (i in 0 until receiptsArr.length()) {
            val rObj = receiptsArr.getJSONObject(i)
            val receipt = rObj.optJSONObject("result") ?: continue
            val logs = receipt.optJSONArray("logs") ?: continue
            for (j in 0 until logs.length()) {
                val cand = decodeCandidateFromLog(logs.getJSONObject(j), seenSlugs, now) ?: continue
                candidates.add(cand)
                if (candidates.size >= limit) return CandidatesPage(candidates, nextPageKey)
            }
        }
        return CandidatesPage(candidates, nextPageKey)
    }

    /**
     * Standard Ethereum JSON-RPC candidate scanner using `eth_getLogs`, avoiding vendor lock-in.
     */
    private fun fetchCandidatesViaLogs(
        endpoints: List<String>,
        limit: Int,
        startToBlock: Long?
    ): CandidatesPage {
        val blockPayload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", "eth_blockNumber")
            put("params", org.json.JSONArray())
        }.toString()

        var curTo = startToBlock ?: -1L
        var activeRpcIdx = 0
        if (curTo < 0L) {
            for (idx in endpoints.indices) {
                val resp = postJsonRpc(endpoints[idx], blockPayload, timeoutMs = 5_000) ?: continue
                val hex = runCatching { JSONObject(resp).optString("result", "") }.getOrNull().orEmpty()
                val num = hex.removePrefix("0x").trim().toLongOrNull(16)
                if (num != null && num > 0L) {
                    curTo = num
                    activeRpcIdx = idx
                    break
                }
            }
        }
        if (curTo <= 0L) return CandidatesPage(emptyList(), null)

        val candidates = mutableListOf<NounsCandidate>()
        val seenSlugs = mutableSetOf<String>()
        val now = System.currentTimeMillis()
        var chunkSize = 50_000L
        var chunksScanned = 0

        while (curTo > 0L && chunksScanned < 8 && candidates.size < limit) {
            val curFrom = (curTo - chunkSize + 1L).coerceAtLeast(1L)
            val logsPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 1)
                put("method", "eth_getLogs")
                val filterObj = JSONObject().apply {
                    put("address", CANDIDATE_CONTRACT)
                    put("fromBlock", "0x" + curFrom.toString(16))
                    put("toBlock", "0x" + curTo.toString(16))
                    put("topics", org.json.JSONArray(listOf(CANDIDATE_CREATED_TOPIC)))
                }
                put("params", org.json.JSONArray(listOf(filterObj)))
            }.toString()

            var logsArr: org.json.JSONArray? = null
            var rangeRejected = false
            for (attempt in endpoints.indices) {
                val rpc = endpoints[(activeRpcIdx + attempt) % endpoints.size]
                val respStr = postJsonRpc(rpc, logsPayload, timeoutMs = 7_000) ?: continue
                val root = runCatching { JSONObject(respStr) }.getOrNull() ?: continue
                val result = root.optJSONArray("result")
                if (result != null) {
                    logsArr = result
                    activeRpcIdx = (activeRpcIdx + attempt) % endpoints.size
                    break
                }
                val errMsg = root.optJSONObject("error")?.optString("message", "").orEmpty().lowercase(Locale.US)
                if ("range" in errMsg || "exceed" in errMsg || "limit" in errMsg || "10000" in errMsg) {
                    rangeRejected = true
                }
            }

            if (logsArr == null && rangeRejected && chunkSize > 2_000L) {
                chunkSize = (chunkSize / 5L).coerceAtLeast(2_000L)
                continue
            }
            if (logsArr == null) {
                activeRpcIdx = (activeRpcIdx + 1) % endpoints.size
                curTo = curFrom - 1L
                chunksScanned++
                continue
            }

            for (i in logsArr.length() - 1 downTo 0) {
                val cand = decodeCandidateFromLog(logsArr.optJSONObject(i) ?: continue, seenSlugs, now) ?: continue
                candidates.add(cand)
                if (candidates.size >= limit) {
                    val nextKey = if (curFrom > 1L) "block:${curFrom - 1L}" else null
                    return CandidatesPage(candidates, nextKey)
                }
            }

            curTo = curFrom - 1L
            chunksScanned++
        }

        val nextKey = if (curTo > 0L) "block:$curTo" else null
        return CandidatesPage(candidates, nextKey)
    }

    private fun decodeCandidateFromLog(
        log: JSONObject,
        seenSlugs: MutableSet<String>,
        now: Long
    ): NounsCandidate? {
        val topics = log.optJSONArray("topics") ?: return null
        if (topics.length() < 2) return null
        val t0 = topics.optString(0)
        if (!t0.equals(CANDIDATE_CREATED_TOPIC, ignoreCase = true)) return null
        val t1 = topics.optString(1)
        val proposer = if (t1.length >= 26) "0x" + t1.substring(26).lowercase(Locale.US) else t1.lowercase(Locale.US)
        val hexData = log.optString("data").removePrefix("0x")
        if (hexData.length < 384) return null

        return try {
            val raw = hexStringToByteArray(hexData)
            val descOffset = readBigInt(raw, 128, 32)
            val slugOffset = readBigInt(raw, 160, 32)
            if (slugOffset + 32 > raw.size) return null
            val slugLen = readBigInt(raw, slugOffset, 32)
            val slugStart = slugOffset + 32
            if (slugStart + slugLen > raw.size || slugLen <= 0) return null
            val slug = String(raw, slugStart, slugLen, Charsets.UTF_8).trim()
            if (slug.isBlank() || !seenSlugs.add(slug)) return null

            var desc = ""
            if (descOffset + 32 <= raw.size) {
                val descLen = readBigInt(raw, descOffset, 32)
                val descStart = descOffset + 32
                if (descStart + descLen <= raw.size && descLen > 0) {
                    desc = String(raw, descStart, descLen, Charsets.UTF_8)
                }
            }

            var title = slug
            for (line in desc.lines()) {
                val trimmed = line.trim().trimStart('#').trim()
                if (trimmed.isNotBlank()) {
                    title = trimmed
                    break
                }
            }

            NounsCandidate(
                slug = slug,
                title = title,
                proposer = proposer,
                timestamp = now
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun hexStringToByteArray(hex: String): ByteArray {
        val len = hex.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len - 1) {
            data[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private fun readBigInt(bytes: ByteArray, offset: Int, length: Int): Int {
        var result = 0
        val start = (offset + length - 4).coerceAtLeast(offset)
        for (i in start until offset + length) {
            result = (result shl 8) or (bytes[i].toInt() and 0xFF)
        }
        return result
    }

    suspend fun fetchCurrentAuction(customRpcUrl: String? = null): Result<NounsAuction> = withContext(Dispatchers.IO) {
        val payloadStr = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", "eth_call")
            val paramsObj = JSONObject().apply {
                put("to", AUCTION_CONTRACT)
                put("data", AUCTION_METHOD_DATA)
            }
            put("params", org.json.JSONArray(listOf(paramsObj, "latest")))
        }.toString()

        for (rpcUrl in resolveRpcEndpoints(customRpcUrl)) {
            try {
                val respJson = postJsonRpc(rpcUrl, payloadStr, timeoutMs = 6_000) ?: continue
                val root = JSONObject(respJson)
                val resultHex = root.optString("result", "")
                if (resultHex.isNotBlank() && !resultHex.startsWith("0xnull") && resultHex != "0x") {
                    val auction = decodeAuction(resultHex)
                    if (auction != null) {
                        return@withContext Result.success(auction)
                    }
                }
            } catch (_: Exception) {
                // Try next RPC endpoint in list
            }
        }

        Result.failure(RuntimeException("Failed to fetch Nouns auction from all RPC endpoints"))
    }

    suspend fun resolveEnsNames(
        addresses: List<String>,
        customRpcUrl: String? = null
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, String>()
        val cleanAddresses = addresses.map { it.lowercase(Locale.US).trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanAddresses.isEmpty()) return@withContext result

        val uncached = mutableListOf<String>()
        for (addr in cleanAddresses) {
            if (addr == "0x0000000000000000000000000000000000000000" || addr.length != 42) {
                result[addr] = ""
                ensCache[addr] = ""
            } else {
                val cached = ensCache[addr]
                if (cached != null) {
                    result[addr] = cached
                } else {
                    uncached.add(addr)
                }
            }
        }

        if (uncached.isEmpty()) {
            return@withContext result
        }

        // Call ReverseRecords getNames(address[])
        val offsetHex = "0000000000000000000000000000000000000000000000000000000000000020"
        val countHex = uncached.size.toString(16).padStart(64, '0')
        val addrsHex = StringBuilder()
        for (addr in uncached) {
            addrsHex.append(addr.removePrefix("0x").padStart(64, '0'))
        }
        val calldata = ENS_GET_NAMES_SELECTOR + offsetHex + countHex + addrsHex.toString()

        val payload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", "eth_call")
            val callObj = JSONObject().apply {
                put("to", REVERSE_RECORDS_CONTRACT)
                put("data", calldata)
            }
            put("params", org.json.JSONArray(listOf(callObj, "latest")))
        }.toString()

        for (rpcUrl in resolveRpcEndpoints(customRpcUrl)) {
            val respStr = postJsonRpc(rpcUrl, payload, timeoutMs = 5_000) ?: continue
            try {
                val root = JSONObject(respStr)
                val resultHex = root.optString("result", "")
                if (resultHex.isNotBlank() && !resultHex.startsWith("0xnull") && resultHex != "0x") {
                    val decodedNames = decodeEnsNames(resultHex)
                    for (i in uncached.indices) {
                        val addr = uncached[i]
                        val name = decodedNames.getOrNull(i) ?: ""
                        ensCache[addr] = name
                        result[addr] = name
                    }
                    return@withContext result
                }
            } catch (_: Exception) {
                // Try next RPC
            }
        }

        for (addr in uncached) {
            if (!result.containsKey(addr)) {
                result[addr] = ""
            }
        }
        result
    }

    companion object {
        const val DAO_PROXY_CONTRACT = "0x6f3E6272A167e8AcCb32072d08E0957F9c79223d"
        const val CANDIDATE_CONTRACT = "0xf790A5f59678dd733fb3De93493A91f472ca1365"
        const val AUCTION_CONTRACT = "0x830bd73e4184cef73443c15111a1df14e495c706"
        const val REVERSE_RECORDS_CONTRACT = "0x3671aE578E63FdF66ad4F3E12CC0c0d71Ac7510C"
        const val PROPOSAL_COUNT_SELECTOR = "0xda35c664"
        const val PROPOSALS_SELECTOR = "0x013cf08b"
        const val PROPOSAL_STATE_SELECTOR = "0x3e4f49e6"
        const val AUCTION_METHOD_DATA = "0x7d9f6db5"
        const val PROPOSAL_CREATED_TOPIC = "0x7d84a6263ae0d98d3329bd7b46bb4e8d6f98cd35a7adb45c274c8b7fd5ebd5e0"
        const val CANDIDATE_CREATED_TOPIC = "0x092e72bcc568a2ad800b1d7bbd7cc3f305e4a7b596092c69d10da00e38d705e6"
        const val ENS_GET_NAMES_SELECTOR = "0xcbf8b66c"

        val STATE_LABELS = mapOf(
            0 to "Pending",
            1 to "Active",
            2 to "Canceled",
            3 to "Defeated",
            4 to "Succeeded",
            5 to "Queued",
            6 to "Expired",
            7 to "Executed",
            8 to "Vetoed",
            9 to "Objection Period",
            10 to "Updatable"
        )

        val RPC_ENDPOINTS = listOf(
            "https://ethereum-rpc.publicnode.com",
            "https://eth.llamarpc.com",
            "https://cloudflare-eth.com",
            "https://1rpc.io/eth"
        )

        /**
         * Prepends the user's configured RPC URL (if valid) before public fallback endpoints.
         */
        fun resolveRpcEndpoints(customRpcUrl: String?): List<String> {
            val normalized = SettingsStore.normalizeHttpUrl(customRpcUrl)
            return if (normalized.isEmpty()) {
                RPC_ENDPOINTS
            } else {
                listOf(normalized) + RPC_ENDPOINTS.filterNot { it.equals(normalized, ignoreCase = true) }
            }
        }

        fun buildCandidateUrl(proposer: String, slug: String): String {
            val cleanSlug = slug.trim()
            val cleanProposer = proposer.trim().lowercase(Locale.US)
            return if (cleanProposer.startsWith("0x") && cleanProposer.length == 42) {
                "https://nouns.wtf/candidates/$cleanProposer-$cleanSlug"
            } else {
                "https://nouns.wtf/candidates/$cleanSlug"
            }
        }

        private val proposalTitleCache = java.util.concurrent.ConcurrentHashMap<Int, String>()
        private val ensCache = java.util.concurrent.ConcurrentHashMap<String, String>()

        fun getCachedEns(address: String): String? {
            val clean = address.lowercase(Locale.US).trim()
            val name = ensCache[clean]
            return if (!name.isNullOrBlank()) name else null
        }

        fun cacheEnsName(address: String, ensName: String) {
            val clean = address.lowercase(Locale.US).trim()
            ensCache[clean] = ensName
        }

        fun decodeEnsNames(hex: String): List<String> {
            val clean = hex.removePrefix("0x").trim()
            if (clean.length < 128) return emptyList()
            val slots = clean.chunked(64)
            if (slots.size < 2) return emptyList()
            return try {
                val count = BigInteger(slots[1], 16).toInt()
                val names = ArrayList<String>(count)
                for (i in 0 until count) {
                    if (2 + i >= slots.size) break
                    val offset = BigInteger(slots[2 + i], 16).toInt()
                    val lenSlot = 2 + (offset / 32)
                    if (lenSlot >= slots.size) {
                        names.add("")
                        continue
                    }
                    val strLen = BigInteger(slots[lenSlot], 16).toInt()
                    if (strLen <= 0) {
                        names.add("")
                        continue
                    }
                    val numDataSlots = (strLen + 31) / 32
                    val sb = StringBuilder()
                    for (s in 1..numDataSlots) {
                        if (lenSlot + s < slots.size) {
                            sb.append(slots[lenSlot + s])
                        }
                    }
                    val dataHex = sb.toString()
                    val byteLen = strLen.coerceAtMost(dataHex.length / 2)
                    val bytes = ByteArray(byteLen)
                    var b = 0
                    while (b < byteLen) {
                        bytes[b] = ((Character.digit(dataHex[b * 2], 16) shl 4) + Character.digit(dataHex[b * 2 + 1], 16)).toByte()
                        b++
                    }
                    names.add(String(bytes, Charsets.UTF_8))
                }
                names
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun cacheProposalTitle(id: Int, title: String) {
            if (id > 0 && title.isNotBlank() && title != "Proposal #$id") {
                proposalTitleCache[id] = title
            }
        }

        fun stateLabelForIndex(stateIndex: Int): String {
            return STATE_LABELS[stateIndex] ?: "State $stateIndex"
        }

        fun decodeProposalStruct(id: Int, hex: String): RawProposalStruct? {
            val clean = hex.removePrefix("0x").trim()
            if (clean.length < 15 * 64) return null
            return try {
                val proposer = "0x" + clean.substring(64 + 24, 128).lowercase(Locale.US)
                val quorum = BigInteger(clean.substring(3 * 64, 4 * 64), 16).toInt()
                val forVotes = BigInteger(clean.substring(7 * 64, 8 * 64), 16).toInt()
                val againstVotes = BigInteger(clean.substring(8 * 64, 9 * 64), 16).toInt()
                val abstainVotes = BigInteger(clean.substring(9 * 64, 10 * 64), 16).toInt()
                val creationBlock = BigInteger(clean.substring(14 * 64, 15 * 64), 16).toLong()
                RawProposalStruct(
                    id = id,
                    proposer = proposer,
                    quorum = quorum,
                    forVotes = forVotes,
                    againstVotes = againstVotes,
                    abstainVotes = abstainVotes,
                    creationBlock = creationBlock
                )
            } catch (_: Exception) {
                null
            }
        }

        fun decodeProposalCreatedDescription(logDataHex: String): Pair<Int, String>? {
            val clean = logDataHex.removePrefix("0x").trim()
            if (clean.length < 9 * 64) return null
            return try {
                val id = BigInteger(clean.substring(0, 64), 16).toInt()
                val descByteOffset = BigInteger(clean.substring(8 * 64, 9 * 64), 16).toInt()
                val descCharOffset = descByteOffset * 2
                if (descCharOffset + 64 > clean.length) return id to ""
                val descByteLength = BigInteger(clean.substring(descCharOffset, descCharOffset + 64), 16).toInt()
                val descDataStart = descCharOffset + 64
                val descDataEnd = (descDataStart + descByteLength * 2).coerceAtMost(clean.length)
                if (descByteLength <= 0 || descDataStart >= descDataEnd) return id to ""
                val descHex = clean.substring(descDataStart, descDataEnd)
                val bytes = ByteArray(descHex.length / 2)
                var i = 0
                while (i < descHex.length - 1) {
                    bytes[i / 2] = ((Character.digit(descHex[i], 16) shl 4) + Character.digit(descHex[i + 1], 16)).toByte()
                    i += 2
                }
                val description = String(bytes, Charsets.UTF_8)
                id to description
            } catch (_: Exception) {
                null
            }
        }

        fun extractProposalTitle(description: String, id: Int): String {
            if (description.isBlank()) return "Proposal #$id"
            for (line in description.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    val cleaned = trimmed.replace(Regex("^#+\\s*"), "").trim()
                    if (cleaned.isNotEmpty()) {
                        return if (cleaned.length > 140) cleaned.take(139) + "…" else cleaned
                    }
                }
            }
            return "Proposal #$id"
        }

        fun decodeAuction(hex: String, now: Long = System.currentTimeMillis()): NounsAuction? {
            val cleanHex = hex.removePrefix("0x").trim()
            if (cleanHex.length < 384) return null
            return try {
                val nounId = BigInteger(cleanHex.substring(0, 64), 16).toInt()
                val amountBigInt = BigInteger(cleanHex.substring(64, 128), 16)
                val amountEth = if (amountBigInt == BigInteger.ZERO) {
                    0.0
                } else {
                    BigDecimal(amountBigInt)
                        .divide(BigDecimal("1000000000000000000"), 4, RoundingMode.HALF_UP)
                        .toDouble()
                }
                val startTime = BigInteger(cleanHex.substring(128, 192), 16).toLong()
                val endTime = BigInteger(cleanHex.substring(192, 256), 16).toLong()
                val bidderWord = cleanHex.substring(256, 320)
                val bidder = "0x" + bidderWord.takeLast(40).lowercase(Locale.US)
                val settled = BigInteger(cleanHex.substring(320, 384), 16).toInt() != 0

                NounsAuction(
                    nounId = nounId,
                    amountWei = amountBigInt.toString(),
                    amountEth = amountEth,
                    startTime = startTime,
                    endTime = endTime,
                    bidder = bidder,
                    settled = settled,
                    timestamp = now
                )
            } catch (_: Exception) {
                null
            }
        }

        fun formatAmount(amountEth: Double): String {
            return if (amountEth <= 0.0) {
                "0.00 ETH"
            } else {
                String.format(Locale.US, "%.2f ETH", amountEth)
            }
        }

        fun formatBidder(bidder: String, ensName: String? = null): String {
            if (bidder.isBlank() || bidder.equals("0x0000000000000000000000000000000000000000", ignoreCase = true)) {
                return "No bids"
            }
            if (!ensName.isNullOrBlank()) {
                return ensName
            }
            return if (bidder.length >= 10) {
                "${bidder.take(6)}...${bidder.takeLast(4)}"
            } else {
                bidder
            }
        }

        fun formatAddress(address: String, ensName: String? = null): String {
            if (address.isBlank() || address.equals("0x0000000000000000000000000000000000000000", ignoreCase = true)) {
                return ""
            }
            if (!ensName.isNullOrBlank()) {
                return ensName
            }
            return if (address.length >= 10) {
                "${address.take(6)}...${address.takeLast(4)}"
            } else {
                address
            }
        }

        fun formatTimeLeft(endTimeSeconds: Long, settled: Boolean, nowMillis: Long = System.currentTimeMillis()): String {
            if (settled) return "Settled"
            val nowSeconds = nowMillis / 1000L
            val diff = endTimeSeconds - nowSeconds
            if (diff <= 0L) return "Auction ended"

            val hours = diff / 3600L
            val minutes = (diff % 3600L) / 60L
            val seconds = diff % 60L

            return when {
                hours > 0L -> "${hours}h ${minutes}m left"
                minutes > 0L -> "${minutes}m ${seconds}s left"
                else -> "${seconds}s left"
            }
        }

        fun toUiModel(
            auction: CachedNounsAuction,
            isStale: Boolean = false,
            ageMarker: String = "",
            nowMillis: Long = System.currentTimeMillis(),
            ensName: String? = null
        ): NounsAuctionUi {
            val resolvedEns = ensName ?: getCachedEns(auction.bidder)
            return NounsAuctionUi(
                nounId = auction.nounId,
                amountWei = auction.amountWei,
                amountEth = auction.amountEth,
                amountFormatted = formatAmount(auction.amountEth),
                startTime = auction.startTime,
                endTime = auction.endTime,
                bidder = auction.bidder,
                bidderFormatted = formatBidder(auction.bidder, resolvedEns),
                settled = auction.settled,
                timeLeftFormatted = formatTimeLeft(auction.endTime, auction.settled, nowMillis),
                isStale = isStale,
                ageMarker = ageMarker
            )
        }

        fun toUiModel(
            auction: NounsAuction,
            isStale: Boolean = false,
            ageMarker: String = "",
            nowMillis: Long = System.currentTimeMillis(),
            ensName: String? = null
        ): NounsAuctionUi {
            val resolvedEns = ensName ?: getCachedEns(auction.bidder)
            return NounsAuctionUi(
                nounId = auction.nounId,
                amountWei = auction.amountWei,
                amountEth = auction.amountEth,
                amountFormatted = formatAmount(auction.amountEth),
                startTime = auction.startTime,
                endTime = auction.endTime,
                bidder = auction.bidder,
                bidderFormatted = formatBidder(auction.bidder, resolvedEns),
                settled = auction.settled,
                timeLeftFormatted = formatTimeLeft(auction.endTime, auction.settled, nowMillis),
                isStale = isStale,
                ageMarker = ageMarker
            )
        }

        val AUCTION_CLIENTS = listOf(
            NounsAuctionClient("nouns.wtf", "https://nouns.wtf"),
            NounsAuctionClient("noun.wtf", "https://noun.wtf/noun/{id}"),
            NounsAuctionClient("nouns.game", "https://nouns.game/auction")
        )

        fun getRandomAuctionClient(): NounsAuctionClient {
            return AUCTION_CLIENTS.random()
        }
    }
}

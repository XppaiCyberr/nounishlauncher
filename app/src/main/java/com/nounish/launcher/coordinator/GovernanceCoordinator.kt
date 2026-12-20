package com.nounish.launcher.coordinator

import com.nounish.launcher.data.CachedLilDigestEvent
import com.nounish.launcher.data.CachedNounsAuction
import com.nounish.launcher.data.CachedNounsCandidate
import com.nounish.launcher.data.CachedNounsProposal
import com.nounish.launcher.data.FeedCacheStore
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.data.LilDigestEventUi
import com.nounish.launcher.data.LilNounsRepository
import com.nounish.launcher.data.NounsAuctionUi
import com.nounish.launcher.data.NounsCandidateUi
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.data.NounsRepository
import com.nounish.launcher.data.PriceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class GovernanceCoordinator(
    private val scope: CoroutineScope,
    private val settingsFlow: StateFlow<LauncherSettings>,
    private val cacheStore: FeedCacheStore,
    val nounsRepository: NounsRepository = NounsRepository(),
    val lilNounsRepository: LilNounsRepository = LilNounsRepository()
) {
    private val _ensResolvedTrigger = MutableStateFlow(0L)

    val homeNounsList: StateFlow<List<NounsProposalUi>> = combine(
        settingsFlow.map { it.nounsStatusFilter }.distinctUntilChanged(),
        cacheStore.cache.map { it.nounsProposals to it.nounsTimestamp }.distinctUntilChanged(),
        _ensResolvedTrigger
    ) { statusFilter, (cached, timestamp), _ ->
        val now = System.currentTimeMillis()
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""

        val filtered = when (statusFilter.lowercase(Locale.US)) {
            "active" -> cached.filter { it.statusLabel.equals("Active", ignoreCase = true) }
            "executed" -> cached.filter { it.statusLabel.equals("Executed", ignoreCase = true) }
            else -> cached
        }

        filtered.map { it.toProposalUi(isStale, ageMarker) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val homeNounsCandidatesList: StateFlow<List<NounsCandidateUi>> = combine(
        cacheStore.cache.map { it.nounsCandidates to it.nounsCandidatesTimestamp }.distinctUntilChanged(),
        _ensResolvedTrigger
    ) { (cached, timestamp), _ ->
        val now = System.currentTimeMillis()
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""

        cached.map { it.toCandidateUi(isStale, ageMarker) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val homeNounsAuction: StateFlow<NounsAuctionUi?> = combine(
        cacheStore.cache.map { it.nounsAuction to it.nounsAuctionTimestamp }.distinctUntilChanged(),
        _ensResolvedTrigger
    ) { (cached, timestamp), _ ->
        if (cached == null) return@combine null
        val now = System.currentTimeMillis()
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""
        NounsRepository.toUiModel(cached, isStale, ageMarker, now)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    // Pagination states
    private val _olderProposals = MutableStateFlow<List<CachedNounsProposal>>(emptyList())
    private val _olderCandidates = MutableStateFlow<List<CachedNounsCandidate>>(emptyList())
    private val _candidateNextPageKey = MutableStateFlow<String?>(null)
    private val _isLoadingOlderProposals = MutableStateFlow(false)
    val isLoadingOlderProposals: StateFlow<Boolean> = _isLoadingOlderProposals.asStateFlow()
    private val _isLoadingOlderCandidates = MutableStateFlow(false)
    val isLoadingOlderCandidates: StateFlow<Boolean> = _isLoadingOlderCandidates.asStateFlow()
    private val _hasMoreProposals = MutableStateFlow(true)
    val hasMoreProposals: StateFlow<Boolean> = _hasMoreProposals.asStateFlow()
    private val _hasMoreCandidates = MutableStateFlow(true)
    val hasMoreCandidates: StateFlow<Boolean> = _hasMoreCandidates.asStateFlow()

    val governanceProposalsList: StateFlow<List<NounsProposalUi>> = combine(
        cacheStore.cache.map { it.nounsProposals to it.nounsTimestamp }.distinctUntilChanged(),
        _olderProposals,
        _ensResolvedTrigger
    ) { (cached, timestamp), olderList, _ ->
        val now = System.currentTimeMillis()
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""
        val baseList = cached.map { it.toProposalUi(isStale, ageMarker) }
        if (olderList.isEmpty()) {
            baseList
        } else {
            val existingIds = baseList.map { it.id }.toSet()
            val olderUi = olderList.filter { it.id !in existingIds }.map { it.toProposalUi(false, "") }
            (baseList + olderUi).sortedByDescending { it.id }
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val governanceCandidatesList: StateFlow<List<NounsCandidateUi>> = combine(
        homeNounsCandidatesList,
        _olderCandidates,
        _ensResolvedTrigger
    ) { baseList, olderList, _ ->
        if (olderList.isEmpty()) {
            baseList
        } else {
            val existingSlugs = baseList.map { it.slug }.toSet()
            val olderUi = olderList.filter { it.slug !in existingSlugs }.map { it.toCandidateUi(false, "") }
            baseList + olderUi
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _olderLilProposals = MutableStateFlow<List<CachedNounsProposal>>(emptyList())
    private val _isLoadingOlderLilProposals = MutableStateFlow(false)
    val isLoadingOlderLilProposals: StateFlow<Boolean> = _isLoadingOlderLilProposals.asStateFlow()
    private val _hasMoreLilProposals = MutableStateFlow(true)
    val hasMoreLilProposals: StateFlow<Boolean> = _hasMoreLilProposals.asStateFlow()

    val lilGovernanceProposalsList: StateFlow<List<NounsProposalUi>> = combine(
        cacheStore.cache.map { it.lilNounsProposals to it.lilNounsTimestamp }.distinctUntilChanged(),
        _olderLilProposals,
        _ensResolvedTrigger
    ) { (cached, timestamp), olderList, _ ->
        val now = System.currentTimeMillis()
        val isStale = timestamp <= 0L || (now - timestamp) > 300_000L
        val ageMarker = if (isStale && timestamp > 0L) PriceRepository.formatAgeMarker(timestamp) else ""

        val combined = if (olderList.isEmpty()) {
            cached
        } else {
            val existingIds = cached.map { it.id }.toSet()
            cached + olderList.filter { it.id !in existingIds }
        }

        combined.map { it.toProposalUi(isStale, ageMarker) }.sortedByDescending { it.id }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _olderLilDigestEvents = MutableStateFlow<List<CachedLilDigestEvent>>(emptyList())
    private val _isLoadingOlderLilDigest = MutableStateFlow(false)
    val isLoadingOlderLilDigest: StateFlow<Boolean> = _isLoadingOlderLilDigest.asStateFlow()
    private val _hasMoreLilDigest = MutableStateFlow(true)
    val hasMoreLilDigest: StateFlow<Boolean> = _hasMoreLilDigest.asStateFlow()
    private val _lilDigestCursor = MutableStateFlow<String?>(null)

    val lilDigestEventsList: StateFlow<List<LilDigestEventUi>> = combine(
        cacheStore.cache.map { it.lilNounsDigest }.distinctUntilChanged(),
        _olderLilDigestEvents,
        _ensResolvedTrigger
    ) { cached, olderList, _ ->
        val combined = if (olderList.isEmpty()) {
            cached
        } else {
            val existingIds = cached.map { it.id }.toSet()
            cached + olderList.filter { it.id !in existingIds }
        }

        val nowSeconds = System.currentTimeMillis() / 1000L
        combined.map { e ->
            val ensActor = NounsRepository.getCachedEns(e.actor)
            val actorFormatted = if (e.actor.isNotBlank()) NounsRepository.formatAddress(e.actor, ensActor) else ""
            val ensCounterpart = NounsRepository.getCachedEns(e.counterpart)
            val counterpartFormatted = if (e.counterpart.isNotBlank()) NounsRepository.formatAddress(e.counterpart, ensCounterpart) else ""
            val diffSec = (nowSeconds - e.timestamp).coerceAtLeast(0L)

            LilDigestEventUi(
                id = e.id,
                kind = e.kind,
                proposalId = e.proposalId,
                proposalTitle = e.proposalTitle,
                actor = e.actor,
                actorFormatted = actorFormatted,
                counterpart = e.counterpart,
                counterpartFormatted = counterpartFormatted,
                undelegated = e.undelegated,
                nounIds = e.nounIds,
                support = e.support,
                voteWeight = e.voteWeight,
                timestamp = e.timestamp,
                timeAgoFormatted = formatDigestTimeAgo(diffSec),
                href = e.href,
                endsAt = e.endsAt,
                nounIdsCount = e.nounIdsCount
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        resolveCachedEnsAsync()
    }

    private fun resolveCachedEnsAsync() {
        scope.launch(Dispatchers.IO) {
            val snap = cacheStore.cache.value
            val addresses = mutableListOf<String>()
            snap.nounsAuction?.let { if (it.bidder.isNotBlank()) addresses.add(it.bidder) }
            snap.nounsProposals.forEach { if (it.proposer.isNotBlank()) addresses.add(it.proposer) }
            snap.nounsCandidates.forEach { if (it.proposer.isNotBlank()) addresses.add(it.proposer) }
            snap.lilNounsProposals.forEach { if (it.proposer.isNotBlank()) addresses.add(it.proposer) }
            if (addresses.isNotEmpty()) {
                val resolved = nounsRepository.resolveEnsNames(
                    addresses = addresses,
                    customRpcUrl = settingsFlow.value.customEthereumRpcUrl
                )
                if (resolved.values.any { it.isNotBlank() }) {
                    _ensResolvedTrigger.value = System.currentTimeMillis()
                }
            }
        }
    }

    fun resetPagination() {
        _olderProposals.value = emptyList()
        _olderCandidates.value = emptyList()
        _olderLilProposals.value = emptyList()
        _olderLilDigestEvents.value = emptyList()
        _candidateNextPageKey.value = null
        _lilDigestCursor.value = null
        _hasMoreProposals.value = true
        _hasMoreCandidates.value = true
        _hasMoreLilProposals.value = true
        _hasMoreLilDigest.value = true
    }

    suspend fun fetchAllActive() = coroutineScope {
        val currentSettings = settingsFlow.value
        if (currentSettings.showNounsAuction || currentSettings.showHomeNouns || currentSettings.enableGovernanceScreen) {
            launch { fetchNounsAuction() }
        }
        if (currentSettings.showHomeNouns || currentSettings.enableGovernanceScreen) {
            launch { fetchNounsProposals() }
            launch { fetchNounsCandidates() }
        }
        if (currentSettings.enableLilGovernanceScreen) {
            launch { fetchLilProposals() }
        }
        if (currentSettings.enableLilDigestScreen) {
            launch { fetchLilDigest() }
        }
    }

    suspend fun fetchNounsAuction() {
        val currentSettings = settingsFlow.value
        if (!currentSettings.showNounsAuction && !currentSettings.showHomeNouns && !currentSettings.enableGovernanceScreen) return

        val auction = nounsRepository.fetchCurrentAuction(
            customRpcUrl = currentSettings.customEthereumRpcUrl
        ).getOrNull() ?: return
        val now = System.currentTimeMillis()
        nounsRepository.resolveEnsNames(
            addresses = listOf(auction.bidder),
            customRpcUrl = currentSettings.customEthereumRpcUrl
        )
        cacheStore.updateNounsAuction(
            CachedNounsAuction(
                nounId = auction.nounId,
                amountWei = auction.amountWei,
                amountEth = auction.amountEth,
                startTime = auction.startTime,
                endTime = auction.endTime,
                bidder = auction.bidder,
                settled = auction.settled,
                timestamp = now
            ),
            now
        )
        _ensResolvedTrigger.value = now
    }

    suspend fun fetchNounsProposals() {
        val currentSettings = settingsFlow.value
        if (!currentSettings.showHomeNouns && !currentSettings.enableGovernanceScreen) return

        cacheStore.cache.value.nounsProposals.forEach { cached ->
            NounsRepository.cacheProposalTitle(cached.id, cached.title)
        }

        // Fetch unfiltered window when full Governance screen is enabled so all filter tabs stay complete
        val fetchAllForGovernance = currentSettings.enableGovernanceScreen
        val queryStatus = if (fetchAllForGovernance) "All" else currentSettings.nounsStatusFilter
        val queryLimit = if (fetchAllForGovernance && !currentSettings.nounsStatusFilter.equals("All", ignoreCase = true)) {
            25
        } else {
            15
        }

        val result = nounsRepository.fetchProposals(
            limit = queryLimit,
            status = queryStatus,
            customRpcUrl = currentSettings.customEthereumRpcUrl
        )
        val proposals = result.getOrNull() ?: return
        val now = System.currentTimeMillis()
        if (proposals.isNotEmpty()) {
            nounsRepository.resolveEnsNames(
                addresses = proposals.map { it.proposer },
                customRpcUrl = currentSettings.customEthereumRpcUrl
            )
        }
        val cachedList = proposals.map { p ->
            CachedNounsProposal(
                id = p.id,
                title = p.title,
                statusLabel = p.statusLabel,
                statusIndex = p.statusIndex,
                proposer = p.proposer,
                forVotes = p.forVotes,
                againstVotes = p.againstVotes,
                abstainVotes = p.abstainVotes,
                quorum = p.quorum,
                timestamp = now
            )
        }
        // Always update cache on RPC success (even if empty) so expired proposals do not freeze
        cacheStore.updateNounsProposals(cachedList, now)
        _ensResolvedTrigger.value = now
    }

    suspend fun fetchNounsCandidates() {
        val currentSettings = settingsFlow.value
        if (!currentSettings.showHomeNouns && !currentSettings.enableGovernanceScreen) return
        if (currentSettings.nounsDisplayMode == "proposals" && !currentSettings.enableGovernanceScreen) return

        val candidates = nounsRepository.fetchCandidates(
            limit = 10,
            customRpcUrl = currentSettings.customEthereumRpcUrl
        ).getOrNull()
        if (!candidates.isNullOrEmpty()) {
            val now = System.currentTimeMillis()
            nounsRepository.resolveEnsNames(
                addresses = candidates.map { it.proposer },
                customRpcUrl = currentSettings.customEthereumRpcUrl
            )
            val cachedList = candidates.map { c ->
                CachedNounsCandidate(
                    slug = c.slug,
                    title = c.title,
                    proposer = c.proposer,
                    timestamp = now
                )
            }
            cacheStore.updateNounsCandidates(cachedList, now)
            _ensResolvedTrigger.value = now
        }
    }

    suspend fun fetchLilProposals() {
        val currentSettings = settingsFlow.value
        if (!currentSettings.enableLilGovernanceScreen) return

        val proposals = lilNounsRepository.fetchProposals(
            limit = 15,
            skip = 0,
            customRpcUrl = currentSettings.customEthereumRpcUrl
        ).getOrNull()
        if (!proposals.isNullOrEmpty()) {
            val now = System.currentTimeMillis()
            nounsRepository.resolveEnsNames(
                addresses = proposals.map { it.proposer },
                customRpcUrl = currentSettings.customEthereumRpcUrl
            )
            val cachedList = proposals.map { p ->
                CachedNounsProposal(
                    id = p.id,
                    title = p.title,
                    statusLabel = p.statusLabel,
                    statusIndex = p.statusIndex,
                    proposer = p.proposer,
                    forVotes = p.forVotes,
                    againstVotes = p.againstVotes,
                    abstainVotes = p.abstainVotes,
                    quorum = p.quorum,
                    timestamp = now
                )
            }
            cacheStore.updateLilNounsProposals(cachedList, now)
            _ensResolvedTrigger.value = now
        }
    }

    suspend fun fetchLilDigest() {
        if (!settingsFlow.value.enableLilDigestScreen) return

        val page = lilNounsRepository.fetchDigestPage(limit = 30).getOrNull()
        if (page != null && page.events.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val addresses = mutableListOf<String>()
            page.events.forEach { e ->
                if (e.actor.isNotBlank()) addresses.add(e.actor)
                if (e.counterpart.isNotBlank()) addresses.add(e.counterpart)
            }
            if (addresses.isNotEmpty()) {
                nounsRepository.resolveEnsNames(
                    addresses = addresses,
                    customRpcUrl = settingsFlow.value.customEthereumRpcUrl
                )
            }
            _lilDigestCursor.value = page.nextCursor
            val cachedList = page.events.map { e ->
                CachedLilDigestEvent(
                    id = e.id,
                    kind = e.kind,
                    proposalId = e.proposalId,
                    proposalTitle = e.proposalTitle,
                    actor = e.actor,
                    counterpart = e.counterpart,
                    undelegated = e.undelegated,
                    nounIds = e.nounIds,
                    support = e.support,
                    voteWeight = e.voteWeight,
                    timestamp = e.timestamp,
                    href = e.href,
                    endsAt = e.endsAt,
                    nounIdsCount = e.nounIdsCount
                )
            }
            cacheStore.updateLilNounsDigest(cachedList, now)
            _ensResolvedTrigger.value = now
        }
    }

    fun loadOlderProposals() {
        if (_isLoadingOlderProposals.value || !_hasMoreProposals.value) return
        scope.launch(Dispatchers.IO) {
            _isLoadingOlderProposals.value = true
            try {
                val customRpc = settingsFlow.value.customEthereumRpcUrl
                val currentMinId = governanceProposalsList.value.minOfOrNull { it.id } ?: 0
                if (currentMinId == 1) {
                    _hasMoreProposals.value = false
                    return@launch
                }
                val beforeId = if (currentMinId > 1) currentMinId - 1 else null
                val newProps = nounsRepository.fetchProposals(
                    limit = 12,
                    status = "All",
                    beforeId = beforeId,
                    customRpcUrl = customRpc
                ).getOrNull()
                if (!newProps.isNullOrEmpty()) {
                    nounsRepository.resolveEnsNames(newProps.map { it.proposer }, customRpcUrl = customRpc)
                    val now = System.currentTimeMillis()
                    val newCached = newProps.map { p ->
                        CachedNounsProposal(
                            id = p.id, title = p.title, statusLabel = p.statusLabel,
                            statusIndex = p.statusIndex, proposer = p.proposer,
                            forVotes = p.forVotes, againstVotes = p.againstVotes,
                            abstainVotes = p.abstainVotes, quorum = p.quorum, timestamp = now
                        )
                    }
                    _olderProposals.update { current -> (current + newCached).distinctBy { it.id } }
                    _ensResolvedTrigger.value = now
                    if ((newProps.minOfOrNull { it.id } ?: 0) <= 1) _hasMoreProposals.value = false
                } else if (beforeId != null && beforeId <= 1) {
                    _hasMoreProposals.value = false
                }
            } catch (_: Exception) {
            } finally {
                _isLoadingOlderProposals.value = false
            }
        }
    }

    fun loadOlderCandidates() {
        if (_isLoadingOlderCandidates.value || !_hasMoreCandidates.value) return
        scope.launch(Dispatchers.IO) {
            _isLoadingOlderCandidates.value = true
            try {
                val customRpc = settingsFlow.value.customEthereumRpcUrl
                val page = nounsRepository.fetchCandidatesPage(
                    limit = 10,
                    pageKey = _candidateNextPageKey.value,
                    customRpcUrl = customRpc
                ).getOrNull()
                if (page != null) {
                    _candidateNextPageKey.value = page.nextPageKey
                    if (page.nextPageKey == null) _hasMoreCandidates.value = false
                    if (page.candidates.isNotEmpty()) {
                        nounsRepository.resolveEnsNames(page.candidates.map { it.proposer }, customRpcUrl = customRpc)
                        val now = System.currentTimeMillis()
                        val newCached = page.candidates.map { c ->
                            CachedNounsCandidate(slug = c.slug, title = c.title, proposer = c.proposer, timestamp = now)
                        }
                        _olderCandidates.update { current -> (current + newCached).distinctBy { it.slug } }
                        _ensResolvedTrigger.value = now
                    }
                } else {
                    _hasMoreCandidates.value = false
                }
            } catch (_: Exception) {
            } finally {
                _isLoadingOlderCandidates.value = false
            }
        }
    }

    fun loadOlderLilProposals() {
        if (_isLoadingOlderLilProposals.value || !_hasMoreLilProposals.value) return
        scope.launch(Dispatchers.IO) {
            _isLoadingOlderLilProposals.value = true
            try {
                val currentMinId = lilGovernanceProposalsList.value.minOfOrNull { it.id } ?: 0
                if (currentMinId <= 1) {
                    _hasMoreLilProposals.value = false
                    return@launch
                }
                val customRpc = settingsFlow.value.customEthereumRpcUrl
                val loadedCount = lilGovernanceProposalsList.value.size
                val newProps = lilNounsRepository.fetchProposals(
                    limit = 12,
                    skip = loadedCount,
                    customRpcUrl = customRpc
                ).getOrNull()
                if (!newProps.isNullOrEmpty()) {
                    nounsRepository.resolveEnsNames(newProps.map { it.proposer }, customRpcUrl = customRpc)
                    val now = System.currentTimeMillis()
                    val newCached = newProps.map { p ->
                        CachedNounsProposal(
                            id = p.id, title = p.title, statusLabel = p.statusLabel,
                            statusIndex = p.statusIndex, proposer = p.proposer,
                            forVotes = p.forVotes, againstVotes = p.againstVotes,
                            abstainVotes = p.abstainVotes, quorum = p.quorum, timestamp = now
                        )
                    }
                    _olderLilProposals.update { current -> (current + newCached).distinctBy { it.id } }
                    _ensResolvedTrigger.value = now
                    if ((newProps.minOfOrNull { it.id } ?: 0) <= 1 || newProps.size < 12) {
                        _hasMoreLilProposals.value = false
                    }
                } else {
                    _hasMoreLilProposals.value = false
                }
            } catch (_: Exception) {
            } finally {
                _isLoadingOlderLilProposals.value = false
            }
        }
    }

    fun loadOlderLilDigest() {
        if (_isLoadingOlderLilDigest.value || !_hasMoreLilDigest.value) return
        val cursor = _lilDigestCursor.value
        if (cursor == null && lilDigestEventsList.value.isNotEmpty()) {
            _hasMoreLilDigest.value = false
            return
        }
        scope.launch(Dispatchers.IO) {
            _isLoadingOlderLilDigest.value = true
            try {
                val page = lilNounsRepository.fetchDigestPage(limit = 20, cursor = cursor).getOrNull()
                if (page != null && page.events.isNotEmpty()) {
                    val addresses = mutableListOf<String>()
                    page.events.forEach { e ->
                        if (e.actor.isNotBlank()) addresses.add(e.actor)
                        if (e.counterpart.isNotBlank()) addresses.add(e.counterpart)
                    }
                    if (addresses.isNotEmpty()) {
                nounsRepository.resolveEnsNames(
                    addresses = addresses,
                    customRpcUrl = settingsFlow.value.customEthereumRpcUrl
                )
            }
                    _lilDigestCursor.value = page.nextCursor
                    if (page.nextCursor == null) _hasMoreLilDigest.value = false
                    val newCached = page.events.map { e ->
                        CachedLilDigestEvent(
                            id = e.id, kind = e.kind, proposalId = e.proposalId,
                            proposalTitle = e.proposalTitle, actor = e.actor,
                            counterpart = e.counterpart, undelegated = e.undelegated,
                            nounIds = e.nounIds, support = e.support,
                            voteWeight = e.voteWeight, timestamp = e.timestamp,
                            href = e.href, endsAt = e.endsAt, nounIdsCount = e.nounIdsCount
                        )
                    }
                    _olderLilDigestEvents.update { current -> (current + newCached).distinctBy { it.id } }
                    _ensResolvedTrigger.value = System.currentTimeMillis()
                } else {
                    _hasMoreLilDigest.value = false
                }
            } catch (_: Exception) {
            } finally {
                _isLoadingOlderLilDigest.value = false
            }
        }
    }

    fun refreshLilProposals() {
        _olderLilProposals.value = emptyList()
        _hasMoreLilProposals.value = true
        scope.launch(Dispatchers.IO) { fetchLilProposals() }
    }

    fun refreshLilDigest() {
        _olderLilDigestEvents.value = emptyList()
        _lilDigestCursor.value = null
        _hasMoreLilDigest.value = true
        scope.launch(Dispatchers.IO) { fetchLilDigest() }
    }

    private fun CachedNounsProposal.toProposalUi(isStale: Boolean, ageMarker: String): NounsProposalUi {
        val ens = NounsRepository.getCachedEns(proposer)
        return NounsProposalUi(
            id = id,
            title = title,
            statusLabel = statusLabel,
            statusIndex = statusIndex,
            proposer = proposer,
            proposerFormatted = NounsRepository.formatAddress(proposer, ens),
            forVotes = forVotes,
            againstVotes = againstVotes,
            abstainVotes = abstainVotes,
            quorum = quorum,
            isStale = isStale,
            ageMarker = ageMarker
        )
    }

    private fun CachedNounsCandidate.toCandidateUi(isStale: Boolean, ageMarker: String): NounsCandidateUi {
        val ens = NounsRepository.getCachedEns(proposer)
        return NounsCandidateUi(
            slug = slug,
            title = title,
            proposer = proposer,
            proposerFormatted = NounsRepository.formatAddress(proposer, ens),
            isStale = isStale,
            ageMarker = ageMarker
        )
    }

    private fun formatDigestTimeAgo(diffSec: Long): String = when {
        diffSec < 60L -> "just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86400L}d ago"
    }
}

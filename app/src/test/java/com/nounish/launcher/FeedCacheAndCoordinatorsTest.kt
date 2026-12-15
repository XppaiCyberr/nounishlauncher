package com.nounish.launcher

import com.nounish.launcher.coordinator.RefreshMode
import com.nounish.launcher.coordinator.SwipeLeftTarget
import com.nounish.launcher.coordinator.buildPollPlan
import com.nounish.launcher.coordinator.resolveRefreshMode
import com.nounish.launcher.coordinator.resolveSwipeLeftTarget
import com.nounish.launcher.data.CachedCoinPrice
import com.nounish.launcher.data.CachedIdxQuote
import com.nounish.launcher.data.CachedLilDigestEvent
import com.nounish.launcher.data.CachedNounsAuction
import com.nounish.launcher.data.CachedNounsCandidate
import com.nounish.launcher.data.CachedNounsProposal
import com.nounish.launcher.data.FeedCacheSnapshot
import com.nounish.launcher.data.FeedCacheStore
import com.nounish.launcher.data.LauncherSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FeedCacheAndCoordinatorsTest {

    @Test
    fun testFeedCacheRoundTripSerialization() {
        val original = FeedCacheSnapshot(
            cryptoPrices = mapOf(
                "BTC" to CachedCoinPrice("95,000", "+2.50%", 2.5, "96,000", "92,500", 1700000000000L, "▂▃▄▅▆▇")
            ),
            usdRate = "16,250",
            usdChange = "+0.20%",
            usdChangePercent = 0.2,
            usdTimestamp = 1700000000100L,
            idxQuotes = mapOf(
                "BBCA" to CachedIdxQuote("BBCA", "Bank Central Asia", 9850.0, 150.0, 1.55, 12_000_000L, 9900.0, 9700.0, 1700000000200L)
            ),
            idxCategories = mapOf(
                "watchlist" to listOf(
                    CachedIdxQuote("BBCA", "Bank Central Asia", 9850.0, 150.0, 1.55, 12_000_000L, 9900.0, 9700.0, 1700000000200L)
                )
            ),
            idxTimestamp = 1700000000200L,
            nounsProposals = listOf(
                CachedNounsProposal(1002, "Fund Public Goods", "Active", 1, "0xabc", 100, 10, 2, 50, 1700000000300L)
            ),
            nounsTimestamp = 1700000000300L,
            nounsCandidates = listOf(
                CachedNounsCandidate("my-cand", "Candidate Title", "0xdef", 1700000000400L)
            ),
            nounsCandidatesTimestamp = 1700000000400L,
            nounsAuction = CachedNounsAuction(2070, "8500000000000000000", 8.5, 1000L, 2000L, "0x123", false, 1700000000500L),
            nounsAuctionTimestamp = 1700000000500L,
            lilNounsProposals = listOf(
                CachedNounsProposal(501, "Lil Prop", "Executed", 7, "0x456", 40, 2, 1, 20, 1700000000600L)
            ),
            lilNounsTimestamp = 1700000000600L,
            lilNounsDigest = listOf(
                CachedLilDigestEvent(
                    id = "ev-1",
                    kind = "delegate",
                    actor = "0x111",
                    counterpart = "0x222",
                    undelegated = false,
                    nounIds = listOf("6887", "6258"),
                    timestamp = 1700000000L,
                    nounIdsCount = 2
                )
            ),
            lilNounsDigestTimestamp = 1700000000700L
        )

        val json = FeedCacheStore.encodeToJson(original)
        val decoded = FeedCacheStore.decodeFromJson(json)

        assertEquals(original.cryptoPrices["BTC"]?.price, decoded.cryptoPrices["BTC"]?.price)
        assertEquals(original.cryptoPrices["BTC"]?.sparkline, decoded.cryptoPrices["BTC"]?.sparkline)
        assertEquals(original.usdRate, decoded.usdRate)
        assertEquals(original.idxQuotes["BBCA"]?.price, decoded.idxQuotes["BBCA"]?.price)
        assertEquals(1, decoded.idxCategories["watchlist"]?.size)
        assertEquals(original.nounsProposals.first().title, decoded.nounsProposals.first().title)
        assertEquals(original.nounsCandidates.first().slug, decoded.nounsCandidates.first().slug)
        assertEquals(original.nounsAuction?.nounId, decoded.nounsAuction?.nounId)
        assertEquals(original.lilNounsProposals.first().id, decoded.lilNounsProposals.first().id)
        assertEquals(listOf("6887", "6258"), decoded.lilNounsDigest.first().nounIds)
    }

    @Test
    fun testFeedCacheStoreDiskFlushAndReload() {
        val tempFile = File.createTempFile("feed_cache_test", ".json")
        tempFile.delete()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val store = FeedCacheStore(tempFile, scope, throttleMs = 60_000L)
            store.updateCryptoPrice("ETH", CachedCoinPrice("3,200", "+1.20%", 1.2), immediatePersist = false)
            assertEquals("3,200", store.cache.value.cryptoPrices["ETH"]?.price)
            // Not written immediately under throttle, flushBlocking persists cleanly
            store.flushBlocking()
            assertTrue(tempFile.exists())

            val reloaded = FeedCacheStore(tempFile, scope)
            assertEquals("3,200", reloaded.cache.value.cryptoPrices["ETH"]?.price)
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun testDisablingCryptoDoesNotBlockIdxOrGovernancePolling() {
        val settings = LauncherSettings(
            cryptoPriceEnabled = false,
            showHomeIdx = true,
            showHomeNouns = true,
            showNounsAuction = true,
            enableGovernanceScreen = true
        )
        val plan = buildPollPlan(settings)
        assertFalse(plan.fetchCrypto)
        assertFalse(plan.fetchUsd)
        assertTrue(plan.fetchIdx)
        assertTrue(plan.fetchGovernance)
    }

    @Test
    fun testSwipeLeftTargetResolution() {
        assertEquals(
            SwipeLeftTarget.Governance,
            resolveSwipeLeftTarget(LauncherSettings(enableGovernanceScreen = true, enableLilGovernanceScreen = true, swipeLeftPackage = "com.example.cam"))
        )
        assertEquals(
            SwipeLeftTarget.LilGovernance,
            resolveSwipeLeftTarget(LauncherSettings(enableGovernanceScreen = false, enableLilGovernanceScreen = true, swipeLeftPackage = "com.example.cam"))
        )
        assertEquals(
            SwipeLeftTarget.LaunchApp("com.example.cam"),
            resolveSwipeLeftTarget(LauncherSettings(enableGovernanceScreen = false, enableLilGovernanceScreen = false, swipeLeftPackage = "com.example.cam"))
        )
        assertEquals(
            SwipeLeftTarget.None,
            resolveSwipeLeftTarget(LauncherSettings(enableGovernanceScreen = false, enableLilGovernanceScreen = false, swipeLeftPackage = null))
        )
    }

    @Test
    fun testRefreshModeConsistentAcrossGovernanceAndDigestScreens() {
        val nounsOnly = LauncherSettings(
            cryptoPriceEnabled = false,
            showHomeCrypto = false,
            showHomeIdx = false,
            showHomeNouns = false,
            showNounsAuction = false,
            enableGovernanceScreen = true,
            enableLilGovernanceScreen = true,
            enableLilDigestScreen = true
        )

        assertEquals(RefreshMode.HOME_OR_GOVERNANCE, resolveRefreshMode(Screen.Home, nounsOnly))
        assertEquals(RefreshMode.HOME_OR_GOVERNANCE, resolveRefreshMode(Screen.Governance, nounsOnly))
        assertEquals(RefreshMode.HOME_OR_GOVERNANCE, resolveRefreshMode(Screen.LilGovernance, nounsOnly))
        assertEquals(RefreshMode.HOME_OR_GOVERNANCE, resolveRefreshMode(Screen.LilDigest, nounsOnly))
        assertEquals(RefreshMode.STOP, resolveRefreshMode(Screen.Drawer, nounsOnly))
        assertEquals(RefreshMode.STOP, resolveRefreshMode(Screen.Settings, nounsOnly))

        val withCrypto = nounsOnly.copy(cryptoPriceEnabled = true)
        assertEquals(RefreshMode.DRAWER, resolveRefreshMode(Screen.Drawer, withCrypto))
    }

    @Test
    fun testNeutralDefaultCornerText() {
        val settings = LauncherSettings()
        assertNotNull(settings.cornerText)
        assertEquals("⌐◨-◨", settings.cornerText)
    }
}

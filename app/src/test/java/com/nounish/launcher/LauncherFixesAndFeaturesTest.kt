package com.nounish.launcher

import com.nounish.launcher.coordinator.resolveIdxDisplayQuotes
import com.nounish.launcher.data.CachedIdxQuote
import com.nounish.launcher.data.DailyWallpaperRepository
import com.nounish.launcher.data.IdxRepository
import com.nounish.launcher.data.LilNounsRepository
import com.nounish.launcher.data.NounsRepository
import com.nounish.launcher.data.PriceRepository
import com.nounish.launcher.data.SettingsStore
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.ui.SettingsCategory
import com.nounish.launcher.ui.settings.filterSettingsEntries
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class LauncherFixesAndFeaturesTest {

    @Test
    fun testPriceFormatPrecisionAndSubDollarTokens() {
        assertEquals("0.00", PriceRepository.formatPrice(0.0))
        assertEquals("0.00001234", PriceRepository.formatPrice(0.00001234))
        assertEquals("0.001500", PriceRepository.formatPrice(0.0015))
        assertEquals("0.0520", PriceRepository.formatPrice(0.052))
        assertEquals("1.50", PriceRepository.formatPrice(1.5))
        assertEquals("199.99", PriceRepository.formatPrice(199.99))
        assertEquals("95,123", PriceRepository.formatPrice(95123.4))
    }

    @Test
    fun testResolvePairPreventsSelfQuoteCollision() {
        val repo = PriceRepository()
        assertEquals("BTCUSDT", repo.resolvePair("BTC", "BTC"))
        assertEquals("USDTUSDC", repo.resolvePair("USDT", "USDT"))
        assertEquals("PEPEUSDT", repo.resolvePair("PEPE", "USDT"))
        assertEquals("ETHBTC", repo.resolvePair("ETHBTC", "USDT"))
    }

    @Test
    fun testIdxGeneratedAtUtcParsing() {
        val json = JSONObject().put("generatedAt", "2026-11-02T21:41:20+00:00")
        val expected = OffsetDateTime.parse("2026-11-02T21:41:20+00:00").toInstant().toEpochMilli()
        assertEquals(expected, IdxRepository.parseGeneratedAtMillis(json, fallbackMs = 123L))

        val invalid = JSONObject().put("generatedAt", "not-a-date")
        assertEquals(456L, IdxRepository.parseGeneratedAtMillis(invalid, fallbackMs = 456L))
    }

    @Test
    fun testIdxGainersAndLosersDoNotMixCategories() {
        val ihsg = CachedIdxQuote("IHSG", "IHSG", 7200.0, 10.0, 0.14)
        val bbca = CachedIdxQuote("BBCA", "Bank Central Asia", 9800.0, 50.0, 0.51)
        val gainer = CachedIdxQuote("BREN", "Barito", 5000.0, 400.0, 8.7)
        val loser = CachedIdxQuote("GOTO", "GoTo", 60.0, -5.0, -7.7)

        val flat = mapOf(
            "IHSG" to ihsg,
            "BBCA" to bbca,
            "BREN" to gainer,
            "GOTO" to loser
        )
        val categories = mapOf(
            "indices" to listOf(ihsg),
            "watchlist" to listOf(bbca),
            "gainers" to listOf(gainer),
            "losers" to listOf(loser)
        )

        val gainersOnly = resolveIdxDisplayQuotes("gainers", listOf("BBCA"), categories, flat)
        assertEquals(listOf("BREN"), gainersOnly.map { it.symbol })

        val losersOnly = resolveIdxDisplayQuotes("losers", listOf("BBCA"), categories, flat)
        assertEquals(listOf("GOTO"), losersOnly.map { it.symbol })

        val watchlistOnly = resolveIdxDisplayQuotes("watchlist", listOf("BBCA"), categories, flat)
        assertEquals(listOf("BBCA"), watchlistOnly.map { it.symbol })
    }

    @Test
    fun testCandidateUrlIncludesProposerPrefix() {
        assertEquals(
            "https://nouns.wtf/candidates/0x1234567890abcdef1234567890abcdef12345678-fund-dev",
            NounsRepository.buildCandidateUrl("0x1234567890AbCdEf1234567890aBcDeF12345678", "fund-dev")
        )
        assertEquals(
            "https://nouns.wtf/candidates/fund-dev",
            NounsRepository.buildCandidateUrl("", "fund-dev")
        )
    }

    @Test
    fun testRpcEndpointsResolutionAndPublicDefaults() {
        val defaults = NounsRepository.resolveRpcEndpoints(null)
        assertTrue(defaults.isNotEmpty())
        assertTrue(defaults.none { it.contains("alchemy.com", ignoreCase = true) })

        val lilDefaults = LilNounsRepository.resolveRpcEndpoints("")
        assertTrue(lilDefaults.none { it.contains("alchemy.com", ignoreCase = true) })

        val withCustom = NounsRepository.resolveRpcEndpoints("my-node.example.com/rpc")
        assertEquals("https://my-node.example.com/rpc", withCustom.first())
    }

    @Test
    fun testNormalizeHttpUrlAndManifestUrl() {
        assertEquals("", SettingsStore.normalizeHttpUrl("   "))
        assertEquals("https://rpc.example.com/v1", SettingsStore.normalizeHttpUrl("rpc.example.com/v1"))
        assertEquals("http://192.168.1.10:8545", SettingsStore.normalizeHttpUrl("http://192.168.1.10:8545"))
        assertEquals(DailyWallpaperRepository.MANIFEST_URL, DailyWallpaperRepository.resolveManifestUrl(""))
        assertEquals(
            "https://custom.example.org/walls.json",
            DailyWallpaperRepository.resolveManifestUrl("custom.example.org/walls.json")
        )
    }

    @Test
    fun testWorkProfileAppIdentifierIsolation() {
        val personalChat = AppItem("WhatsApp", "com.whatsapp", "com.whatsapp.Main", isWorkProfile = false)
        val workChat = AppItem("WhatsApp", "com.whatsapp", "com.whatsapp.Main", isWorkProfile = true)
        val apps = listOf(personalChat, workChat)

        assertTrue(personalChat.matchesStoredId("com.whatsapp"))
        assertFalse(workChat.matchesStoredId("com.whatsapp"))
        assertEquals(personalChat, AppItem.findByStoredId(apps, "com.whatsapp"))
        assertEquals(workChat, AppItem.findByStoredId(apps, workChat.key))
        assertFalse(personalChat.matchesStoredId(workChat.key))
    }

    @Test
    fun testSettingsSearchMatchesCustomUrlsAndGestures() {
        val rpcMatches = filterSettingsEntries("rpc url")
        assertTrue(rpcMatches.any { it.key == "custom_rpc_url" && it.category == SettingsCategory.NOUNS })

        val wallMatches = filterSettingsEntries("wallpaper url")
        assertTrue(wallMatches.any { it.key == "daily_wallpaper_url" && it.category == SettingsCategory.THEME })

        val swipeMatches = filterSettingsEntries("swipe left")
        assertTrue(swipeMatches.any { it.key == "swipe_left" && it.category == SettingsCategory.GENERAL })

        assertTrue(filterSettingsEntries("   ").isEmpty())
    }
}

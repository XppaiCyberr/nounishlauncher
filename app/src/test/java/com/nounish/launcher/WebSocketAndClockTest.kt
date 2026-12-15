package com.nounish.launcher

import com.nounish.launcher.data.BinanceWebSocketClient
import com.nounish.launcher.data.NounsProposalUi
import com.nounish.launcher.ui.governance.filterGovernanceProposals
import com.nounish.launcher.ui.home.computeAuctionTickDelayMs
import com.nounish.launcher.ui.home.computeClockTickDelayMs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class WebSocketAndClockTest {

    @Test
    fun testWebSocketPongEchoesMaskedPingPayload() {
        val pingPayload = "binance-heartbeat-123".toByteArray(Charsets.UTF_8)
        val maskKey = byteArrayOf(0x12, 0x34, 0x56, 0x78)

        val pongBytes = BinanceWebSocketClient.buildPongFrame(pingPayload, maskKey)

        // Verify header bits: FIN=1, opcode=0xA (Pong), MASK=1, length=payload.size
        assertEquals(0x8A.toByte(), pongBytes[0])
        assertEquals((0x80 or pingPayload.size).toByte(), pongBytes[1])

        // Verify reading back via readFrame unmasks to identical ping payload
        val decoded = BinanceWebSocketClient.readFrame(ByteArrayInputStream(pongBytes))
        assertNotNull(decoded)
        assertTrue(decoded!!.fin)
        assertEquals(BinanceWebSocketClient.OPCODE_PONG, decoded.opcode)
        assertArrayEquals(pingPayload, decoded.payload)
    }

    @Test
    fun testWebSocketReadFragmentedFramesAndShortReadEof() {
        val part1 = "{\"s\":\"BTC".toByteArray(Charsets.UTF_8)
        val part2 = "USDT\"}".toByteArray(Charsets.UTF_8)

        val frame1 = byteArrayOf(0x01, part1.size.toByte()) + part1 // FIN=0, TEXT
        val frame2 = byteArrayOf(0x80.toByte(), part2.size.toByte()) + part2 // FIN=1, CONTINUATION

        val stream = ByteArrayInputStream(frame1 + frame2)
        val decoded1 = BinanceWebSocketClient.readFrame(stream)
        val decoded2 = BinanceWebSocketClient.readFrame(stream)

        assertNotNull(decoded1)
        assertFalse(decoded1!!.fin)
        assertEquals(BinanceWebSocketClient.OPCODE_TEXT, decoded1.opcode)

        assertNotNull(decoded2)
        assertTrue(decoded2!!.fin)
        assertEquals(BinanceWebSocketClient.OPCODE_CONTINUATION, decoded2.opcode)

        val combined = String(decoded1.payload + decoded2.payload, Charsets.UTF_8)
        assertEquals("{\"s\":\"BTCUSDT\"}", combined)

        // Premature EOF (claims 10 bytes, only 3 available) must return null
        val truncated = byteArrayOf(0x81.toByte(), 10, 'a'.code.toByte(), 'b'.code.toByte(), 'c'.code.toByte())
        assertNull(BinanceWebSocketClient.readFrame(ByteArrayInputStream(truncated)))
    }

    @Test
    fun testClockTickDelayAlignment() {
        // At 15.250s into a minute:
        val nowMillis = 60_000L * 100 + 15_250L
        assertEquals(750L, computeClockTickDelayMs(nowMillis, showSeconds = true))
        assertEquals(44_750L, computeClockTickDelayMs(nowMillis, showSeconds = false))

        // Exactly on minute boundary -> full period
        val exactMinute = 60_000L * 100
        assertEquals(1_000L, computeClockTickDelayMs(exactMinute, showSeconds = true))
        assertEquals(60_000L, computeClockTickDelayMs(exactMinute, showSeconds = false))
    }

    @Test
    fun testAuctionTickDelay() {
        val endTimeSec = 10_000L
        // Settled -> no ticks
        assertNull(computeAuctionTickDelayMs(endTimeSec, settled = true, nowMillis = 5_000_000L))
        // Ended -> no ticks
        assertNull(computeAuctionTickDelayMs(endTimeSec, settled = false, nowMillis = 10_001_000L))
        // Under 1 hour (30m remaining, aligned to 200ms past second) -> 800ms
        val underOneHour = (endTimeSec - 1800L) * 1000L + 200L
        assertEquals(800L, computeAuctionTickDelayMs(endTimeSec, settled = false, nowMillis = underOneHour))
        // Over 1 hour (1h 59m 50s remaining) -> flips to 1h 58m in 51_000ms
        val overOneHour = (endTimeSec - 7190L) * 1000L
        assertEquals(51_000L, computeAuctionTickDelayMs(endTimeSec, settled = false, nowMillis = overOneHour))
        // Exactly 1h 0m 10s remaining -> capped at 10_000ms so 1s ticks start right at 1h
        val nearOneHour = (endTimeSec - 3610L) * 1000L
        assertEquals(10_000L, computeAuctionTickDelayMs(endTimeSec, settled = false, nowMillis = nearOneHour))
    }

    @Test
    fun testFilterGovernanceProposals() {
        val sample = listOf(
            NounsProposalUi(1, "A", "Active", 1, "0x1", "", 10, 0),
            NounsProposalUi(2, "B", "Executed", 7, "0x2", "", 20, 0),
            NounsProposalUi(3, "C", "Defeated", 3, "0x3", "", 1, 10),
            NounsProposalUi(4, "D", "Canceled", 2, "0x4", "", 0, 0),
            NounsProposalUi(5, "E", "Vetoed", 8, "0x5", "", 0, 0)
        )
        assertEquals(5, filterGovernanceProposals(sample, "All").size)
        assertEquals(listOf(1), filterGovernanceProposals(sample, "Active").map { it.id })
        assertEquals(listOf(2), filterGovernanceProposals(sample, "Executed").map { it.id })
        assertEquals(listOf(3, 4, 5), filterGovernanceProposals(sample, "Defeated").map { it.id })
    }
}

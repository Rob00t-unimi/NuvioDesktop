package com.nuvio.app.features.streams

import com.nuvio.app.features.plugins.PluginStreamCardMeta
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreamHealthTrackerTest {

    @BeforeTest
    fun setUp() {
        StreamHealthTracker.resetForTests()
    }

    @AfterTest
    fun tearDown() {
        StreamHealthTracker.resetForTests()
    }

    @Test
    fun parsesBitrateUnits() {
        assertEquals(12.5, StreamHealthTracker.parseBitrateMbps("12.5 Mbps"))
        assertEquals(8.5, StreamHealthTracker.parseBitrateMbps("8500 kbps"))
        assertEquals(1000.0, StreamHealthTracker.parseBitrateMbps("1 Gbps"))
        assertEquals(4.2, StreamHealthTracker.parseBitrateMbps("~4,2 Mbps"))
        assertNull(StreamHealthTracker.parseBitrateMbps("unknown"))
    }

    @Test
    fun tracksProviderReputationAndBandwidth() {
        StreamHealthTracker.recordPlaybackSuccess("vixsrc", bitrateMbps = 10.0, startupMs = 1_500L)
        assertTrue(StreamHealthTracker.providerScoreDelta("vixsrc") > 0.0)
        val initialBw = StreamHealthTracker.currentEstimatedBandwidthMbps()
        assertNotNull(initialBw)
        assertEquals(15.0, initialBw)
        assertEquals(0.0, StreamHealthTracker.bitratePenalty(8.0))
        assertEquals(-35.0, StreamHealthTracker.bitratePenalty(12.0)) // 12 * 1.4 = 16.8 > 15
        assertEquals(-60.0, StreamHealthTracker.bitratePenalty(20.0))

        StreamHealthTracker.recordPlaybackFailure("flaky")
        assertTrue(StreamHealthTracker.providerScoreDelta("flaky") <= -28.0)

        StreamHealthTracker.recordBufferingStall("flaky", bitrateMbps = 10.0)
        val reducedBw = StreamHealthTracker.currentEstimatedBandwidthMbps()!!
        assertTrue(reducedBw < initialBw)
    }

    @Test
    fun smartSelectorDemotesFailingProviderAndHighBitrate() {
        StreamHealthTracker.recordPlaybackSuccess("good", bitrateMbps = 10.0, startupMs = 1_000L)
        StreamHealthTracker.recordPlaybackFailure("bad")
        StreamHealthTracker.recordPlaybackFailure("bad")

        val badStream = StreamItem(
            addonId = "plugin:itastream",
            addonName = "ItaStream",
            name = "Bad 4K ITA",
            url = "https://example.com/bad.m3u8",
            pluginCardMeta = PluginStreamCardMeta(
                resolution = "4K",
                languageTag = "ITA",
                bitrateText = "30 Mbps",
                transport = "hls",
                sourceId = "bad",
            ),
        )
        val goodStream = StreamItem(
            addonId = "plugin:itastream",
            addonName = "ItaStream",
            name = "Good 1080p ITA",
            url = "https://example.com/good.m3u8",
            pluginCardMeta = PluginStreamCardMeta(
                resolution = "1080p",
                languageTag = "ITA",
                bitrateText = "8 Mbps",
                transport = "hls",
                sourceId = "good",
            ),
        )

        val ranked = StreamAutoPlaySelector.rankSmartAutoPlayStreams(
            streams = listOf(badStream, goodStream),
            mode = StreamAutoPlayMode.SMART_BALANCED,
        )
        assertEquals("Good 1080p ITA", ranked.first().name)
    }
}

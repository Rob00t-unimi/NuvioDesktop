package com.nuvio.app.features.plugins

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PluginStreamPresentationTest {

    @Test
    fun `rejects non hex colors and strips script or html characters`() {
        assertNull(PluginStreamPresentationSanitizer.sanitizeHexColor("javascript:alert(1)"))
        assertNull(PluginStreamPresentationSanitizer.sanitizeHexColor("red"))
        assertEquals("#FF5500", PluginStreamPresentationSanitizer.sanitizeHexColor(" #FF5500 "))

        val cleaned = PluginStreamPresentationSanitizer.sanitizePlainText("<script>alert(1)</script>4K\nHDR", 24)
        assertEquals("scriptalert(1)/script4K", cleaned?.take(23))
    }

    @Test
    fun `caps sections at 8 and badges at 3`() {
        val rawSections = (1..12).map { i ->
            mapOf("id" to "sec_$i", "title" to "Section $i", "accentColor" to "#112233")
        }
        val presentation = PluginStreamPresentationSanitizer.sanitizePresentation(
            mapOf(
                "sortMode" to "preserve_plugin_order",
                "cardStyle" to "compact",
                "accentColor" to "#00E5FF",
                "sections" to rawSections,
            ),
        )!!
        assertEquals(PluginStreamSortMode.PRESERVE_PLUGIN_ORDER, presentation.sortMode)
        assertEquals(PluginStreamCardStyle.COMPACT, presentation.cardStyle)
        assertEquals(8, presentation.sections.size)

        val rawBadges = (1..10).map { i ->
            mapOf("label" to "B$i", "icon" to "4k", "color" to "#AABBCC")
        }
        val badges = PluginStreamPresentationSanitizer.sanitizeBadges(rawBadges)
        assertEquals(6, badges.size)
        assertEquals(PluginStreamBadgeIcon.FOUR_K, badges.first().icon)

        val meta = PluginStreamPresentationSanitizer.sanitizeCardMeta(
            mapOf(
                "resolution" to "4K",
                "resolutionTag" to "UHD",
                "languageTag" to "ITA",
                "sizeText" to "7.73 GB",
                "bitrateText" to "~7.6 Mbps",
                "seeders" to 9,
            ),
        )!!
        assertEquals("4K", meta.resolution)
        assertEquals("UHD", meta.resolutionTag)
        assertEquals("ITA", meta.languageTag)
        assertEquals("7.73 GB", meta.sizeText)
        assertEquals("~7.6 Mbps", meta.bitrateText)
        assertEquals(9, meta.seeders)
    }

    @Test
    fun `merges manifest defaults with dynamic override`() {
        val base = PluginStreamPresentation(
            sortMode = PluginStreamSortMode.PRESERVE_PLUGIN_ORDER,
            cardStyle = PluginStreamCardStyle.COMPACT,
            accentColor = "#111111",
            sections = listOf(PluginStreamSection("hd", "HD")),
        )
        val dynamic = PluginStreamPresentation(
            sortMode = PluginStreamSortMode.DEFAULT,
            cardStyle = PluginStreamCardStyle.DETAILED,
            accentColor = "#222222",
            sections = emptyList(),
        )
        val merged = PluginStreamPresentationSanitizer.merge(base, dynamic)!!
        assertEquals(PluginStreamSortMode.PRESERVE_PLUGIN_ORDER, merged.sortMode)
        assertEquals(PluginStreamCardStyle.DETAILED, merged.cardStyle)
        assertEquals("#222222", merged.accentColor)
        assertEquals(listOf(PluginStreamSection("hd", "HD")), merged.sections)
    }
}

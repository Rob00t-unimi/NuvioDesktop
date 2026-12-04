package com.nuvio.app.features.home

import com.nuvio.app.features.catalog.CatalogTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeTabScopeMapperTest {

    private fun section(key: String, type: String): HomeCatalogSection = HomeCatalogSection(
        key = key,
        title = key,
        subtitle = "Addon",
        addonName = "Addon",
        target = CatalogTarget.Addon(
            manifestUrl = "https://example.com/manifest.json",
            contentType = type,
            catalogId = key,
        ),
        items = listOf(
            MetaPreview(
                id = "id_$key",
                type = type,
                name = "Title $key",
            ),
        ),
    )

    @Test
    fun `movies scope keeps movie catalogs and filters hero items`() {
        val state = HomeUiState(
            heroItems = listOf(
                MetaPreview(id = "m1", type = "movie", name = "Movie 1"),
                MetaPreview(id = "s1", type = "series", name = "Series 1"),
            ),
            sections = listOf(
                section("addon1:movie:popular", "movie"),
                section("addon1:series:trending", "series"),
            ),
        )

        val scoped = state.forTabScope(
            scope = HomeTabScope.MOVIES,
            prefs = ScopedHomePrefs(),
        )

        assertEquals(listOf("addon1:movie:popular"), scoped.sections.map { it.key })
        assertEquals(listOf("m1"), scoped.heroItems.map { it.id })
    }

    @Test
    fun `series scope respects custom order and disabled keys`() {
        val state = HomeUiState(
            sections = listOf(
                section("addon1:series:a", "series"),
                section("addon1:series:b", "series"),
                section("addon1:movie:c", "movie"),
            ),
        )

        val scoped = state.forTabScope(
            scope = HomeTabScope.SERIES,
            prefs = ScopedHomePrefs(
                orderKeys = listOf("addon1:series:b", "addon1:series:a"),
                disabledKeys = setOf("addon1:series:a"),
            ),
        )

        assertEquals(listOf("addon1:series:b"), scoped.sections.map { it.key })
    }
}

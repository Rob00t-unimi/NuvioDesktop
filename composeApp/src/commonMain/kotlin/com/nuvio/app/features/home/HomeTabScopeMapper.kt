package com.nuvio.app.features.home

data class ScopedHomePrefs(
    val heroEnabled: Boolean = true,
    val orderKeys: List<String> = emptyList(),
    val disabledKeys: Set<String> = emptySet(),
    val extraSections: List<HomeCatalogSection> = emptyList(),
    val customTitles: Map<String, String> = emptyMap(),
)

internal fun HomeTabScope.matchesCatalogType(type: String?): Boolean {
    val normalized = type?.trim()?.lowercase().orEmpty()
    return when (this) {
        HomeTabScope.HOME -> true
        HomeTabScope.MOVIES -> normalized == "movie" || normalized == "film"
        HomeTabScope.SERIES -> normalized == "series" || normalized == "tv" || normalized == "show"
    }
}

internal fun HomeUiState.forTabScope(
    scope: HomeTabScope,
    prefs: ScopedHomePrefs,
): HomeUiState {
    val orderIndex = prefs.orderKeys.withIndex().associate { it.value to it.index }
    fun List<HomeCatalogSection>.applyUnifiedOrderAndAliases(): List<HomeCatalogSection> {
        val renamed = map { section ->
            val alias = prefs.customTitles[section.key]?.takeIf { it.isNotBlank() }
            if (alias != null) section.copy(title = alias) else section
        }
        return if (prefs.orderKeys.isEmpty()) {
            renamed
        } else {
            renamed.sortedBy { orderIndex[it.key] ?: Int.MAX_VALUE }
        }
    }

    if (scope == HomeTabScope.HOME) {
        val combined = (sections + prefs.extraSections).applyUnifiedOrderAndAliases()
        return if (combined == sections) this else copy(sections = combined)
    }

    val matchingSections = sections.filter { section ->
        val matchesType = section.key.contains(":movie:", ignoreCase = true).let { isMovieKey ->
            when (scope) {
                HomeTabScope.HOME -> true
                HomeTabScope.MOVIES -> isMovieKey || section.items.any { scope.matchesCatalogType(it.type) }
                HomeTabScope.SERIES -> section.key.contains(":series:", ignoreCase = true) ||
                    section.key.contains(":tv:", ignoreCase = true) ||
                    section.items.any { scope.matchesCatalogType(it.type) }
            }
        }
        section.key !in prefs.disabledKeys &&
            (section.key in orderIndex || matchesType)
    }.map { section ->
        val filteredItems = section.items.filter { scope.matchesCatalogType(it.type) }
        if (filteredItems.size == section.items.size) section else section.copy(items = filteredItems)
    }.filter { it.items.isNotEmpty() }
    val orderedSections = (matchingSections + prefs.extraSections).applyUnifiedOrderAndAliases()

    val filteredHeroItems = heroItems.filter { scope.matchesCatalogType(it.type) }
        .ifEmpty {
            orderedSections.flatMap { it.items }
                .distinctBy { "${it.type}:${it.id}" }
                .take(8)
        }

    return copy(
        sections = orderedSections,
        heroItems = filteredHeroItems,
    )
}

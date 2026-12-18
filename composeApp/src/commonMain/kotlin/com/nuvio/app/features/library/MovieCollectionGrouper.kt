package com.nuvio.app.features.library

import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

internal const val MOVIE_COLLECTION_ID_PREFIX = "tmdb_collection:"

internal data class GroupedMovieCollection(
    val key: String,
    val collectionId: Int,
    val name: String,
    val posterUrl: String?,
    val items: List<LibraryItem>,
)

internal object MovieCollectionGrouper {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stateMutex = Mutex()
    private val requestSemaphore = Semaphore(6)
    private val resolvedOrInFlightIds = HashSet<String>()

    private val _collectionsByItemId =
        MutableStateFlow<Map<String, TmdbMetadataService.MovieCollectionSummary>>(emptyMap())
    val collectionsByItemId: StateFlow<Map<String, TmdbMetadataService.MovieCollectionSummary>> =
        _collectionsByItemId.asStateFlow()

    /**
     * Progressively resolves TMDB `belongs_to_collection` metadata in a persistent background scope.
     * Prioritizes the leading (immediately visible) movies of each section so sagas collapse quickly
     * without waiting for the entire library to finish or losing progress when switching tabs.
     */
    fun prefetchForSections(sections: List<LibrarySection>) {
        TmdbSettingsRepository.ensureLoaded()
        if (TmdbSettingsRepository.effectiveApiKey().isBlank()) return

        val prioritized = LinkedHashMap<String, LibraryItem>()
        sections.forEach { section ->
            section.items
                .asSequence()
                .filter { it.isGroupableMovie() }
                .take(25)
                .forEach { if (it.id !in prioritized) prioritized[it.id] = it }
        }
        sections.forEach { section ->
            section.items
                .asSequence()
                .filter { it.isGroupableMovie() }
                .drop(25)
                .forEach { if (it.id !in prioritized) prioritized[it.id] = it }
        }
        if (prioritized.isEmpty()) return

        scope.launch {
            val pending = stateMutex.withLock {
                prioritized.values.filter { resolvedOrInFlightIds.add(it.id) }
            }
            if (pending.isEmpty()) return@launch

            pending.chunked(12).forEach { batch ->
                val batchResults = coroutineScope {
                    batch.map { item ->
                        async {
                            val summary = requestSemaphore.withPermit {
                                val tmdbId = resolveMovieTmdbId(item) ?: return@withPermit null
                                runCatching { TmdbMetadataService.fetchMovieCollectionSummary(tmdbId) }.getOrNull()
                            }
                            item.id to summary
                        }
                    }.awaitAll()
                }
                val nonNull = batchResults.mapNotNull { (id, summary) ->
                    if (summary != null) id to summary else null
                }
                if (nonNull.isNotEmpty()) {
                    stateMutex.withLock {
                        _collectionsByItemId.value = _collectionsByItemId.value + nonNull
                    }
                }
            }
        }
    }

    fun groupItems(
        items: List<LibraryItem>,
        collectionByItemId: Map<String, TmdbMetadataService.MovieCollectionSummary>,
    ): Pair<List<LibraryItem>, Map<String, GroupedMovieCollection>> {
        if (collectionByItemId.isEmpty()) return items to emptyMap()

        val itemsByCollectionId = LinkedHashMap<Int, MutableList<LibraryItem>>()
        val summaryByCollectionId = HashMap<Int, TmdbMetadataService.MovieCollectionSummary>()
        items.forEach { item ->
            if (!item.type.equals("movie", ignoreCase = true)) return@forEach
            val summary = collectionByItemId[item.id] ?: return@forEach
            itemsByCollectionId.getOrPut(summary.id) { mutableListOf() }.add(item)
            summaryByCollectionId[summary.id] = summary
        }

        val multiMovieCollectionIds = itemsByCollectionId
            .filterValues { it.size >= 2 }
            .keys
        if (multiMovieCollectionIds.isEmpty()) return items to emptyMap()

        val emittedCollectionIds = HashSet<Int>()
        val resultItems = ArrayList<LibraryItem>(items.size)
        val collectionsMap = LinkedHashMap<String, GroupedMovieCollection>()

        items.forEach { item ->
            val summary = if (item.type.equals("movie", ignoreCase = true)) collectionByItemId[item.id] else null
            if (summary == null || summary.id !in multiMovieCollectionIds) {
                resultItems.add(item)
                return@forEach
            }
            if (emittedCollectionIds.add(summary.id)) {
                val sagaItems = itemsByCollectionId[summary.id]
                    .orEmpty()
                    .sortedBy { it.releaseInfo.orEmpty().take(4).toIntOrNull() ?: Int.MAX_VALUE }
                val syntheticKey = "$MOVIE_COLLECTION_ID_PREFIX${summary.id}"
                collectionsMap[syntheticKey] = GroupedMovieCollection(
                    key = syntheticKey,
                    collectionId = summary.id,
                    name = summary.name,
                    posterUrl = summary.posterUrl ?: sagaItems.firstOrNull { !it.poster.isNullOrBlank() }?.poster,
                    items = sagaItems,
                )
                val ratings = sagaItems.mapNotNull { it.imdbRating?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite) }
                val avgRating = if (ratings.isNotEmpty()) ((ratings.average() * 10.0).toInt() / 10.0).toString() else item.imdbRating
                resultItems.add(
                    item.copy(
                        id = syntheticKey,
                        name = summary.name,
                        poster = summary.posterUrl ?: sagaItems.firstOrNull { !it.poster.isNullOrBlank() }?.poster ?: item.poster,
                        rawPosterUrl = summary.posterUrl ?: item.rawPosterUrl,
                        releaseInfo = "${sagaItems.size} film",
                        imdbRating = avgRating,
                        description = sagaItems.joinToString(separator = " • ") { it.name },
                    )
                )
            }
        }
        return resultItems to collectionsMap
    }

    private fun LibraryItem.isGroupableMovie(): Boolean =
        type.equals("movie", ignoreCase = true) && !id.startsWith(MOVIE_COLLECTION_ID_PREFIX)

    private suspend fun resolveMovieTmdbId(item: LibraryItem): Int? {
        item.tmdbId?.takeIf { it > 0 }?.let { return it }
        val rawId = item.id.trim()
        if (rawId.startsWith("tmdb:", ignoreCase = true)) {
            rawId.substringAfter(':').substringBefore(':').toIntOrNull()?.let { return it }
        }
        val lookupId = item.imdbId?.takeIf { it.isNotBlank() } ?: rawId
        val resolved = runCatching {
            TmdbService.ensureTmdbId(videoId = lookupId, mediaType = "movie")
        }.getOrNull() ?: return null
        return resolved.toIntOrNull()
    }
}

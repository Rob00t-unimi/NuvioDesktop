package com.nuvio.app.features.library

import com.nuvio.app.features.tmdb.TmdbMetadataService
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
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
    private val requestSemaphore = Semaphore(6)

    suspend fun resolveCollectionsForMovies(
        items: List<LibraryItem>,
    ): Map<String, TmdbMetadataService.MovieCollectionSummary> {
        if (TmdbSettingsRepository.effectiveApiKey().isBlank()) return emptyMap()
        val movieItems = items
            .filter { it.type.equals("movie", ignoreCase = true) && !it.id.startsWith(MOVIE_COLLECTION_ID_PREFIX) }
            .distinctBy { it.id }
        if (movieItems.isEmpty()) return emptyMap()

        return coroutineScope {
            movieItems.map { item ->
                async {
                    val summary = requestSemaphore.withPermit {
                        val tmdbId = resolveMovieTmdbId(item) ?: return@withPermit null
                        runCatching { TmdbMetadataService.fetchMovieCollectionSummary(tmdbId) }.getOrNull()
                    }
                    if (summary != null) item.id to summary else null
                }
            }.awaitAll().filterNotNull().toMap()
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
                resultItems.add(
                    item.copy(
                        id = syntheticKey,
                        name = summary.name,
                        poster = summary.posterUrl ?: sagaItems.firstOrNull { !it.poster.isNullOrBlank() }?.poster ?: item.poster,
                        rawPosterUrl = summary.posterUrl ?: item.rawPosterUrl,
                        releaseInfo = "${sagaItems.size} film",
                        description = sagaItems.joinToString(separator = " • ") { it.name },
                    )
                )
            }
        }
        return resultItems to collectionsMap
    }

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

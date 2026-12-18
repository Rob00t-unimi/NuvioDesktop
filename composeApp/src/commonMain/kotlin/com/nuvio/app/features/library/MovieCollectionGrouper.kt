package com.nuvio.app.features.library

import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.MetaPreview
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
    val backdropUrl: String? = null,
    val items: List<LibraryItem>,
)

internal data class GroupedMetaCollection(
    val key: String,
    val collectionId: Int,
    val name: String,
    val posterUrl: String?,
    val backdropUrl: String? = null,
    val items: List<MetaPreview>,
)

internal fun GroupedMovieCollection.toMetaCollection(): GroupedMetaCollection =
    GroupedMetaCollection(
        key = key,
        collectionId = collectionId,
        name = name,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        items = items.map { it.toMetaPreview() },
    )

private data class MovieLookupCandidate(
    val id: String,
    val tmdbId: Int? = null,
    val imdbId: String? = null,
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

    fun prefetchForSections(sections: List<LibrarySection>) {
        val candidates = ArrayList<MovieLookupCandidate>()
        sections.forEach { section ->
            section.items.asSequence().filter { it.isGroupableMovie() }.take(25).forEach {
                candidates.add(MovieLookupCandidate(it.id, it.tmdbId, it.imdbId))
            }
        }
        sections.forEach { section ->
            section.items.asSequence().filter { it.isGroupableMovie() }.drop(25).forEach {
                candidates.add(MovieLookupCandidate(it.id, it.tmdbId, it.imdbId))
            }
        }
        prefetchCandidates(candidates)
    }

    fun prefetchForMetaSections(sections: List<HomeCatalogSection>) {
        val candidates = ArrayList<MovieLookupCandidate>()
        sections.forEach { section ->
            section.items.asSequence().filter { it.isGroupableMetaMovie() }.take(20).forEach {
                candidates.add(MovieLookupCandidate(it.id))
            }
        }
        sections.forEach { section ->
            section.items.asSequence().filter { it.isGroupableMetaMovie() }.drop(20).forEach {
                candidates.add(MovieLookupCandidate(it.id))
            }
        }
        prefetchCandidates(candidates)
    }

    fun prefetchForMetaPreviews(items: List<MetaPreview>) {
        val candidates = items.asSequence()
            .filter { it.isGroupableMetaMovie() }
            .map { MovieLookupCandidate(it.id) }
            .toList()
        prefetchCandidates(candidates)
    }

    private fun prefetchCandidates(candidates: List<MovieLookupCandidate>) {
        if (candidates.isEmpty()) return
        TmdbSettingsRepository.ensureLoaded()
        if (TmdbSettingsRepository.effectiveApiKey().isBlank()) return

        val deduplicated = LinkedHashMap<String, MovieLookupCandidate>()
        candidates.forEach { if (it.id !in deduplicated) deduplicated[it.id] = it }

        scope.launch {
            val pending = stateMutex.withLock {
                deduplicated.values.filter { resolvedOrInFlightIds.add(it.id) }
            }
            if (pending.isEmpty()) return@launch

            pending.chunked(12).forEach { batch ->
                val batchResults = coroutineScope {
                    batch.map { candidate ->
                        async {
                            val summary = requestSemaphore.withPermit {
                                val tmdbId = resolveMovieTmdbId(candidate) ?: return@withPermit null
                                runCatching { TmdbMetadataService.fetchMovieCollectionSummary(tmdbId) }.getOrNull()
                            }
                            candidate.id to summary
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
        items.forEach { item ->
            if (!item.type.equals("movie", ignoreCase = true)) return@forEach
            val summary = collectionByItemId[item.id] ?: return@forEach
            itemsByCollectionId.getOrPut(summary.id) { mutableListOf() }.add(item)
        }

        val multiMovieCollectionIds = itemsByCollectionId.filterValues { it.size >= 2 }.keys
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
                    .sortedBy { extractYear(it.releaseInfo) ?: Int.MAX_VALUE }
                val syntheticKey = "$MOVIE_COLLECTION_ID_PREFIX${summary.id}"
                val poster = summary.posterUrl ?: sagaItems.firstOrNull { !it.poster.isNullOrBlank() }?.poster ?: item.poster
                val backdrop = summary.backdropUrl ?: sagaItems.firstOrNull { !it.banner.isNullOrBlank() }?.banner ?: poster
                collectionsMap[syntheticKey] = GroupedMovieCollection(
                    key = syntheticKey,
                    collectionId = summary.id,
                    name = summary.name,
                    posterUrl = poster,
                    backdropUrl = backdrop,
                    items = sagaItems,
                )
                val avgRating = averageRatingString(sagaItems.map { it.imdbRating }) ?: item.imdbRating
                resultItems.add(
                    item.copy(
                        id = syntheticKey,
                        name = summary.name,
                        poster = poster,
                        rawPosterUrl = summary.posterUrl ?: item.rawPosterUrl,
                        banner = backdrop,
                        releaseInfo = "${sagaItems.size} film",
                        imdbRating = avgRating,
                        description = sagaItems.joinToString(separator = " • ") { it.name },
                    )
                )
            }
        }
        return resultItems to collectionsMap
    }

    fun groupMetaPreviews(
        items: List<MetaPreview>,
        collectionByItemId: Map<String, TmdbMetadataService.MovieCollectionSummary>,
    ): Pair<List<MetaPreview>, Map<String, GroupedMetaCollection>> {
        if (collectionByItemId.isEmpty()) return items to emptyMap()

        val itemsByCollectionId = LinkedHashMap<Int, MutableList<MetaPreview>>()
        items.forEach { item ->
            if (!item.type.equals("movie", ignoreCase = true)) return@forEach
            val summary = collectionByItemId[item.id] ?: return@forEach
            itemsByCollectionId.getOrPut(summary.id) { mutableListOf() }.add(item)
        }

        val multiMovieCollectionIds = itemsByCollectionId.filterValues { it.size >= 2 }.keys
        if (multiMovieCollectionIds.isEmpty()) return items to emptyMap()

        val emittedCollectionIds = HashSet<Int>()
        val resultItems = ArrayList<MetaPreview>(items.size)
        val collectionsMap = LinkedHashMap<String, GroupedMetaCollection>()

        items.forEach { item ->
            val summary = if (item.type.equals("movie", ignoreCase = true)) collectionByItemId[item.id] else null
            if (summary == null || summary.id !in multiMovieCollectionIds) {
                resultItems.add(item)
                return@forEach
            }
            if (emittedCollectionIds.add(summary.id)) {
                val sagaItems = itemsByCollectionId[summary.id]
                    .orEmpty()
                    .sortedBy { extractYear(it.releaseInfo) ?: Int.MAX_VALUE }
                val syntheticKey = "$MOVIE_COLLECTION_ID_PREFIX${summary.id}"
                val poster = summary.posterUrl ?: sagaItems.firstOrNull { !it.poster.isNullOrBlank() }?.poster ?: item.poster
                val backdrop = summary.backdropUrl ?: sagaItems.firstOrNull { !it.banner.isNullOrBlank() }?.banner ?: poster
                collectionsMap[syntheticKey] = GroupedMetaCollection(
                    key = syntheticKey,
                    collectionId = summary.id,
                    name = summary.name,
                    posterUrl = poster,
                    backdropUrl = backdrop,
                    items = sagaItems,
                )
                val avgRating = averageRatingString(sagaItems.map { it.imdbRating }) ?: item.imdbRating
                resultItems.add(
                    item.copy(
                        id = syntheticKey,
                        name = summary.name,
                        poster = poster,
                        rawPosterUrl = summary.posterUrl ?: item.rawPosterUrl,
                        banner = backdrop,
                        releaseInfo = "${sagaItems.size} film",
                        imdbRating = avgRating,
                        description = sagaItems.joinToString(separator = " • ") { it.name },
                    )
                )
            }
        }
        return resultItems to collectionsMap
    }

    private fun extractYear(releaseInfo: String?): Int? =
        releaseInfo?.trim()?.take(4)?.toIntOrNull()

    private fun averageRatingString(rawRatings: List<String?>): String? {
        val ratings = rawRatings.mapNotNull { it?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite) }
        if (ratings.isEmpty()) return null
        return ((ratings.average() * 10.0).toInt() / 10.0).toString()
    }

    private fun LibraryItem.isGroupableMovie(): Boolean =
        type.equals("movie", ignoreCase = true) && !id.startsWith(MOVIE_COLLECTION_ID_PREFIX)

    private fun MetaPreview.isGroupableMetaMovie(): Boolean =
        type.equals("movie", ignoreCase = true) && !id.startsWith(MOVIE_COLLECTION_ID_PREFIX)

    private suspend fun resolveMovieTmdbId(candidate: MovieLookupCandidate): Int? {
        candidate.tmdbId?.takeIf { it > 0 }?.let { return it }
        val rawId = candidate.id.trim()
        if (rawId.startsWith("tmdb:", ignoreCase = true)) {
            rawId.substringAfter(':').substringBefore(':').toIntOrNull()?.let { return it }
        }
        val lookupId = candidate.imdbId?.takeIf { it.isNotBlank() } ?: rawId
        val resolved = runCatching {
            TmdbService.ensureTmdbId(videoId = lookupId, mediaType = "movie")
        }.getOrNull() ?: return null
        return resolved.toIntOrNull()
    }
}

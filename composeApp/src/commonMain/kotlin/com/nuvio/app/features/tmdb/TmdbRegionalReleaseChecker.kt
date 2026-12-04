package com.nuvio.app.features.tmdb

import com.nuvio.app.core.time.EpisodeReleaseDatePlatform
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.RegionalReleaseType
import com.nuvio.app.features.home.isUnreleased
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

internal object TmdbRegionalReleaseChecker {
    private val yearRegex = Regex("""\b(19|20)\d{2}\b""")
    private val digitalOrPhysicalTypes = setOf(4, 5, 6)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cacheMutex = Mutex()
    private val cache = HashMap<String, Boolean>()
    private val inFlightKeys = HashSet<String>()
    private val requestSemaphore = Semaphore(6)

    fun normalizeCountryCode(raw: String?): String {
        val cleaned = raw?.trim()?.uppercase().orEmpty()
        return if (cleaned.length == 2 && cleaned.all { it in 'A'..'Z' }) cleaned else ""
    }

    fun clearCache() {
        scope.launch {
            cacheMutex.withLock {
                cache.clear()
                inFlightKeys.clear()
            }
        }
    }

    suspend fun filterReleasedItems(
        items: List<MetaPreview>,
        countryCode: String,
        releaseType: RegionalReleaseType,
        todayIsoDate: String,
        nowEpochMs: Long = EpisodeReleaseDatePlatform.nowEpochMs(),
    ): List<MetaPreview> {
        val normalizedCountry = normalizeCountryCode(countryCode)
        if (normalizedCountry.isEmpty()) {
            return items.filterNot { it.isUnreleased(todayIsoDate, nowEpochMs) }
        }
        return coroutineScope {
            val checks = items.map { item ->
                async {
                    item to isUnreleasedInCountry(item, normalizedCountry, releaseType, todayIsoDate, nowEpochMs)
                }
            }.awaitAll()
            checks.mapNotNull { (item, unreleased) -> if (unreleased) null else item }
        }
    }

    fun filterReleasedItemsSyncAndPrefetch(
        items: List<MetaPreview>,
        countryCode: String,
        releaseType: RegionalReleaseType,
        todayIsoDate: String,
        nowEpochMs: Long = EpisodeReleaseDatePlatform.nowEpochMs(),
        onResolved: () -> Unit,
    ): List<MetaPreview> {
        val normalizedCountry = normalizeCountryCode(countryCode)
        if (normalizedCountry.isEmpty()) {
            return items.filterNot { it.isUnreleased(todayIsoDate, nowEpochMs) }
        }
        val missing = mutableListOf<MetaPreview>()
        val kept = items.filter { item ->
            if (item.isUnreleased(todayIsoDate, nowEpochMs)) return@filter false
            if (isOlderThanWindow(item, todayIsoDate)) return@filter true
            val cacheKey = quickCacheKey(item, normalizedCountry, releaseType, todayIsoDate)
            val cached = cache[cacheKey]
            if (cached != null) {
                !cached
            } else {
                missing += item
                true
            }
        }
        if (missing.isNotEmpty()) {
            scope.launch {
                var resolvedAny = false
                coroutineScope {
                    missing.map { item ->
                        async {
                            val key = quickCacheKey(item, normalizedCountry, releaseType, todayIsoDate)
                            val shouldFetch = cacheMutex.withLock {
                                if (cache.containsKey(key) || !inFlightKeys.add(key)) {
                                    false
                                } else {
                                    true
                                }
                            }
                            if (shouldFetch) {
                                try {
                                    val unreleased = isUnreleasedInCountry(
                                        item = item,
                                        countryCode = normalizedCountry,
                                        releaseType = releaseType,
                                        todayIsoDate = todayIsoDate,
                                        nowEpochMs = nowEpochMs,
                                    )
                                    cacheMutex.withLock {
                                        cache[key] = unreleased
                                        inFlightKeys.remove(key)
                                    }
                                    if (unreleased) resolvedAny = true
                                } catch (t: Throwable) {
                                    cacheMutex.withLock { inFlightKeys.remove(key) }
                                }
                            }
                        }
                    }.awaitAll()
                }
                if (resolvedAny) onResolved()
            }
        }
        return kept
    }

    suspend fun isUnreleasedInCountry(
        item: MetaPreview,
        countryCode: String,
        releaseType: RegionalReleaseType,
        todayIsoDate: String,
        nowEpochMs: Long = EpisodeReleaseDatePlatform.nowEpochMs(),
    ): Boolean {
        if (item.isUnreleased(todayIsoDate, nowEpochMs)) return true
        val normalizedCountry = normalizeCountryCode(countryCode)
        if (normalizedCountry.isEmpty()) return false
        if (TmdbSettingsRepository.effectiveApiKey().isBlank()) return false
        if (isOlderThanWindow(item, todayIsoDate)) return false

        val isTv = item.type.equals("series", ignoreCase = true) ||
            item.type.equals("tv", ignoreCase = true)
        val mediaTypeKey = if (isTv) "tv" else "movie"

        val quickKey = quickCacheKey(item, normalizedCountry, releaseType, todayIsoDate)
        cacheMutex.withLock { cache[quickKey] }?.let { return it }

        val tmdbId = resolveNumericTmdbId(item, mediaTypeKey) ?: return false
        val tmdbCacheKey = "$tmdbId|$mediaTypeKey|$normalizedCountry|${releaseType.name}|$todayIsoDate"
        cacheMutex.withLock { cache[tmdbCacheKey] }?.let { cached ->
            cacheMutex.withLock { cache[quickKey] = cached }
            return cached
        }

        val result = requestSemaphore.withPermit {
            runCatching {
                if (isTv) {
                    checkTvRegionalRelease(tmdbId, normalizedCountry)
                } else {
                    checkMovieRegionalRelease(tmdbId, normalizedCountry, releaseType, todayIsoDate)
                }
            }.getOrNull()
        } ?: return false
        cacheMutex.withLock {
            cache[tmdbCacheKey] = result
            cache[quickKey] = result
        }
        return result
    }

    private fun quickCacheKey(
        item: MetaPreview,
        countryCode: String,
        releaseType: RegionalReleaseType,
        todayIsoDate: String,
    ): String = "${item.id}|${item.type}|$countryCode|${releaseType.name}|$todayIsoDate"

    private suspend fun resolveNumericTmdbId(item: MetaPreview, mediaTypeKey: String): Int? {
        extractNumericTmdbId(item.id)?.let { return it }
        val resolved = runCatching {
            TmdbService.ensureTmdbId(videoId = item.id, mediaType = mediaTypeKey)
        }.getOrNull() ?: return null
        return resolved.toIntOrNull()
    }

    private suspend fun checkMovieRegionalRelease(
        movieId: Int,
        countryCode: String,
        releaseType: RegionalReleaseType,
        todayIsoDate: String,
    ): Boolean {
        val results = TmdbMetadataService.fetchMovieReleaseDatesRaw(movieId) ?: return false
        return evaluateMovieRegionalRelease(results, countryCode, releaseType, todayIsoDate)
    }

    private suspend fun checkTvRegionalRelease(
        tvId: Int,
        countryCode: String,
    ): Boolean = coroutineScope {
        val providersDeferred = async { runCatching { TmdbMetadataService.fetchTvWatchProviderCountries(tvId) }.getOrNull() }
        val translationsDeferred = async { runCatching { TmdbMetadataService.fetchTvTranslationsRaw(tvId) }.getOrNull() }
        val providers = providersDeferred.await()
        val translations = translationsDeferred.await()
        evaluateTvRegionalLocalization(
            providerCountries = providers.orEmpty(),
            translations = translations.orEmpty(),
            countryCode = countryCode,
            hadSuccessfulResponse = providers != null || translations != null,
        )
    }

    internal fun extractNumericTmdbId(rawId: String): Int? {
        val trimmed = rawId.trim()
        if (trimmed.startsWith("tmdb:", ignoreCase = true)) {
            return trimmed.substringAfter(':').substringBefore(':').toIntOrNull()
        }
        return trimmed.toIntOrNull()
    }

    internal fun isOlderThanWindow(item: MetaPreview, todayIsoDate: String): Boolean {
        val currentYear = todayIsoDate.take(4).toIntOrNull() ?: return false
        val dateText = item.rawReleaseDate?.takeIf { it.isNotBlank() } ?: item.releaseInfo.orEmpty()
        val year = yearRegex.find(dateText)?.value?.toIntOrNull() ?: return false
        return year < currentYear - 2
    }

    internal fun evaluateMovieRegionalRelease(
        results: List<TmdbMovieReleaseDateCountry>,
        countryCode: String,
        releaseType: RegionalReleaseType,
        todayIsoDate: String,
    ): Boolean {
        if (results.isEmpty()) return false
        val countryEntry = results.firstOrNull {
            it.iso31661.equals(countryCode, ignoreCase = true)
        } ?: return true

        val items = countryEntry.releaseDates
        if (items.isEmpty()) return true

        val matchingItems = when (releaseType) {
            RegionalReleaseType.ALL -> items
            RegionalReleaseType.DIGITAL_OR_PHYSICAL -> items.filter { it.type in digitalOrPhysicalTypes }
        }
        if (matchingItems.isEmpty()) return true

        val todayDay = todayIsoDate.take(10)
        val hasReleasedDate = matchingItems.any { entry ->
            val rawDate = entry.releaseDate?.trim()?.take(10) ?: return@any false
            rawDate.length == 10 && rawDate <= todayDay
        }
        return !hasReleasedDate
    }

    internal fun evaluateTvRegionalLocalization(
        providerCountries: Set<String>,
        translations: List<TmdbTvTranslation>,
        countryCode: String,
        hadSuccessfulResponse: Boolean,
    ): Boolean {
        if (!hadSuccessfulResponse) return false
        if (providerCountries.isEmpty() && translations.isEmpty()) return false

        if (providerCountries.any { it.equals(countryCode, ignoreCase = true) }) return false

        val hasTranslation = translations.any { translation ->
            translation.iso31661.equals(countryCode, ignoreCase = true) && (
                !translation.data?.title.isNullOrBlank() ||
                    !translation.data?.name.isNullOrBlank() ||
                    !translation.data?.overview.isNullOrBlank()
                )
        }
        return !hasTranslation
    }
}

package com.nuvio.app.features.streams

import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.features.usenet.UsenetPlayback
import com.nuvio.app.features.usenet.UsenetRepository
import kotlin.math.ln
import kotlin.math.min

object StreamAutoPlaySelector {

    fun orderAddonStreams(
        groups: List<AddonStreamGroup>,
        installedOrder: List<String>,
        preferredGroupIds: Set<String> = emptySet(),
    ): List<AddonStreamGroup> {
        if (groups.isEmpty()) return groups
        if (preferredGroupIds.isNotEmpty()) {
            val (preferred, rest) = groups.partition { it.addonId in preferredGroupIds }
            return preferred + orderAddonStreams(rest, installedOrder)
        }

        val addonRankByName = HashMap<String, Int>(installedOrder.size)
        installedOrder.forEachIndexed { index, addonName ->
            if (addonName !in addonRankByName) {
                addonRankByName[addonName] = index
            }
        }

        val (directDebridEntries, remainingEntries) = groups.partition { group ->
            group.addonId.startsWith("debrid:") ||
                group.streams.any { stream -> stream.isAddonDebridCandidate && stream.isDirectDebridStream }
        }
        if (installedOrder.isEmpty()) {
            return directDebridEntries + remainingEntries.sortedBy { it.addonName.lowercase() }
        }

        val (addonEntries, pluginEntries) = remainingEntries.partition { group ->
            group.addonName in addonRankByName
        }
        val orderedAddons = addonEntries.sortedBy { group ->
            addonRankByName.getValue(group.addonName)
        }
        val orderedPlugins = pluginEntries.sortedBy { it.addonName.lowercase() }
        return directDebridEntries + orderedAddons + orderedPlugins
    }

    fun selectAutoPlayStream(
        streams: List<StreamItem>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>,
        preferredBingeGroup: String? = null,
        preferBingeGroupInSelection: Boolean = false,
        bingeGroupOnly: Boolean = false,
        debridEnabled: Boolean = true,
        activeResolverProviderId: String? = null,
    ): StreamItem? =
        evaluateAutoPlayStream(
            streams = streams,
            mode = mode,
            regexPattern = regexPattern,
            source = source,
            installedAddonNames = installedAddonNames,
            selectedAddons = selectedAddons,
            selectedPlugins = selectedPlugins,
            preferredBingeGroup = preferredBingeGroup,
            preferBingeGroupInSelection = preferBingeGroupInSelection,
            bingeGroupOnly = bingeGroupOnly,
            debridEnabled = debridEnabled,
            activeResolverProviderId = activeResolverProviderId,
        ).stream

    fun evaluateAutoPlayStream(
        streams: List<StreamItem>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>,
        preferredBingeGroup: String? = null,
        preferBingeGroupInSelection: Boolean = false,
        bingeGroupOnly: Boolean = false,
        debridEnabled: Boolean = true,
        activeResolverProviderId: String? = null,
    ): StreamAutoPlayEvaluation {
        if (streams.isEmpty()) return StreamAutoPlayEvaluation()

        val sourceScopedStreams = when (source) {
            StreamAutoPlaySource.ALL_SOURCES -> streams
            StreamAutoPlaySource.INSTALLED_ADDONS_ONLY -> streams.filter { it.serverTarget != null || it.addonName in installedAddonNames }
            StreamAutoPlaySource.ENABLED_PLUGINS_ONLY -> streams.filter { it.addonName !in installedAddonNames }
        }
        val candidateStreams = sourceScopedStreams.filter { stream ->
            val isAddonStream = stream.addonName in installedAddonNames
            if (stream.serverTarget != null) {
                true
            } else if (isAddonStream) {
                selectedAddons.isEmpty() || stream.addonName in selectedAddons
            } else {
                selectedPlugins.isEmpty() || stream.addonName in selectedPlugins
            }
        }
        if (candidateStreams.isEmpty()) return StreamAutoPlayEvaluation()
        if (mode == StreamAutoPlayMode.MANUAL && !bingeGroupOnly) {
            return StreamAutoPlayEvaluation()
        }

        val targetBingeGroup = preferredBingeGroup?.trim().orEmpty()
        val bingeGroupCandidates = if (preferBingeGroupInSelection && targetBingeGroup.isNotEmpty()) {
            candidateStreams.filter { stream -> stream.behaviorHints.bingeGroup == targetBingeGroup }
        } else {
            emptyList()
        }
        val preferredReadyStream = bingeGroupCandidates.firstOrNull { stream ->
            stream.isAutoPlayable(debridEnabled, activeResolverProviderId)
        }
        if (bingeGroupOnly) {
            val readyStreams = preferredReadyStream?.let(::listOf).orEmpty()
            return StreamAutoPlayEvaluation(
                stream = preferredReadyStream,
                readyStreams = readyStreams,
                hasPendingDebridCandidate = preferredReadyStream == null &&
                    bingeGroupCandidates.any {
                        it.isPendingDebridAutoPlay(debridEnabled, activeResolverProviderId)
                    },
            )
        }
        if (mode == StreamAutoPlayMode.MANUAL) {
            return StreamAutoPlayEvaluation()
        }
        val preferredStream = if (preferBingeGroupInSelection && targetBingeGroup.isNotEmpty()) {
            candidateStreams.firstOrNull { stream ->
                stream.behaviorHints.bingeGroup == targetBingeGroup &&
                    stream.isAutoPlayable(debridEnabled, activeResolverProviderId)
            }
        } else {
            null
        }
        val matchingStreams = when (mode) {
            StreamAutoPlayMode.MANUAL -> emptyList()
            StreamAutoPlayMode.FIRST_STREAM -> candidateStreams
            StreamAutoPlayMode.SMART_BALANCED,
            StreamAutoPlayMode.SMART_FAST_HTTP,
            StreamAutoPlayMode.SMART_MAX_QUALITY,
            -> rankSmartAutoPlayStreams(candidateStreams, mode)
            StreamAutoPlayMode.REGEX_MATCH -> {
                val pattern = regexPattern.trim()

                val userRegex = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
                    ?: return StreamAutoPlayEvaluation()

                val exclusionMatches = Regex("\\(\\?![^)]*?\\(([^)]+)\\)").findAll(pattern)

                val exclusionWords = exclusionMatches
                    .flatMap { match -> match.groupValues[1].split("|") }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toList()

                val excludeRegex = if (exclusionWords.isNotEmpty()) {
                    Regex(
                        "\\b(${exclusionWords.joinToString("|") { Regex.escape(it) }})\\b",
                        RegexOption.IGNORE_CASE,
                    )
                } else null

                candidateStreams.filter { stream ->
                    val url = stream.playableDirectUrl.orEmpty()

                    val searchableText = buildString {
                        append(stream.addonName).append(' ')
                        append(stream.name.orEmpty()).append(' ')
                        append(stream.streamLabel).append(' ')
                        append(stream.description.orEmpty()).append(' ')
                        append(url)
                    }

                    if (!userRegex.containsMatchIn(searchableText)) return@filter false

                    if (excludeRegex != null && excludeRegex.containsMatchIn(searchableText)) {
                        return@filter false
                    }

                    true
                }
            }
        }
        if (matchingStreams.isEmpty() && preferredStream == null) return StreamAutoPlayEvaluation()

        val readyStreams = buildList {
            preferredStream?.let(::add)
            matchingStreams
                .filter { it.isAutoPlayable(debridEnabled, activeResolverProviderId) }
                .filterNot { it == preferredStream }
                .forEach(::add)
        }
        val selected = readyStreams.firstOrNull()
        if (selected != null) {
            return StreamAutoPlayEvaluation(
                stream = selected,
                readyStreams = readyStreams,
            )
        }

        return StreamAutoPlayEvaluation(
            readyStreams = readyStreams,
            hasPendingDebridCandidate = matchingStreams.any {
                it.isPendingDebridAutoPlay(debridEnabled, activeResolverProviderId)
            },
        )
    }

    private fun StreamItem.isAutoPlayable(
        debridEnabled: Boolean,
        activeResolverProviderId: String?,
    ): Boolean =
        playableDirectUrl != null ||
            serverTarget != null ||
            // A release already found unplayable with these providers is never chosen automatically.
            (isUsenet && UsenetRepository.isSupported && !UsenetPlayback.isMarkedUnavailable(this)) ||
            (
                AppFeaturePolicy.p2pEnabled &&
                    needsLocalDebridResolve &&
                    p2pInfoHash != null &&
                    !isPendingDebridAutoPlay(debridEnabled, activeResolverProviderId)
            ) ||
            (debridEnabled && isAddonDebridCandidate && isReadyDebridAutoPlay(activeResolverProviderId))

    private fun StreamItem.isReadyDebridAutoPlay(activeResolverProviderId: String?): Boolean =
        when {
            isDirectDebridStream -> clientResolve?.service.matchesResolver(activeResolverProviderId)
            isCachedDebridTorrentStream -> debridCacheStatus?.providerId.matchesResolver(activeResolverProviderId)
            else -> false
        }

    private fun StreamItem.isPendingDebridAutoPlay(
        debridEnabled: Boolean,
        activeResolverProviderId: String?,
    ): Boolean {
        if (!debridEnabled || !isInstalledAddonStream || !needsLocalDebridResolve) return false
        if (!debridCacheStatus?.providerId.matchesResolver(activeResolverProviderId)) return false
        val state = debridCacheStatus?.state
        return state == null || state == StreamDebridCacheState.CHECKING
    }

    private fun String?.matchesResolver(activeResolverProviderId: String?): Boolean {
        val active = activeResolverProviderId?.trim().orEmpty()
        return active.isBlank() || this == null || equals(active, ignoreCase = true)
    }

    internal fun rankSmartAutoPlayStreams(
        streams: List<StreamItem>,
        mode: StreamAutoPlayMode,
    ): List<StreamItem> {
        if (streams.size <= 1) return streams
        return streams.mapIndexed { index, stream ->
            Triple(stream, scoreSmartStream(stream, mode), index)
        }.sortedWith(
            compareByDescending<Triple<StreamItem, Double, Int>> { it.second }
                .thenBy { it.third },
        ).map { it.first }
    }

    private fun scoreSmartStream(stream: StreamItem, mode: StreamAutoPlayMode): Double {
        val meta = stream.pluginCardMeta
        val combinedText = buildString {
            append(stream.name.orEmpty()).append(' ')
            append(stream.title.orEmpty()).append(' ')
            append(stream.description.orEmpty()).append(' ')
            append(meta?.resolution.orEmpty()).append(' ')
            append(meta?.languageTag.orEmpty())
        }
        val isTorrent = meta?.transport.equals("torrent", ignoreCase = true) ||
            (stream.isTorrentStream && !stream.isCachedDebridTorrentStream)

        val seeds = meta?.seeders ?: Regex("""(?:\uD83D\uDC64|seeds?\s*[:=]?)\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(combinedText)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val peers = meta?.peers

        var score = 0.0

        // 1. Transport preference
        score += when (mode) {
            StreamAutoPlayMode.SMART_FAST_HTTP -> if (!isTorrent) 45.0 else 0.0
            StreamAutoPlayMode.SMART_MAX_QUALITY -> if (isTorrent && (seeds == null || seeds >= 3)) 30.0 else if (!isTorrent) 0.0 else -20.0
            else -> if (!isTorrent) 15.0 else if (seeds == null || seeds >= 3) 10.0 else -15.0
        }

        // 2. Torrent swarm health (seeds + seed/peer ratio)
        if (isTorrent) {
            score += when {
                seeds == null -> 4.0
                seeds <= 0 -> -200.0
                seeds <= 2 -> -60.0
                else -> {
                    val base = min(35.0, (ln(seeds + 1.0) / ln(2.0)) * 6.5)
                    val swarmFactor = if (peers != null && peers >= 0) {
                        0.30 + 0.70 * (seeds.toDouble() / (seeds + peers).coerceAtLeast(1))
                    } else {
                        0.75
                    }
                    base * swarmFactor
                }
            }
        }

        // 3. Resolution quality
        val upper = combinedText.uppercase()
        score += when {
            upper.contains("4K") || upper.contains("2160P") -> if (mode == StreamAutoPlayMode.SMART_MAX_QUALITY) 34.0 else 24.0
            upper.contains("1440P") -> 20.0
            upper.contains("1080P") -> 18.0
            upper.contains("720P") -> 12.0
            upper.contains("480P") -> 2.0
            else -> 0.0
        }

        // 4. Language preference (ITA / MULTI)
        if (Regex("""\bITA\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedText)) score += 30.0
        else if (Regex("""\bMULTI\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedText)) score += 15.0

        // 5. Plugin curated "Top" section boost
        if (stream.pluginSectionId.equals("top", ignoreCase = true)) score += 12.0

        // 6. Adaptive health: temporary provider reliability & passive bandwidth check
        val healthSourceId = meta?.sourceId ?: stream.addonName.lowercase()
        score += StreamHealthTracker.providerScoreDelta(healthSourceId)
        score += StreamHealthTracker.bitratePenalty(StreamHealthTracker.parseBitrateMbps(meta?.bitrateText))

        // 7. Mild continuity bonus for season-pack torrents
        if (isTorrent && meta?.seasonPack == true) score += 5.0

        return score
    }
}

data class StreamAutoPlayEvaluation(
    val stream: StreamItem? = null,
    val readyStreams: List<StreamItem> = emptyList(),
    val hasPendingDebridCandidate: Boolean = false,
)

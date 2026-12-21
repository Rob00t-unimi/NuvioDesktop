package com.nuvio.app.features.home

import com.nuvio.app.features.addons.AddonRepository
import androidx.compose.ui.text.intl.Locale
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.servers.ServerCatalog
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.tmdb.TmdbRegionalReleaseChecker
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString

data class HomeCatalogSettingsItem(
    val key: String,
    val defaultTitle: String,
    val addonName: String,
    val customTitle: String = "",
    val enabled: Boolean = true,
    val heroSourceEnabled: Boolean = true,
    val order: Int = 0,
    val isCollection: Boolean = false,
    val collectionId: String? = null,
    val isPinnedToTop: Boolean = false,
    val canReorder: Boolean = true,
    val addonKey: String? = null,
) {
    val displayTitle: String
        get() = customTitle.ifBlank { defaultTitle }
}

data class HomeCatalogSettingsUiState(
    val heroEnabled: Boolean = true,
    val showCatalogType: Boolean = true,
    val hideUnreleasedContent: Boolean = false,
    val hideUnreleasedCountry: String = "",
    val hideUnreleasedReleaseType: RegionalReleaseType = RegionalReleaseType.ALL,
    val homeTabEnabled: Boolean = true,
    val moviesTabEnabled: Boolean = false,
    val seriesTabEnabled: Boolean = false,
    val navTabOrder: List<String> = emptyList(),
    val moviesHeroEnabled: Boolean = true,
    val seriesHeroEnabled: Boolean = true,
    val homeContinueWatchingEnabled: Boolean = true,
    val moviesContinueWatchingEnabled: Boolean = true,
    val seriesContinueWatchingEnabled: Boolean = true,
    val moviesHeroSourceKeys: Set<String> = emptySet(),
    val seriesHeroSourceKeys: Set<String> = emptySet(),
    val scopedCatalogSortOrders: Map<String, String> = emptyMap(),
    val moviesDisabledCatalogKeys: Set<String> = emptySet(),
    val seriesDisabledCatalogKeys: Set<String> = emptySet(),
    val homeCatalogOrder: List<String> = emptyList(),
    val moviesCatalogOrder: List<String> = emptyList(),
    val seriesCatalogOrder: List<String> = emptyList(),
    val scopedCustomTitles: Map<String, String> = emptyMap(),
    val homeTraktSectionKeys: Set<String> = emptySet(),
    val moviesTraktSectionKeys: Set<String> = emptySet(),
    val seriesTraktSectionKeys: Set<String> = emptySet(),
    val followAddonsOrder: Boolean = false,
    val items: List<HomeCatalogSettingsItem> = emptyList(),
) {
    val signature: String
        get() = buildString {
            append(heroEnabled)
            append('|')
            append(showCatalogType)
            append('|')
            append(hideUnreleasedContent)
            append('|')
            append(hideUnreleasedCountry)
            append('|')
            append(hideUnreleasedReleaseType.name)
            append('|')
            append(followAddonsOrder)
            append('|')
            append(
                items.joinToString(separator = "|") { item ->
                    "${item.key}:${item.order}:${item.enabled}:${item.heroSourceEnabled}:${item.customTitle}"
                }
            )
        }
}

internal data class HomeCatalogPreference(
    val customTitle: String,
    val enabled: Boolean,
    val heroSourceEnabled: Boolean,
    val order: Int,
)

internal data class HomeCatalogSettingsSnapshot(
    val heroEnabled: Boolean,
    val showCatalogType: Boolean,
    val hideUnreleasedContent: Boolean,
    val hideUnreleasedCountry: String = "",
    val hideUnreleasedReleaseType: RegionalReleaseType = RegionalReleaseType.ALL,
    val preferences: Map<String, HomeCatalogPreference>,
)

@Serializable
private data class StoredHomeCatalogPreference(
    val key: String,
    val customTitle: String = "",
    val enabled: Boolean = true,
    val heroSourceEnabled: Boolean = true,
    val order: Int = 0,
)

@Serializable
private data class StoredHomeCatalogSettingsPayload(
    val heroEnabled: Boolean = true,
    val showCatalogType: Boolean = true,
    val hideUnreleasedContent: Boolean = false,
    val hideUnreleasedCountry: String = "",
    val hideUnreleasedReleaseType: String = RegionalReleaseType.ALL.name,
    val homeTabEnabled: Boolean = true,
    val moviesTabEnabled: Boolean = false,
    val seriesTabEnabled: Boolean = false,
    val navTabOrder: List<String> = emptyList(),
    val moviesHeroEnabled: Boolean = true,
    val seriesHeroEnabled: Boolean = true,
    val homeContinueWatchingEnabled: Boolean = true,
    val moviesContinueWatchingEnabled: Boolean = true,
    val seriesContinueWatchingEnabled: Boolean = true,
    val moviesHeroSourceKeys: Set<String> = emptySet(),
    val seriesHeroSourceKeys: Set<String> = emptySet(),
    val scopedCatalogSortOrders: Map<String, String> = emptyMap(),
    val moviesDisabledCatalogKeys: Set<String> = emptySet(),
    val seriesDisabledCatalogKeys: Set<String> = emptySet(),
    val homeCatalogOrder: List<String> = emptyList(),
    val moviesCatalogOrder: List<String> = emptyList(),
    val seriesCatalogOrder: List<String> = emptyList(),
    val scopedCustomTitles: Map<String, String> = emptyMap(),
    val homeTraktSectionKeys: Set<String> = emptySet(),
    val moviesTraktSectionKeys: Set<String> = emptySet(),
    val seriesTraktSectionKeys: Set<String> = emptySet(),
    val followAddonsOrder: Boolean = false,
    val items: List<StoredHomeCatalogPreference> = emptyList(),
)

object HomeCatalogSettingsRepository {
    const val HERO_SOURCE_SELECTION_LIMIT = 2

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _uiState = MutableStateFlow(HomeCatalogSettingsUiState())
    val uiState: StateFlow<HomeCatalogSettingsUiState> = _uiState.asStateFlow()

    private val emptySnapshot = HomeCatalogSettingsSnapshot(
        heroEnabled = true,
        showCatalogType = true,
        hideUnreleasedContent = false,
        preferences = emptyMap(),
    )
    private val snapshotRef = atomic(emptySnapshot)
    private val syncMutex = Mutex()
    private var hasLoaded = false
    private var lastPersistedPayload: String? = null
    private var definitions: List<HomeCatalogDefinition> = emptyList()
    private var collectionDefinitions: List<CollectionCatalogDefinition> = emptyList()
    private var lastCatalogSync: CatalogSyncInput? = null
    private var lastCollectionSync: Pair<List<Collection>, String>? = null
    private val preferencesRef = atomic<Map<String, StoredHomeCatalogPreference>>(emptyMap())
    private var preferences: Map<String, StoredHomeCatalogPreference>
        get() = preferencesRef.value
        set(value) {
            preferencesRef.value = value
        }
    private var heroEnabled = true
    private var showCatalogType = true
    private var hideUnreleasedContent = false
    private var hideUnreleasedCountry = ""
    private var hideUnreleasedReleaseType = RegionalReleaseType.ALL
    private var homeTabEnabled = true
    private var moviesTabEnabled = false
    private var seriesTabEnabled = false
    private var navTabOrder: List<String> = emptyList()
    private var moviesHeroEnabled = true
    private var seriesHeroEnabled = true
    private var homeContinueWatchingEnabled = true
    private var moviesContinueWatchingEnabled = true
    private var seriesContinueWatchingEnabled = true
    private var moviesHeroSourceKeys: Set<String> = emptySet()
    private var seriesHeroSourceKeys: Set<String> = emptySet()
    private var scopedCatalogSortOrders: Map<String, String> = emptyMap()
    private var moviesDisabledCatalogKeys: Set<String> = emptySet()
    private var seriesDisabledCatalogKeys: Set<String> = emptySet()
    private var homeCatalogOrder: List<String> = emptyList()
    private var moviesCatalogOrder: List<String> = emptyList()
    private var seriesCatalogOrder: List<String> = emptyList()
    private var scopedCustomTitles: Map<String, String> = emptyMap()
    private var homeTraktSectionKeys: Set<String> = emptySet()
    private var moviesTraktSectionKeys: Set<String> = emptySet()
    private var seriesTraktSectionKeys: Set<String> = emptySet()
    private var followAddonsOrder = false

    fun onProfileChanged() {
        hasLoaded = false
        preferences = emptyMap()
        heroEnabled = true
        showCatalogType = true
        hideUnreleasedContent = false
        hideUnreleasedCountry = ""
        hideUnreleasedReleaseType = RegionalReleaseType.ALL
        homeTabEnabled = true
        moviesTabEnabled = false
        seriesTabEnabled = false
        navTabOrder = emptyList()
        moviesHeroEnabled = true
        seriesHeroEnabled = true
        homeContinueWatchingEnabled = true
        moviesContinueWatchingEnabled = true
        seriesContinueWatchingEnabled = true
        moviesHeroSourceKeys = emptySet()
        seriesHeroSourceKeys = emptySet()
        scopedCatalogSortOrders = emptyMap()
        moviesDisabledCatalogKeys = emptySet()
        seriesDisabledCatalogKeys = emptySet()
        homeCatalogOrder = emptyList()
        moviesCatalogOrder = emptyList()
        seriesCatalogOrder = emptyList()
        scopedCustomTitles = emptyMap()
        homeTraktSectionKeys = emptySet()
        moviesTraktSectionKeys = emptySet()
        seriesTraktSectionKeys = emptySet()
        followAddonsOrder = false
        definitions = emptyList()
        collectionDefinitions = emptyList()
        snapshotRef.value = emptySnapshot
        lastPersistedPayload = null
        lastCatalogSync = null
        lastCollectionSync = null
        _uiState.value = HomeCatalogSettingsUiState()
    }

    fun clearLocalState() {
        hasLoaded = false
        definitions = emptyList()
        collectionDefinitions = emptyList()
        lastCatalogSync = null
        lastCollectionSync = null
        preferences = emptyMap()
        heroEnabled = true
        showCatalogType = true
        hideUnreleasedContent = false
        hideUnreleasedCountry = ""
        hideUnreleasedReleaseType = RegionalReleaseType.ALL
        homeTabEnabled = true
        moviesTabEnabled = false
        seriesTabEnabled = false
        navTabOrder = emptyList()
        moviesHeroEnabled = true
        seriesHeroEnabled = true
        homeContinueWatchingEnabled = true
        moviesContinueWatchingEnabled = true
        seriesContinueWatchingEnabled = true
        moviesHeroSourceKeys = emptySet()
        seriesHeroSourceKeys = emptySet()
        scopedCatalogSortOrders = emptyMap()
        moviesDisabledCatalogKeys = emptySet()
        seriesDisabledCatalogKeys = emptySet()
        homeCatalogOrder = emptyList()
        moviesCatalogOrder = emptyList()
        seriesCatalogOrder = emptyList()
        scopedCustomTitles = emptyMap()
        homeTraktSectionKeys = emptySet()
        moviesTraktSectionKeys = emptySet()
        seriesTraktSectionKeys = emptySet()
        followAddonsOrder = false
        snapshotRef.value = emptySnapshot
        lastPersistedPayload = null
        _uiState.value = HomeCatalogSettingsUiState()
    }

    suspend fun syncCatalogs(
        addons: List<ManagedAddon>,
        catalogDefinitions: List<HomeCatalogDefinition>? = null,
    ) = withContext(Dispatchers.Default) {
        syncMutex.withLock {
            syncCatalogsInternal(addons, catalogDefinitions)
        }
    }

    private fun syncCatalogsInternal(
        addons: List<ManagedAddon>,
        catalogDefinitions: List<HomeCatalogDefinition>?,
    ) {
        ensureLoaded()
        val collections = CollectionRepository.collections.value
        val syncInput = CatalogSyncInput(addons, collections, Locale.current.toLanguageTag(), ServerRepository.uiState.value.revision)
        if (lastCatalogSync == syncInput) return
        definitions = catalogDefinitions ?: buildHomeCatalogDefinitions(addons)
        collectionDefinitions = buildCollectionDefinitions(collections)
        lastCatalogSync = syncInput
        lastCollectionSync = lastCollectionSync?.takeIf {
            it.first == collections && it.second == syncInput.locale
        }
        if (definitions.isEmpty() && collectionDefinitions.isEmpty()) {
            publish()
            return
        }
        normalizePreferences()
        enforcePinnedCollectionsAtTop()
        publish()
        persist()
    }

    suspend fun syncCollections(
        collections: List<Collection>,
        addons: List<ManagedAddon> = AddonRepository.uiState.value.addons.enabledAddons(),
    ) = withContext(Dispatchers.Default) {
        syncMutex.withLock {
            syncCollectionsInternal(collections = collections, addons = addons)
        }
    }

    private fun syncCollectionsInternal(
        collections: List<Collection>,
        addons: List<ManagedAddon>,
    ) {
        ensureLoaded()
        val syncInput = collections to Locale.current.toLanguageTag()
        if (lastCollectionSync == syncInput) return
        if (definitions.isEmpty()) definitions = buildHomeCatalogDefinitions(addons)
        collectionDefinitions = buildCollectionDefinitions(collections)
        lastCatalogSync = lastCatalogSync?.takeIf {
            it.collections == collections && it.locale == syncInput.second
        }
        lastCollectionSync = syncInput
        normalizePreferences()
        enforcePinnedCollectionsAtTop()
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
    }

    internal fun snapshot(): HomeCatalogSettingsSnapshot {
        ensureLoaded()
        return snapshotRef.value
    }

    fun setHeroEnabled(enabled: Boolean) {
        ensureLoaded()
        if (heroEnabled == enabled) return
        heroEnabled = enabled
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
    }

    fun setShowCatalogType(enabled: Boolean) {
        ensureLoaded()
        if (showCatalogType == enabled) return
        showCatalogType = enabled
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setHideUnreleasedContent(enabled: Boolean) {
        ensureLoaded()
        if (hideUnreleasedContent == enabled) return
        hideUnreleasedContent = enabled
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setHideUnreleasedCountry(countryCode: String) {
        ensureLoaded()
        val normalized = TmdbRegionalReleaseChecker.normalizeCountryCode(countryCode)
        if (hideUnreleasedCountry == normalized) return
        hideUnreleasedCountry = normalized
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setHideUnreleasedReleaseType(releaseType: RegionalReleaseType) {
        ensureLoaded()
        if (hideUnreleasedReleaseType == releaseType) return
        hideUnreleasedReleaseType = releaseType
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setHomeTabEnabled(enabled: Boolean) {
        ensureLoaded()
        if (homeTabEnabled == enabled) return
        homeTabEnabled = enabled
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun moveNavTab(tabName: String, availableTabNames: List<String>, delta: Int) {
        ensureLoaded()
        if (delta == 0) return
        val effective = (navTabOrder.filter { it in availableTabNames } + availableTabNames.filterNot { it in navTabOrder })
            .toMutableList()
        val index = effective.indexOf(tabName)
        if (index < 0) return
        val target = index + delta
        if (target !in effective.indices) return
        effective.add(target, effective.removeAt(index))
        navTabOrder = effective
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun resetNavTabOrder() {
        ensureLoaded()
        if (navTabOrder.isEmpty()) return
        navTabOrder = emptyList()
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setMoviesTabEnabled(enabled: Boolean) {
        ensureLoaded()
        if (moviesTabEnabled == enabled) return
        moviesTabEnabled = enabled
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setSeriesTabEnabled(enabled: Boolean) {
        ensureLoaded()
        if (seriesTabEnabled == enabled) return
        seriesTabEnabled = enabled
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun toggleScopedTraktSectionKey(scope: HomeTabScope, key: String) {
        ensureLoaded()
        when (scope) {
            HomeTabScope.HOME -> {
                homeTraktSectionKeys = if (key in homeTraktSectionKeys) {
                    homeTraktSectionKeys - key
                } else {
                    homeTraktSectionKeys + key
                }
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
            HomeTabScope.MOVIES -> {
                moviesTraktSectionKeys = if (key in moviesTraktSectionKeys) {
                    moviesTraktSectionKeys - key
                } else {
                    moviesTraktSectionKeys + key
                }
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
            HomeTabScope.SERIES -> {
                seriesTraktSectionKeys = if (key in seriesTraktSectionKeys) {
                    seriesTraktSectionKeys - key
                } else {
                    seriesTraktSectionKeys + key
                }
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
        }
    }

    fun setScopedContinueWatchingEnabled(scope: HomeTabScope, enabled: Boolean) {
        ensureLoaded()
        val changed = when (scope) {
            HomeTabScope.HOME -> (homeContinueWatchingEnabled != enabled).also { if (it) homeContinueWatchingEnabled = enabled }
            HomeTabScope.MOVIES -> (moviesContinueWatchingEnabled != enabled).also { if (it) moviesContinueWatchingEnabled = enabled }
            HomeTabScope.SERIES -> (seriesContinueWatchingEnabled != enabled).also { if (it) seriesContinueWatchingEnabled = enabled }
        }
        if (!changed) return
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setScopedHeroSourceEnabled(scope: HomeTabScope, key: String, enabled: Boolean) {
        ensureLoaded()
        if (scope == HomeTabScope.HOME) {
            setHeroSourceEnabled(key, enabled)
            return
        }
        val current = if (scope == HomeTabScope.MOVIES) moviesHeroSourceKeys else seriesHeroSourceKeys
        val updated = if (!enabled) {
            current - key
        } else if (key in current || current.size >= HERO_SOURCE_SELECTION_LIMIT) {
            current
        } else {
            current + key
        }
        if (updated == current) return
        if (scope == HomeTabScope.MOVIES) moviesHeroSourceKeys = updated else seriesHeroSourceKeys = updated
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setScopedCatalogSortOrder(scope: HomeTabScope, catalogKey: String, sortOrder: String) {
        ensureLoaded()
        val mapKey = "${scope.name}:$catalogKey"
        val normalized = sortOrder.trim().uppercase()
        val updated = if (normalized.isEmpty() || normalized == "DEFAULT") {
            scopedCatalogSortOrders - mapKey
        } else {
            scopedCatalogSortOrders + (mapKey to normalized)
        }
        if (updated == scopedCatalogSortOrders) return
        scopedCatalogSortOrders = updated
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setScopedHeroEnabled(scope: HomeTabScope, enabled: Boolean) {
        ensureLoaded()
        when (scope) {
            HomeTabScope.HOME -> setHeroEnabled(enabled)
            HomeTabScope.MOVIES -> if (moviesHeroEnabled != enabled) {
                moviesHeroEnabled = enabled
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
            HomeTabScope.SERIES -> if (seriesHeroEnabled != enabled) {
                seriesHeroEnabled = enabled
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
        }
    }

    fun toggleScopedDisabledCatalogKey(scope: HomeTabScope, key: String) {
        ensureLoaded()
        when (scope) {
            HomeTabScope.HOME -> setEnabled(key, preferences[key]?.enabled != true)
            HomeTabScope.MOVIES -> {
                moviesDisabledCatalogKeys = if (key in moviesDisabledCatalogKeys) {
                    moviesDisabledCatalogKeys - key
                } else {
                    moviesDisabledCatalogKeys + key
                }
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
            HomeTabScope.SERIES -> {
                seriesDisabledCatalogKeys = if (key in seriesDisabledCatalogKeys) {
                    seriesDisabledCatalogKeys - key
                } else {
                    seriesDisabledCatalogKeys + key
                }
                publish()
                persist()
                HomeCatalogSettingsSyncService.triggerPush()
            }
        }
    }

    fun moveScopedCatalogKey(scope: HomeTabScope, key: String, availableKeys: List<String>, delta: Int) {
        ensureLoaded()
        if (delta == 0) return
        val currentOrder = when (scope) {
            HomeTabScope.HOME -> homeCatalogOrder
            HomeTabScope.MOVIES -> moviesCatalogOrder
            HomeTabScope.SERIES -> seriesCatalogOrder
        }
        val effectiveOrder = (currentOrder.filter { it in availableKeys } + availableKeys.filterNot { it in currentOrder })
            .toMutableList()
        val index = effectiveOrder.indexOf(key)
        if (index < 0) return
        val targetIndex = index + delta
        if (targetIndex !in effectiveOrder.indices) return
        effectiveOrder.add(targetIndex, effectiveOrder.removeAt(index))
        when (scope) {
            HomeTabScope.HOME -> homeCatalogOrder = effectiveOrder
            HomeTabScope.MOVIES -> moviesCatalogOrder = effectiveOrder
            HomeTabScope.SERIES -> seriesCatalogOrder = effectiveOrder
        }
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setScopedCustomTitle(key: String, alias: String) {
        ensureLoaded()
        val trimmed = alias.trim()
        val updated = if (trimmed.isEmpty()) scopedCustomTitles - key else scopedCustomTitles + (key to trimmed)
        if (updated == scopedCustomTitles) return
        scopedCustomTitles = updated
        publish()
        persist()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun setFollowAddonsOrder(enabled: Boolean) {
        ensureLoaded()
        if (followAddonsOrder == enabled) return
        followAddonsOrder = enabled
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
    }

    fun setHeroSourceEnabled(key: String, enabled: Boolean) {
        updatePreference(key, pushRemote = false) { preference ->
            if (!enabled) {
                preference.copy(heroSourceEnabled = false)
            } else if (selectedHeroSourceCount(excludingKey = key) >= HERO_SOURCE_SELECTION_LIMIT) {
                preference
            } else {
                preference.copy(heroSourceEnabled = true)
            }
        }
    }

    fun setEnabled(key: String, enabled: Boolean) {
        updatePreference(key) { preference ->
            preference.copy(enabled = enabled)
        }
    }

    fun setCustomTitle(key: String, title: String) {
        updatePreference(key) { preference ->
            preference.copy(customTitle = title)
        }
    }

    fun resetToDefaults() {
        ensureLoaded()
        heroEnabled = true
        showCatalogType = true
        hideUnreleasedContent = false
        hideUnreleasedCountry = ""
        hideUnreleasedReleaseType = RegionalReleaseType.ALL
        homeTabEnabled = true
        moviesTabEnabled = false
        seriesTabEnabled = false
        navTabOrder = emptyList()
        moviesHeroEnabled = true
        seriesHeroEnabled = true
        homeContinueWatchingEnabled = true
        moviesContinueWatchingEnabled = true
        seriesContinueWatchingEnabled = true
        moviesHeroSourceKeys = emptySet()
        seriesHeroSourceKeys = emptySet()
        scopedCatalogSortOrders = emptyMap()
        moviesDisabledCatalogKeys = emptySet()
        seriesDisabledCatalogKeys = emptySet()
        homeCatalogOrder = emptyList()
        moviesCatalogOrder = emptyList()
        seriesCatalogOrder = emptyList()
        scopedCustomTitles = emptyMap()
        homeTraktSectionKeys = emptySet()
        moviesTraktSectionKeys = emptySet()
        seriesTraktSectionKeys = emptySet()
        followAddonsOrder = false
        preferences = emptyMap()
        normalizePreferences()
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun moveUp(key: String) {
        move(key = key, direction = -1)
    }

    fun moveDown(key: String) {
        move(key = key, direction = 1)
    }

    fun moveByIndex(fromIndex: Int, toIndex: Int) {
        ensureLoaded()
        moveInEffectiveOrder(effectiveOrderedKeys(), fromIndex, toIndex)
    }

    fun moveByKey(fromKey: String, toKey: String): Boolean {
        ensureLoaded()
        val allKeys = effectiveOrderedKeys()
        return moveInEffectiveOrder(allKeys, allKeys.indexOf(fromKey), allKeys.indexOf(toKey))
    }

    private fun moveInEffectiveOrder(allKeys: List<String>, fromIndex: Int, toIndex: Int): Boolean {
        if (allKeys.isEmpty()) return false
        if (fromIndex !in allKeys.indices || toIndex !in allKeys.indices) return false
        if (fromIndex == toIndex) return false
        val pinnedKeys = pinnedCollectionKeys()
        if (allKeys[fromIndex] in pinnedKeys || allKeys[toIndex] in pinnedKeys) return false
        val orderedKeys = if (followAddonsOrder) {
            dragCollectionOverAddonBlock(
                order = allKeys,
                key = allKeys[fromIndex],
                targetKey = allKeys[toIndex],
                collectionKeys = collectionDefinitions.mapTo(mutableSetOf()) { it.key },
                pinnedKeys = pinnedKeys,
                ownerOf = catalogOwnerOf(),
            ) ?: return false
        } else {
            allKeys.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        }
        val updatedPreferences = preferences.toMutableMap()
        orderedKeys.forEachIndexed { index, itemKey ->
            val current = updatedPreferences[itemKey] ?: return@forEachIndexed
            updatedPreferences[itemKey] = current.copy(order = index)
        }
        preferences = updatedPreferences
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
        return true
    }

    private fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true

        val payload = HomeCatalogSettingsStorage.loadPayload().orEmpty().trim()
        if (payload.isEmpty()) return

        val parsedPayload = runCatching {
            json.decodeFromString<StoredHomeCatalogSettingsPayload>(payload)
        }.getOrNull()

        if (parsedPayload != null) {
            lastPersistedPayload = payload
            heroEnabled = parsedPayload.heroEnabled
            showCatalogType = parsedPayload.showCatalogType
            hideUnreleasedContent = parsedPayload.hideUnreleasedContent
            hideUnreleasedCountry = TmdbRegionalReleaseChecker.normalizeCountryCode(parsedPayload.hideUnreleasedCountry)
            hideUnreleasedReleaseType = RegionalReleaseType.fromKey(parsedPayload.hideUnreleasedReleaseType)
            homeTabEnabled = parsedPayload.homeTabEnabled
            moviesTabEnabled = parsedPayload.moviesTabEnabled
            seriesTabEnabled = parsedPayload.seriesTabEnabled
            navTabOrder = parsedPayload.navTabOrder
            moviesHeroEnabled = parsedPayload.moviesHeroEnabled
            seriesHeroEnabled = parsedPayload.seriesHeroEnabled
            homeContinueWatchingEnabled = parsedPayload.homeContinueWatchingEnabled
            moviesContinueWatchingEnabled = parsedPayload.moviesContinueWatchingEnabled
            seriesContinueWatchingEnabled = parsedPayload.seriesContinueWatchingEnabled
            moviesHeroSourceKeys = parsedPayload.moviesHeroSourceKeys
            seriesHeroSourceKeys = parsedPayload.seriesHeroSourceKeys
            scopedCatalogSortOrders = parsedPayload.scopedCatalogSortOrders
            moviesDisabledCatalogKeys = parsedPayload.moviesDisabledCatalogKeys
            seriesDisabledCatalogKeys = parsedPayload.seriesDisabledCatalogKeys
            homeCatalogOrder = parsedPayload.homeCatalogOrder
            moviesCatalogOrder = parsedPayload.moviesCatalogOrder
            seriesCatalogOrder = parsedPayload.seriesCatalogOrder
            scopedCustomTitles = parsedPayload.scopedCustomTitles
            homeTraktSectionKeys = parsedPayload.homeTraktSectionKeys
            moviesTraktSectionKeys = parsedPayload.moviesTraktSectionKeys
            seriesTraktSectionKeys = parsedPayload.seriesTraktSectionKeys
            followAddonsOrder = parsedPayload.followAddonsOrder
            preferences = parsedPayload.items.associateBy { it.key }
            publish()
            return
        }

        val legacyItems = runCatching {
            json.decodeFromString<List<StoredHomeCatalogPreference>>(payload)
        }.getOrDefault(emptyList())

        preferences = legacyItems.associateBy { it.key }
        publish()
    }

    private fun normalizePreferences() {
        val current = preferences
        data class UnifiedEntry(val key: String, val isCollection: Boolean)
        val catalogEntries = definitions.map { UnifiedEntry(it.key, false) }
        val collectionEntries = collectionDefinitions.map { UnifiedEntry(it.key, true) }
        val allEntries = catalogEntries + collectionEntries
        val knownKeys = allEntries.mapTo(linkedSetOf(), UnifiedEntry::key)
        var nextOrder = (current.values.maxOfOrNull(StoredHomeCatalogPreference::order) ?: -1) + 1

        val orderedEntries = allEntries.mapIndexed { defaultIndex, entry ->
            Triple(
                entry,
                current[entry.key]?.order ?: (nextOrder + defaultIndex),
                defaultIndex,
            )
        }.sortedWith(
            compareBy<Triple<UnifiedEntry, Int, Int>>(
                { it.second },
                { it.third },
            ),
        ).map { it.first }

        val normalized = current
            .filterKeys { it !in knownKeys }
            .toMutableMap()
        var enabledHeroSourceCount = 0
        orderedEntries.forEach { entry ->
            val stored = current[entry.key]
            val heroSourceEnabled = if (entry.isCollection) {
                false
            } else {
                (stored?.heroSourceEnabled ?: true) &&
                    enabledHeroSourceCount < HERO_SOURCE_SELECTION_LIMIT
            }
            if (heroSourceEnabled) {
                enabledHeroSourceCount += 1
            }
            normalized[entry.key] = StoredHomeCatalogPreference(
                key = entry.key,
                customTitle = stored?.customTitle.orEmpty(),
                enabled = stored?.enabled ?: true,
                heroSourceEnabled = heroSourceEnabled,
                order = stored?.order ?: nextOrder++,
            )
        }
        preferences = normalized.toMap()
    }

    private fun publish() {
        val effectiveOrder = effectiveOrderIndex()
        snapshotRef.value = HomeCatalogSettingsSnapshot(
            heroEnabled = heroEnabled,
            showCatalogType = showCatalogType,
            hideUnreleasedContent = hideUnreleasedContent,
            hideUnreleasedCountry = hideUnreleasedCountry,
            hideUnreleasedReleaseType = hideUnreleasedReleaseType,
            preferences = preferences.mapValues { (key, value) ->
                HomeCatalogPreference(
                    customTitle = value.customTitle,
                    enabled = value.enabled,
                    heroSourceEnabled = value.heroSourceEnabled,
                    order = effectiveOrder[key] ?: value.order,
                )
            },
        )
        val catalogItems = definitions
            .map { definition ->
                val preference = preferences[definition.key]
                HomeCatalogSettingsItem(
                    key = definition.key,
                    defaultTitle = definition.defaultTitle,
                    addonName = definition.addonName,
                    customTitle = preference?.customTitle.orEmpty(),
                    enabled = preference?.enabled ?: true,
                    heroSourceEnabled = preference?.heroSourceEnabled ?: true,
                    order = effectiveOrder[definition.key] ?: preference?.order ?: 0,
                    canReorder = !followAddonsOrder,
                    addonKey = definition.addonKey(),
                )
            }

        val collectionItems = collectionDefinitions.map { colDef ->
            val preference = preferences[colDef.key]
            HomeCatalogSettingsItem(
                key = colDef.key,
                defaultTitle = colDef.title,
                addonName = colDef.subtitle,
                customTitle = preference?.customTitle.orEmpty(),
                enabled = preference?.enabled ?: true,
                heroSourceEnabled = false,
                order = effectiveOrder[colDef.key] ?: preference?.order ?: 0,
                isCollection = true,
                collectionId = colDef.collectionId,
                isPinnedToTop = colDef.isPinnedToTop,
            )
        }

        val items = (catalogItems + collectionItems)
            .sortedBy { it.order }

        val nextState = HomeCatalogSettingsUiState(
            heroEnabled = heroEnabled,
            showCatalogType = showCatalogType,
            hideUnreleasedContent = hideUnreleasedContent,
            hideUnreleasedCountry = hideUnreleasedCountry,
            hideUnreleasedReleaseType = hideUnreleasedReleaseType,
            homeTabEnabled = homeTabEnabled,
            moviesTabEnabled = moviesTabEnabled,
            seriesTabEnabled = seriesTabEnabled,
            navTabOrder = navTabOrder,
            moviesHeroEnabled = moviesHeroEnabled,
            seriesHeroEnabled = seriesHeroEnabled,
            homeContinueWatchingEnabled = homeContinueWatchingEnabled,
            moviesContinueWatchingEnabled = moviesContinueWatchingEnabled,
            seriesContinueWatchingEnabled = seriesContinueWatchingEnabled,
            moviesHeroSourceKeys = moviesHeroSourceKeys,
            seriesHeroSourceKeys = seriesHeroSourceKeys,
            scopedCatalogSortOrders = scopedCatalogSortOrders,
            moviesDisabledCatalogKeys = moviesDisabledCatalogKeys,
            seriesDisabledCatalogKeys = seriesDisabledCatalogKeys,
            homeCatalogOrder = homeCatalogOrder,
            moviesCatalogOrder = moviesCatalogOrder,
            seriesCatalogOrder = seriesCatalogOrder,
            scopedCustomTitles = scopedCustomTitles,
            homeTraktSectionKeys = homeTraktSectionKeys,
            moviesTraktSectionKeys = moviesTraktSectionKeys,
            seriesTraktSectionKeys = seriesTraktSectionKeys,
            followAddonsOrder = followAddonsOrder,
            items = items,
        )
        if (_uiState.value != nextState) _uiState.value = nextState
    }

    private fun persist() {
        val payload = json.encodeToString(
            StoredHomeCatalogSettingsPayload(
                heroEnabled = heroEnabled,
                showCatalogType = showCatalogType,
                hideUnreleasedContent = hideUnreleasedContent,
                hideUnreleasedCountry = hideUnreleasedCountry,
                hideUnreleasedReleaseType = hideUnreleasedReleaseType.name,
                homeTabEnabled = homeTabEnabled,
                moviesTabEnabled = moviesTabEnabled,
                seriesTabEnabled = seriesTabEnabled,
                navTabOrder = navTabOrder,
                moviesHeroEnabled = moviesHeroEnabled,
                seriesHeroEnabled = seriesHeroEnabled,
                homeContinueWatchingEnabled = homeContinueWatchingEnabled,
                moviesContinueWatchingEnabled = moviesContinueWatchingEnabled,
                seriesContinueWatchingEnabled = seriesContinueWatchingEnabled,
                moviesHeroSourceKeys = moviesHeroSourceKeys,
                seriesHeroSourceKeys = seriesHeroSourceKeys,
                scopedCatalogSortOrders = scopedCatalogSortOrders,
                moviesDisabledCatalogKeys = moviesDisabledCatalogKeys,
                seriesDisabledCatalogKeys = seriesDisabledCatalogKeys,
                homeCatalogOrder = homeCatalogOrder,
                moviesCatalogOrder = moviesCatalogOrder,
                seriesCatalogOrder = seriesCatalogOrder,
                scopedCustomTitles = scopedCustomTitles,
                homeTraktSectionKeys = homeTraktSectionKeys,
                moviesTraktSectionKeys = moviesTraktSectionKeys,
                seriesTraktSectionKeys = seriesTraktSectionKeys,
                followAddonsOrder = followAddonsOrder,
                items = preferences.values.sortedBy { it.order },
            ),
        )
        if (payload == lastPersistedPayload) return
        HomeCatalogSettingsStorage.savePayload(payload)
        lastPersistedPayload = payload
    }

    private fun updatePreference(
        key: String,
        pushRemote: Boolean = true,
        transform: (StoredHomeCatalogPreference) -> StoredHomeCatalogPreference,
    ) {
        ensureLoaded()
        val current = preferences[key] ?: defaultPreferenceForMissingKey(key) ?: return
        val updated = transform(current)
        if (updated == current) return
        preferences = preferences + (key to updated)
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        if (pushRemote) {
            HomeCatalogSettingsSyncService.triggerPush()
        }
    }

    private fun selectedHeroSourceCount(excludingKey: String? = null): Int {
        val catalogKeys = definitions.mapTo(mutableSetOf()) { it.key }
        return preferences.count { (itemKey, preference) ->
            itemKey != excludingKey && itemKey in catalogKeys && preference.heroSourceEnabled
        }
    }

    private fun move(
        key: String,
        direction: Int,
    ) {
        ensureLoaded()
        val allKeys = effectiveOrderedKeys()
        if (allKeys.isEmpty()) return

        val orderedKeys = if (followAddonsOrder) {
            moveCollectionInAddonsOrder(allKeys, key, direction) ?: return
        } else {
            val currentIndex = allKeys.indexOf(key)
            if (currentIndex == -1) return

            val targetIndex = currentIndex + direction
            if (targetIndex !in allKeys.indices) return

            allKeys.toMutableList().apply { add(targetIndex, removeAt(currentIndex)) }
        }

        val updatedPreferences = preferences.toMutableMap()
        orderedKeys.forEachIndexed { index, itemKey ->
            val current = updatedPreferences[itemKey] ?: return@forEachIndexed
            updatedPreferences[itemKey] = current.copy(order = index)
        }
        preferences = updatedPreferences

        publish()
        persist()
        HomeRepository.applyCurrentSettings()
        HomeCatalogSettingsSyncService.triggerPush()
    }

    fun exportToSyncPayload(): SyncHomeCatalogPayload {
        ensureLoaded()
        val catalogDefinitionsByKey = definitions.associateBy { it.key }
        val collectionDefinitionsByKey = collectionDefinitions.associateBy { it.key }
        val items = preferences.values.filterNot { ServerCatalog.isServerKey(it.key) }.sortedBy { it.order }.map { pref ->
            val catalogDefinition = catalogDefinitionsByKey[pref.key]
            val collectionDefinition = collectionDefinitionsByKey[pref.key]
            val isCollection = collectionDefinition != null || pref.key.startsWith("collection_")
            if (isCollection) {
                SyncCatalogItem(
                    addonId = "",
                    type = "",
                    catalogId = "",
                    enabled = pref.enabled,
                    order = pref.order,
                    customTitle = pref.customTitle,
                    isCollection = true,
                    collectionId = collectionDefinition?.collectionId ?: pref.key.removePrefix("collection_"),
                    key = pref.key,
                )
            } else {
                val legacyParts = pref.key.split(':', limit = 3)
                SyncCatalogItem(
                    addonId = catalogDefinition?.addonIdForSync() ?: legacyParts.getOrElse(0) { "" },
                    type = catalogDefinition?.type ?: legacyParts.getOrElse(1) { "" },
                    catalogId = catalogDefinition?.catalogId ?: legacyParts.getOrElse(2) { "" },
                    enabled = pref.enabled,
                    order = pref.order,
                    customTitle = pref.customTitle,
                    isCollection = false,
                    key = pref.key,
                )
            }
        }
        return SyncHomeCatalogPayload(
            showCatalogType = showCatalogType,
            hideUnreleasedContent = hideUnreleasedContent,
            hideUnreleasedCountry = hideUnreleasedCountry,
            hideUnreleasedReleaseType = hideUnreleasedReleaseType.name,
            homeTabEnabled = homeTabEnabled,
            moviesTabEnabled = moviesTabEnabled,
            seriesTabEnabled = seriesTabEnabled,
            moviesHeroEnabled = moviesHeroEnabled,
            seriesHeroEnabled = seriesHeroEnabled,
            homeContinueWatchingEnabled = homeContinueWatchingEnabled,
            moviesContinueWatchingEnabled = moviesContinueWatchingEnabled,
            seriesContinueWatchingEnabled = seriesContinueWatchingEnabled,
            moviesHeroSourceKeys = moviesHeroSourceKeys,
            seriesHeroSourceKeys = seriesHeroSourceKeys,
            scopedCatalogSortOrders = scopedCatalogSortOrders,
            navTabOrder = navTabOrder,
            homeCatalogOrder = homeCatalogOrder,
            moviesCatalogOrder = moviesCatalogOrder,
            seriesCatalogOrder = seriesCatalogOrder,
            moviesDisabledCatalogKeys = moviesDisabledCatalogKeys,
            seriesDisabledCatalogKeys = seriesDisabledCatalogKeys,
            scopedCustomTitles = scopedCustomTitles,
            homeTraktSectionKeys = homeTraktSectionKeys,
            moviesTraktSectionKeys = moviesTraktSectionKeys,
            seriesTraktSectionKeys = seriesTraktSectionKeys,
            libraryDisplayCustom = com.nuvio.app.features.library.LibraryDisplaySettingsRepository.toCustomSyncPayload(),
            tmdbApiKey = com.nuvio.app.features.tmdb.TmdbSettingsRepository.snapshot().apiKey.takeIf { it.isNotBlank() },
            pluginRepositories = com.nuvio.app.features.plugins.PluginRepository.uiState.value.let { pState ->
                pState.repositories.filter { it.manifestUrl.isNotBlank() }.map { repo ->
                    val repoScrapers = pState.scrapers.filter {
                        it.repositoryUrl.trim().equals(repo.manifestUrl.trim(), ignoreCase = true)
                    }
                    SyncPluginRepositoryPayload(
                        url = repo.manifestUrl.trim(),
                        enabledScrapers = repoScrapers.filter { it.enabled }.map { it.name }.toSet(),
                        disabledScrapers = repoScrapers.filter { !it.enabled }.map { it.name }.toSet(),
                    )
                }
            },
            items = items,
        )
    }

    fun applyFromRemote(payload: SyncHomeCatalogPayload) {
        ensureLoaded()
        showCatalogType = payload.showCatalogType
        hideUnreleasedContent = payload.hideUnreleasedContent
        hideUnreleasedCountry = TmdbRegionalReleaseChecker.normalizeCountryCode(payload.hideUnreleasedCountry)
        hideUnreleasedReleaseType = RegionalReleaseType.fromKey(payload.hideUnreleasedReleaseType)
        homeTabEnabled = payload.homeTabEnabled
        moviesTabEnabled = payload.moviesTabEnabled
        seriesTabEnabled = payload.seriesTabEnabled
        moviesHeroEnabled = payload.moviesHeroEnabled
        seriesHeroEnabled = payload.seriesHeroEnabled
        homeContinueWatchingEnabled = payload.homeContinueWatchingEnabled
        moviesContinueWatchingEnabled = payload.moviesContinueWatchingEnabled
        seriesContinueWatchingEnabled = payload.seriesContinueWatchingEnabled
        moviesHeroSourceKeys = payload.moviesHeroSourceKeys
        seriesHeroSourceKeys = payload.seriesHeroSourceKeys
        scopedCatalogSortOrders = payload.scopedCatalogSortOrders
        navTabOrder = payload.navTabOrder
        homeCatalogOrder = payload.homeCatalogOrder
        moviesCatalogOrder = payload.moviesCatalogOrder
        seriesCatalogOrder = payload.seriesCatalogOrder
        moviesDisabledCatalogKeys = payload.moviesDisabledCatalogKeys
        seriesDisabledCatalogKeys = payload.seriesDisabledCatalogKeys
        scopedCustomTitles = payload.scopedCustomTitles
        homeTraktSectionKeys = payload.homeTraktSectionKeys
        moviesTraktSectionKeys = payload.moviesTraktSectionKeys
        seriesTraktSectionKeys = payload.seriesTraktSectionKeys
        com.nuvio.app.features.library.LibraryDisplaySettingsRepository.applyCustomSyncPayload(payload.libraryDisplayCustom)
        payload.tmdbApiKey?.takeIf { it.isNotBlank() }?.let {
            com.nuvio.app.features.tmdb.TmdbSettingsRepository.setApiKey(it)
        }
        if (payload.items.isNotEmpty()) {
            val existingHeroState = preferences.mapValues { it.value.heroSourceEnabled }
            val remotePreferences = payload.items.associate { item ->
                val key = item.preferenceKey()
                key to StoredHomeCatalogPreference(
                    key = key,
                    customTitle = item.customTitle,
                    enabled = item.enabled,
                    heroSourceEnabled = existingHeroState[key] ?: true,
                    order = item.order,
                )
            }
            val remoteKeys = remotePreferences.keys
            val knownKeys = knownPreferenceKeys()
            val preservedPreferences = preferences.filterKeys { key ->
                key !in remoteKeys && (key in knownKeys || key.requiresExplicitSyncKey())
            }
            preferences = preservedPreferences + remotePreferences
            normalizePreferences()
        }
        hasLoaded = true
        publish()
        persist()
        HomeRepository.applyCurrentSettings()
    }

    private fun allOrderedKeys(): List<String> {
        val catalogKeys = definitions.map { it.key }
        val collectionKeys = collectionDefinitions.map { it.key }
        return (catalogKeys + collectionKeys)
            .sortedBy { key -> preferences[key]?.order ?: Int.MAX_VALUE }
    }

    private fun pinnedCollectionKeys(): Set<String> =
        collectionDefinitions
            .asSequence()
            .filter { it.isPinnedToTop }
            .map { it.key }
            .toSet()

    private fun catalogOwnerOf(): (String) -> String? {
        val owners = definitions.associate { it.key to it.addonKey() }
        return owners::get
    }

    private fun effectiveOrderedKeys(): List<String> {
        val orderedKeys = allOrderedKeys()
        if (!followAddonsOrder) return orderedKeys
        val pinnedKeys = pinnedCollectionKeys()
        return orderedKeys.filter { it in pinnedKeys } + followAddonsOrderKeys(
            addonKeys = definitions.map { it.key },
            collectionKeys = collectionDefinitions.map { it.key }.filterNot { it in pinnedKeys },
            referenceOrderKeys = orderedKeys.filterNot { it in pinnedKeys },
            ownerOf = catalogOwnerOf(),
        )
    }

    private fun effectiveOrderIndex(): Map<String, Int> {
        if (!followAddonsOrder) return emptyMap()
        return effectiveOrderedKeys().withIndex().associate { (index, key) -> key to index }
    }

    private fun moveCollectionInAddonsOrder(
        orderedKeys: List<String>,
        key: String,
        direction: Int,
    ): List<String>? =
        moveCollectionAcrossAddonBlock(
            order = orderedKeys,
            key = key,
            direction = direction,
            collectionKeys = collectionDefinitions.mapTo(mutableSetOf()) { it.key },
            pinnedKeys = pinnedCollectionKeys(),
            ownerOf = catalogOwnerOf(),
        )

    private fun enforcePinnedCollectionsAtTop() {
        val orderedKeys = allOrderedKeys()
        if (orderedKeys.isEmpty()) return

        val pinnedCollectionKeys = pinnedCollectionKeys()
        if (pinnedCollectionKeys.isEmpty()) return

        val pinnedKeys = orderedKeys.filter { it in pinnedCollectionKeys }
        if (pinnedKeys.isEmpty()) return

        val nonPinnedKeys = orderedKeys.filterNot { it in pinnedCollectionKeys }
        val reorderedKeys = pinnedKeys + nonPinnedKeys
        if (reorderedKeys == orderedKeys) return

        val updatedPreferences = preferences.toMutableMap()
        reorderedKeys.forEachIndexed { index, itemKey ->
            val current = updatedPreferences[itemKey] ?: return@forEachIndexed
            updatedPreferences[itemKey] = current.copy(order = index)
        }
        preferences = updatedPreferences
    }

    private fun defaultPreferenceForMissingKey(key: String): StoredHomeCatalogPreference? {
        val isCollection = collectionDefinitions.any { it.key == key }
        val isCatalog = definitions.any { it.key == key }
        if (!isCollection && !isCatalog) return null

        return StoredHomeCatalogPreference(
            key = key,
            enabled = true,
            heroSourceEnabled = isCatalog &&
                selectedHeroSourceCount(excludingKey = key) < HERO_SOURCE_SELECTION_LIMIT,
            order = _uiState.value.items.firstOrNull { it.key == key }?.order
                ?: ((preferences.values.maxOfOrNull { it.order } ?: -1) + 1),
        )
    }

    private fun knownPreferenceKeys(): Set<String> =
        definitions.mapTo(mutableSetOf()) { it.key }.also { keys ->
            keys.addAll(collectionDefinitions.map { it.key })
        }

    private fun HomeCatalogDefinition.addonKey(): String = serverConnectionId ?: manifestUrl

    private fun HomeCatalogDefinition.addonIdForSync(): String {
        val suffix = ":$type:$catalogId"
        return key.removeSuffix(suffix)
    }

    private fun SyncCatalogItem.preferenceKey(): String =
        key.ifBlank {
            if (isCollection) {
                "collection_$collectionId"
            } else {
                "$addonId:$type:$catalogId"
            }
        }

    private fun String.requiresExplicitSyncKey(): Boolean =
        !startsWith("collection_") && count { it == ':' } > 2
}

internal data class CollectionCatalogDefinition(
    val key: String,
    val collectionId: String,
    val title: String,
    val subtitle: String,
    val isPinnedToTop: Boolean,
)

internal fun visibleCollectionsWithUniqueIds(collections: List<Collection>): List<Collection> =
    collections
        .filter { collection -> collection.folders.isNotEmpty() }
        .distinctBy(Collection::id)

internal fun buildCollectionDefinitions(collections: List<Collection>): List<CollectionCatalogDefinition> =
    visibleCollectionsWithUniqueIds(collections).map { collection ->
        CollectionCatalogDefinition(
            key = "collection_${collection.id}",
            collectionId = collection.id,
            title = collection.title,
            subtitle = runBlocking { getString(Res.string.collections_folder_count, collection.folders.size) },
            isPinnedToTop = collection.pinToTop,
        )
    }

private data class CatalogSyncInput(
    val addons: List<ManagedAddon>,
    val collections: List<Collection>,
    val locale: String,
    val serverRevision: Int,
)

package com.nuvio.app.features.home

import co.touchlab.kermit.Logger
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.sync.HOME_CATALOG_SHARED_SYNC_PLATFORM
import com.nuvio.app.core.sync.putSyncOriginClientId
import com.nuvio.app.features.profiles.ProfileRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

@Serializable
data class SyncCatalogItem(
    @SerialName("addon_id") val addonId: String,
    val type: String,
    @SerialName("catalog_id") val catalogId: String,
    val enabled: Boolean = true,
    val order: Int = 0,
    @SerialName("custom_title") val customTitle: String = "",
    @SerialName("is_collection") val isCollection: Boolean = false,
    @SerialName("collection_id") val collectionId: String = "",
    val key: String = "",
)

@Serializable
data class SyncLibraryDisplayCustomPayload(
    @SerialName("sort_option") val sortOption: String? = null,
    @SerialName("hidden_trakt_list_keys") val hiddenTraktListKeys: Set<String> = emptySet(),
    @SerialName("imported_trakt_list_specs") val importedTraktListSpecs: Set<String> = emptySet(),
    @SerialName("trakt_list_order") val traktListOrder: List<String> = emptyList(),
    @SerialName("trakt_list_custom_names") val traktListCustomNames: Map<String, String> = emptyMap(),
    @SerialName("group_movies_by_collection") val groupMoviesByCollection: Boolean = false,
    @SerialName("list_sort_orders") val listSortOrders: Map<String, String> = emptyMap(),
)

@Serializable
data class SyncPluginRepositoryPayload(
    val url: String,
    @SerialName("enabled_scrapers") val enabledScrapers: Set<String> = emptySet(),
    @SerialName("disabled_scrapers") val disabledScrapers: Set<String> = emptySet(),
)

@Serializable
data class SyncHomeCatalogPayload(
    @SerialName("show_catalog_type") val showCatalogType: Boolean = true,
    @SerialName("hide_unreleased_content") val hideUnreleasedContent: Boolean = false,
    @SerialName("hide_unreleased_country") val hideUnreleasedCountry: String = "",
    @SerialName("hide_unreleased_release_type") val hideUnreleasedReleaseType: String = "ALL",
    @SerialName("home_tab_enabled") val homeTabEnabled: Boolean = true,
    @SerialName("movies_tab_enabled") val moviesTabEnabled: Boolean = false,
    @SerialName("series_tab_enabled") val seriesTabEnabled: Boolean = false,
    @SerialName("movies_hero_enabled") val moviesHeroEnabled: Boolean = true,
    @SerialName("series_hero_enabled") val seriesHeroEnabled: Boolean = true,
    @SerialName("home_continue_watching_enabled") val homeContinueWatchingEnabled: Boolean = true,
    @SerialName("movies_continue_watching_enabled") val moviesContinueWatchingEnabled: Boolean = true,
    @SerialName("series_continue_watching_enabled") val seriesContinueWatchingEnabled: Boolean = true,
    @SerialName("movies_hero_source_keys") val moviesHeroSourceKeys: Set<String> = emptySet(),
    @SerialName("series_hero_source_keys") val seriesHeroSourceKeys: Set<String> = emptySet(),
    @SerialName("scoped_catalog_sort_orders") val scopedCatalogSortOrders: Map<String, String> = emptyMap(),
    @SerialName("nav_tab_order") val navTabOrder: List<String> = emptyList(),
    @SerialName("home_catalog_order") val homeCatalogOrder: List<String> = emptyList(),
    @SerialName("movies_catalog_order") val moviesCatalogOrder: List<String> = emptyList(),
    @SerialName("series_catalog_order") val seriesCatalogOrder: List<String> = emptyList(),
    @SerialName("movies_disabled_catalog_keys") val moviesDisabledCatalogKeys: Set<String> = emptySet(),
    @SerialName("series_disabled_catalog_keys") val seriesDisabledCatalogKeys: Set<String> = emptySet(),
    @SerialName("scoped_custom_titles") val scopedCustomTitles: Map<String, String> = emptyMap(),
    @SerialName("home_trakt_section_keys") val homeTraktSectionKeys: Set<String> = emptySet(),
    @SerialName("movies_trakt_section_keys") val moviesTraktSectionKeys: Set<String> = emptySet(),
    @SerialName("series_trakt_section_keys") val seriesTraktSectionKeys: Set<String> = emptySet(),
    @SerialName("library_display_custom") val libraryDisplayCustom: SyncLibraryDisplayCustomPayload? = null,
    @SerialName("tmdb_api_key") val tmdbApiKey: String? = null,
    @SerialName("plugin_repositories") val pluginRepositories: List<SyncPluginRepositoryPayload> = emptyList(),
    val items: List<SyncCatalogItem> = emptyList(),
)

@Serializable
private data class SupabaseHomeCatalogSettingsBlob(
    @SerialName("profile_id") val profileId: Int = 1,
    @SerialName("settings_json") val settingsJson: JsonObject = buildJsonObject { },
)

private data class PullToken(
    val userId: String,
    val profileId: Int,
)

private data class CachedSharedSettings(
    val token: PullToken,
    val settingsJson: JsonObject,
)

internal fun mergeHomeCatalogSettingsJson(
    remoteJson: JsonObject?,
    localJson: JsonObject,
): JsonObject = buildJsonObject {
    remoteJson?.forEach { (key, value) -> put(key, value) }
    localJson.forEach { (key, value) -> put(key, value) }
}

object HomeCatalogSettingsSyncService {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val log = Logger.withTag("HomeCatalogSettingsSyncService")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private const val HIDE_UNRELEASED_CONTENT_KEY = "hide_unreleased_content"
    private const val SHOW_CATALOG_TYPE_KEY = "show_catalog_type"

    @Volatile
    var isSyncingFromRemote: Boolean = false

    private var pushJob: Job? = null

    @Volatile
    private var completedInitialPull: PullToken? = null

    @Volatile
    private var cachedSharedSettings: CachedSharedSettings? = null

    suspend fun pullFromServer(profileId: Int) {
        runCatching {
            val pullToken = currentPullToken(profileId) ?: return
            val localPayload = HomeCatalogSettingsRepository.exportToSyncPayload()
            val remoteBlob = fetchRemoteBlob(profileId)
            cachedSharedSettings = CachedSharedSettings(
                token = pullToken,
                settingsJson = remoteBlob?.settingsJson ?: buildJsonObject { },
            )
            val remotePayload = remoteBlob?.let { blob ->
                decodePayloadPreservingLocalDefaults(blob.settingsJson, localPayload)
            }

            if (remoteBlob == null) {
                log.i { "pullFromServer — no remote home catalog settings found; preserving local" }
                markInitialPullComplete(pullToken)
                return
            }

            if (remotePayload == null) {
                log.w { "pullFromServer — failed to parse remote home catalog settings" }
                markInitialPullComplete(pullToken)
                return
            }

            if (remotePayload.items.isEmpty()) {
                log.i { "pullFromServer — remote has empty items, preserving local catalog order" }
                applyRemotePayload(remotePayload)
                markInitialPullComplete(pullToken)
                return
            }

            applyRemotePayload(remotePayload)
            log.i { "pullFromServer — applied ${remotePayload.items.size} items from remote" }
            markInitialPullComplete(pullToken)
        }.onFailure { e ->
            isSyncingFromRemote = false
            log.e(e) { "pullFromServer — FAILED" }
        }
    }

    fun triggerPush() {
        val requestedToken = currentPullToken()
        if (requestedToken == null || !hasCompletedInitialPull(requestedToken)) {
            log.d { "triggerPush — skipped before initial home catalog pull completed" }
            return
        }
        pushJob?.cancel()
        pushJob = scope.launch {
            delay(500)
            if (isSyncingFromRemote) return@launch
            if (currentPullToken() != requestedToken) return@launch
            pushToRemote(requestedToken)
        }
    }

    private suspend fun pushToRemote(token: PullToken) {
        runCatching {
            val payload = HomeCatalogSettingsRepository.exportToSyncPayload()
            val jsonElement = mergedSharedPayloadJson(token, payload)

            val params = buildJsonObject {
                put("p_profile_id", token.profileId)
                put("p_platform", HOME_CATALOG_SHARED_SYNC_PLATFORM)
                put("p_settings_json", jsonElement)
                putSyncOriginClientId()
            }
            SupabaseProvider.client.postgrest.rpc("sync_push_home_catalog_settings", params)
            cachedSharedSettings = CachedSharedSettings(token = token, settingsJson = jsonElement)
            log.d { "pushToRemote — success" }
        }.onFailure { e ->
            log.e(e) { "pushToRemote — FAILED" }
        }
    }

    private fun currentPullToken(profileId: Int = ProfileRepository.activeProfileId): PullToken? {
        val authState = AuthRepository.state.value
        if (authState !is AuthState.Authenticated || authState.isAnonymous) return null
        return PullToken(
            userId = authState.userId,
            profileId = profileId,
        )
    }

    private fun hasCompletedInitialPull(token: PullToken): Boolean =
        completedInitialPull == token

    private fun markInitialPullComplete(token: PullToken) {
        completedInitialPull = token
    }

    private fun applyRemotePayload(
        payload: SyncHomeCatalogPayload,
    ) {
        isSyncingFromRemote = true
        try {
            HomeCatalogSettingsRepository.applyFromRemote(payload)
        } finally {
            isSyncingFromRemote = false
        }
        if (payload.pluginRepositories.isNotEmpty()) {
            scope.launch {
                applyPluginRepositoriesFromRemote(payload.pluginRepositories)
            }
        }
    }

    private suspend fun applyPluginRepositoriesFromRemote(remoteRepos: List<SyncPluginRepositoryPayload>) {
        runCatching {
            val state = com.nuvio.app.features.plugins.PluginRepository.uiState.value
            val localByUrl = state.repositories.associateBy { it.manifestUrl.trim().lowercase() }
            for (remote in remoteRepos) {
                val cleanUrl = remote.url.trim()
                if (cleanUrl.isBlank()) continue
                if (cleanUrl.lowercase() !in localByUrl) {
                    com.nuvio.app.features.plugins.PluginRepository.addRepository(cleanUrl)
                }
                val scrapers = com.nuvio.app.features.plugins.PluginRepository.uiState.value.scrapers
                    .filter { it.repositoryUrl.trim().equals(cleanUrl, ignoreCase = true) }
                for (scraper in scrapers) {
                    val shouldEnable = when {
                        scraper.name in remote.enabledScrapers -> true
                        scraper.name in remote.disabledScrapers -> false
                        else -> null
                    }
                    if (shouldEnable != null && scraper.enabled != shouldEnable) {
                        com.nuvio.app.features.plugins.PluginRepository.toggleScraper(scraper.id, shouldEnable)
                    }
                }
            }
        }.onFailure { e ->
            log.w(e) { "applyPluginRepositoriesFromRemote — failed" }
        }
    }

    private suspend fun fetchRemoteBlob(
        profileId: Int,
    ): SupabaseHomeCatalogSettingsBlob? {
        val params = buildJsonObject {
            put("p_profile_id", profileId)
            put("p_platform", HOME_CATALOG_SHARED_SYNC_PLATFORM)
        }
        val result = SupabaseProvider.client.postgrest.rpc("sync_pull_home_catalog_settings", params)
        return result.decodeList<SupabaseHomeCatalogSettingsBlob>().firstOrNull()
    }

    private fun decodePayloadPreservingLocalDefaults(
        settingsJson: JsonObject,
        localPayload: SyncHomeCatalogPayload,
    ): SyncHomeCatalogPayload? = runCatching {
        val decoded = json.decodeFromJsonElement(SyncHomeCatalogPayload.serializer(), settingsJson)
        decoded.copy(
            showCatalogType = if (settingsJson.containsKey(SHOW_CATALOG_TYPE_KEY)) {
                decoded.showCatalogType
            } else {
                localPayload.showCatalogType
            },
            hideUnreleasedContent = if (settingsJson.containsKey(HIDE_UNRELEASED_CONTENT_KEY)) {
                decoded.hideUnreleasedContent
            } else {
                localPayload.hideUnreleasedContent
            },
            hideUnreleasedCountry = if (settingsJson.containsKey("hide_unreleased_country")) {
                decoded.hideUnreleasedCountry
            } else {
                localPayload.hideUnreleasedCountry
            },
            hideUnreleasedReleaseType = if (settingsJson.containsKey("hide_unreleased_release_type")) {
                decoded.hideUnreleasedReleaseType
            } else {
                localPayload.hideUnreleasedReleaseType
            },
        )
    }.getOrNull()

    private fun mergedSharedPayloadJson(
        token: PullToken,
        payload: SyncHomeCatalogPayload,
    ): JsonObject {
        val localJson = json.encodeToJsonElement(SyncHomeCatalogPayload.serializer(), payload).jsonObject
        val remoteJson = cachedSharedSettings
            ?.takeIf { cached -> cached.token == token }
            ?.settingsJson
        return mergeHomeCatalogSettingsJson(remoteJson = remoteJson, localJson = localJson)
    }
}

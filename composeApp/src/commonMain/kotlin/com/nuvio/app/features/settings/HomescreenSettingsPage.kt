package com.nuvio.app.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LocalNuvioReorderSession
import com.nuvio.app.core.ui.NuvioReorderableItem
import com.nuvio.app.core.ui.NuvioActionLabel
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.home.HomeCatalogSettingsItem
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.HomeTabScope
import com.nuvio.app.features.home.RegionalReleaseType
import com.nuvio.app.features.home.components.HomeEmptyStateCard
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_retry
import nuvio.composeapp.generated.resources.action_reset
import nuvio.composeapp.generated.resources.compose_nav_movies
import nuvio.composeapp.generated.resources.compose_nav_series
import nuvio.composeapp.generated.resources.layout_hide_unreleased
import nuvio.composeapp.generated.resources.layout_hide_unreleased_country
import nuvio.composeapp.generated.resources.layout_hide_unreleased_country_dialog_hint
import nuvio.composeapp.generated.resources.layout_hide_unreleased_country_global
import nuvio.composeapp.generated.resources.layout_hide_unreleased_country_sub
import nuvio.composeapp.generated.resources.layout_hide_unreleased_requires_tmdb
import nuvio.composeapp.generated.resources.layout_hide_unreleased_release_type
import nuvio.composeapp.generated.resources.layout_hide_unreleased_release_type_all
import nuvio.composeapp.generated.resources.layout_hide_unreleased_release_type_digital
import nuvio.composeapp.generated.resources.layout_hide_unreleased_release_type_sub
import nuvio.composeapp.generated.resources.layout_hide_unreleased_sub
import nuvio.composeapp.generated.resources.layout_section_scope
import nuvio.composeapp.generated.resources.layout_show_movies_tab
import nuvio.composeapp.generated.resources.layout_show_movies_tab_sub
import nuvio.composeapp.generated.resources.layout_show_series_tab
import nuvio.composeapp.generated.resources.layout_show_series_tab_sub
import nuvio.composeapp.generated.resources.layout_trakt_sections
import nuvio.composeapp.generated.resources.layout_catalog_type
import nuvio.composeapp.generated.resources.layout_catalog_type_sub
import nuvio.composeapp.generated.resources.settings_homescreen_empty_message
import nuvio.composeapp.generated.resources.settings_homescreen_empty_title
import nuvio.composeapp.generated.resources.settings_homescreen_addon_catalog_count
import nuvio.composeapp.generated.resources.settings_homescreen_follow_addons_order
import nuvio.composeapp.generated.resources.settings_homescreen_follow_addons_order_description
import nuvio.composeapp.generated.resources.settings_homescreen_keep_home_focused
import nuvio.composeapp.generated.resources.settings_homescreen_limit_reached
import nuvio.composeapp.generated.resources.settings_homescreen_load_failed_title
import nuvio.composeapp.generated.resources.settings_homescreen_no_sources_selected
import nuvio.composeapp.generated.resources.settings_homescreen_pin_to_move_toast
import nuvio.composeapp.generated.resources.settings_homescreen_section_catalogs
import nuvio.composeapp.generated.resources.settings_homescreen_section_catalogs_collections
import nuvio.composeapp.generated.resources.settings_homescreen_section_collections
import nuvio.composeapp.generated.resources.settings_homescreen_section_hero
import nuvio.composeapp.generated.resources.settings_homescreen_section_hero_sources
import nuvio.composeapp.generated.resources.settings_homescreen_selected_count
import nuvio.composeapp.generated.resources.settings_homescreen_show_hero
import nuvio.composeapp.generated.resources.settings_homescreen_show_hero_description
import nuvio.composeapp.generated.resources.settings_homescreen_summary
import nuvio.composeapp.generated.resources.settings_homescreen_summary_hint
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableCollectionItemScope

internal fun LazyListScope.homescreenSettingsContent(
    isTablet: Boolean,
    heroEnabled: Boolean,
    showCatalogType: Boolean,
    hideUnreleasedContent: Boolean,
    followAddonsOrder: Boolean,
    items: List<HomeCatalogSettingsItem>,
    isCatalogLoading: Boolean,
    catalogErrorMessage: String?,
) {
    val selectedHeroSourceCount = items.count { it.heroSourceEnabled }
    val enabledCatalogCount = items.count { it.enabled }
    item {
        HomescreenSummaryCard(
            isTablet = isTablet,
            enabledCatalogCount = enabledCatalogCount,
            totalCatalogCount = items.size,
            selectedHeroSourceCount = selectedHeroSourceCount,
        )
    }
    item {
        SettingsSection(
            title = stringResource(Res.string.settings_homescreen_section_hero),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
                SettingsSwitchRow(
                    title = "Mostra scheda Home",
                    description = "Mostra o nascondi la sezione Home nel menu di navigazione",
                    checked = repoState.homeTabEnabled,
                    isTablet = isTablet,
                    onCheckedChange = HomeCatalogSettingsRepository::setHomeTabEnabled,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Mostra Continua a guardare",
                    description = "Mostra la riga Continua a guardare nella sezione Home",
                    checked = repoState.homeContinueWatchingEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { HomeCatalogSettingsRepository.setScopedContinueWatchingEnabled(HomeTabScope.HOME, it) },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_homescreen_show_hero),
                    description = stringResource(Res.string.settings_homescreen_show_hero_description),
                    checked = heroEnabled,
                    isTablet = isTablet,
                    onCheckedChange = HomeCatalogSettingsRepository::setHeroEnabled,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.layout_catalog_type),
                    description = stringResource(Res.string.layout_catalog_type_sub),
                    checked = showCatalogType,
                    isTablet = isTablet,
                    onCheckedChange = HomeCatalogSettingsRepository::setShowCatalogType,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.layout_hide_unreleased),
                    description = stringResource(Res.string.layout_hide_unreleased_sub),
                    checked = hideUnreleasedContent,
                    isTablet = isTablet,
                    onCheckedChange = HomeCatalogSettingsRepository::setHideUnreleasedContent,
                )
                if (hideUnreleasedContent) {
                    val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
                    val tmdbState by com.nuvio.app.features.tmdb.TmdbSettingsRepository.uiState.collectAsState()
                    val hasTmdbApiKey = remember(tmdbState) {
                        com.nuvio.app.features.tmdb.TmdbSettingsRepository.effectiveApiKey().isNotBlank()
                    }
                    var showCountryDialog by remember { mutableStateOf(false) }
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.layout_hide_unreleased_country),
                        description = if (hasTmdbApiKey) {
                            stringResource(Res.string.layout_hide_unreleased_country_sub)
                        } else {
                            stringResource(Res.string.layout_hide_unreleased_requires_tmdb)
                        },
                        isTablet = isTablet,
                        trailingContent = {
                            Text(
                                text = if (!hasTmdbApiKey) {
                                    "TMDB API Key mancante"
                                } else {
                                    repoState.hideUnreleasedCountry.ifBlank {
                                        stringResource(Res.string.layout_hide_unreleased_country_global)
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (hasTmdbApiKey) {
                                    MaterialTheme.nuvio.colors.textSecondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                        },
                        onClick = { if (hasTmdbApiKey) showCountryDialog = true },
                    )
                    if (showCountryDialog) {
                        var draft by remember(repoState.hideUnreleasedCountry) {
                            mutableStateOf(repoState.hideUnreleasedCountry)
                        }
                        AlertDialog(
                            onDismissRequest = { showCountryDialog = false },
                            title = { Text(stringResource(Res.string.layout_hide_unreleased_country)) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = stringResource(Res.string.layout_hide_unreleased_country_dialog_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    OutlinedTextField(
                                        value = draft,
                                        onValueChange = { input ->
                                            draft = input.uppercase().filter { it in 'A'..'Z' }.take(2)
                                        },
                                        singleLine = true,
                                        placeholder = { Text("IT") },
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("" to stringResource(Res.string.layout_hide_unreleased_country_global), "IT" to "IT", "US" to "US", "GB" to "GB").forEach { (code, label) ->
                                            TextButton(onClick = {
                                                HomeCatalogSettingsRepository.setHideUnreleasedCountry(code)
                                                showCountryDialog = false
                                            }) {
                                                Text(label)
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    HomeCatalogSettingsRepository.setHideUnreleasedCountry(draft)
                                    showCountryDialog = false
                                }) {
                                    Text("OK")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showCountryDialog = false }) {
                                    Text("Cancel")
                                }
                            },
                        )
                    }
                    if (hasTmdbApiKey && repoState.hideUnreleasedCountry.isNotBlank()) {
                        val nextType = if (repoState.hideUnreleasedReleaseType == RegionalReleaseType.ALL) {
                            RegionalReleaseType.DIGITAL_OR_PHYSICAL
                        } else {
                            RegionalReleaseType.ALL
                        }
                        val currentLabel = if (repoState.hideUnreleasedReleaseType == RegionalReleaseType.ALL) {
                            stringResource(Res.string.layout_hide_unreleased_release_type_all)
                        } else {
                            stringResource(Res.string.layout_hide_unreleased_release_type_digital)
                        }
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsNavigationRow(
                            title = stringResource(Res.string.layout_hide_unreleased_release_type),
                            description = stringResource(Res.string.layout_hide_unreleased_release_type_sub),
                            isTablet = isTablet,
                            trailingContent = {
                                Text(
                                    text = currentLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.nuvio.colors.textSecondary,
                                )
                            },
                            onClick = { HomeCatalogSettingsRepository.setHideUnreleasedReleaseType(nextType) },
                        )
                    }
                }
            }
        }
    }
    item {
        val catalogOnlyItems = items.filter { !it.isCollection }
        if (heroEnabled && catalogOnlyItems.isNotEmpty()) {
            var heroSourcesExpanded by remember { mutableStateOf(false) }
            SettingsSection(
                title = stringResource(Res.string.settings_homescreen_section_hero_sources),
                isTablet = isTablet,
            ) {
                HeroSourcesDropdown(
                    isTablet = isTablet,
                    items = catalogOnlyItems,
                    selectedHeroSourceCount = selectedHeroSourceCount,
                    expanded = heroSourcesExpanded,
                    onExpandedChange = { heroSourcesExpanded = it },
                )
            }
        }
    }
    if (isCatalogLoading && items.isEmpty()) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                NuvioLoadingIndicator(
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    } else if (catalogErrorMessage != null && items.isEmpty()) {
        item {
            HomeEmptyStateCard(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(Res.string.settings_homescreen_load_failed_title),
                message = catalogErrorMessage,
                actionLabel = stringResource(Res.string.action_retry),
                onActionClick = AddonRepository::refreshAll,
            )
        }
    } else if (items.isEmpty()) {
        item {
            HomeEmptyStateCard(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(Res.string.settings_homescreen_empty_title),
                message = stringResource(Res.string.settings_homescreen_empty_message),
            )
        }
    } else {
        item(key = HOMESCREEN_CATALOGS_HEADER_KEY) {
            val catalogCount = items.count { !it.isCollection }
            val collectionCount = items.count { it.isCollection }
            val sectionTitle = when {
                collectionCount > 0 && catalogCount > 0 -> stringResource(Res.string.settings_homescreen_section_catalogs_collections)
                collectionCount > 0 -> stringResource(Res.string.settings_homescreen_section_collections)
                else -> stringResource(Res.string.settings_homescreen_section_catalogs)
            }
            SettingsSection(
                title = sectionTitle,
                isTablet = isTablet,
                actions = {
                    NuvioActionLabel(
                        text = stringResource(Res.string.action_reset),
                        onClick = HomeCatalogSettingsRepository::resetToDefaults,
                    )
                },
            ) {
                SettingsGroup(isTablet = isTablet) {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_homescreen_follow_addons_order),
                        description = stringResource(Res.string.settings_homescreen_follow_addons_order_description),
                        checked = followAddonsOrder,
                        isTablet = isTablet,
                        onCheckedChange = HomeCatalogSettingsRepository::setFollowAddonsOrder,
                    )
                }
            }
        }
        item(key = "homescreen_unified_catalogs_and_trakt") {
            val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
            val traktState by com.nuvio.app.features.trakt.TraktLibraryRepository.uiState.collectAsState()
            val libraryDisplay by com.nuvio.app.features.library.LibraryDisplaySettingsRepository.uiState.collectAsState()
            LaunchedEffect(Unit) {
                com.nuvio.app.features.trakt.TraktLibraryRepository.ensureLoaded()
                com.nuvio.app.features.trakt.TraktLibraryRepository.ensureFresh()
            }
            val unifiedRows = remember(items, traktState.listTabs, repoState, libraryDisplay) {
                val baseRows = items.map { item ->
                    val alias = repoState.scopedCustomTitles[item.key]?.takeIf { it.isNotBlank() }
                        ?: item.customTitle
                    UnifiedLayoutRowItem(
                        key = item.key,
                        defaultTitle = item.defaultTitle,
                        customTitle = alias,
                        subtitle = item.addonName,
                        enabled = item.enabled,
                        isTrakt = false,
                        canReorder = item.canReorder && !item.isPinnedToTop,
                        sortOrder = repoState.scopedCatalogSortOrders["${HomeTabScope.HOME.name}:${item.key}"].orEmpty(),
                    )
                }
                val traktRows = traktState.listTabs.map { tab ->
                    val alias = repoState.scopedCustomTitles[tab.key]?.takeIf { it.isNotBlank() }
                        ?: libraryDisplay.traktListCustomNames[tab.key].orEmpty()
                    UnifiedLayoutRowItem(
                        key = tab.key,
                        defaultTitle = tab.title,
                        customTitle = alias,
                        subtitle = "Trakt",
                        enabled = tab.key in repoState.homeTraktSectionKeys,
                        isTrakt = true,
                        canReorder = true,
                        sortOrder = repoState.scopedCatalogSortOrders["${HomeTabScope.HOME.name}:${tab.key}"].orEmpty(),
                    )
                }
                val all = baseRows + traktRows
                val orderIndex = repoState.homeCatalogOrder.withIndex().associate { it.value to it.index }
                if (orderIndex.isEmpty()) all else all.sortedBy { orderIndex[it.key] ?: Int.MAX_VALUE }
            }
            val orderedKeys = remember(unifiedRows) { unifiedRows.map { it.key } }
            UnifiedLayoutCatalogGroup(
                rows = unifiedRows,
                isTablet = isTablet,
                onMove = { key, delta ->
                    HomeCatalogSettingsRepository.moveScopedCatalogKey(HomeTabScope.HOME, key, orderedKeys, delta)
                },
                onRename = { row, newAlias ->
                    if (row.isTrakt) {
                        HomeCatalogSettingsRepository.setScopedCustomTitle(row.key, newAlias)
                    } else {
                        HomeCatalogSettingsRepository.setCustomTitle(row.key, newAlias)
                        HomeCatalogSettingsRepository.setScopedCustomTitle(row.key, newAlias)
                    }
                },
                onToggle = { row, checked ->
                    if (row.isTrakt) {
                        HomeCatalogSettingsRepository.toggleScopedTraktSectionKey(HomeTabScope.HOME, row.key)
                    } else {
                        HomeCatalogSettingsRepository.setEnabled(row.key, checked)
                    }
                },
                onSortChange = { row, sortKey ->
                    HomeCatalogSettingsRepository.setScopedCatalogSortOrder(HomeTabScope.HOME, row.key, sortKey)
                },
            )
        }
    }
}

internal fun LazyListScope.scopedHomescreenSettingsContent(
    scope: HomeTabScope,
    isTablet: Boolean,
    items: List<HomeCatalogSettingsItem>,
) {
    item {
        val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
        val traktState by com.nuvio.app.features.trakt.TraktLibraryRepository.uiState.collectAsState()
        LaunchedEffect(Unit) {
            com.nuvio.app.features.trakt.TraktLibraryRepository.ensureLoaded()
            com.nuvio.app.features.trakt.TraktLibraryRepository.ensureFresh()
        }
        val isMovies = scope == HomeTabScope.MOVIES
        val tabEnabled = if (isMovies) repoState.moviesTabEnabled else repoState.seriesTabEnabled
        val heroEnabled = if (isMovies) repoState.moviesHeroEnabled else repoState.seriesHeroEnabled
        val scopedCatalogs = items.filter {
            !it.isCollection && if (isMovies) {
                it.key.contains(":movie:", ignoreCase = true)
            } else {
                it.key.contains(":series:", ignoreCase = true) || it.key.contains(":tv:", ignoreCase = true)
            }
        }
        val traktItems = traktState.listTabs.filter { tab ->
            if (isMovies) tab.key != com.nuvio.app.features.trakt.TRAKT_HISTORY_SERIES_KEY
            else tab.key != com.nuvio.app.features.trakt.TRAKT_HISTORY_MOVIES_KEY
        }
        val disabledKeys = if (isMovies) repoState.moviesDisabledCatalogKeys else repoState.seriesDisabledCatalogKeys
        val activeTraktKeys = if (isMovies) repoState.moviesTraktSectionKeys else repoState.seriesTraktSectionKeys
        val enabledCatalogCount = scopedCatalogs.count { it.key !in disabledKeys } +
            traktItems.count { it.key in activeTraktKeys }

        HomescreenSummaryCard(
            isTablet = isTablet,
            enabledCatalogCount = enabledCatalogCount,
            totalCatalogCount = scopedCatalogs.size + traktItems.size,
            selectedHeroSourceCount = 0,
        )
        SettingsSection(
            title = stringResource(Res.string.settings_homescreen_section_hero),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = stringResource(if (isMovies) Res.string.layout_show_movies_tab else Res.string.layout_show_series_tab),
                    description = stringResource(if (isMovies) Res.string.layout_show_movies_tab_sub else Res.string.layout_show_series_tab_sub),
                    checked = tabEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled ->
                        if (isMovies) HomeCatalogSettingsRepository.setMoviesTabEnabled(enabled)
                        else HomeCatalogSettingsRepository.setSeriesTabEnabled(enabled)
                    },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Mostra Continua a guardare",
                    description = if (isMovies) {
                        "Mostra i film in corso nella sezione Film"
                    } else {
                        "Mostra le serie in corso nella sezione Serie TV"
                    },
                    checked = if (isMovies) repoState.moviesContinueWatchingEnabled else repoState.seriesContinueWatchingEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled -> HomeCatalogSettingsRepository.setScopedContinueWatchingEnabled(scope, enabled) },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_homescreen_show_hero),
                    description = stringResource(Res.string.settings_homescreen_show_hero_description),
                    checked = heroEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled -> HomeCatalogSettingsRepository.setScopedHeroEnabled(scope, enabled) },
                )
            }
        }
        val selectedHeroKeys = if (isMovies) repoState.moviesHeroSourceKeys else repoState.seriesHeroSourceKeys
        val libraryDisplay by com.nuvio.app.features.library.LibraryDisplaySettingsRepository.uiState.collectAsState()
        val heroCandidates = remember(scopedCatalogs, traktItems, repoState, libraryDisplay) {
            scopedCatalogs.map { c ->
                val title = repoState.scopedCustomTitles[c.key]?.takeIf { it.isNotBlank() } ?: c.displayTitle
                Triple(c.key, title, c.addonName)
            } + traktItems.map { t ->
                val title = repoState.scopedCustomTitles[t.key]?.takeIf { it.isNotBlank() }
                    ?: libraryDisplay.traktListCustomNames[t.key]?.takeIf { it.isNotBlank() }
                    ?: t.title
                Triple(t.key, title, "Trakt")
            }
        }
        if (heroEnabled && heroCandidates.isNotEmpty()) {
            var expanded by remember(scope) { mutableStateOf(false) }
            SettingsSection(
                title = stringResource(Res.string.settings_homescreen_section_hero_sources),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .clickable { expanded = !expanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    Res.string.settings_homescreen_selected_count,
                                    selectedHeroKeys.size,
                                    HomeCatalogSettingsRepository.HERO_SOURCE_SELECTION_LIMIT,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = heroCandidates.filter { it.first in selectedHeroKeys }
                                    .joinToString(separator = ", ") { it.second }
                                    .ifBlank { "Automatico (dai cataloghi visibili)" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Column {
                            SettingsGroupDivider(isTablet = isTablet)
                            heroCandidates.forEachIndexed { idx, (key, title, subtitle) ->
                                if (idx > 0) SettingsGroupDivider(isTablet = isTablet)
                                val checked = key in selectedHeroKeys
                                SettingsSwitchRow(
                                    title = title,
                                    description = subtitle.ifBlank { null },
                                    checked = checked,
                                    enabled = checked || selectedHeroKeys.size < HomeCatalogSettingsRepository.HERO_SOURCE_SELECTION_LIMIT,
                                    isTablet = isTablet,
                                    onCheckedChange = { enabled ->
                                        HomeCatalogSettingsRepository.setScopedHeroSourceEnabled(scope, key, enabled)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    item {
        val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
        val traktState by com.nuvio.app.features.trakt.TraktLibraryRepository.uiState.collectAsState()
        val libraryDisplay by com.nuvio.app.features.library.LibraryDisplaySettingsRepository.uiState.collectAsState()
        val isMovies = scope == HomeTabScope.MOVIES
        val disabledKeys = if (isMovies) repoState.moviesDisabledCatalogKeys else repoState.seriesDisabledCatalogKeys
        val activeTraktKeys = if (isMovies) repoState.moviesTraktSectionKeys else repoState.seriesTraktSectionKeys
        val orderKeys = if (isMovies) repoState.moviesCatalogOrder else repoState.seriesCatalogOrder

        val unifiedRows = remember(items, traktState.listTabs, repoState, libraryDisplay, isMovies) {
            val catalogRows = items.filter {
                !it.isCollection && if (isMovies) {
                    it.key.contains(":movie:", ignoreCase = true)
                } else {
                    it.key.contains(":series:", ignoreCase = true) || it.key.contains(":tv:", ignoreCase = true)
                }
            }.map { catalog ->
                val alias = repoState.scopedCustomTitles[catalog.key]?.takeIf { it.isNotBlank() }
                    ?: catalog.customTitle
                UnifiedLayoutRowItem(
                    key = catalog.key,
                    defaultTitle = catalog.defaultTitle,
                    customTitle = alias,
                    subtitle = catalog.addonName,
                    enabled = catalog.key !in disabledKeys,
                    isTrakt = false,
                    canReorder = true,
                    sortOrder = repoState.scopedCatalogSortOrders["${scope.name}:${catalog.key}"].orEmpty(),
                )
            }
            val traktRows = traktState.listTabs.filter { tab ->
                if (isMovies) tab.key != com.nuvio.app.features.trakt.TRAKT_HISTORY_SERIES_KEY
                else tab.key != com.nuvio.app.features.trakt.TRAKT_HISTORY_MOVIES_KEY
            }.map { tab ->
                val alias = repoState.scopedCustomTitles[tab.key]?.takeIf { it.isNotBlank() }
                    ?: libraryDisplay.traktListCustomNames[tab.key].orEmpty()
                UnifiedLayoutRowItem(
                    key = tab.key,
                    defaultTitle = tab.title,
                    customTitle = alias,
                    subtitle = "Trakt",
                    enabled = tab.key in activeTraktKeys,
                    isTrakt = true,
                    canReorder = true,
                    sortOrder = repoState.scopedCatalogSortOrders["${scope.name}:${tab.key}"].orEmpty(),
                )
            }
            val all = catalogRows + traktRows
            val orderIndex = orderKeys.withIndex().associate { it.value to it.index }
            if (orderIndex.isEmpty()) all else all.sortedBy { orderIndex[it.key] ?: Int.MAX_VALUE }
        }
        val orderedKeys = remember(unifiedRows) { unifiedRows.map { it.key } }

        SettingsSection(
            title = stringResource(Res.string.settings_homescreen_section_catalogs),
            isTablet = isTablet,
        ) {
            UnifiedLayoutCatalogGroup(
                rows = unifiedRows,
                isTablet = isTablet,
                onMove = { key, delta ->
                    HomeCatalogSettingsRepository.moveScopedCatalogKey(scope, key, orderedKeys, delta)
                },
                onRename = { row, newAlias ->
                    HomeCatalogSettingsRepository.setScopedCustomTitle(row.key, newAlias)
                },
                onToggle = { row, _ ->
                    if (row.isTrakt) {
                        HomeCatalogSettingsRepository.toggleScopedTraktSectionKey(scope, row.key)
                    } else {
                        HomeCatalogSettingsRepository.toggleScopedDisabledCatalogKey(scope, row.key)
                    }
                },
                onSortChange = { row, sortKey ->
                    HomeCatalogSettingsRepository.setScopedCatalogSortOrder(scope, row.key, sortKey)
                },
            )
        }
    }
}

internal fun LazyListScope.libraryLayoutSettingsContent(
    isTablet: Boolean,
) {
    item(key = "library_trakt_lists_management") {
        val traktState by com.nuvio.app.features.trakt.TraktLibraryRepository.uiState.collectAsState()
        val libraryDisplay by com.nuvio.app.features.library.LibraryDisplaySettingsRepository.uiState.collectAsState()
        val coroutineScope = rememberCoroutineScope()
        var showImportDialog by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            com.nuvio.app.features.library.LibraryDisplaySettingsRepository.ensureLoaded()
            com.nuvio.app.features.trakt.TraktLibraryRepository.ensureLoaded()
            com.nuvio.app.features.trakt.TraktLibraryRepository.ensureFresh()
        }

        val traktRows = remember(traktState.listTabs, libraryDisplay) {
            val orderIndex = libraryDisplay.traktListOrder.withIndex().associate { it.value to it.index }
            traktState.listTabs
                .sortedBy { orderIndex[it.key] ?: Int.MAX_VALUE }
                .map { tab ->
                    val isImported = tab.key.startsWith(com.nuvio.app.features.trakt.TRAKT_IMPORTED_LIST_PREFIX)
                    UnifiedLayoutRowItem(
                        key = tab.key,
                        defaultTitle = tab.title,
                        customTitle = libraryDisplay.traktListCustomNames[tab.key].orEmpty(),
                        subtitle = if (isImported) "Trakt • Lista importata" else "Trakt",
                        enabled = tab.key !in libraryDisplay.hiddenTraktListKeys,
                        isTrakt = true,
                        canReorder = true,
                        canRemove = isImported,
                        sortOrder = libraryDisplay.listSortOrders[tab.key].orEmpty(),
                    )
                }
        }
        val orderedKeys = remember(traktRows) { traktRows.map { it.key } }

        SettingsSection(
            title = "Liste Trakt in Libreria",
            isTablet = isTablet,
            actions = {
                NuvioActionLabel(
                    text = "+ Importa URL",
                    onClick = { showImportDialog = true },
                )
            },
        ) {
            if (traktRows.isEmpty()) {
                SettingsGroup(isTablet = isTablet) {
                    Text(
                        text = "Collega il tuo account Trakt in Integrazioni → Trakt per gestire visibilità, ordine e alias delle tue liste.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.nuvio.colors.textSecondary,
                        modifier = Modifier.padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 16.dp),
                    )
                }
            } else {
                UnifiedLayoutCatalogGroup(
                    rows = traktRows,
                    isTablet = isTablet,
                    onMove = { key, delta ->
                        com.nuvio.app.features.library.LibraryDisplaySettingsRepository.moveTraktList(key, orderedKeys, delta)
                    },
                    onRename = { row, newAlias ->
                        com.nuvio.app.features.library.LibraryDisplaySettingsRepository.setTraktListCustomName(row.key, newAlias)
                    },
                    onToggle = { row, _ ->
                        com.nuvio.app.features.library.LibraryDisplaySettingsRepository.toggleTraktListVisibility(row.key)
                    },
                    onRemove = { row ->
                        val spec = row.key.removePrefix(com.nuvio.app.features.trakt.TRAKT_IMPORTED_LIST_PREFIX)
                        com.nuvio.app.features.library.LibraryDisplaySettingsRepository.removeImportedTraktList(spec)
                        coroutineScope.launch { com.nuvio.app.features.trakt.TraktLibraryRepository.refreshNow() }
                    },
                    onSortChange = { row, sortKey ->
                        com.nuvio.app.features.library.LibraryDisplaySettingsRepository.setListSortOrder(row.key, sortKey)
                    },
                    includeLibraryAddedSort = true,
                )
            }
        }

        if (showImportDialog) {
            var urlDraft by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showImportDialog = false },
                title = { Text("Importa lista pubblica Trakt") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Incolla l'URL pubblico di una lista Trakt (es. https://trakt.tv/users/utente/lists/nome-lista) oppure utente/nome-lista.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = urlDraft,
                            onValueChange = { urlDraft = it },
                            singleLine = true,
                            placeholder = { Text("https://trakt.tv/users/.../lists/...") },
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val parsed = parseTraktPublicListInput(urlDraft)
                            if (parsed != null) {
                                com.nuvio.app.features.library.LibraryDisplaySettingsRepository.addImportedTraktList(parsed)
                                coroutineScope.launch { com.nuvio.app.features.trakt.TraktLibraryRepository.refreshNow() }
                                showImportDialog = false
                            } else {
                                NuvioToastController.show("URL Trakt non valido")
                            }
                        },
                    ) {
                        Text("Importa")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showImportDialog = false }) {
                        Text("Annulla")
                    }
                },
            )
        }
    }
}

private data class UnifiedLayoutRowItem(
    val key: String,
    val defaultTitle: String,
    val customTitle: String,
    val subtitle: String,
    val enabled: Boolean,
    val isTrakt: Boolean,
    val canReorder: Boolean = true,
    val canRemove: Boolean = false,
    val sortOrder: String = "",
) {
    val displayTitle: String
        get() = customTitle.ifBlank { defaultTitle }
}

private fun catalogSortOrderLabel(sortOrder: String): String = when (sortOrder.trim().uppercase()) {
    "IMDB_RATING_DESC" -> "Voto IMDb"
    "ADDED_DESC" -> "Aggiunti di recente"
    "ADDED_ASC" -> "Aggiunti per primi"
    "RELEASED_DESC" -> "Anno (più recenti)"
    "RELEASED_ASC" -> "Anno (meno recenti)"
    "TITLE_ASC" -> "Titolo A–Z"
    "TITLE_DESC" -> "Titolo Z–A"
    else -> "Predefinito (originale)"
}

private fun parseTraktPublicListInput(input: String): String? {
    val trimmed = input.trim().trimEnd('/')
    if (trimmed.isEmpty()) return null
    val regex = Regex("""(?:https?://)?(?:www\.)?trakt\.tv/users/([^/\s]+)/lists/([^/\s?#]+)""", RegexOption.IGNORE_CASE)
    regex.find(trimmed)?.let { match ->
        return "${match.groupValues[1]}/${match.groupValues[2]}"
    }
    val parts = trimmed.split('/').filter { it.isNotBlank() }
    if (parts.size == 2 && !trimmed.contains("://")) {
        return "${parts[0]}/${parts[1]}"
    }
    return null
}

private enum class CatalogListFilter { ALL, ENABLED, DISABLED, TRAKT }

@Composable
private fun UnifiedLayoutCatalogGroup(
    rows: List<UnifiedLayoutRowItem>,
    isTablet: Boolean,
    onMove: (String, Int) -> Unit,
    onRename: (UnifiedLayoutRowItem, String) -> Unit,
    onToggle: (UnifiedLayoutRowItem, Boolean) -> Unit,
    onRemove: ((UnifiedLayoutRowItem) -> Unit)? = null,
    onSortChange: ((UnifiedLayoutRowItem, String) -> Unit)? = null,
    includeLibraryAddedSort: Boolean = false,
) {
    var editingRow by remember { mutableStateOf<UnifiedLayoutRowItem?>(null) }
    var sortingRow by remember { mutableStateOf<UnifiedLayoutRowItem?>(null) }
    var movingRow by remember { mutableStateOf<Pair<UnifiedLayoutRowItem, Int>?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(CatalogListFilter.ALL.name) }
    var visibleLimit by rememberSaveable { mutableStateOf(40) }

    val filterEnum = CatalogListFilter.entries.firstOrNull { it.name == activeFilter } ?: CatalogListFilter.ALL
    val indexedRows = remember(rows) { rows.mapIndexed { idx, row -> idx to row } }
    val firstReorderableIndex = remember(rows) { rows.indexOfFirst { it.canReorder }.coerceAtLeast(0) }
    val enabledCount = remember(rows) { rows.count { it.enabled } }
    val disabledCount = rows.size - enabledCount
    val traktCount = remember(rows) { rows.count { it.isTrakt } }

    val filteredRows = remember(indexedRows, searchQuery, filterEnum) {
        val q = searchQuery.trim().lowercase()
        indexedRows.filter { (_, row) ->
            val matchesFilter = when (filterEnum) {
                CatalogListFilter.ALL -> true
                CatalogListFilter.ENABLED -> row.enabled
                CatalogListFilter.DISABLED -> !row.enabled
                CatalogListFilter.TRAKT -> row.isTrakt
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            row.displayTitle.lowercase().contains(q) ||
                row.defaultTitle.lowercase().contains(q) ||
                row.subtitle.lowercase().contains(q)
        }
    }
    val displayedRows = if (searchQuery.isNotBlank() || filteredRows.size <= visibleLimit) {
        filteredRows
    } else {
        filteredRows.take(visibleLimit)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (rows.size > 6) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Cerca catalogo o addon (${rows.size} totali)...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Pulisci")
                        }
                    }
                } else null,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val chips = buildList {
                    add(CatalogListFilter.ALL to "Tutti (${rows.size})")
                    add(CatalogListFilter.ENABLED to "Attivi ($enabledCount)")
                    add(CatalogListFilter.DISABLED to "Disattivi ($disabledCount)")
                    if (traktCount > 0) add(CatalogListFilter.TRAKT to "Trakt ($traktCount)")
                }
                chips.forEach { (chipFilter, label) ->
                    val selected = filterEnum == chipFilter
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.nuvio.colors.textSecondary,
                        modifier = Modifier
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.nuvio.colors.surfaceCard,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable {
                                activeFilter = chipFilter.name
                                visibleLimit = 40
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        SettingsGroup(isTablet = isTablet) {
            if (displayedRows.isEmpty()) {
                Text(
                    text = "Nessun catalogo corrisponde al filtro.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.nuvio.colors.textMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                )
            }
            displayedRows.forEachIndexed { displayIndex, (realIndex, row) ->
                if (displayIndex > 0) SettingsGroupDivider(isTablet = isTablet)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTablet) 16.dp else 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (row.canReorder && rows.size > 1) {
                        Text(
                            text = "#${realIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { movingRow = row to realIndex }
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                        Text(
                            text = row.displayTitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (row.enabled) MaterialTheme.nuvio.colors.textPrimary else MaterialTheme.nuvio.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitleText = buildString {
                            if (row.subtitle.isNotBlank()) append(row.subtitle)
                            if (row.customTitle.isNotBlank() && row.customTitle != row.defaultTitle) {
                                if (isNotEmpty()) append(" • ")
                                append(row.defaultTitle)
                            }
                            if (row.sortOrder.isNotBlank() && row.sortOrder != "DEFAULT") {
                                if (isNotEmpty()) append(" • ")
                                append(catalogSortOrderLabel(row.sortOrder))
                            }
                        }
                        if (subtitleText.isNotBlank()) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.nuvio.colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (onSortChange != null) {
                        val hasCustomSort = row.sortOrder.isNotBlank() && row.sortOrder != "DEFAULT"
                        IconButton(
                            onClick = { sortingRow = row },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Ordinamento",
                                tint = if (hasCustomSort) MaterialTheme.colorScheme.primary else MaterialTheme.nuvio.colors.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { editingRow = row },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rinomina",
                            tint = MaterialTheme.nuvio.colors.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    if (row.canRemove && onRemove != null) {
                        IconButton(
                            onClick = { onRemove(row) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Rimuovi",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    if (rows.size > 2) {
                        IconButton(
                            onClick = { onMove(row.key, firstReorderableIndex - realIndex) },
                            enabled = row.canReorder && realIndex > firstReorderableIndex,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerticalAlignTop,
                                contentDescription = "Porta in cima",
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { onMove(row.key, -1) },
                        enabled = row.canReorder && realIndex > firstReorderableIndex,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Sposta su",
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = { onMove(row.key, 1) },
                        enabled = row.canReorder && realIndex < rows.lastIndex,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Sposta giù",
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (rows.size > 2) {
                        IconButton(
                            onClick = { onMove(row.key, rows.lastIndex - realIndex) },
                            enabled = row.canReorder && realIndex < rows.lastIndex,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerticalAlignBottom,
                                contentDescription = "Porta in fondo",
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    Switch(
                        checked = row.enabled,
                        onCheckedChange = { checked -> onToggle(row, checked) },
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }

        if (searchQuery.isBlank() && filteredRows.size > displayedRows.size) {
            val remaining = filteredRows.size - displayedRows.size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                TextButton(onClick = { visibleLimit += 40 }) {
                    Text("Mostra altri (+${minOf(40, remaining)})")
                }
                TextButton(onClick = { visibleLimit = filteredRows.size }) {
                    Text("Mostra tutti (${filteredRows.size})")
                }
            }
        }
    }

    movingRow?.let { (target, currentIndex) ->
        var posDraft by remember(target.key, currentIndex) { mutableStateOf((currentIndex + 1).toString()) }
        val minPos = firstReorderableIndex + 1
        val maxPos = rows.size
        AlertDialog(
            onDismissRequest = { movingRow = null },
            title = { Text("Sposta posizione") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${target.displayTitle}\nPosizione attuale: #${currentIndex + 1} di $maxPos (intervallo $minPos–$maxPos)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.nuvio.colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = posDraft,
                        onValueChange = { input -> posDraft = input.filter { it.isDigit() } },
                        singleLine = true,
                        label = { Text("Nuova posizione ($minPos–$maxPos)") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            onMove(target.key, firstReorderableIndex - currentIndex)
                            movingRow = null
                        }) { Text("Prima ($minPos)") }
                        TextButton(onClick = {
                            val mid = (firstReorderableIndex + rows.lastIndex) / 2
                            onMove(target.key, mid - currentIndex)
                            movingRow = null
                        }) { Text("Metà (${(firstReorderableIndex + rows.lastIndex) / 2 + 1})") }
                        TextButton(onClick = {
                            onMove(target.key, rows.lastIndex - currentIndex)
                            movingRow = null
                        }) { Text("Ultima ($maxPos)") }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = posDraft.toIntOrNull()?.coerceIn(minPos, maxPos)
                        if (parsed != null) {
                            onMove(target.key, (parsed - 1) - currentIndex)
                        }
                        movingRow = null
                    },
                ) { Text("Sposta") }
            },
            dismissButton = {
                TextButton(onClick = { movingRow = null }) { Text("Annulla") }
            },
        )
    }

    editingRow?.let { target ->
        var aliasDraft by remember(target.key) { mutableStateOf(target.customTitle) }
        AlertDialog(
            onDismissRequest = { editingRow = null },
            title = { Text("Alias sezione") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Nome originale: ${target.defaultTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.nuvio.colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = aliasDraft,
                        onValueChange = { aliasDraft = it },
                        singleLine = true,
                        placeholder = { Text(target.defaultTitle) },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(target, aliasDraft)
                        editingRow = null
                    },
                ) {
                    Text("Salva")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (target.customTitle.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onRename(target, "")
                                editingRow = null
                            },
                        ) {
                            Text("Ripristina")
                        }
                    }
                    TextButton(onClick = { editingRow = null }) {
                        Text("Annulla")
                    }
                }
            },
        )
    }

    sortingRow?.let { target ->
        val options = buildList {
            add("DEFAULT")
            if (includeLibraryAddedSort) {
                add("ADDED_DESC")
                add("ADDED_ASC")
            }
            add("IMDB_RATING_DESC")
            add("RELEASED_DESC")
            add("RELEASED_ASC")
            add("TITLE_ASC")
            add("TITLE_DESC")
        }
        val current = target.sortOrder.ifBlank { "DEFAULT" }
        AlertDialog(
            onDismissRequest = { sortingRow = null },
            title = { Text("Ordinamento • ${target.displayTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    options.forEach { opt ->
                        val selected = opt == current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSortChange?.invoke(target, opt)
                                    sortingRow = null
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = catalogSortOrderLabel(opt),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.nuvio.colors.textPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sortingRow = null }) {
                    Text("Chiudi")
                }
            },
        )
    }
}

@Composable
private fun HeroSourcesDropdown(
    isTablet: Boolean,
    items: List<HomeCatalogSettingsItem>,
    selectedHeroSourceCount: Int,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    val noSourcesSelected = stringResource(Res.string.settings_homescreen_no_sources_selected)
    SettingsGroup(isTablet = isTablet) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .clickable { onExpandedChange(!expanded) },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(
                        Res.string.settings_homescreen_selected_count,
                        selectedHeroSourceCount,
                        HomeCatalogSettingsRepository.HERO_SOURCE_SELECTION_LIMIT,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = items.filter { it.heroSourceEnabled }
                        .joinToString(separator = ", ") { it.displayTitle }
                        .ifBlank { noSourcesSelected },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column {
                SettingsGroupDivider(isTablet = isTablet)
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        SettingsGroupDivider(isTablet = isTablet)
                    }
                    SettingsSwitchRow(
                        title = item.displayTitle,
                        description = if (!item.heroSourceEnabled &&
                            selectedHeroSourceCount >= HomeCatalogSettingsRepository.HERO_SOURCE_SELECTION_LIMIT
                        ) {
                            stringResource(
                                Res.string.settings_homescreen_limit_reached,
                                item.addonName,
                                HomeCatalogSettingsRepository.HERO_SOURCE_SELECTION_LIMIT,
                            )
                        } else {
                            item.addonName
                        },
                        checked = item.heroSourceEnabled,
                        enabled = item.heroSourceEnabled ||
                            selectedHeroSourceCount < HomeCatalogSettingsRepository.HERO_SOURCE_SELECTION_LIMIT,
                        isTablet = isTablet,
                        onCheckedChange = { HomeCatalogSettingsRepository.setHeroSourceEnabled(item.key, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomescreenSummaryCard(
    isTablet: Boolean,
    enabledCatalogCount: Int,
    totalCatalogCount: Int,
    selectedHeroSourceCount: Int,
) {
    SettingsGroup(isTablet = isTablet) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(Res.string.settings_homescreen_keep_home_focused),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(
                    Res.string.settings_homescreen_summary,
                    enabledCatalogCount,
                    totalCatalogCount,
                    selectedHeroSourceCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.settings_homescreen_summary_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private class HomescreenCatalogListEntry(
    val key: String,
    val items: List<HomeCatalogSettingsItem>,
    val isAddonBlock: Boolean = false,
)

private fun homescreenCatalogListEntries(
    items: List<HomeCatalogSettingsItem>,
    followAddonsOrder: Boolean,
): List<HomescreenCatalogListEntry> {
    if (!followAddonsOrder) {
        return items.map { HomescreenCatalogListEntry(homescreenCatalogRowKey(it.key), listOf(it)) }
    }
    val entries = mutableListOf<HomescreenCatalogListEntry>()
    var block = mutableListOf<HomeCatalogSettingsItem>()
    fun closeBlock() {
        if (block.isEmpty()) return
        entries += HomescreenCatalogListEntry(homescreenCatalogBlockKey(block.first().key), block, isAddonBlock = true)
        block = mutableListOf()
    }
    items.forEach { item ->
        if (item.isCollection || item.addonKey == null) {
            closeBlock()
            entries += HomescreenCatalogListEntry(homescreenCatalogRowKey(item.key), listOf(item))
        } else {
            if (block.isNotEmpty() && block.last().addonKey != item.addonKey) closeBlock()
            block += item
        }
    }
    closeBlock()
    return entries
}

@Composable
private fun LazyItemScope.HomescreenCatalogListEntry(
    entry: HomescreenCatalogListEntry,
    isFirst: Boolean,
    isLast: Boolean,
    isTablet: Boolean,
) {
    val collapsed = entry.isAddonBlock && LocalNuvioReorderSession.current?.isCompact == true
    NuvioReorderableItem(
        key = entry.key,
        enabled = entry.items.none { it.isPinnedToTop },
    ) { dragHandleScope, isDragging ->
        Column(
            modifier = Modifier.settingsCardSegment(
                isFirst = isFirst,
                isLast = isLast,
                isLifted = isDragging,
            ),
        ) {
            if (collapsed) {
                if (!isFirst) {
                    SettingsGroupDivider(isTablet = isTablet)
                }
                HomescreenCollapsedAddonRow(
                    addonName = entry.items.first().addonName,
                    catalogCount = entry.items.size,
                    isTablet = isTablet,
                )
                return@Column
            }
            entry.items.forEachIndexed { index, item ->
                key(item.key) {
                    HomescreenCatalogEntryRow(
                        item = item,
                        showDivider = !isFirst || index > 0,
                        isTablet = isTablet,
                        dragHandleScope = dragHandleScope,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomescreenCatalogEntryRow(
    item: HomeCatalogSettingsItem,
    showDivider: Boolean,
    isTablet: Boolean,
    dragHandleScope: ReorderableCollectionItemScope?,
) {
    var expanded by rememberSaveable(item.key) { mutableStateOf(false) }
    val hapticFeedback = LocalHapticFeedback.current
    val pinToMoveToast = stringResource(Res.string.settings_homescreen_pin_to_move_toast)
    if (showDivider) {
        SettingsGroupDivider(isTablet = isTablet)
    }
    HomescreenCatalogRow(
        item = item,
        isTablet = isTablet,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        onTitleChange = { HomeCatalogSettingsRepository.setCustomTitle(item.key, it) },
        onEnabledChange = { HomeCatalogSettingsRepository.setEnabled(item.key, it) },
        dragHandleScope = dragHandleScope,
        onPinnedDragAttempt = {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            NuvioToastController.show(pinToMoveToast)
        },
    )
}

@Composable
private fun HomescreenCollapsedAddonRow(
    addonName: String,
    catalogCount: Int,
    isTablet: Boolean,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isTablet) 20.dp else 16.dp,
                vertical = if (isTablet) 18.dp else 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = addonName,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(Res.plurals.settings_homescreen_addon_catalog_count, catalogCount, catalogCount),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textMuted,
        )
    }
}

@Composable
private fun ScopedCatalogsDialogRow(
    title: String,
    isTablet: Boolean,
    catalogItems: List<HomeCatalogSettingsItem>,
    disabledKeys: Set<String>,
    onToggle: (String) -> Unit,
    onMove: ((String, Int) -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    var showDialog by rememberSaveable(title) { mutableStateOf(false) }
    val enabledCount = catalogItems.count { it.key !in disabledKeys }
    val countSummary = "$enabledCount / ${catalogItems.size}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDialog = true }
            .padding(
                horizontal = if (isTablet) 20.dp else 16.dp,
                vertical = if (isTablet) 16.dp else 14.dp,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = countSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = tokens.colors.textMuted,
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = title) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    catalogItems.forEachIndexed { index, item ->
                        val isChecked = item.key !in disabledKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(item.key) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { onToggle(item.key) },
                            )
                            Text(
                                text = item.displayTitle.ifBlank { item.defaultTitle },
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (onMove != null) {
                                IconButton(
                                    onClick = { onMove(item.key, -1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = null,
                                    )
                                }
                                IconButton(
                                    onClick = { onMove(item.key, 1) },
                                    enabled = index < catalogItems.lastIndex,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = "OK")
                }
            },
        )
    }
}

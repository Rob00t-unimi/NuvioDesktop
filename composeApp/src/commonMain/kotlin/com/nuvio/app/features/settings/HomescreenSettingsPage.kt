package com.nuvio.app.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
        val entries = homescreenCatalogListEntries(items, followAddonsOrder)
        itemsIndexed(entries, key = { _, entry -> entry.key }) { index, entry ->
            HomescreenCatalogListEntry(
                entry = entry,
                isFirst = index == 0,
                isLast = index == entries.lastIndex,
                isTablet = isTablet,
            )
        }
    }
    item {
        val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
        val traktState by com.nuvio.app.features.trakt.TraktLibraryRepository.uiState.collectAsState()
        val libraryDisplay by com.nuvio.app.features.library.LibraryDisplaySettingsRepository.uiState.collectAsState()
        val traktItems = remember(traktState.listTabs, libraryDisplay.traktListOrder) {
            val orderIndex = libraryDisplay.traktListOrder.withIndex().associate { it.value to it.index }
            traktState.listTabs.sortedBy { orderIndex[it.key] ?: Int.MAX_VALUE }
        }
        if (traktItems.isNotEmpty()) {
            SettingsSection(
                title = stringResource(Res.string.layout_trakt_sections),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    traktItems.forEachIndexed { idx, tab ->
                        if (idx > 0) SettingsGroupDivider(isTablet = isTablet)
                        val displayTitle = libraryDisplay.traktListCustomNames[tab.key]?.takeIf { it.isNotBlank() } ?: tab.title
                        SettingsSwitchRow(
                            title = displayTitle,
                            checked = tab.key in repoState.homeTraktSectionKeys,
                            isTablet = isTablet,
                            onCheckedChange = {
                                HomeCatalogSettingsRepository.toggleScopedTraktSectionKey(HomeTabScope.HOME, tab.key)
                            },
                        )
                    }
                }
            }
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
        val disabledKeys = if (isMovies) repoState.moviesDisabledCatalogKeys else repoState.seriesDisabledCatalogKeys
        val enabledCatalogCount = scopedCatalogs.count { it.key !in disabledKeys }

        HomescreenSummaryCard(
            isTablet = isTablet,
            enabledCatalogCount = enabledCatalogCount,
            totalCatalogCount = scopedCatalogs.size,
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
                    title = stringResource(Res.string.settings_homescreen_show_hero),
                    description = stringResource(Res.string.settings_homescreen_show_hero_description),
                    checked = heroEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { enabled -> HomeCatalogSettingsRepository.setScopedHeroEnabled(scope, enabled) },
                )
            }
        }
    }
    item {
        val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
        val isMovies = scope == HomeTabScope.MOVIES
        val traktState by com.nuvio.app.features.trakt.TraktLibraryRepository.uiState.collectAsState()
        val traktItems = traktState.listTabs.filter { tab ->
            if (isMovies) tab.key != com.nuvio.app.features.trakt.TRAKT_HISTORY_SERIES_KEY
            else tab.key != com.nuvio.app.features.trakt.TRAKT_HISTORY_MOVIES_KEY
        }
        if (traktItems.isNotEmpty()) {
            val activeKeys = if (isMovies) repoState.moviesTraktSectionKeys else repoState.seriesTraktSectionKeys
            SettingsSection(
                title = stringResource(Res.string.layout_trakt_sections),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    traktItems.forEachIndexed { idx, tab ->
                        if (idx > 0) SettingsGroupDivider(isTablet = isTablet)
                        SettingsSwitchRow(
                            title = tab.title,
                            checked = tab.key in activeKeys,
                            isTablet = isTablet,
                            onCheckedChange = {
                                HomeCatalogSettingsRepository.toggleScopedTraktSectionKey(scope, tab.key)
                            },
                        )
                    }
                }
            }
        }
    }
    item {
        val repoState by HomeCatalogSettingsRepository.uiState.collectAsState()
        val isMovies = scope == HomeTabScope.MOVIES
        val scopedCatalogs = items.filter {
            !it.isCollection && if (isMovies) {
                it.key.contains(":movie:", ignoreCase = true)
            } else {
                it.key.contains(":series:", ignoreCase = true) || it.key.contains(":tv:", ignoreCase = true)
            }
        }
        val orderKeys = if (isMovies) repoState.moviesCatalogOrder else repoState.seriesCatalogOrder
        val orderedCatalogs = orderKeys.mapNotNull { key -> scopedCatalogs.firstOrNull { it.key == key } } +
            scopedCatalogs.filterNot { it.key in orderKeys }
        val orderedKeys = orderedCatalogs.map { it.key }
        val disabledKeys = if (isMovies) repoState.moviesDisabledCatalogKeys else repoState.seriesDisabledCatalogKeys

        SettingsSection(
            title = stringResource(Res.string.settings_homescreen_section_catalogs),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                orderedCatalogs.forEachIndexed { index, catalog ->
                    if (index > 0) SettingsGroupDivider(isTablet = isTablet)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = catalog.displayTitle.ifBlank { catalog.defaultTitle },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.nuvio.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (catalog.addonName.isNotBlank()) {
                                Text(
                                    text = catalog.addonName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.nuvio.colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = { HomeCatalogSettingsRepository.moveScopedCatalogKey(scope, catalog.key, orderedKeys, -1) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.KeyboardArrowUp, contentDescription = null)
                        }
                        IconButton(
                            onClick = { HomeCatalogSettingsRepository.moveScopedCatalogKey(scope, catalog.key, orderedKeys, 1) },
                            enabled = index < orderedCatalogs.lastIndex,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                        }
                        androidx.compose.material3.Switch(
                            checked = catalog.key !in disabledKeys,
                            onCheckedChange = {
                                HomeCatalogSettingsRepository.toggleScopedDisabledCatalogKey(scope, catalog.key)
                            },
                        )
                    }
                }
            }
        }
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

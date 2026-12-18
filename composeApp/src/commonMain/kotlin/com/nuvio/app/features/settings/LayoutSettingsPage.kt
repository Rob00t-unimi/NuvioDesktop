package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.floatingNavigationGlowSupported
import com.nuvio.app.core.ui.labelRes
import com.nuvio.app.isIos
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.AppScreenTab
import com.nuvio.app.core.ui.NuvioActionLabel
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.orderedAllNavTabs
import com.nuvio.app.core.ui.NuvioBottomSheetActionRow
import com.nuvio.app.core.ui.NuvioBottomSheetDivider
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.isDesktop
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.cd_selected
import nuvio.composeapp.generated.resources.compose_settings_page_hover_preview
import nuvio.composeapp.generated.resources.settings_appearance_desktop_navigation
import nuvio.composeapp.generated.resources.settings_appearance_desktop_navigation_sheet_title
import nuvio.composeapp.generated.resources.settings_appearance_desktop_navigation_top_bar
import nuvio.composeapp.generated.resources.settings_appearance_hover_preview_description
import nuvio.composeapp.generated.resources.settings_appearance_nav_bar_style_sheet_title
import nuvio.composeapp.generated.resources.settings_appearance_sidebar_style
import nuvio.composeapp.generated.resources.settings_appearance_sidebar_style_sheet_title
import nuvio.composeapp.generated.resources.settings_appearance_top_bar_style
import nuvio.composeapp.generated.resources.settings_appearance_top_bar_style_sheet_title
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.collections_header
import nuvio.composeapp.generated.resources.compose_settings_page_continue_watching
import nuvio.composeapp.generated.resources.compose_nav_home
import nuvio.composeapp.generated.resources.compose_nav_library
import nuvio.composeapp.generated.resources.compose_nav_movies
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.compose_nav_series
import nuvio.composeapp.generated.resources.compose_nav_settings
import nuvio.composeapp.generated.resources.compose_settings_page_homescreen
import nuvio.composeapp.generated.resources.layout_show_movies_tab_sub
import nuvio.composeapp.generated.resources.layout_show_series_tab_sub
import nuvio.composeapp.generated.resources.compose_settings_page_meta_screen
import nuvio.composeapp.generated.resources.compose_settings_page_poster_customization
import nuvio.composeapp.generated.resources.compose_settings_page_streams
import nuvio.composeapp.generated.resources.compose_settings_root_streams_description
import nuvio.composeapp.generated.resources.settings_appearance_continue_watching_description
import nuvio.composeapp.generated.resources.settings_appearance_liquid_glass
import nuvio.composeapp.generated.resources.settings_appearance_liquid_glass_description
import nuvio.composeapp.generated.resources.settings_appearance_nav_bar_style
import nuvio.composeapp.generated.resources.settings_appearance_poster_customization_description
import nuvio.composeapp.generated.resources.settings_appearance_section_detail_page
import nuvio.composeapp.generated.resources.settings_appearance_section_home
import nuvio.composeapp.generated.resources.settings_appearance_section_streams
import nuvio.composeapp.generated.resources.settings_content_discovery_collections_description
import nuvio.composeapp.generated.resources.settings_content_discovery_homescreen_description
import nuvio.composeapp.generated.resources.settings_content_discovery_meta_screen_description
import nuvio.composeapp.generated.resources.settings_nav_bar_glow_off
import nuvio.composeapp.generated.resources.settings_nav_bar_glow_on
import nuvio.composeapp.generated.resources.settings_nav_bar_summary
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.layoutSettingsContent(
    isTablet: Boolean,
    liquidGlassNativeTabBarSupported: Boolean,
    onHomescreenClick: () -> Unit,
    onMoviesScreenClick: () -> Unit,
    onSeriesScreenClick: () -> Unit,
    onLibraryScreenClick: () -> Unit,
    onMetaScreenClick: () -> Unit,
    onStreamsClick: () -> Unit,
    onCollectionsClick: () -> Unit,
    onContinueWatchingClick: () -> Unit,
    onPosterCustomizationClick: () -> Unit,
    onHoverPreviewClick: () -> Unit,
) {
    item {
        SettingsSection(
            title = "Schermate principali",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_homescreen),
                    description = stringResource(Res.string.settings_content_discovery_homescreen_description),
                    isTablet = isTablet,
                    onClick = onHomescreenClick,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_nav_movies),
                    description = stringResource(Res.string.layout_show_movies_tab_sub),
                    isTablet = isTablet,
                    onClick = onMoviesScreenClick,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_nav_series),
                    description = stringResource(Res.string.layout_show_series_tab_sub),
                    isTablet = isTablet,
                    onClick = onSeriesScreenClick,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_nav_library),
                    description = "Liste Trakt, ordine, alias e importazione liste pubbliche",
                    isTablet = isTablet,
                    onClick = onLibraryScreenClick,
                )
            }
        }
    }
    item {
        SettingsSection(
            title = "Cofanetti e visualizzazione",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                val libraryDisplay by remember {
                    com.nuvio.app.features.library.LibraryDisplaySettingsRepository.ensureLoaded()
                    com.nuvio.app.features.library.LibraryDisplaySettingsRepository.uiState
                }.collectAsStateWithLifecycle()
                val tmdbState by com.nuvio.app.features.tmdb.TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
                val hasTmdbApiKey = remember(tmdbState) {
                    com.nuvio.app.features.tmdb.TmdbSettingsRepository.effectiveApiKey().isNotBlank()
                }
                SettingsSwitchRow(
                    title = "Raggruppa film in cofanetti / saghe",
                    description = if (hasTmdbApiKey) {
                        "Raggruppa automaticamente i film della stessa saga (TMDB) in un unico cofanetto in tutta l'app."
                    } else {
                        "Richiede una TMDB API Key configurata nelle impostazioni Servizi → Integrazioni → TMDB."
                    },
                    checked = libraryDisplay.groupMoviesByCollection,
                    enabled = hasTmdbApiKey || libraryDisplay.groupMoviesByCollection,
                    isTablet = isTablet,
                    onCheckedChange = com.nuvio.app.features.library.LibraryDisplaySettingsRepository::setGroupMoviesByCollection,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.collections_header),
                    description = stringResource(Res.string.settings_content_discovery_collections_description),
                    isTablet = isTablet,
                    onClick = onCollectionsClick,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_continue_watching),
                    description = stringResource(Res.string.settings_appearance_continue_watching_description),
                    isTablet = isTablet,
                    onClick = onContinueWatchingClick,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_poster_customization),
                    description = stringResource(Res.string.settings_appearance_poster_customization_description),
                    isTablet = isTablet,
                    onClick = onPosterCustomizationClick,
                )
                if (isDesktop) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_page_hover_preview),
                        description = stringResource(Res.string.settings_appearance_hover_preview_description),
                        isTablet = isTablet,
                        onClick = onHoverPreviewClick,
                    )
                }
            }
        }
    }
    item {
        val homeSettings by HomeCatalogSettingsRepository.uiState.collectAsStateWithLifecycle()
        val orderedTabs = remember(homeSettings.navTabOrder) {
            orderedAllNavTabs(homeSettings.navTabOrder).filter { it != AppScreenTab.Settings }
        }
        val orderedNames = remember(orderedTabs) { orderedTabs.map { it.name } }
        SettingsSection(
            title = "Menu di navigazione",
            isTablet = isTablet,
            actions = {
                if (homeSettings.navTabOrder.isNotEmpty()) {
                    NuvioActionLabel(
                        text = "Ripristina",
                        onClick = HomeCatalogSettingsRepository::resetNavTabOrder,
                    )
                }
            },
        ) {
            SettingsGroup(isTablet = isTablet) {
                orderedTabs.forEachIndexed { index, tab ->
                    if (index > 0) SettingsGroupDivider(isTablet = isTablet)
                    val label = when (tab) {
                        AppScreenTab.Home -> stringResource(Res.string.compose_nav_home)
                        AppScreenTab.Movies -> stringResource(Res.string.compose_nav_movies)
                        AppScreenTab.Series -> stringResource(Res.string.compose_nav_series)
                        AppScreenTab.Search -> stringResource(Res.string.compose_nav_search)
                        AppScreenTab.Library -> stringResource(Res.string.compose_nav_library)
                        AppScreenTab.Settings -> stringResource(Res.string.compose_nav_settings)
                    }
                    val toggleChecked: Boolean? = when (tab) {
                        AppScreenTab.Home -> homeSettings.homeTabEnabled
                        AppScreenTab.Movies -> homeSettings.moviesTabEnabled
                        AppScreenTab.Series -> homeSettings.seriesTabEnabled
                        else -> null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.nuvio.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (toggleChecked == null) {
                                Text(
                                    text = "Sempre visibile",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.nuvio.colors.textMuted,
                                )
                            }
                        }
                        IconButton(
                            onClick = { HomeCatalogSettingsRepository.moveNavTab(tab.name, orderedNames, -1) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.KeyboardArrowUp, contentDescription = "Sposta su")
                        }
                        IconButton(
                            onClick = { HomeCatalogSettingsRepository.moveNavTab(tab.name, orderedNames, 1) },
                            enabled = index < orderedTabs.lastIndex,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.KeyboardArrowDown, contentDescription = "Sposta giù")
                        }
                        if (toggleChecked != null) {
                            Switch(
                                checked = toggleChecked,
                                onCheckedChange = { checked ->
                                    when (tab) {
                                        AppScreenTab.Home -> HomeCatalogSettingsRepository.setHomeTabEnabled(checked)
                                        AppScreenTab.Movies -> HomeCatalogSettingsRepository.setMoviesTabEnabled(checked)
                                        AppScreenTab.Series -> HomeCatalogSettingsRepository.setSeriesTabEnabled(checked)
                                        else -> Unit
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    item {
        SettingsSection(
            title = stringResource(Res.string.settings_appearance_section_streams),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_streams),
                    description = stringResource(Res.string.compose_settings_root_streams_description),
                    isTablet = isTablet,
                    onClick = onStreamsClick,
                )
            }
        }
    }
    item {
        SettingsSection(
            title = stringResource(Res.string.settings_appearance_section_detail_page),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_meta_screen),
                    description = stringResource(Res.string.settings_content_discovery_meta_screen_description),
                    isTablet = isTablet,
                    onClick = onMetaScreenClick,
                )
            }
        }
    }
    if (isDesktop || !isIos || liquidGlassNativeTabBarSupported) {
        item {
            var showNavBarStyleSheet by remember { mutableStateOf(false) }
            var showDesktopNavigationSheet by remember { mutableStateOf(false) }
            val desktopNavigationLayout by remember {
                ThemeSettingsRepository.ensureLoaded()
                ThemeSettingsRepository.desktopNavigationLayout
            }.collectAsStateWithLifecycle()
            val selectedNavBarStyle by ThemeSettingsRepository.navBarStyle.collectAsStateWithLifecycle()
            val glowEnabled by ThemeSettingsRepository.navBarGlowEnabled.collectAsStateWithLifecycle()
            val liquidGlassNativeTabBarEnabled by ThemeSettingsRepository.liquidGlassNativeTabBarEnabled.collectAsStateWithLifecycle()
            val effectiveNavBarStyle = if (isTablet) NavBarStyle.COMPACT else selectedNavBarStyle
            val navBarStyleAvailable = !isIos
            SettingsSection(
                title = stringResource(Res.string.settings_appearance_nav_bar_style),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    if (liquidGlassNativeTabBarSupported) {
                        SettingsSwitchRow(
                            title = stringResource(Res.string.settings_appearance_liquid_glass),
                            description = stringResource(Res.string.settings_appearance_liquid_glass_description),
                            checked = liquidGlassNativeTabBarEnabled,
                            isTablet = isTablet,
                            onCheckedChange = ThemeSettingsRepository::setLiquidGlassNativeTabBar,
                        )
                    }
                    if (isDesktop) {
                        SettingsNavigationRow(
                            title = stringResource(Res.string.settings_appearance_desktop_navigation),
                            description = if (isTablet) {
                                stringResource(desktopNavigationLayout.labelRes)
                            } else {
                                stringResource(Res.string.settings_appearance_desktop_navigation_top_bar)
                            },
                            isTablet = isTablet,
                            onClick = {
                                if (isTablet) {
                                    showDesktopNavigationSheet = true
                                }
                            },
                        )
                        SettingsGroupDivider(isTablet = isTablet)
                        val isSidebarActive = isTablet && desktopNavigationLayout == DesktopNavigationLayout.Sidebar
                        SettingsNavigationRow(
                            title = stringResource(
                                if (isSidebarActive) {
                                    Res.string.settings_appearance_sidebar_style
                                } else {
                                    Res.string.settings_appearance_top_bar_style
                                },
                            ),
                            description = stringResource(selectedNavBarStyle.labelRes),
                            isTablet = isTablet,
                            onClick = { showNavBarStyleSheet = true },
                        )
                    } else if (navBarStyleAvailable) {
                        if (liquidGlassNativeTabBarSupported) SettingsGroupDivider(isTablet = isTablet)
                        SettingsNavigationRow(
                            title = stringResource(Res.string.settings_appearance_nav_bar_style),
                            description = if (floatingNavigationGlowSupported && effectiveNavBarStyle != NavBarStyle.CLASSIC) {
                                stringResource(
                                    Res.string.settings_nav_bar_summary,
                                    stringResource(effectiveNavBarStyle.labelRes),
                                    stringResource(if (glowEnabled) Res.string.settings_nav_bar_glow_on else Res.string.settings_nav_bar_glow_off),
                                )
                            } else {
                                stringResource(effectiveNavBarStyle.labelRes)
                            },
                            isTablet = isTablet,
                            onClick = { showNavBarStyleSheet = true },
                        )
                    }
                }
            }
            if (showDesktopNavigationSheet) {
                DesktopNavigationLayoutBottomSheet(
                    selectedLayout = desktopNavigationLayout,
                    onLayoutSelected = {
                        ThemeSettingsRepository.setDesktopNavigationLayout(it)
                        showDesktopNavigationSheet = false
                    },
                    onDismiss = { showDesktopNavigationSheet = false },
                )
            }
            if (isDesktop && showNavBarStyleSheet) {
                NavBarStyleBottomSheet(
                    selectedStyle = selectedNavBarStyle,
                    isTablet = isTablet,
                    desktopNavigationLayout = desktopNavigationLayout,
                    onStyleSelected = {
                        ThemeSettingsRepository.setNavBarStyle(it)
                        showNavBarStyleSheet = false
                    },
                    onDismiss = { showNavBarStyleSheet = false },
                )
            } else if (navBarStyleAvailable && showNavBarStyleSheet) {
                NavigationBarSettingsSheet(
                    isTablet = isTablet,
                    selectedStyle = effectiveNavBarStyle,
                    onStyleSelected = ThemeSettingsRepository::setNavBarStyle,
                    glowEnabled = glowEnabled,
                    onGlowChanged = ThemeSettingsRepository::setNavBarGlowEnabled,
                    onDismiss = { showNavBarStyleSheet = false },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DesktopNavigationLayoutBottomSheet(
    selectedLayout: DesktopNavigationLayout,
    onLayoutSelected: (DesktopNavigationLayout) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    NuvioModalBottomSheet(
        onDismissRequest = {
            coroutineScope.launch {
                dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
            }
        },
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            item {
                Text(
                    text = stringResource(Res.string.settings_appearance_desktop_navigation_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }

            itemsIndexed(DesktopNavigationLayout.entries) { index, layout ->
                if (index > 0) {
                    NuvioBottomSheetDivider()
                }
                NuvioBottomSheetActionRow(
                    title = stringResource(layout.labelRes),
                    onClick = {
                        onLayoutSelected(layout)
                        coroutineScope.launch {
                            dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
                        }
                    },
                    trailingContent = {
                        if (layout == selectedLayout) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(Res.string.cd_selected),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NavBarStyleBottomSheet(
    selectedStyle: NavBarStyle,
    isTablet: Boolean = true,
    desktopNavigationLayout: DesktopNavigationLayout = DesktopNavigationLayout.Default,
    onStyleSelected: (NavBarStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val isSidebarActive = isDesktop && isTablet && desktopNavigationLayout == DesktopNavigationLayout.Sidebar
    val availableStyles = remember(isDesktop, isTablet) {
        when {
            isDesktop -> listOf(NavBarStyle.ADAPTIVE, NavBarStyle.EXPANDED, NavBarStyle.COMPACT)
            isIos -> NavBarStyle.entries.filter { it != NavBarStyle.CLASSIC }
            else -> NavBarStyle.entries
        }
    }

    NuvioModalBottomSheet(
        onDismissRequest = {
            coroutineScope.launch {
                dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
            }
        },
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            item {
                Text(
                    text = if (isSidebarActive) {
                        stringResource(Res.string.settings_appearance_sidebar_style_sheet_title)
                    } else if (isDesktop) {
                        stringResource(Res.string.settings_appearance_top_bar_style_sheet_title)
                    } else {
                        stringResource(Res.string.settings_appearance_nav_bar_style_sheet_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }

            itemsIndexed(availableStyles) { index, style ->
                if (index > 0) {
                    NuvioBottomSheetDivider()
                }
                val rowTitle = stringResource(style.labelRes)
                NuvioBottomSheetActionRow(
                    title = rowTitle,
                    onClick = {
                        onStyleSelected(style)
                        coroutineScope.launch {
                            dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
                        }
                    },
                    trailingContent = {
                        if (style == selectedStyle) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(Res.string.cd_selected),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
    }
}

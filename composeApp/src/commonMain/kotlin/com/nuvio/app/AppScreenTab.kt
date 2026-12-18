package com.nuvio.app

import com.nuvio.app.core.ui.NativeNavigationTab
import com.nuvio.app.features.home.HomeCatalogSettingsUiState

enum class AppScreenTab {
    Home,
    Movies,
    Series,
    Search,
    Library,
    Settings,
    ;

    companion object {
        fun fromName(name: String): AppScreenTab =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: Home
    }
}

internal fun orderedAllNavTabs(navTabOrder: List<String>): List<AppScreenTab> {
    if (navTabOrder.isEmpty()) return AppScreenTab.entries
    val orderIndex = navTabOrder.withIndex().associate { it.value to it.index }
    return AppScreenTab.entries.sortedBy { orderIndex[it.name] ?: Int.MAX_VALUE }
}

internal fun orderedVisibleNavTabs(settings: HomeCatalogSettingsUiState): List<AppScreenTab> =
    orderedAllNavTabs(settings.navTabOrder).filter { tab ->
        when (tab) {
            AppScreenTab.Home -> settings.homeTabEnabled
            AppScreenTab.Movies -> settings.moviesTabEnabled
            AppScreenTab.Series -> settings.seriesTabEnabled
            AppScreenTab.Search,
            AppScreenTab.Library,
            AppScreenTab.Settings,
            -> true
        }
    }

internal fun AppScreenTab.toNativeNavigationTab(): NativeNavigationTab = when (this) {
    AppScreenTab.Home, AppScreenTab.Movies, AppScreenTab.Series -> NativeNavigationTab.Home
    AppScreenTab.Search -> NativeNavigationTab.Search
    AppScreenTab.Library -> NativeNavigationTab.Library
    AppScreenTab.Settings -> NativeNavigationTab.Settings
}

internal fun NativeNavigationTab.toAppScreenTab(): AppScreenTab = when (this) {
    NativeNavigationTab.Home -> AppScreenTab.Home
    NativeNavigationTab.Search -> AppScreenTab.Search
    NativeNavigationTab.Library -> AppScreenTab.Library
    NativeNavigationTab.Settings -> AppScreenTab.Settings
}

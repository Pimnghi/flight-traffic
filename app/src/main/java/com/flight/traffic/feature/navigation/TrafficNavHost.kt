package com.flight.traffic.feature.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.ui.platform.LocalContext
import com.flight.traffic.FLightTrafficApplication
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.domain.model.HistoryEntry
import com.flight.traffic.feature.search.SearchScreen
import com.flight.traffic.feature.search.SearchViewModel
import androidx.navigation.compose.rememberNavController
import com.flight.traffic.R
import com.flight.traffic.data.repository.DefaultCityRepository
import com.flight.traffic.feature.home.HomeScreen
import com.flight.traffic.feature.home.HomeViewModel

private enum class Tab(val route: String, val label: Int, val icon: Int) {
    HOME("home", R.string.home, R.drawable.ic_home),
    TRANSFER("transfer", R.string.transfer, R.drawable.ic_transfer),
    SAVED("saved", R.string.saved, R.drawable.ic_favorite),
    SETTINGS("settings", R.string.settings, R.drawable.ic_settings),
}

@Composable
fun TrafficNavHost() {
    val app = LocalContext.current.applicationContext as FLightTrafficApplication
    val search = viewModel {
        SearchViewModel(app.searchRepository, SearchCatalog(app.searchRepository, app.searchNetwork, app.demoMode))
    }
    TrafficNavHost(search)
}

@Composable
internal fun TrafficNavHost(search: SearchViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val focus = LocalFocusManager.current
    val selected = Tab.entries.find { it.route == entry?.destination?.route } ?: Tab.HOME
    val home = viewModel { HomeViewModel(DefaultCityRepository()) }
    val input by home.uiState.collectAsStateWithLifecycle()
    val state by search.state.collectAsStateWithLifecycle()
    val searching = entry?.destination?.route == "search"

    fun openSearch() {
        focus.clearFocus()
        if (!searching) nav.navigate("search") { launchSingleTop = true }
    }

    fun submit() {
        openSearch()
        search.submit(input.mode, input.query)
    }

    fun repeatSearch(item: HistoryEntry) {
        home.selectMode(item.kind)
        home.editQuery(item.keyword)
        openSearch()
        search.submit(item.kind, item.keyword)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!searching) NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                        onClick = {
                            focus.clearFocus()
                            if (selected != tab) {
                                nav.navigate(tab.route) {
                                    popUpTo(Tab.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Tab.TRANSFER.route) { SectionIntro(Tab.TRANSFER, R.string.transfer_note) }
            composable(Tab.SAVED.route) { SectionIntro(Tab.SAVED, R.string.saved_note) }
            composable(Tab.SETTINGS.route) { SectionIntro(Tab.SETTINGS, R.string.settings_note) }
            composable(Tab.HOME.route) {
                HomeScreen(
                    state = input,
                    search = state,
                    onHistory = {
                        search.reset()
                        openSearch()
                    },
                    onRepeat = ::repeatSearch,
                    onModeChange = home::selectMode,
                    onQueryChange = home::editQuery,
                    onSearch = ::submit,
                )
            }
            composable("search") {
                SearchScreen(
                    input = input,
                    state = state,
                    onBack = { nav.popBackStack() },
                    onMode = {
                        if (it != input.mode) search.reset()
                        home.selectMode(it)
                    },
                    onEdit = {
                        search.reset()
                        home.editQuery(it)
                    },
                    onSubmit = ::submit,
                    onRepeat = ::repeatSearch,
                    onDelete = search::delete,
                    onClear = search::clear,
                    onReload = search::refresh,
                )
            }
        }
    }
}

@Composable
private fun SectionIntro(tab: Tab, message: Int) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(tab.icon), null, Modifier.size(44.dp), MaterialTheme.colorScheme.primary)
        Text(stringResource(tab.label), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

package com.flight.traffic.feature.navigation

import android.net.Uri
import androidx.lifecycle.createSavedStateHandle
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.TransitRepository
import com.flight.traffic.feature.detail.DetailScreen
import com.flight.traffic.feature.detail.DetailViewModel
import com.flight.traffic.feature.favorite.FavoriteScreen
import com.flight.traffic.feature.favorite.FavoriteViewModel
import com.flight.traffic.feature.nearby.NearbyScreen
import com.flight.traffic.feature.nearby.NearbyViewModel
import com.flight.traffic.feature.nearby.DeviceNearby
import com.flight.traffic.feature.nearby.nearbySource
import com.flight.traffic.domain.repository.NearbySource
import com.flight.traffic.feature.transfer.TransferScreen
import com.flight.traffic.feature.transfer.OnlineTransfer
import com.flight.traffic.feature.transfer.TransferViewModel

import androidx.compose.foundation.layout.*
import com.flight.traffic.feature.settings.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import com.flight.traffic.feature.search.Results
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.ui.platform.LocalContext
import com.flight.traffic.FLightTrafficApplication
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.feature.search.SearchScreen
import com.flight.traffic.feature.search.SearchViewModel
import androidx.navigation.compose.rememberNavController
import com.flight.traffic.R
import com.flight.traffic.data.repository.DefaultCityRepository
import com.flight.traffic.feature.home.HomeScreen
import com.flight.traffic.feature.home.HomeViewModel

internal val LocalOnlineFavorites = staticCompositionLocalOf<FavoriteViewModel?> { null }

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
    val network = Network(City.ZHUHAI.code, "amap")
    val online = viewModel(key = "favorites:$network") { FavoriteViewModel(app.transitRepository, network) }
    CompositionLocalProvider(LocalOnlineFavorites provides online) {
        TrafficNavHost(search, app.searchRepository, app.searchNetwork, nearbySource(app))
    }
}

@Composable
internal fun TrafficNavHost(
    search: SearchViewModel,
    repository: TransitRepository,
    network: Network,
    device: NearbySource? = null,
) {
    val favorites = viewModel(key = "favorites:$network") { FavoriteViewModel(repository, network) }
    val saved by favorites.state.collectAsStateWithLifecycle()
    val online = LocalOnlineFavorites.current ?: favorites
    val onlineSaved by online.state.collectAsStateWithLifecycle()
    val realRepository = (LocalContext.current.applicationContext as FLightTrafficApplication).transitRepository
    val nearby = viewModel(key = "nearby:$network:${device != null}") {
        NearbyViewModel(search.catalog, repository, device)
    }
    val nearbyState by nearby.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val focus = LocalFocusManager.current
    val selected = Tab.entries.find { it.route == entry?.destination?.route } ?: Tab.HOME
    val settings = settingsViewModel()
    val preferences by settings.state.collectAsStateWithLifecycle()
    val home = viewModel { HomeViewModel(DefaultCityRepository(preferences.values.city), createSavedStateHandle()) }
    val input by home.uiState.collectAsStateWithLifecycle()
    val state by search.state.collectAsStateWithLifecycle()
    val searching = entry?.destination?.route == "search"

    fun selectTab(tab: Tab) {
        focus.clearFocus()
        if (selected != tab) {
            nav.navigate(tab.route) {
                popUpTo(Tab.HOME.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    fun openDetail(key: TransitKey, replace: Boolean = false) {
        focus.clearFocus()
        val path = when (key) {
            is RouteKey -> listOf("line", key.network.city, key.network.source, key.id, key.direction)
            is StopKey -> listOf("stop", key.network.city, key.network.source, key.id)
        }
        val current = nav.currentDestination ?: return
        nav.navigate(path.joinToString("/") { Uri.encode(it) }) {
            if (replace) popUpTo(current.id) { inclusive = true }
            launchSingleTop = !replace
        }
    }

    fun openSearch(submitted: Boolean = true) {
        focus.clearFocus()
        if (!searching) nav.navigate("search") { launchSingleTop = true }
        nav.currentBackStackEntry?.savedStateHandle?.set("submitted", submitted)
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

    val density = LocalDensity.current
    val compactKeyboard = LocalWindowInfo.current.containerSize.height < with(density) { 480.dp.roundToPx() } &&
        WindowInsets.ime.getBottom(density) > 0
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!compactKeyboard && Tab.entries.any { it.route == entry?.destination?.route }) NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                        onClick = { selectTab(tab) },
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
            composable(Tab.TRANSFER.route) {
                if (device != null) OnlineTransfer(search.catalog)
                else {
                    val transfer = viewModel { TransferViewModel(search.catalog, saved = createSavedStateHandle()) }
                    TransferScreen(transfer, state.demo)
                }
            }
            composable("nearby") {
                if (device != null) DeviceNearby(nearby) { nav.popBackStack() }
                else NearbyScreen(
                    state = nearbyState,
                    demo = state.demo,
                    onBack = { nav.popBackStack() },
                    onRefresh = nearby::refresh,
                    onStop = { openDetail(it) },
                )
            }
            composable(Tab.SAVED.route) {
                var useOnline by rememberSaveable { mutableStateOf(false) }
                val active = if (useOnline) online else favorites
                Column {
                    if (state.demo && online !== favorites) {
                        TextButton(onClick = { useOnline = !useOnline }) {
                            Text(if (useOnline) "返回演示收藏" else "查看高德收藏（${onlineSaved.routes.size} 条线路 · ${onlineSaved.stops.size} 个站点）")
                        }
                    }
                    FavoriteScreen(
                        state = if (useOnline) onlineSaved else saved,
                        demo = state.demo && !useOnline,
                        onOpen = { openDetail(it) },
                        onRemove = { active.setFavorite(it, false) },
                        onReload = active::reload,
                    )
                }
            }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(
                    state = preferences,
                    model = settings,
                    onPrivacy = { nav.navigate("privacy") },
                    onAbout = { nav.navigate("about") },
                )
            }
            composable("privacy") { InfoScreen(privacy = true, demo = state.demo) { nav.popBackStack() } }
            composable("about") { InfoScreen(privacy = false, demo = state.demo) { nav.popBackStack() } }
            composable(Tab.HOME.route) {
                HomeScreen(
                    state = input,
                    search = state,
                    showRecent = preferences.values.showRecent,
                    nearby = nearbyState,
                    onNearby = {
                        focus.clearFocus()
                        nav.navigate("nearby") { launchSingleTop = true }
                    },
                    favorites = saved,
                    onSaved = { selectTab(Tab.SAVED) },
                    onRoute = { openDetail(it) },
                    onReload = favorites::reload,
                    onHistory = {
                        search.reset()
                        openSearch(submitted = false)
                    },
                    onRepeat = ::repeatSearch,
                    onModeChange = home::selectMode,
                    onQueryChange = home::editQuery,
                    onSearch = ::submit,
                )
            }
            composable("search") { page ->
                LaunchedEffect(page) {
                    if (page.savedStateHandle.get<Boolean>("submitted") == true && search.state.value.results == Results.Idle) {
                        search.submit(input.mode, input.query, record = false)
                    }
                }
                SearchScreen(
                    input = input,
                    state = state,
                    onBack = { nav.popBackStack() },
                    onMode = {
                        if (it != input.mode) {
                            page.savedStateHandle["submitted"] = false
                            search.reset()
                        }
                        home.selectMode(it)
                    },
                    onEdit = {
                        page.savedStateHandle["submitted"] = false
                        search.reset()
                        home.editQuery(it)
                    },
                    onSubmit = ::submit,
                    onDetail = { openDetail(it) },
                    onRepeat = ::repeatSearch,
                    onDelete = search::delete,
                    onClear = search::clear,
                    onReload = search::refresh,
                )
            }
            for (pattern in listOf("line/{city}/{source}/{id}/{direction}", "stop/{city}/{source}/{id}")) {
                composable(pattern) { page ->
                    val args = checkNotNull(page.arguments)
                    fun arg(name: String) = checkNotNull(args.getString(name))
                    val network = Network(arg("city"), arg("source"))
                    val key = args.getString("direction")?.let { RouteKey(network, arg("id"), it) }
                        ?: StopKey(network, arg("id"))
                    val real = network.source == "amap" && online !== favorites
                    val active = if (real) online else favorites
                    val model = viewModel { DetailViewModel(if (real) realRepository else repository, key) }
                    val detail by model.state.collectAsStateWithLifecycle()
                    DetailScreen(
                        state = detail,
                        line = key is RouteKey,
                        favorites = if (real) onlineSaved else saved,
                        onFavorite = { active.setFavorite(key, it) },
                        onReload = active::reload,
                        demo = state.demo && !real,
                        onBack = { nav.popBackStack() },
                        onRetry = model::load,
                        onOpen = { openDetail(it) },
                        onSwitch = { openDetail(it, replace = true) },
                    )
                }
            }
        }
    }
}

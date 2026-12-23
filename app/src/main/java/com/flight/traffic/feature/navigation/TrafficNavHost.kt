package com.flight.traffic.feature.navigation

import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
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
import com.flight.traffic.feature.transfer.TransferPlansScreen
import com.flight.traffic.feature.transfer.TransferMap
import com.flight.traffic.domain.repository.TransitPlan
import com.flight.traffic.feature.transfer.OnlineTransfer
import com.flight.traffic.feature.transfer.TransferViewModel

import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.flight.traffic.feature.settings.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.graphics.luminance
import android.app.Activity
import android.content.ContextWrapper
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.flight.traffic.FLightTrafficApplication
import com.flight.traffic.data.repository.SearchCatalog
import com.flight.traffic.feature.search.SearchScreen
import com.flight.traffic.feature.search.SearchResults
import com.flight.traffic.feature.search.HistoryScreen
import com.flight.traffic.feature.search.SearchViewModel
import androidx.navigation.compose.rememberNavController
import com.flight.traffic.R
import com.flight.traffic.data.repository.DefaultCityRepository
import com.flight.traffic.feature.home.onlineSearch
import com.flight.traffic.feature.home.CityMapEntry
import com.flight.traffic.feature.home.HomeScreen
import com.flight.traffic.feature.home.HomeViewModel

internal val LocalOnlineFavorites = staticCompositionLocalOf<FavoriteViewModel?> { null }

internal enum class Tab(val route: String, val label: Int, val icon: Int, val selectedIcon: Int) {
    HOME("home", R.string.home, R.drawable.ic_home, R.drawable.ic_home_selected),
    SAVED("saved", R.string.saved, R.drawable.ic_favorite, R.drawable.ic_favorite_selected),
    SETTINGS("settings", R.string.settings, R.drawable.ic_settings, R.drawable.ic_settings_selected),
}

internal const val PAGE_SLIDE_MS = 280

internal val LocalPageOverlays = staticCompositionLocalOf<androidx.compose.runtime.MutableState<Int>?> { null }

private fun slideDirection(from: String?, to: String?, popping: Boolean): Int {
    val source = Tab.entries.indexOfFirst { it.route == from }
    val target = Tab.entries.indexOfFirst { it.route == to }
    if (source >= 0 && target >= 0) return target.compareTo(source)
    return if (popping) -1 else 1
}

@Composable
fun TrafficNavHost() {
    val app = LocalContext.current.applicationContext as FLightTrafficApplication
    val search = viewModel {
        SearchViewModel(app.searchRepository, SearchCatalog(app.searchRepository, app.searchNetwork, app.demoMode))
    }
    TrafficNavHost(search, app.searchRepository, app.searchNetwork, nearbySource(app))
}

@Composable
internal fun TrafficNavHost(
    search: SearchViewModel,
    repository: TransitRepository,
    network: Network,
    device: NearbySource? = null,
) {
    val favorites = viewModel(key = "favorites:$network") { FavoriteViewModel(repository, network) }
    val overlays = remember { mutableStateOf(0) }
    CompositionLocalProvider(LocalOnlineFavorites provides favorites, LocalPageOverlays provides overlays) {
        TrafficContent(search, repository, network, device, favorites)
    }
}

@Composable
private fun TrafficContent(
    search: SearchViewModel,
    repository: TransitRepository,
    network: Network,
    device: NearbySource?,
    favorites: FavoriteViewModel,
) {
    val saved by favorites.state.collectAsStateWithLifecycle()
    val selectedPlan = remember(favorites) { mutableStateOf<TransitPlan?>(null) }
    val online = if (search.catalog.demo) null else onlineSearch(repository, search)
    val favoriteAddresses = remember(online, favorites) {
        online?.stationAddress?.let { com.flight.traffic.ui.StationAddressState(it) }
    }
    LaunchedEffect(favoriteAddresses, saved.stops) { favoriteAddresses?.retain(saved.stops) }
    val nearby = viewModel(key = "nearby:$network:${device != null}") {
        NearbyViewModel(search.catalog, repository, device)
    }
    val nearbyState by nearby.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val mapPlan = remember { mutableStateOf<TransitPlan?>(null) }
    fun openPlanMap(plan: TransitPlan) {
        mapPlan.value = plan
        nav.navigate("plan-map") { launchSingleTop = true }
    }
    val entry by nav.currentBackStackEntryAsState()
    val focus = LocalFocusManager.current
    val currentTab = Tab.entries.find { it.route == entry?.destination?.route }
    val lastTab = remember { mutableStateOf(Tab.HOME) }
    if (currentTab != null) SideEffect { lastTab.value = currentTab }
    val selected = currentTab ?: lastTab.value
    val showBar = currentTab != null && LocalPageOverlays.current?.value == 0
    val settings = settingsViewModel()
    val preferences by settings.state.collectAsStateWithLifecycle()
    val home = viewModel { HomeViewModel(DefaultCityRepository(preferences.values.city), createSavedStateHandle()) }
    val input by home.uiState.collectAsStateWithLifecycle()
    val state by search.state.collectAsStateWithLifecycle()
    val historyOpen = entry?.destination?.route == "search/history"
    LaunchedEffect(search, historyOpen) { search.showFullHistory(historyOpen) }

    val view = LocalView.current
    val window = remember(view) {
        generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.window
    }
    val darkIcons = currentTab != Tab.HOME && MaterialTheme.colorScheme.background.luminance() > 0.5f
    SideEffect {
        if (window != null) WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkIcons
    }
    fun selectTab(tab: Tab, fromBarClick: Boolean = false) {
        if (!showBar) return
        focus.clearFocus()
        if (nav.currentDestination?.route != tab.route) {
            nav.navigate(tab.route) {
                popUpTo(Tab.HOME.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            if (fromBarClick && nav.currentDestination?.route == tab.route) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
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

    val submitted = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    fun resetSearch() {
        submitted.value = 0
        search.reset()
    }

    fun runSearch() {
        val current = home.uiState.value
        if (!current.canSearch) return
        submitted.value++
        if (online == null) search.submit(current.mode, current.query)
    }

    fun submit() {
        focus.clearFocus()
        runSearch()
    }

    fun repeatSearch(item: HistoryEntry) {
        home.selectMode(item.kind)
        home.editQuery(item.keyword)
        submit()
    }

    val density = LocalDensity.current
    val compactKeyboard = LocalWindowInfo.current.containerSize.height < with(density) { 480.dp.roundToPx() } &&
        WindowInsets.ime.getBottom(density) > 0
    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Scaffold anchors the slot to the bottom. Keeping the child at its top
            // moves the whole bar by its measured height as the slot collapses.
            if (!compactKeyboard) AnimatedVisibility(
                visible = showBar,
                enter = expandVertically(tween(PAGE_SLIDE_MS), expandFrom = Alignment.Top),
                exit = shrinkVertically(tween(PAGE_SLIDE_MS), shrinkTowards = Alignment.Top),
            ) {
                if (preferences.values.floatingNavigation) {
                    FloatingTabBar(
                        selected = selected,
                        onClick = { selectTab(it, fromBarClick = true) },
                        onCross = { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) },
                        onSnap = { selectTab(it) },
                    )
                } else NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selected == tab,
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                            ),
                            onClick = { selectTab(tab, fromBarClick = true) },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            enterTransition = {
                val direction = slideDirection(initialState.destination.route, targetState.destination.route, false)
                slideInHorizontally(tween(PAGE_SLIDE_MS)) { it * direction }
            },
            exitTransition = {
                val direction = slideDirection(initialState.destination.route, targetState.destination.route, false)
                slideOutHorizontally(tween(PAGE_SLIDE_MS)) { -it * direction }
            },
            popEnterTransition = {
                val direction = slideDirection(initialState.destination.route, targetState.destination.route, true)
                slideInHorizontally(tween(PAGE_SLIDE_MS)) { it * direction }
            },
            popExitTransition = {
                val direction = slideDirection(initialState.destination.route, targetState.destination.route, true)
                slideOutHorizontally(tween(PAGE_SLIDE_MS)) { -it * direction }
            },
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
                .windowInsetsPadding(NavigationBarDefaults.windowInsets.only(WindowInsetsSides.Bottom)),
        ) {
            insetPage("nearby") {
                if (device != null) DeviceNearby(nearby) { nav.popBackStack() }
                else NearbyScreen(
                    state = nearbyState,
                    demo = state.demo,
                    onBack = { nav.popBackStack() },
                    onRefresh = nearby::refresh,
                    onStop = { openDetail(it) },
                )
            }
            insetPage("savedPlan") { page ->
                val plan = selectedPlan.value ?: saved.plans.find { it.itinerary == page.savedStateHandle.get<String>("plan") }
                if (plan != null) {
                    TransferPlansScreen(listOf(plan), { nav.popBackStack() }, ::openPlanMap)
                } else if (!saved.busy) {
                    LaunchedEffect(page) { nav.popBackStack() }
                }
            }
            insetPage("plan-map") { page ->
                val plan = mapPlan.value
                if (plan != null) {
                    TransferMap(plan) { nav.popBackStack() }
                } else {
                    LaunchedEffect(page) { nav.popBackStack() }
                }
            }
            insetPage(Tab.SAVED.route) {
                FavoriteScreen(
                    state = saved,
                    addresses = favoriteAddresses,
                    demo = state.demo,
                    onOpen = { openDetail(it) },
                    onReload = favorites::reload,
                    onPlan = {
                        selectedPlan.value = it
                        nav.navigate("savedPlan") { launchSingleTop = true }
                        nav.currentBackStackEntry?.savedStateHandle?.set("plan", it.itinerary)
                    },
                )
            }
            insetPage(Tab.SETTINGS.route) {
                SettingsScreen(
                    state = preferences,
                    onReload = settings::reload,
                    onOpen = { section -> nav.navigate(section.route) { launchSingleTop = true } },
                    onPrivacy = { nav.navigate("privacy") },
                    onAbout = { nav.navigate("about") },
                )
            }
            for (section in SettingsSection.entries) {
                insetPage(section.route) {
                    val cache = if (section == SettingsSection.DATA && !state.demo) {
                        viewModel { CacheViewModel(repository, network) }
                    } else null
                    SettingsDetail(
                        section, preferences, settings, cache,
                        onThemeStyle = { nav.navigate("theme/style") { launchSingleTop = true } },
                    ) { nav.popBackStack() }
                }
            }
            insetPage("theme/style") {
                ThemeStyleScreen(preferences.values.theme, settings::theme) { nav.popBackStack() }
            }
            insetPage("privacy") { InfoScreen(privacy = true, demo = state.demo) { nav.popBackStack() } }
            insetPage("about") { InfoScreen(privacy = false, demo = state.demo) { nav.popBackStack() } }
            composable(Tab.HOME.route) {
                HomeScreen(
                    city = preferences.values.city.label,
                    onCity = { nav.navigate(SettingsSection.CITY.route) { launchSingleTop = true } },
                    onMap = { nav.navigate("city-map") { launchSingleTop = true } },
                    onTransfer = { nav.navigate("tripPlanner") { launchSingleTop = true } },
                    demo = state.demo,
                    nearby = nearbyState,
                    onNearby = {
                        focus.clearFocus()
                        nav.navigate("nearby") { launchSingleTop = true }
                    },
                    onSearch = {
                        resetSearch()
                        nav.navigate("search") { launchSingleTop = true }
                    },
                )
            }
            insetPage("city-map") {
                CityMapEntry { nav.popBackStack() }
            }
            insetPage("tripPlanner") { page ->
                val homeEntry = remember(page) { nav.getBackStackEntry(Tab.HOME.route) }
                val back: () -> Unit = { nav.popBackStack() }
                CompositionLocalProvider(LocalViewModelStoreOwner provides homeEntry) {
                    if (device != null) OnlineTransfer(search.catalog, back, ::openPlanMap)
                    else {
                        val transfer = viewModel { TransferViewModel(search.catalog, saved = createSavedStateHandle()) }
                        TransferScreen(transfer, state.demo, back)
                    }
                }
            }
            insetPage("search") { page ->
                val scope = rememberCoroutineScope()
                val pending = remember { mutableStateOf<Job?>(null) }
                SearchScreen(
                    showRecent = preferences.values.showRecent,
                    input = input,
                    state = state,
                    onBack = { nav.popBackStack() },
                    onMode = {
                        if (it != home.uiState.value.mode) {
                            pending.value?.cancel()
                            resetSearch()
                            home.selectMode(it)
                            runSearch()
                        }
                    },
                    onEdit = { text ->
                        pending.value?.cancel()
                        resetSearch()
                        home.editQuery(text)
                        if (text.isNotBlank()) {
                            pending.value = scope.launch {
                                delay(if (online == null) 180L else 300L)
                                if (nav.currentBackStackEntry == page) runSearch()
                            }
                        }
                    },
                    onSubmit = {
                        pending.value?.cancel()
                        if (submitted.value == 0) submit() else focus.clearFocus()
                    },
                    onRepeat = { item ->
                        pending.value?.cancel()
                        scope.launch {
                            val target = search.catalog.recentTarget(item)
                            if (nav.currentBackStackEntry == page) {
                                if (target != null) openDetail(target) else repeatSearch(item)
                            }
                        }
                    },
                    onAllHistory = {
                        focus.clearFocus()
                        nav.navigate("search/history") { launchSingleTop = true }
                    },
                    onReload = search::refresh,
                    results = if (submitted.value == 0) null else {
                        {
                            if (online != null) {
                                online.InlineResults(input.mode, input.query, submitted.value)
                            } else {
                                LaunchedEffect(page) {
                                    if (search.state.value.results == Results.Idle) search.submit(input.mode, input.query)
                                }
                                SearchResults(state, ::submit) { result ->
                                    val kind = if (result.key is RouteKey) SearchKind.ROUTE else SearchKind.STOP
                                    search.recordViewed(kind, result.title, result.key)
                                    openDetail(result.key)
                                }
                            }
                        }
                    },
                )
            }
            insetPage("search/history") {
                HistoryScreen(
                    city = input.city,
                    state = state,
                    onBack = { nav.popBackStack() },
                    onRepeat = {
                        nav.popBackStack()
                        repeatSearch(it)
                    },
                    onDelete = search::delete,
                    onClear = search::clear,
                    onReload = search::refresh,
                    onMoreHistory = search::loadMoreHistory,
                )
            }
            for (pattern in listOf("line/{city}/{source}/{id}/{direction}", "stop/{city}/{source}/{id}")) {
                insetPage(pattern) { page ->
                    val args = checkNotNull(page.arguments)
                    fun arg(name: String) = checkNotNull(args.getString(name))
                    val network = Network(arg("city"), arg("source"))
                    val key = args.getString("direction")?.let { RouteKey(network, arg("id"), it) }
                        ?: StopKey(network, arg("id"))
                    if (online != null) {
                        online.SavedPage(key) { nav.popBackStack() }
                        return@insetPage
                    }
                    val model = viewModel { DetailViewModel(repository, key) }
                    val detail by model.state.collectAsStateWithLifecycle()
                    DetailScreen(
                        state = detail,
                        line = key is RouteKey,
                        favorites = saved,
                        onFavorite = { favorites.setFavorite(key, it) },
                        onReload = favorites::reload,
                        demo = state.demo,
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

// Apply the top inset per destination so sliding away from home never shifts either page.
private fun NavGraphBuilder.insetPage(route: String, content: @Composable (NavBackStackEntry) -> Unit) {
    composable(route) { entry ->
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
            val headerBottom = remember { androidx.compose.runtime.mutableIntStateOf(0) }
            CompositionLocalProvider(com.flight.traffic.ui.LocalHeaderBottom provides headerBottom) {
                content(entry)
            }
        }
    }
}

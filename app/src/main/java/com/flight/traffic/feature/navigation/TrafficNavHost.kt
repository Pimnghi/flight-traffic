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
import androidx.navigation.compose.dialog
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
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val focus = LocalFocusManager.current
    val selected = Tab.entries.find { it.route == entry?.destination?.route } ?: Tab.HOME
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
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
                val model = viewModel { HomeViewModel(DefaultCityRepository()) }
                val state by model.uiState.collectAsStateWithLifecycle()
                HomeScreen(
                    state = state,
                    onModeChange = model::selectMode,
                    onQueryChange = model::editQuery,
                    onSearch = { nav.navigate("search_info") { launchSingleTop = true } },
                )
            }
            dialog("search_info") {
                AlertDialog(
                    onDismissRequest = { nav.popBackStack() },
                    title = { Text(stringResource(R.string.search_unavailable)) },
                    text = { Text(stringResource(R.string.search_explanation)) },
                    confirmButton = {
                        TextButton(onClick = { nav.popBackStack() }) {
                            Text(stringResource(R.string.back_home))
                        }
                    },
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

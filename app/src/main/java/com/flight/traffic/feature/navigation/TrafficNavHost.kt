package com.flight.traffic.feature.navigation

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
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

@Composable
fun TrafficNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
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

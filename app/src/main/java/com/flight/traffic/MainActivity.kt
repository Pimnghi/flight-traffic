package com.flight.traffic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flight.traffic.domain.model.MapStyle
import com.flight.traffic.domain.model.ThemeMode
import com.flight.traffic.feature.settings.settingsViewModel
import com.flight.traffic.feature.navigation.TrafficNavHost
import com.flight.traffic.ui.theme.FLightTrafficTheme

internal val LocalMapStyle = androidx.compose.runtime.staticCompositionLocalOf { MapStyle.BUS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsViewModel().state.collectAsStateWithLifecycle()
            if (!settings.loaded) return@setContent
            val dark = when (settings.values.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightNavigationBars = !dark
                }
            }
            FLightTrafficTheme(
                darkTheme = dark,
                pureBlack = settings.values.pureBlack,
                dynamicColor = settings.values.dynamicColor,
                presetColor = settings.values.presetColor,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(LocalMapStyle provides settings.values.mapStyle) {
                    TrafficNavHost()
                }
            }
        }
    }
}

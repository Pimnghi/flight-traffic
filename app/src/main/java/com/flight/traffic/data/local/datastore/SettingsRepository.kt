package com.flight.traffic.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.flight.traffic.domain.model.AppSettings
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.MapStyle
import com.flight.traffic.domain.model.ThemeMode
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

private val Context.settingsStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.settingsStore)

    private val city = stringPreferencesKey("default_city")
    private val theme = stringPreferencesKey("theme_mode")
    private val pureBlack = booleanPreferencesKey("pure_black")
    private val dynamicColor = booleanPreferencesKey("dynamic_color")
    private val presetColor = intPreferencesKey("preset_color_argb")
    private val floatingNavigation = booleanPreferencesKey("floating_navigation")
    private val recent = booleanPreferencesKey("show_recent")
    private val mapStyle = stringPreferencesKey("map_style")
    private val mapStops = booleanPreferencesKey("show_map_stops")

    val settings = store.data.onStart {
        store.edit {
            if (it[city] == null) it[city] = City.ZHUHAI.code
            it.remove(intPreferencesKey("custom_color_argb"))
        }
    }.map { values ->
        AppSettings(
            city = City.entries.find { it.code == values[city] } ?: City.ZHUHAI,
            theme = ThemeMode.entries.find { it.name == values[theme] } ?: ThemeMode.SYSTEM,
            floatingNavigation = values[floatingNavigation] ?: false,
            pureBlack = values[pureBlack] ?: false,
            showRecent = values[recent] ?: true,
            mapStyle = MapStyle.entries.find { it.name == values[mapStyle] } ?: MapStyle.BUS,
            showMapStops = values[mapStops] ?: true,
            dynamicColor = values[dynamicColor] ?: true,
            presetColor = values[presetColor] ?: AppSettings.DEFAULT_PRESET,
        )
    }

    suspend fun setCity(selected: City) {
        store.edit { it[city] = selected.code }
    }

    suspend fun setMapStyle(style: MapStyle) {
        store.edit { it[mapStyle] = style.name }
    }

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[theme] = mode.name }
    }

    suspend fun setPureBlack(enabled: Boolean) {
        store.edit { it[pureBlack] = enabled }
    }

    suspend fun setThemeColor(argb: Int?) {
        store.edit {
            it[dynamicColor] = argb == null
            if (argb != null) it[presetColor] = argb
        }
    }

    suspend fun setFloatingNavigation(enabled: Boolean) {
        store.edit { it[floatingNavigation] = enabled }
    }

    suspend fun setRecent(enabled: Boolean) {
        store.edit { it[recent] = enabled }
    }

    suspend fun setMapStops(enabled: Boolean) {
        store.edit { it[mapStops] = enabled }
    }
}

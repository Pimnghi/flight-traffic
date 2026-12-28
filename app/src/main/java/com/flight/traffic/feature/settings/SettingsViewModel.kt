package com.flight.traffic.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.AppSettings
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.MapStyle
import com.flight.traffic.domain.model.ThemeMode
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsState(
    val values: AppSettings = AppSettings(),
    val loaded: Boolean = false,
    val failed: Boolean = false,
)

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    private val mutable = MutableStateFlow(SettingsState())
    val state = mutable.asStateFlow()
    private var observer: Job? = null

    init {
        reload()
    }

    fun reload() {
        observer?.cancel()
        observer = viewModelScope.launch {
            repository.settings.catch { error ->
                if (error !is IOException) throw error
                mutable.update { it.copy(loaded = true, failed = true) }
            }.collect { mutable.value = SettingsState(it, loaded = true) }
        }
    }

    fun city(selected: City) = save { repository.setCity(selected) }
    fun mapStyle(style: MapStyle) = save { repository.setMapStyle(style) }
    fun theme(mode: ThemeMode) = save { repository.setTheme(mode) }
    fun themeColor(argb: Int?) = save { repository.setThemeColor(argb) }
    fun floatingNavigation(enabled: Boolean) = save { repository.setFloatingNavigation(enabled) }
    fun pureBlack(enabled: Boolean) = save { repository.setPureBlack(enabled) }
    fun recent(show: Boolean) = save { repository.setRecent(show) }
    fun mapStops(show: Boolean) = save { repository.setMapStops(show) }

    private fun save(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (_: IOException) {
                mutable.update { it.copy(failed = true) }
            }
        }
    }
}

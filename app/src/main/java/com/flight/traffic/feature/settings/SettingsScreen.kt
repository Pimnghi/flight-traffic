package com.flight.traffic.feature.settings

import com.flight.traffic.ui.BackButton
import com.flight.traffic.ui.MenuChevron
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.R
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.ThemeMode
import com.flight.traffic.domain.model.City
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.TrafficHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun settingsViewModel(): SettingsViewModel {
    val app = LocalContext.current.applicationContext
    return viewModel { SettingsViewModel(SettingsRepository(app)) }
}

internal enum class SettingsSection(val route: String, val title: Int, val icon: Int) {
    CITY("settings/city", R.string.settings_city, R.drawable.ic_pin),
    THEME("theme", R.string.theme_style, R.drawable.ic_brush),
    TRAVEL("settings/travel", R.string.travel, R.drawable.ic_bus),
    MAP("settings/map", R.string.settings_map, R.drawable.ic_map),
    DATA("settings/data", R.string.settings_data, R.drawable.ic_data),
}

@Composable
internal fun SettingsScreen(
    state: SettingsState,
    onReload: () -> Unit,
    onOpen: (SettingsSection) -> Unit,
    onPrivacy: () -> Unit,
    onAbout: () -> Unit,
) {
    val values = state.values
    SettingsColumn {
        PageTitle(R.string.settings)
        if (state.failed) SettingsError(onReload)
        SettingsSection.entries.forEach { section ->
            Surface(shape = MaterialTheme.shapes.large) {
                LinkRow(
                    label = section.title,
                    icon = section.icon,
                    summary = if (section == SettingsSection.CITY) values.city.label else null,
                    onOpen = { onOpen(section) },
                )
            }
        }
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                LinkRow(R.string.privacy, R.drawable.ic_privacy, onOpen = onPrivacy)
                HorizontalDivider(Modifier.padding(horizontal = 18.dp))
                LinkRow(R.string.about, R.drawable.ic_info, onOpen = onAbout)
            }
        }
    }
}

@Composable
private fun SettingsError(reload: () -> Unit) {
    Text(stringResource(R.string.settings_failure), color = MaterialTheme.colorScheme.error)
    TextButton(onClick = reload) { Text(stringResource(R.string.reload)) }
}

@Composable
internal fun SettingsDetail(
    section: SettingsSection,
    state: SettingsState,
    model: SettingsViewModel,
    cache: CacheViewModel?,
    back: () -> Unit,
) {
    val values = state.values
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(section.title), back)
        SettingsColumn {
            if (state.failed) SettingsError(model::reload)
            when (section) {
                SettingsSection.CITY -> {
                    Hint(R.string.city_only)
                    Surface(shape = MaterialTheme.shapes.large) {
                        Column(Modifier.selectableGroup()) {
                            City.entries.forEach { city ->
                                val selected = values.city == city
                                Row(
                                    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                                        model.city(city)
                                        back()
                                    }.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(city.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    RadioButton(selected, onClick = null)
                                }
                            }
                        }
                    }
                }
                SettingsSection.THEME -> {
                    Heading(R.string.theme_mode)
                    ThemeModeSelector(values.theme, model::theme)
                    Surface(shape = MaterialTheme.shapes.large) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Heading(R.string.theme_color)
                            ColorSelector(values, model::themeColor)
                        }
                    }
                    Preference(
                        R.string.floating_navigation, R.string.floating_navigation_help,
                        values.floatingNavigation, model::floatingNavigation,
                    )
                }
                SettingsSection.TRAVEL -> Preference(
                    R.string.show_recent, R.string.recent_help, values.showRecent, model::recent,
                )
                SettingsSection.MAP -> Preference(
                    R.string.map_stops, R.string.map_help, values.showMapStops, model::mapStops,
                )
                SettingsSection.DATA -> {
                    if (cache == null) Hint(R.string.settings_demo_cache) else CacheSettings(cache)
                }
            }
        }
    }
}

@Composable
private fun SettingsColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun Preference(title: Int, hint: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Heading(title)
                Hint(hint)
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun LinkRow(label: Int, icon: Int, summary: String? = null, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Heading(label)
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        MenuChevron()
    }
}

@Composable
private fun Heading(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Hint(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun InfoScreen(privacy: Boolean, demo: Boolean, back: () -> Unit) {
    SettingsColumn {
        BackButton(back)
        if (privacy) {
            Text(stringResource(R.string.privacy), style = MaterialTheme.typography.headlineLarge)
            Heading(R.string.privacy_local)
            Hint(R.string.privacy_local_text)
            Heading(R.string.privacy_location)
            Hint(R.string.privacy_location_text)
            Heading(R.string.privacy_manage)
            Hint(R.string.privacy_manage_text)
        } else {
            val app = LocalContext.current.applicationContext
            val version by produceState<String?>(null, app) {
                value = withContext(Dispatchers.IO) {
                    try {
                        val info = app.packageManager.getPackageInfo(app.packageName, 0)
                        app.getString(R.string.version_label, info.versionName.orEmpty(), PackageInfoCompat.getLongVersionCode(info))
                    } catch (_: PackageManager.NameNotFoundException) {
                        app.getString(R.string.version_missing)
                    }
                }
            }
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            version?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (demo) Heading(R.string.demo_notice)
            Hint(R.string.app_summary)
        }
    }
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@Composable
private fun ThemeModeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                icon = {},
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text(stringResource(mode.label())) }
        }
    }
}

package com.flight.traffic.feature.settings

import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.R
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun settingsViewModel(): SettingsViewModel {
    val app = LocalContext.current.applicationContext
    return viewModel { SettingsViewModel(SettingsRepository(app)) }
}

@Composable
internal fun SettingsScreen(
    cache: CacheViewModel?,
    state: SettingsState,
    model: SettingsViewModel,
    onTheme: () -> Unit,
    onPrivacy: () -> Unit,
    onAbout: () -> Unit,
) {
    val values = state.values
    SettingsColumn {
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineLarge)
        if (state.failed) {
            Text(stringResource(R.string.settings_failure), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = model::reload) { Text(stringResource(R.string.reload)) }
        }
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Heading(R.string.settings_city)
                        Hint(R.string.city_only)
                    }
                    Text(values.city.label, color = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider()
                Heading(R.string.theme_mode)
                ThemeModeSelector(values.theme, model::theme)
                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onTheme).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PalettePreview(MaterialTheme.colorScheme, false, Modifier.size(40.dp))
                    Column(Modifier.weight(1f)) {
                        Heading(R.string.theme_color)
                        Text(currentColorName(values), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("›")
                }
            }
        }
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                Preference(R.string.show_recent, R.string.recent_help, values.showRecent, model::recent)
                HorizontalDivider(Modifier.padding(horizontal = 18.dp))
                Preference(R.string.map_stops, R.string.map_help, values.showMapStops, model::mapStops)
            }
        }
        if (cache != null) CacheSettings(cache)
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                LinkRow(R.string.privacy, onPrivacy)
                HorizontalDivider(Modifier.padding(horizontal = 18.dp))
                LinkRow(R.string.about, onAbout)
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

@Composable
private fun LinkRow(label: Int, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(18.dp)) {
        Heading(label)
        Spacer(Modifier.weight(1f))
        Text("›")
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
        TextButton(onClick = back) { Text(stringResource(R.string.detail_back)) }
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

@Composable
internal fun ThemeModeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            val label = when (mode) {
                ThemeMode.SYSTEM -> R.string.theme_system
                ThemeMode.LIGHT -> R.string.theme_light
                ThemeMode.DARK -> R.string.theme_dark
            }
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                icon = {},
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) { Text(stringResource(label)) }
        }
    }
}

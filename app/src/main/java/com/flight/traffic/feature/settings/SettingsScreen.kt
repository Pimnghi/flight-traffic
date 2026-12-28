package com.flight.traffic.feature.settings

import com.flight.traffic.ui.MenuChevron
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import com.flight.traffic.ui.secondaryScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.flight.traffic.ui.cardRow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flight.traffic.R
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.MapStyle
import com.flight.traffic.domain.model.ThemeMode
import com.flight.traffic.ui.PageTitle
import com.flight.traffic.ui.SecondaryContentPadding
import com.flight.traffic.ui.TrafficHeader
import androidx.compose.foundation.shape.RoundedCornerShape
import com.flight.traffic.ui.theme.sectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun settingsViewModel(): SettingsViewModel {
    val app = LocalContext.current.applicationContext
    return viewModel { SettingsViewModel(SettingsRepository(app)) }
}

internal enum class SettingsSection(val route: String, val title: Int, val icon: Int) {
    CITY("settings/city", R.string.settings_city, R.drawable.ic_city),
    THEME("theme", R.string.theme_style, R.drawable.ic_palette),
    SEARCH("settings/travel", R.string.search_title, R.drawable.ic_search),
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
    SettingsColumn(primary = true) {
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
    onThemeStyle: () -> Unit,
    onMapStyle: () -> Unit,
    back: () -> Unit,
) {
    val values = state.values
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (section == SettingsSection.CITY) {
            CityPicker(values.city, back, error = { if (state.failed) SettingsError(model::reload) }, onSelect = model::city)
            return@Column
        }
        TrafficHeader(stringResource(section.title), back)
        SettingsColumn(spacing = SettingsGroupGap) {
            if (state.failed) SettingsError(model::reload)
            when (section) {
                SettingsSection.CITY -> Unit
                SettingsSection.THEME -> {
                    Column {
                        Surface(shape = MaterialTheme.shapes.large) {
                            Column {
                                Box(Modifier.clickable(onClick = onThemeStyle)) {
                                    SettingValueRow(
                                        stringResource(R.string.theme_mode),
                                        stringResource(values.theme.label()),
                                    ) { SettingsChevron() }
                                }
                                HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                                PreferenceRow(R.string.pure_black, values.pureBlack, model::pureBlack)
                            }
                        }
                        CardNote(stringResource(R.string.pure_black_help))
                    }
                    SettingsGroup(R.string.theme_color) {
                        Surface(shape = MaterialTheme.shapes.large) {
                            Box(Modifier.fillMaxWidth().padding(SettingsTextInset)) {
                                ColorSelector(values, model::themeColor)
                            }
                        }
                    }
                    Preference(
                        R.string.floating_navigation, R.string.floating_navigation_help,
                        values.floatingNavigation, model::floatingNavigation,
                    )
                }
                SettingsSection.SEARCH -> Preference(
                    R.string.show_recent, R.string.recent_help, values.showRecent, model::recent,
                )
                SettingsSection.MAP -> {
                    Surface(shape = MaterialTheme.shapes.large) {
                        Box(Modifier.clickable(onClick = onMapStyle)) {
                            SettingValueRow(
                                stringResource(R.string.map_style),
                                stringResource(values.mapStyle.label()),
                            ) { SettingsChevron() }
                        }
                    }
                    Preference(
                        R.string.map_stops, R.string.map_help, values.showMapStops, model::mapStops,
                    )
                }
                SettingsSection.DATA -> {
                    if (cache == null) Hint(R.string.settings_demo_cache) else CacheSettings(cache)
                }
            }
        }
    }
}

internal val SettingsTextInset = 18.dp
internal val SettingsIconSize = 20.dp
internal val SettingsGroupGap = 24.dp
internal val SettingsNoteGap = 8.dp

@Composable
internal fun SettingsGroup(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SettingsNoteGap)) {
        Text(
            stringResource(title), Modifier.padding(horizontal = SettingsTextInset),
            style = MaterialTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
private fun SettingsColumn(
    primary: Boolean = false,
    spacing: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth()
                .then(if (primary) Modifier.verticalScroll(rememberScrollState()) else Modifier.secondaryScroll())
                .padding(if (primary) PaddingValues(16.dp) else SecondaryContentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
private fun Preference(title: Int, hint: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column {
        Surface(shape = MaterialTheme.shapes.large) {
            PreferenceRow(title, checked, onChange)
        }
        CardNote(stringResource(hint))
    }
}

@Composable
private fun PreferenceRow(title: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .cardRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun CardNote(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text, Modifier.padding(horizontal = SettingsTextInset).padding(top = SettingsNoteGap),
        style = MaterialTheme.typography.bodySmall, color = color,
    )
}

@Composable
internal fun SettingValueRow(
    label: String,
    value: String,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().cardRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        ) {
            Text(
                value, Modifier.weight(1f, fill = false),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            trailing()
        }
    }
}

@Composable
internal fun LinkRow(label: Int, icon: Int, summary: String? = null, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).cardRow(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(SettingsIconSize), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(label), style = MaterialTheme.typography.sectionTitle)
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
        ) {
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            val style = MaterialTheme.typography.bodyLarge
            if (summary != null) {
                Text(
                    summary, Modifier.weight(1f, fill = false), style = style, color = color,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            SettingsChevron()
        }
    }
}

@Composable
internal fun SettingsChevron() {
    val style = MaterialTheme.typography.bodyLarge
    MenuChevron(
        modifier = Modifier.size(with(LocalDensity.current) { style.fontSize.toDp() }),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Heading(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.sectionTitle)
}

@Composable
private fun Hint(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun AmapPolicyLink(inline: Boolean = false) {
    val uri = LocalUriHandler.current
    val url = stringResource(R.string.amap_policy_url)
    var failed by remember { mutableStateOf(false) }
    val label = if (failed) url else stringResource(R.string.amap_policy)
    val open = { failed = runCatching { uri.openUri(url) }.isFailure }
    if (inline) {
        Text(
            text = label,
            modifier = Modifier.clickable(interactionSource = null, indication = null, onClick = open),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    } else {
        TextButton(onClick = open) { Text(label) }
    }
}

@Composable
internal fun InfoScreen(
    privacy: Boolean,
    demo: Boolean,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(if (privacy) R.string.privacy else R.string.about), back)
        if (privacy) {
            SettingsColumn {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = SettingsTextInset),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Heading(R.string.privacy_local)
                    Hint(R.string.privacy_local_text)
                    Heading(R.string.privacy_location)
                    Hint(R.string.privacy_location_text)
                    Hint(R.string.nearby_privacy_text)
                    Heading(R.string.transfer_privacy)
                    Hint(R.string.transfer_privacy_text)
                    AmapPolicyLink(inline = true)
                    Heading(R.string.privacy_manage)
                    Hint(R.string.privacy_manage_text)
                }
            }
            return@Column
        }
        SettingsColumn(spacing = SettingsGroupGap) {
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
            AppIntroduction()
            Column {
                Surface(shape = MaterialTheme.shapes.large) {
                    SettingValueRow(stringResource(R.string.version_title), version ?: "…")
                }
                if (demo) CardNote(stringResource(R.string.demo_notice))
            }
            Surface(shape = MaterialTheme.shapes.large) {
                Column {
                    GitHubRow(R.string.about_developer, "Pimnghi", "https://github.com/Pimnghi")
                    HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                    GitHubRow(R.string.about_repository, "flight-traffic", "https://github.com/Pimnghi/flight-traffic")
                }
            }
        }
    }
}

@Composable
private fun AppIntroduction() {
    Surface(shape = MaterialTheme.shapes.large) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = SettingsTextInset, vertical = 24.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            // Draw the launcher layers directly so the device's icon mask cannot force a circle.
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(108.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.sectionTitle, fontSize = 20.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.app_summary),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
private fun GitHubRow(label: Int, name: String, url: String) {
    val handler = LocalUriHandler.current
    var failed by remember(url) { mutableStateOf(false) }
    Box(Modifier.clickable(role = Role.Button) {
        failed = runCatching { handler.openUri(url) }.isFailure
    }) {
        SettingValueRow(stringResource(label), if (failed) url else name) { SettingsChevron() }
    }
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun MapStyle.label() = when (this) {
    MapStyle.NORMAL -> R.string.map_style_normal
    MapStyle.SATELLITE -> R.string.map_style_satellite
    MapStyle.NIGHT -> R.string.map_style_night
    MapStyle.NAVI -> R.string.map_style_navi
    MapStyle.BUS -> R.string.map_style_bus
    MapStyle.NAVI_NIGHT -> R.string.map_style_navi_night
}

@Composable
internal fun MapStyleScreen(selected: MapStyle, onSelect: (MapStyle) -> Unit, back: () -> Unit) {
    StyleOptions(R.string.map_style, MapStyle.entries, selected, MapStyle::label, onSelect, back)
}

@Composable
internal fun ThemeStyleScreen(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, back: () -> Unit) {
    StyleOptions(R.string.theme_style_title, ThemeMode.entries, selected, ThemeMode::label, onSelect, back)
}

@Composable
private fun <T> StyleOptions(
    title: Int,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TrafficHeader(stringResource(title), back)
        SettingsColumn {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.selectableGroup()) {
                    options.forEachIndexed { index, mode ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = SettingsTextInset))
                        Row(
                            Modifier.fillMaxWidth().selectable(mode == selected, role = Role.RadioButton) {
                                if (mode != selected) onSelect(mode)
                            }.cardRow(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(label(mode)), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            RadioButton(selected = mode == selected, onClick = null)
                        }
                    }
                }
            }
        }
    }
}

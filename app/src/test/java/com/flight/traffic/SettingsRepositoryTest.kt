package com.flight.traffic

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferencesSerializer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.AppSettings
import com.flight.traffic.domain.model.MapStyle
import com.flight.traffic.domain.model.ThemeMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun preferencesPersistAcrossReopen() = runBlocking {
        val file = folder.root.resolve("test.preferences_pb")
        suspend fun open(block: suspend (SettingsRepository) -> Unit) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                // Windows JVM File.renameTo can fail when replacing an existing preferences file.
                val store = if (java.io.File.separatorChar == '\\') {
                    val storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) { file.toOkioPath() }
                    PreferenceDataStoreFactory.create(storage = storage, scope = scope)
                } else {
                    PreferenceDataStoreFactory.create(scope = scope) { file }
                }
                block(SettingsRepository(store))
            } finally {
                scope.coroutineContext.job.cancelAndJoin()
            }
        }
        open {
            assertEquals(AppSettings(), it.settings.first())
            it.setMapStyle(MapStyle.SATELLITE)
            it.setTheme(ThemeMode.DARK)
            it.setPureBlack(true)
            it.setThemeColor(0xFFC94373.toInt())
            it.setFloatingNavigation(true)
            it.setRecent(false)
            it.setMapStops(false)
        }
        open {
            val stored = it.settings.first()
            assertEquals(
                AppSettings(
                    mapStyle = MapStyle.SATELLITE,
                    theme = ThemeMode.DARK, showRecent = false, showMapStops = false,
                    floatingNavigation = true,
                    pureBlack = true,
                    dynamicColor = false, presetColor = 0xFFC94373.toInt(),
                ),
                stored,
            )
            it.setTheme(ThemeMode.LIGHT)
            assertEquals(stored.copy(theme = ThemeMode.LIGHT), it.settings.first())
            it.setThemeColor(null)
            assertEquals(stored.copy(theme = ThemeMode.LIGHT, dynamicColor = true), it.settings.first())
        }
        open {
            val restored = it.settings.first()
            assertEquals(true, restored.dynamicColor)
            assertEquals(0xFFC94373.toInt(), restored.presetColor)
            it.setThemeColor(restored.presetColor)
            assertEquals(restored.copy(dynamicColor = false), it.settings.first())
        }
    }
}

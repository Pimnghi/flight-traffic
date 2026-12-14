package com.flight.traffic

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.flight.traffic.data.local.datastore.SettingsRepository
import com.flight.traffic.domain.model.AppSettings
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
                block(SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file }))
            } finally {
                scope.coroutineContext.job.cancelAndJoin()
            }
        }
        open {
            assertEquals(AppSettings(), it.settings.first())
            it.setTheme(ThemeMode.DARK)
            it.setRecent(false)
            it.setMapStops(false)
        }
        open {
            val stored = it.settings.first()
            assertEquals(AppSettings(theme = ThemeMode.DARK, showRecent = false, showMapStops = false), stored)
            it.setTheme(ThemeMode.LIGHT)
            assertEquals(stored.copy(theme = ThemeMode.LIGHT), it.settings.first())
        }
    }
}

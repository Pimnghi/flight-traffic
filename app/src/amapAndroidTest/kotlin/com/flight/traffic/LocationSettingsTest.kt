package com.flight.traffic

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import com.flight.traffic.feature.nearby.openLocationSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSettingsTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    private fun intercepted(launch: (Intent) -> Unit) = object : ContextWrapper(app) {
        override fun startActivity(intent: Intent) = launch(intent)
    }

    @Test
    fun permissionAndDeviceSettingsUseDifferentTargets() {
        assertTrue(openLocationSettings(intercepted {
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, it.action)
            assertEquals("package:${app.packageName}", it.dataString)
        }, permission = true))
        assertTrue(openLocationSettings(intercepted {
            assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, it.action)
            assertNull(it.data)
        }, permission = false))
    }

    @Test
    fun unavailableSettingsAllowManualFallback() {
        assertFalse(openLocationSettings(intercepted { throw ActivityNotFoundException() }, false))
        assertFalse(openLocationSettings(intercepted { throw SecurityException() }, true))
    }
}

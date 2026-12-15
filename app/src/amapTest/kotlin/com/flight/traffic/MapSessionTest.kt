package com.flight.traffic

import androidx.lifecycle.LifecycleOwner
import com.flight.traffic.feature.home.MapSession
import org.junit.Assert.assertEquals
import org.junit.Test

class MapSessionTest {
    private val owner = object : LifecycleOwner {
        override val lifecycle get() = error("No registry needed for direct callbacks")
    }
    private val events = mutableListOf<String>()
    private val session = MapSession({ events += "resume" }, { events += "pause" }, { events += "destroy" })

    @Test
    fun disposalWhileVisiblePausesBeforeDestroyAndIgnoresLateCallbacks() {
        session.onResume(owner)
        session.close()
        session.onPause(owner)
        session.onDestroy(owner)
        session.onResume(owner)
        assertEquals(listOf("resume", "pause", "destroy"), events)
    }

    @Test
    fun backgroundThenActivityDestructionDoesNotPauseTwice() {
        session.onResume(owner)
        session.onPause(owner)
        session.onResume(owner)
        session.onPause(owner)
        session.onDestroy(owner)
        session.close()
        assertEquals(listOf("resume", "pause", "resume", "pause", "destroy"), events)
    }

    @Test
    fun failedCreationDoesNotPauseAnInactiveView() {
        session.close()
        assertEquals(listOf("destroy"), events)
    }
}

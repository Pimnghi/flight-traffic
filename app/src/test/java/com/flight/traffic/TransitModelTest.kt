package com.flight.traffic

import com.flight.traffic.domain.model.*
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TransitModelTest {
    private val network = Network("test", "fixture")
    private val key = RouteKey(network, "1", "out")

    @Test
    fun identityIncludesDirectionCityAndSource() {
        assertNotEquals(key, key.copy(direction = "back"))
        assertNotEquals(key, key.copy(network = network.copy(city = "other")))
        assertNotEquals(key, key.copy(network = network.copy(source = "other")))
        assertThrows(IllegalArgumentException::class.java) { key.copy(id = " ") }
    }

    @Test
    fun coordinatesMustBePairedAndValid() {
        val stop = BusStop(StopKey(network, "1"), "测试站", 0)
        assertThrows(IllegalArgumentException::class.java) { stop.copy(latitude = 1.0) }
        assertThrows(IllegalArgumentException::class.java) { stop.copy(latitude = 91.0, longitude = 0.0) }
    }

    @Test
    fun rejectsCrossNetworkStops() {
        val stop = BusStop(StopKey(network.copy(city = "other"), "1"), "测试站", 0)
        assertThrows(IllegalArgumentException::class.java) {
            RouteDetail(BusRoute(key, "测试线", 0), listOf(stop))
        }
    }
}

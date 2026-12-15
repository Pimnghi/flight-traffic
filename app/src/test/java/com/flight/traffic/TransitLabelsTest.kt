package com.flight.traffic

import com.flight.traffic.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class TransitLabelsTest {
    private val network = Network("440400", "fixture")
    private val route = BusRoute(RouteKey(network, "1", "out"), "测试线路", 1, fare = "1 元")

    @Test
    fun normalizeOnlyNumberedRouteSpacing() {
        assertEquals("K1路", " ｋ　１ 路 ".routeKeyword())
        assertEquals("旅游 专线", "旅游 专线".routeKeyword())
        assertEquals("Z11", "ｚ１１".routeKeyword())
    }

    @Test
    fun inferOvernightOnlyWithTwoValidTimes() {
        val day = route.copy(firstBus = "06:20", lastBus = "00:25")
        assertEquals("00:25（可能次日）", day.lastLabel)
        assertEquals("00:25", day.copy(firstBus = null).lastLabel)
        assertEquals("06:20", day.copy(lastBus = "06:20").lastLabel)
        assertEquals("22:40", day.copy(lastBus = "22:40").lastLabel)
        assertNull(day.copy(lastBus = "  ").lastLabel)
    }

    @Test
    fun regionHintDoesNotChangeStoredFare() {
        val other = route.copy(destination = "澳門大學總站")
        assertEquals("币种待核实", other.fareLabel)
        assertEquals("1 元", other.fare)
        assertEquals("1 元", route.fareLabel)
        assertNull(route.copy(fare = " ").fareLabel)
    }

    @Test
    fun repeatedTerminusKeepsOrderedLandmarksAndSeparateIds() {
        val stops = listOf("香洲", "甲", "乙", "香洲").mapIndexed { index, name ->
            BusStop(StopKey(network, index.toString()), name, 1)
        }
        val loop = route.copy(origin = "香洲", destination = "香洲")
        assertEquals("香洲 · 首尾同站", loop.directionLabel())
        assertEquals("经 甲 → 乙", RouteDetail(loop, stops).viaLabel())
        assertEquals(setOf("香洲"), stops.duplicateNames())
        assertNull(RouteDetail(route, stops).viaLabel())
    }
}

package com.flight.traffic

import com.flight.traffic.data.remote.amap.lineSummary
import com.flight.traffic.data.remote.amap.stationInfo
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.repository.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class StationMappingTest {
    private val city = City.ZHUHAI

    @Test
    fun separatesPlatformsAndDeduplicatesOnlyMatchingRouteKeys() {
        val out = lineSummary(city, "1", "示例", "甲", "乙", 1)!!
        val back = lineSummary(city, "2", "示例", "乙", "甲", 1)!!
        val point = GeoPoint(22.1, 113.1)
        val a = stationInfo(city, "a", "测试站", point, listOf(out, out, back), 2)!!
        val b = stationInfo(city, "b", "测试站", null, emptyList(), 2)!!
        assertNotEquals(a.stop.key, b.stop.key)
        assertEquals(listOf(out, back), a.routes)
        assertNull(b.stop.latitude)
        assertEquals(point.longitude, a.stop.longitude)
    }

    @Test
    fun rejectsAnonymousStations() {
        assertNull(stationInfo(city, null, "站名", null, emptyList(), 0))
        assertNull(stationInfo(city, "id", " ", null, emptyList(), 0))
    }
}

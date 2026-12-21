package com.flight.traffic

import com.flight.traffic.domain.repository.distanceMeters
import com.flight.traffic.data.remote.amap.isTransitEndpoint
import com.flight.traffic.data.remote.amap.isZhuhaiDistrict
import com.flight.traffic.data.remote.amap.nearbyRows
import com.flight.traffic.domain.model.BusStop
import com.flight.traffic.domain.model.Network
import com.flight.traffic.domain.model.StopKey
import com.flight.traffic.domain.repository.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class NearbyDistanceTest {
    @Test
    fun cityMapRequiresValidZhuhaiCode() {
        for (code in listOf("440400", "440402", "440403", "440404")) {
            assertEquals(true, isZhuhaiDistrict(code))
        }
        for (code in listOf(null, "", "4404", "4404ab", "442000", "440305", "820000")) {
            assertEquals(false, isZhuhaiDistrict(code))
        }
    }

    private val center = GeoPoint(22.25, 113.5)

    @Test
    fun acceptsNearbyAndSearchedStationsForZhuhaiTransit() {
        fun stop(source: String, city: String = "440400") =
            BusStop(StopKey(Network(city, source), "a"), "测试站", 1, 22.25, 113.5)

        assertEquals(true, stop("amap-poi").isTransitEndpoint())
        assertEquals(true, stop("amap").isTransitEndpoint())
        assertEquals(false, stop("amap-poi", "442000").isTransitEndpoint())
        assertEquals(false, stop("device").isTransitEndpoint())
        assertEquals(false, stop("amap").copy(latitude = null, longitude = null).isTransitEndpoint())
    }

    @Test
    fun straightLineDistanceInMeters() {
        assertEquals(0.0, distanceMeters(center, center), 0.001)
        assertEquals(111.2, distanceMeters(center, center.copy(latitude = 22.251)), 0.1)
    }

    @Test
    fun sortsWithinRadiusAndKeepsDistinctPlatforms() {
        val network = Network("440400", "amap-poi")
        val a = BusStop(StopKey(network, "a"), "同名站", 1, 22.255, 113.5)
        val b = a.copy(key = StopKey(network, "b"), latitude = 22.251)
        val outside = a.copy(key = StopKey(network, "c"), latitude = 22.26)
        val missing = a.copy(key = StopKey(network, "d"), latitude = null, longitude = null)
        val rows = nearbyRows(center, listOf(a, b, a, outside, missing))
        assertEquals(listOf(b, a), rows.map { it.stop })
        assertEquals(listOf(111, 556), rows.map { it.meters })
    }
}

package com.flight.traffic

import com.flight.traffic.feature.transfer.stationDistance
import org.junit.Assert.assertEquals
import org.junit.Test

class StationDistanceTest {
    @Test
    fun formatsMetersAndRoundsKilometersToOneDecimal() {
        assertEquals("0m", stationDistance(0))
        assertEquals("999m", stationDistance(999))
        assertEquals("1km", stationDistance(1000))
        assertEquals("1.3km", stationDistance(1250))
        assertEquals("10km", stationDistance(9999))
    }
}

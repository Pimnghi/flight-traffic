package com.flight.traffic

import com.flight.traffic.data.remote.amap.transitPlan
import com.flight.traffic.domain.repository.TransitLeg
import org.junit.Assert.*
import org.junit.Test

class TransitMappingTest {
    private val leg = TransitLeg("示例线路", "甲", "乙")

    @Test
    fun convertsUnitsAndCountsBoardings() {
        val direct = transitPlan(61, 142.8f, listOf(leg), emptyList())!!
        assertEquals(2, direct.minutes)
        assertEquals(143, direct.walkingMeters)
        assertEquals(0, direct.transfers)
        val change = transitPlan(1200, 200f, listOf(leg, TransitLeg("示例二", "乙", "丙")), emptyList())!!
        assertEquals(1, change.transfers)
        assertEquals(20, change.minutes)
    }

    @Test
    fun skipsIncompleteOrNonBusPlans() {
        assertNull(transitPlan(600, 40f, emptyList(), emptyList()))
        assertNull(transitPlan(0, 40f, listOf(leg), emptyList()))
        assertNull(transitPlan(300, Float.NaN, listOf(leg), emptyList()))
    }
}

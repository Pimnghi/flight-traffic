package com.flight.traffic

import com.flight.traffic.data.remote.amap.matchesLineQuery
import com.flight.traffic.data.remote.amap.fareLabel
import com.flight.traffic.data.remote.amap.lineSummary
import com.flight.traffic.domain.model.reverseIn
import com.flight.traffic.domain.model.routeOptions
import com.flight.traffic.domain.model.City
import org.junit.Assert.*
import org.junit.Test

class LineDetailTest {
    @Test
    fun exactLineMatchPreservesPrefixesAndDistinctNumbers() {
        assertEquals(true, "K1路（甲--乙）".matchesLineQuery(" k1 "))
        assertEquals(true, "1路(甲--乙)".matchesLineQuery("1"))
        assertEquals(false, "11路(甲--乙)".matchesLineQuery("1路"))
        assertEquals(false, "L1路(甲--乙)".matchesLineQuery("1"))
        assertEquals(false, "72路环线(甲--甲)".matchesLineQuery("环线"))
    }

    private val out = lineSummary(City.ZHUHAI, "A", "1路(甲--乙)", "甲", "乙", 1)!!
    private val back = lineSummary(City.ZHUHAI, "B", "1路(乙--甲)", "乙", "甲", 1)!!

    @Test
    fun onlyMergeUniqueOppositesAndKeepOriginalKeys() {
        val option = listOf(out, back, out).routeOptions().single()
        assertEquals("甲 ↔ 乙", option.label)
        assertEquals(out, option.route)
        assertEquals(back, option.reverse)
        assertEquals("乙 ↔ 甲", listOf(back, out).routeOptions().single().label)
        assertEquals("甲 → 乙", listOf(out).routeOptions().single().label)
        val branch = back.copy(name = "1路（支线）(乙--甲)")
        assertEquals(2, listOf(out, branch).routeOptions().size)
        assertEquals(3, listOf(out, back, back.copy(key = back.key.copy(id = "C"))).routeOptions().size)
        assertEquals(2, listOf(out.copy(destination = "甲"), back.copy(origin = "甲")).routeOptions().size)
    }

    @Test
    fun onlySwitchesUnambiguousDirections() {
        assertEquals(back, out.reverseIn(listOf(out, back, back.copy(name = "11路"))))
        assertNull(out.reverseIn(listOf(back, back.copy(key = back.key.copy(id = "C")))))
        assertNull(out.copy(destination = "甲").reverseIn(listOf(back)))
        assertNull(out.reverseIn(listOf(back.copy(key = back.key.copy(id = "A")))))
    }

    @Test
    fun doesNotInferFreeRidesFromMissingPrices() {
        assertNull(fareLabel(0f, 0f))
        assertNull(fareLabel(3f, 2f))
        assertEquals("2 元", fareLabel(2f, 2f))
        assertEquals("1 元 起，全程 3 元", fareLabel(1f, 3f))
    }
}

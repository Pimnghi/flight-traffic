package com.flight.traffic

import com.flight.traffic.data.remote.amap.lineIssue
import com.flight.traffic.data.remote.amap.lineSummary
import com.flight.traffic.domain.model.City
import com.flight.traffic.domain.model.Network
import com.flight.traffic.domain.repository.LineIssue
import org.junit.Assert.*
import org.junit.Test

class LineMappingTest {
    @Test
    fun preservesDirectionsAndProviderIds() {
        val city = City.ZHUHAI
        val first = lineSummary(city, "id1", "示例", "甲", "乙", 42)!!
        val reverse = lineSummary(city, "id1", "示例", "乙", "甲", 42)!!
        val other = lineSummary(city, "id2", "示例", "甲", "乙", 42)!!
        assertEquals(Network("440400", "amap"), first.key.network)
        assertEquals(3, setOf(first.key, reverse.key, other.key).size)
        assertEquals(42L, first.updatedAt)
        assertNull(first.fare)
    }

    @Test
    fun skipsInvalidRecordsWithoutInventingMissingFields() {
        assertNull(lineSummary(City.ZHUHAI, " ", "示例", null, null, 1))
        assertNull(lineSummary(City.ZHUHAI, "id", null, null, null, 1))
        val route = lineSummary(City.ZHUHAI, "id", "示例", " ", null, 1)!!
        assertNull(route.origin)
        assertNull(route.destination)
    }

    @Test
    fun classifiesSdkFailures() {
        assertEquals(LineIssue.AUTH, lineIssue(1008))
        assertEquals(LineIssue.NETWORK, lineIssue(1806))
        assertEquals(LineIssue.LIMIT, lineIssue(1004))
        assertEquals(LineIssue.SERVICE, lineIssue(-1))
    }
}

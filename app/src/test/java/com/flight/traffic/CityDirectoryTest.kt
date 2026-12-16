package com.flight.traffic

import com.flight.traffic.feature.settings.cityDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CityDirectoryTest {
    @Test
    fun directoryHasUniqueNamesAndOrderedInitials() {
        val names = cityDirectory.values.flatten()
        assertEquals(361, names.size)
        assertEquals(names.size, names.distinct().size)
        assertEquals(cityDirectory.keys.sorted(), cityDirectory.keys.toList())
        assertEquals(30, names.count { it.endsWith("自治州") })
        assertEquals(7, names.count { it.endsWith("地区") })
        assertEquals(3, names.count { it.endsWith("盟") })
        assertEquals(13, names.count { it.endsWith("县") })
        assertTrue("珠海市" in cityDirectory.getValue('Z'))
        assertTrue("香港特别行政区" in cityDirectory.getValue('X'))
        assertTrue("澳门特别行政区" in cityDirectory.getValue('A'))
        assertTrue("台北市" in cityDirectory.getValue('T'))
        assertTrue("重庆市" in cityDirectory.getValue('C'))
        assertTrue("厦门市" in cityDirectory.getValue('X'))
    }
}

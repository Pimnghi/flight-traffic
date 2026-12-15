package com.flight.traffic

import com.flight.traffic.domain.model.CachePolicy
import org.junit.Assert.*
import org.junit.Test

class CachePolicyTest {
    @Test
    fun exactBoundaryAndFutureTimestamps() {
        val now = 2 * CachePolicy.MAX_AGE_MS
        assertFalse(CachePolicy.stale(now, now))
        assertFalse(CachePolicy.stale(now - CachePolicy.MAX_AGE_MS + 1, now))
        assertTrue(CachePolicy.stale(now - CachePolicy.MAX_AGE_MS, now))
        assertTrue(CachePolicy.stale(now + 1, now))
    }
}

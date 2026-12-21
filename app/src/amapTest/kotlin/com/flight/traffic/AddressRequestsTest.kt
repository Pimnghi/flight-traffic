package com.flight.traffic

import com.flight.traffic.data.remote.amap.AddressRequests
import com.flight.traffic.domain.repository.GeoPoint
import kotlinx.coroutines.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AddressRequestsTest {
    @Test
    fun onlyConcurrentLookupsShareARequest() = runBlocking {
        val requests = AddressRequests()
        val point = GeoPoint(22.2, 113.5)
        val release = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        val jobs = List(2) {
            async(start = CoroutineStart.UNDISPATCHED) {
                requests.run(point) {
                    calls.incrementAndGet()
                    release.await()
                    "测试路"
                }
            }
        }
        release.complete(Unit)
        assertEquals(listOf("测试路", "测试路"), jobs.awaitAll())
        assertEquals(1, calls.get())
        assertEquals("新地址", requests.run(point) { "新地址" })
    }
}

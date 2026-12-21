package com.flight.traffic.data.remote.amap

import android.content.Context
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.geocoder.GeocodeSearch
import com.amap.api.services.geocoder.RegeocodeQuery
import com.flight.traffic.domain.repository.GeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class StationAddresses(private val app: Context) {
    private val cache = android.util.LruCache<GeoPoint, String>(128)
    private val requests = Mutex()

    suspend fun lookup(point: GeoPoint): String? {
        cache.get(point)?.let { return it }
        return requests.withLock {
            cache.get(point)?.let { return it }
            // Serialize SDK requests and let off-screen rows cancel before contacting the service.
            delay(200)
            try {
                withContext(Dispatchers.IO) {
                    prepareSearch(app)
                    val coordinate = LatLonPoint(point.latitude, point.longitude)
                    val query = RegeocodeQuery(coordinate, 100f, GeocodeSearch.AMAP).apply {
                        extensions = "all"
                    }
                    val address = GeocodeSearch(app).getFromLocation(query) ?: return@withContext null
                    val street = address.streetNumber?.street?.takeIf { it.isNotBlank() }
                        ?: address.roads.orEmpty().filter { !it.name.isNullOrBlank() }
                            .minByOrNull { it.distance }?.name
                    listOfNotNull(address.district, address.township, street)
                        .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        .joinToString(" ").ifBlank { null }?.also { cache.put(point, it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                null
            }
        }
    }
}

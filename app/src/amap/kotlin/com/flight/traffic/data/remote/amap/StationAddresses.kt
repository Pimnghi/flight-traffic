package com.flight.traffic.data.remote.amap

import android.content.Context
import com.flight.traffic.FLightTrafficApplication
import com.flight.traffic.data.local.sqlite.StationAddressStore
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.geocoder.GeocodeSearch
import com.amap.api.services.geocoder.RegeocodeQuery
import com.flight.traffic.domain.repository.GeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Share only concurrent requests. Completed responses never remain in the coordinator.
internal class AddressRequests {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val active = mutableMapOf<GeoPoint, Deferred<String?>>()

    suspend fun run(point: GeoPoint, fetch: suspend () -> String?): String? {
        val task = synchronized(active) {
            active[point] ?: scope.async(start = CoroutineStart.LAZY) {
                fetch()
            }.also { job ->
                active[point] = job
                job.invokeOnCompletion { synchronized(active) { active.remove(point) } }
            }
        }
        return task.await()
    }
}

private val requests = AddressRequests()
private val geocoderGate = Mutex()

internal fun Context.stationAddressStore() =
    StationAddressStore((applicationContext as FLightTrafficApplication).database)

internal class StationAddresses(private val app: Context) {
    private val store = app.stationAddressStore()

    suspend fun lookup(point: GeoPoint): String? {
        store.read(point)?.let { return it }
        delay(200)
        return requests.run(point) {
            store.resolve(point) { geocoderGate.withLock { geocode(point) } }
        }
    }

    private suspend fun geocode(point: GeoPoint): String? {
        return try {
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
                    .joinToString(" ").ifBlank { null }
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

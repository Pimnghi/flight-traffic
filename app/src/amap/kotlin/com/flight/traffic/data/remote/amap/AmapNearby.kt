package com.flight.traffic.data.remote.amap

import android.content.Context
import android.os.Build
import androidx.core.location.LocationCompat
import com.amap.api.maps.CoordinateConverter
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.LatLng
import com.amap.api.services.core.AMapException
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.geocoder.GeocodeSearch
import com.amap.api.services.geocoder.RegeocodeQuery
import com.amap.api.services.poisearch.PoiSearchV2
import com.flight.traffic.core.location.*
import com.flight.traffic.domain.model.*
import com.flight.traffic.domain.repository.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.*

internal const val RADIUS = 1000

internal fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    val lat = Math.toRadians(b.latitude - a.latitude)
    val lon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(lat / 2).pow(2) + cos(Math.toRadians(a.latitude)) *
        cos(Math.toRadians(b.latitude)) * sin(lon / 2).pow(2)
    return 12742000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

internal fun nearbyRows(center: GeoPoint, stops: List<BusStop>): List<NearbyStop> =
    stops.mapNotNull { stop ->
        val point = GeoPoint(stop.latitude ?: return@mapNotNull null, stop.longitude ?: return@mapNotNull null)
        val meters = distanceMeters(center, point)
        if (meters > RADIUS) null else NearbyStop(stop, meters.roundToInt(), emptyList())
    }.sortedBy { it.meters }.distinctBy { it.stop.key }

internal fun isZhuhaiDistrict(code: String?): Boolean =
    code != null && code.length == 6 && code.all { it in '0'..'9' } &&
        code.startsWith(City.ZHUHAI.code.take(4))

internal class AmapNearby(private val app: Context) : NearbySource {
    suspend fun cityMapCenter(): GeoPoint? = withContext(Dispatchers.IO) {
        val fix = locate() as? NearbyStatus.Ready ?: return@withContext null
        val center = fix.center ?: return@withContext null
        ensureActive()
        if (!app.canLocate()) return@withContext null
        prepareSearch(app)
        val query = RegeocodeQuery(LatLonPoint(center.latitude, center.longitude), 200f, GeocodeSearch.AMAP)
        val address = GeocodeSearch(app).getFromLocation(query)
        center.takeIf { isZhuhaiDistrict(address?.adCode) }
    }

    suspend fun locate(): NearbyStatus = withContext(Dispatchers.IO) {
        if (!app.canLocate()) return@withContext NearbyStatus.PermissionRequired
        val locator = ForegroundLocation(app)
        if (!locator.enabled()) return@withContext NearbyStatus.LocationDisabled
        val fix = locator.once() ?: return@withContext NearbyStatus.Timeout
        // Avoid transmitting distant coordinates. District codes below enforce the city boundary.
        if (fix.latitude !in 21.0..22.7 || fix.longitude !in 112.5..114.6) {
            return@withContext NearbyStatus.OutsideCity
        }
        ensureActive()
        try {
            MapsInitializer.updatePrivacyShow(app, true, true)
            MapsInitializer.updatePrivacyAgree(app, true)
            val converted = CoordinateConverter(app).from(CoordinateConverter.CoordType.GPS)
                .coord(LatLng(fix.latitude, fix.longitude)).convert() ?: invalidLine()
            val center = GeoPoint(converted.latitude, converted.longitude)
            NearbyStatus.Ready(
                emptyList(), center, fix.accuracy.roundToInt().takeIf { fix.hasAccuracy() },
                !app.precise(), LocationCompat.isMock(fix) || Build.HARDWARE in setOf("ranchu", "goldfish"),
            )
        } catch (_: LinkageError) {
            throw LineFailure(LineIssue.SERVICE)
        }
    }

    override suspend fun nearby(network: Network): NearbyStatus = withContext(Dispatchers.IO) {
        val located = locate()
        if (located !is NearbyStatus.Ready) return@withContext located
        searchAround(network, located) { app.canLocate() }
    }

    internal suspend fun searchAround(
        network: Network,
        located: NearbyStatus.Ready,
        authorized: () -> Boolean,
    ): NearbyStatus = withContext(Dispatchers.IO) {
        val center = checkNotNull(located.center)
        try {
            prepareSearch(app)
            val query = PoiSearchV2.Query("", "150700", network.city).apply {
                setCityLimit(true)
                pageSize = 25
            }
            val search = PoiSearchV2(app, query)
            search.bound = PoiSearchV2.SearchBound(LatLonPoint(center.latitude, center.longitude), RADIUS, true)
            ensureActive()
            if (!authorized()) return@withContext NearbyStatus.PermissionRequired
            val pois = search.searchPOI()?.pois ?: invalidLine()
            val now = System.currentTimeMillis()
            val stops = pois.mapNotNull { poi ->
                if (poi.adCode?.startsWith(network.city.take(4)) != true ||
                    poi.typeCode?.startsWith("1507") != true) return@mapNotNull null
                val id = poi.poiId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = poi.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val point = poi.latLonPoint?.point() ?: return@mapNotNull null
                BusStop(StopKey(network.copy(source = "amap-poi"), id), title, now, point.latitude, point.longitude)
            }
            located.copy(stops = nearbyRows(center, stops))
        } catch (e: AMapException) {
            throw LineFailure(lineIssue(e.errorCode), e.errorCode)
        } catch (_: LinkageError) {
            throw LineFailure(LineIssue.SERVICE)
        }
    }
}

package com.flight.traffic

import android.content.Context
import com.amap.api.maps.MapView
import com.amap.api.maps.MapsInitializer
import com.amap.api.services.busline.BusLineSearch
import com.amap.api.services.busline.BusStationSearch
import com.amap.api.services.core.ServiceSettings
import com.amap.api.services.route.RouteSearchV2
import org.junit.Test

// Inspect public signatures without constructing an SDK client or sending requests.
class AmapApiTest {
    @Test
    fun mapAndSearchExposeConsentMethods() {
        MapView::class.java.getConstructor(Context::class.java)
        val flag = Boolean::class.javaPrimitiveType!!
        for (api in listOf(MapsInitializer::class.java, ServiceSettings::class.java)) {
            api.getMethod("updatePrivacyShow", Context::class.java, flag, flag)
            api.getMethod("updatePrivacyAgree", Context::class.java, flag)
        }
    }

    @Test
    fun transitQueriesExposeAsyncMethods() {
        BusLineSearch::class.java.getMethod("searchBusLineAsyn")
        BusStationSearch::class.java.getMethod("searchBusStationAsyn")
        RouteSearchV2::class.java.getMethod("calculateBusRouteAsyn", RouteSearchV2.BusRouteQuery::class.java)
    }
}

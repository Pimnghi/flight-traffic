package com.flight.traffic

import android.app.Application
import com.flight.traffic.domain.model.City
import android.content.pm.ApplicationInfo
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.domain.model.Network
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.domain.repository.TransitRepository

class FLightTrafficApplication : Application() {
    val transitRepository: TransitRepository by lazy { SQLiteTransitRepository(this) }

    val demoMode by lazy { applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
    val searchNetwork by lazy { Network(City.ZHUHAI.code, if (demoMode) "demo" else "amap") }
    val searchRepository: TransitRepository by lazy {
        if (demoMode) SQLiteTransitRepository(DatabaseHelper(this, "search_demo.db"))
        else transitRepository
    }
}

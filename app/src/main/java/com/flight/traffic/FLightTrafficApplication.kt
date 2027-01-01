package com.flight.traffic

import android.app.Application
import com.flight.traffic.domain.model.City
import com.flight.traffic.data.local.sqlite.DatabaseHelper
import com.flight.traffic.domain.model.Network
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.domain.repository.TransitRepository

class FLightTrafficApplication : Application() {
    internal val database by lazy { DatabaseHelper(this) }
    val transitRepository: TransitRepository by lazy { SQLiteTransitRepository(database) }

    val demoMode = BuildConfig.DEMO
    val searchNetwork by lazy { Network(City.ZHUHAI.code, if (demoMode) "demo" else "amap") }
    val searchRepository: TransitRepository by lazy {
        if (demoMode) SQLiteTransitRepository(DatabaseHelper(this, "search_demo.db"))
        else transitRepository
    }
}

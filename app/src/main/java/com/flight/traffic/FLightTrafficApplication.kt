package com.flight.traffic

import android.app.Application
import com.flight.traffic.data.repository.SQLiteTransitRepository
import com.flight.traffic.domain.repository.TransitRepository

class FLightTrafficApplication : Application() {
    val transitRepository: TransitRepository by lazy { SQLiteTransitRepository(this) }
}

package com.flight.traffic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.flight.traffic.feature.navigation.TrafficNavHost
import com.flight.traffic.ui.theme.FLightTrafficTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FLightTrafficTheme { TrafficNavHost() }
        }
    }
}

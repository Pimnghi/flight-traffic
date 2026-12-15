package com.flight.traffic.feature.nearby

import android.content.Context
import androidx.compose.runtime.Composable
import com.flight.traffic.domain.repository.NearbySource

internal fun nearbySource(context: Context): NearbySource? = null

@Composable
internal fun DeviceNearby(model: NearbyViewModel, onBack: () -> Unit) = Unit

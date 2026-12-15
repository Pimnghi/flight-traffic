package com.flight.traffic.core.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

internal fun Context.supportsLocation() =
    packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION) &&
        getSystemService(LocationManager::class.java) != null

internal fun Context.canLocate() = checkSelfPermission(ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED
internal fun Context.precise() = checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED

internal class ForegroundLocation(private val context: Context) {
    private val manager = checkNotNull(context.getSystemService(LocationManager::class.java))

    fun enabled() = LocationManagerCompat.isLocationEnabled(manager)

    @SuppressLint("MissingPermission")
    suspend fun once(): Location? {
        if (!context.canLocate()) throw SecurityException()
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            if (context.precise()) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { manager.isProviderEnabled(it) }
        for ((index, provider) in providers.withIndex()) {
            val location = withTimeoutOrNull(if (index == 0) 12000L else 5000L) {
                suspendCancellableCoroutine<Location?> { continuation ->
                    val signal = CancellationSignal()
                    continuation.invokeOnCancellation { signal.cancel() }
                    LocationManagerCompat.getCurrentLocation(
                        manager, provider, signal, ContextCompat.getMainExecutor(context),
                    ) { continuation.resume(it) }
                }
            }
            if (location != null) return location
        }
        return null
    }
}

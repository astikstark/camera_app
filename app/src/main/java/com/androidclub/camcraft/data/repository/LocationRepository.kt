package com.androidclub.camcraft.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Repository for retrieving device GPS coordinates when geotagging is enabled.
 */
class LocationRepository(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Location? {
        if (!hasLocationPermission()) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        // Check recent last-known location first for zero-latency shutter response
        for (provider in providers) {
            if ( runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)) {
                val lastKnown = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
                if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 5 * 60 * 1000L) {
                    return lastKnown
                }
            }
        }

        // Request fresh fix on Android R+ with a short 2.5s timeout so capture isn't stalled
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = providers.firstOrNull {
                runCatching { locationManager.isProviderEnabled(it) }.getOrDefault(false)
            } ?: return null

            return withTimeoutOrNull(2500L) {
                suspendCancellableCoroutine { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        locationManager.getCurrentLocation(
                            activeProvider,
                            signal,
                            context.mainExecutor
                        ) { location ->
                            if (cont.isActive) cont.resume(location)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }

        return null
    }
}

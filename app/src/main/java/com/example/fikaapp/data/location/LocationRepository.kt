package com.example.fikaapp.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.fikaapp.domain.model.GeoPoint
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import kotlinx.coroutines.tasks.await

class LocationRepository(private val context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

    /** Returns the last known location, or null if none is available. */
    @SuppressLint("MissingPermission")
    suspend fun lastKnownLocation(): GeoPoint? {
        if (!hasLocationPermission()) return null
        val location = client.lastLocation.await() ?: return null
        return GeoPoint(location.latitude, location.longitude)
    }

    /**
     * Best current location: a fresh fix if one arrives within [timeoutMs],
     * otherwise the last known fix. The last known fix can be stale (for example
     * from another place), so a live fix is preferred.
     */
    suspend fun currentLocation(timeoutMs: Long = 8_000L): GeoPoint? {
        if (!hasLocationPermission()) return null
        return withTimeoutOrNull(timeoutMs) { locationUpdates().first() }
            ?: lastKnownLocation()
    }

    /** Emits location updates while collected. Requires location permission. */
    @SuppressLint("MissingPermission")
    fun locationUpdates(intervalMs: Long = 5_000L): Flow<GeoPoint> = callbackFlow {
        if (!hasLocationPermission()) {
            close(SecurityException("Location permission not granted"))
            return@callbackFlow
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(GeoPoint(it.latitude, it.longitude)) }
            }
        }
        client.requestLocationUpdates(request, callback, null)
        awaitClose { client.removeLocationUpdates(callback) }
    }
}

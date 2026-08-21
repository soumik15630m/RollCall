package com.rollcall.app.data.geo

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Thin wrapper over FusedLocationProvider for one-shot current-location fixes. */
class LocationProvider(private val context: Context) {

    fun hasFineLocation(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): Location? {
        if (!hasFineLocation()) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val fix = suspendCancellableCoroutine<Location?> { cont ->
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
        // A cold GPS often returns null for a fresh high-accuracy fix; fall back to the last known
        // position so the map can still center somewhere sensible.
        return fix ?: lastLocation(client)
    }

    @SuppressLint("MissingPermission")
    private suspend fun lastLocation(client: com.google.android.gms.location.FusedLocationProviderClient): Location? {
        return suspendCancellableCoroutine { cont ->
            client.lastLocation
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
    }
}

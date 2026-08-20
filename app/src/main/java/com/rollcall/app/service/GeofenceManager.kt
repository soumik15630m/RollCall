package com.rollcall.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.rollcall.app.model.AttendanceLocation

/**
 * Registers/clears the geofences used for background automatic attendance marking. The actual
 * ENTER events are delivered to [GeofenceReceiver].
 */
class GeofenceManager(private val context: Context) {

    private val client = LocationServices.getGeofencingClient(context)

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java).apply { action = ACTION_GEOFENCE_EVENT }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    private fun hasFineLocation(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun register(locations: List<AttendanceLocation>) {
        if (!hasFineLocation() || locations.isEmpty()) return
        val fences = locations.map { loc ->
            Geofence.Builder()
                .setRequestId(loc.id)
                .setCircularRegion(loc.latitude, loc.longitude, loc.radiusMeters)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                // Let the OS batch/delay delivery by up to ~2 min. Hardware geofencing then stays in
                // a low-power state instead of polling GPS - far easier on the battery, and the grace
                // window means a couple of minutes' latency still marks you present in time.
                .setNotificationResponsiveness(120_000)
                .build()
        }
        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofences(fences)
            .build()
        runCatching { client.addGeofences(request, pendingIntent()) }
    }

    fun clear() {
        runCatching { client.removeGeofences(pendingIntent()) }
    }

    companion object {
        const val ACTION_GEOFENCE_EVENT = "com.rollcall.app.GEOFENCE_EVENT"
    }
}

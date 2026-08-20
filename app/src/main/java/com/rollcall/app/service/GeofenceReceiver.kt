package com.rollcall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.rollcall.app.data.geo.GeoAttendance
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.preferences.UserPreferencesRepository
import com.rollcall.app.data.repository.AttendanceRepository
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.AttendanceStatus
import com.rollcall.app.model.subjectName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Handles background geofence ENTER events: if the user has opted in and a class is scheduled right
 * now (and isn't already marked), marks it present automatically and posts a confirmation.
 */
class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != GeofenceManager.ACTION_GEOFENCE_EVENT) return
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        if (event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_ENTER) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context)
                if (!prefs.autoMarkEnabled.first() || !prefs.autoMarkBackground.first()) return@launch

                val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                val repository = AttendanceRepository(dao)
                val state = repository.appState.first()

                val grace = prefs.attendanceGraceMinutes.first()
                val now = java.time.LocalTime.now()
                val current = GeoAttendance.currentUnmarkedClass(state, now.hour * 60 + now.minute, grace) ?: return@launch

                // When per-subject matching is on, only auto-mark if a fence the user actually entered
                // is tied to this class's subject (or to no subject at all).
                if (prefs.locationPerSubject.first()) {
                    val enteredIds = event.triggeringGeofences?.map { it.requestId }?.toSet() ?: emptySet()
                    val places = prefs.attendanceLocations.first()
                    val matches = places.any {
                        it.id in enteredIds && (it.subjectIds.isEmpty() || it.subjectIds.contains(current.subjectId))
                    }
                    if (!matches) return@launch
                }

                repository.setMark(todayKey(), current.periodId, current.subjectId, AttendanceStatus.PRESENT)

                // Confirmation notification for the auto-mark.
                val service = SanctuaryNotificationService(context)
                service.showHubAlert(
                    title = "Marked present automatically",
                    message = "${state.subjectName(current.subjectId)} · ${current.slotLabel} — on arrival"
                )
            } finally {
                pending.finish()
            }
        }
    }
}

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

                repository.setMark(todayKey(), current.periodId, current.subjectId, AttendanceStatus.PRESENT)

                val service = SanctuaryNotificationService(context)
                service.showHubAlert(
                    title = "Marked present",
                    message = "${state.subjectName(current.subjectId)} · ${current.slotLabel} (auto, on arrival)"
                )
            } finally {
                pending.finish()
            }
        }
    }
}

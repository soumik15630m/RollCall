package com.rollcall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.repository.AttendanceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SanctuaryBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val db = RollCallDatabase.getDatabase(context)
            val repository = AttendanceRepository(db.attendanceDao())
            val notificationService = SanctuaryNotificationService(context)

            CoroutineScope(Dispatchers.IO).launch {
                val state = repository.appState.first()
                val prefs = com.rollcall.app.data.preferences.UserPreferencesRepository(context)
                val leadMinutes = prefs.reminderLeadMinutes.first()
                val graceMinutes = prefs.attendanceGraceMinutes.first()
                notificationService.scheduleClassAlarms(state, leadMinutes, graceMinutes)
                notificationService.scheduleHabitReminders(state)
                notificationService.scheduleDailyReminders()

                // Geofences are dropped on reboot — re-register them if background auto-mark is on.
                if (prefs.autoMarkEnabled.first() && prefs.autoMarkBackground.first()) {
                    val locations = prefs.attendanceLocations.first()
                    if (locations.isNotEmpty()) GeofenceManager(context).register(locations)
                }
            }
        }
    }
}

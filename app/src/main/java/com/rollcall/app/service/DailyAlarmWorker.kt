package com.rollcall.app.service

import android.content.Context
import androidx.work.*
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.repository.AttendanceRepository
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class DailyAlarmWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val db = RollCallDatabase.getDatabase(applicationContext)
        val repository = AttendanceRepository(db.attendanceDao())
        val notificationService = SanctuaryNotificationService(applicationContext)

        val state = repository.appState.first()
        val prefs = com.rollcall.app.data.preferences.UserPreferencesRepository(applicationContext)
        val leadMinutes = prefs.reminderLeadMinutes.first()
        val graceMinutes = prefs.attendanceGraceMinutes.first()
        notificationService.scheduleClassAlarms(state, leadMinutes, graceMinutes)
        notificationService.scheduleHabitReminders(state)

        val tasks = com.rollcall.app.data.repository.TaskRepository(db.attendanceDao()).allTasks.first()
        notificationService.scheduleTaskReminders(tasks)
        notificationService.scheduleDailyReminders()

        return Result.success()
    }

    companion object {
        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyAlarmWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(calculateDelayTo4AM(), TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "daily_alarm_refresh",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        private fun calculateDelayTo4AM(): Long {
            val now = LocalDateTime.now()
            var next4AM = now.with(LocalTime.of(4, 0))
            if (now.isAfter(next4AM)) {
                next4AM = next4AM.plusDays(1)
            }
            return Duration.between(now, next4AM).toMillis()
        }
    }
}

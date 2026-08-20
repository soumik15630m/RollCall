package com.rollcall.app.service

import com.rollcall.app.model.AttendanceStatus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.repository.AttendanceRepository
import com.rollcall.app.data.repository.RitualRepository
import com.rollcall.app.data.repository.TaskRepository
import com.rollcall.app.data.todayKey
import com.rollcall.app.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private fun isInQuietHours(context: Context): Boolean {
    val prefs = UserPreferencesRepository(context)
    val start = runBlocking { prefs.quietStartHour.first() }
    val end = runBlocking { prefs.quietEndHour.first() }
    if (start < 0 || end < 0 || start == end) return false
    val hour = java.time.LocalTime.now().hour
    // Handles windows that cross midnight (e.g. 22 -> 7).
    return if (start < end) hour in start until end else (hour >= start || hour < end)
}

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val service = SanctuaryNotificationService(context)

        // Suppress reminder pop-ups (but never user-tap MARK actions) during quiet hours.
        val isReminder = intent.action == SanctuaryNotificationService.ACTION_TRIGGER_REMINDER ||
            intent.action == SanctuaryNotificationService.ACTION_TRIGGER_RITUAL_REMINDER ||
            intent.action == SanctuaryNotificationService.ACTION_DAILY_DIGEST ||
            intent.action == SanctuaryNotificationService.ACTION_STREAK_CHECK ||
            intent.action == SanctuaryNotificationService.ACTION_LATE_NUDGE
        if (isReminder && isInQuietHours(context)) return

        when (intent.action) {
            SanctuaryNotificationService.ACTION_TRIGGER_REMINDER -> {
                val subjectName = intent.getStringExtra(SanctuaryNotificationService.EXTRA_SUBJECT_NAME) ?: return
                val classTime = intent.getStringExtra(SanctuaryNotificationService.EXTRA_CLASS_TIME) ?: return
                val periodId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_PERIOD_ID) ?: return
                val subjectId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_SUBJECT_ID) ?: ""

                service.showHubAlert(
                    title = "Class Starting Soon",
                    message = "$subjectName at $classTime",
                    actions = listOf(
                        SanctuaryNotificationService.NotificationAction(
                            label = "Mark Present",
                            action = SanctuaryNotificationService.ACTION_MARK_PRESENT,
                            extras = mapOf(
                                SanctuaryNotificationService.EXTRA_PERIOD_ID to periodId,
                                SanctuaryNotificationService.EXTRA_SUBJECT_ID to subjectId
                            )
                        )
                    )
                )
            }

            SanctuaryNotificationService.ACTION_LATE_NUDGE -> {
                val subjectName = intent.getStringExtra(SanctuaryNotificationService.EXTRA_SUBJECT_NAME) ?: return
                val classTime = intent.getStringExtra(SanctuaryNotificationService.EXTRA_CLASS_TIME) ?: ""
                val periodId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_PERIOD_ID) ?: return
                val subjectId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_SUBJECT_ID) ?: ""

                val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                val repository = AttendanceRepository(dao)
                CoroutineScope(Dispatchers.IO).launch {
                    // Don't nag if the class was already marked in the meantime.
                    val already = repository.appState.first().attendance[todayKey()]?.containsKey(periodId) == true
                    if (already) return@launch
                    service.showHubAlert(
                        title = "Running late?",
                        message = "$subjectName ($classTime) is under way and still unmarked.",
                        actions = listOf(
                            SanctuaryNotificationService.NotificationAction(
                                label = "Mark Present",
                                action = SanctuaryNotificationService.ACTION_MARK_PRESENT,
                                extras = mapOf(
                                    SanctuaryNotificationService.EXTRA_PERIOD_ID to periodId,
                                    SanctuaryNotificationService.EXTRA_SUBJECT_ID to subjectId
                                )
                            )
                        ),
                        notificationId = SanctuaryNotificationService.lateNudgeNotificationId(periodId)
                    )
                }
            }

            SanctuaryNotificationService.ACTION_MARK_PRESENT -> {
                val periodId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_PERIOD_ID) ?: return
                val subjectId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_SUBJECT_ID) ?: return

                val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                val repository = AttendanceRepository(dao)

                CoroutineScope(Dispatchers.IO).launch {
                    val today = todayKey()
                    repository.setMark(today, periodId, subjectId, AttendanceStatus.PRESENT)

                    // Dismiss hub
                    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    notificationManager.cancel(SanctuaryNotificationService.HUB_NOTIFICATION_ID)
                }
            }

            SanctuaryNotificationService.ACTION_TRIGGER_RITUAL_REMINDER -> {
                val ritualId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_RITUAL_ID) ?: return
                val ritualName = intent.getStringExtra(SanctuaryNotificationService.EXTRA_RITUAL_NAME) ?: "Habit"
                val ritualIcon = intent.getStringExtra(SanctuaryNotificationService.EXTRA_RITUAL_ICON) ?: "✨"
                val ritualGoal = intent.getStringExtra(SanctuaryNotificationService.EXTRA_RITUAL_GOAL).orEmpty()
                val notificationId = intent.getIntExtra(
                    SanctuaryNotificationService.EXTRA_NOTIFICATION_ID,
                    ritualId.hashCode()
                )

                service.showHubAlert(
                    title = "$ritualIcon $ritualName",
                    message = ritualGoal.ifBlank { "Time to keep the streak alive." },
                    actions = listOf(
                        SanctuaryNotificationService.NotificationAction(
                            label = "Mark Done",
                            action = SanctuaryNotificationService.ACTION_MARK_RITUAL_DONE,
                            extras = mapOf(
                                SanctuaryNotificationService.EXTRA_RITUAL_ID to ritualId,
                                SanctuaryNotificationService.EXTRA_NOTIFICATION_ID to notificationId.toString()
                            )
                        )
                    ),
                    notificationId = notificationId,
                    channelId = SanctuaryNotificationService.RITUAL_CHANNEL_ID
                )
            }

            SanctuaryNotificationService.ACTION_MARK_RITUAL_DONE -> {
                val ritualId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_RITUAL_ID) ?: return
                val notificationId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_NOTIFICATION_ID)
                    ?.toIntOrNull()
                    ?: ritualId.hashCode()

                val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                val repository = RitualRepository(dao)

                CoroutineScope(Dispatchers.IO).launch {
                    repository.markRitualDone(ritualId, todayKey())
                    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    notificationManager.cancel(notificationId)
                }
            }

            SanctuaryNotificationService.ACTION_TRIGGER_TASK_REMINDER -> {
                val taskId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_TASK_ID) ?: return
                val title = intent.getStringExtra(SanctuaryNotificationService.EXTRA_TASK_TITLE) ?: "Task"
                val notificationId = intent.getIntExtra(
                    SanctuaryNotificationService.EXTRA_NOTIFICATION_ID,
                    SanctuaryNotificationService.taskNotificationId(taskId)
                )
                service.showHubAlert(
                    title = "Task due",
                    message = title,
                    actions = listOf(
                        SanctuaryNotificationService.NotificationAction(
                            label = "Mark done",
                            action = SanctuaryNotificationService.ACTION_COMPLETE_TASK,
                            extras = mapOf(
                                SanctuaryNotificationService.EXTRA_TASK_ID to taskId,
                                SanctuaryNotificationService.EXTRA_NOTIFICATION_ID to notificationId.toString()
                            )
                        )
                    ),
                    notificationId = notificationId
                )
            }

            SanctuaryNotificationService.ACTION_COMPLETE_TASK -> {
                val taskId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_TASK_ID) ?: return
                val notificationId = intent.getStringExtra(SanctuaryNotificationService.EXTRA_NOTIFICATION_ID)
                    ?.toIntOrNull()
                    ?: SanctuaryNotificationService.taskNotificationId(taskId)
                val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                val repository = TaskRepository(dao)
                CoroutineScope(Dispatchers.IO).launch {
                    repository.toggleTaskCompletion(taskId, true)
                    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    notificationManager.cancel(notificationId)
                }
            }

            SanctuaryNotificationService.ACTION_DAILY_DIGEST -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                    val appState = AttendanceRepository(dao).appState.first()
                    val tasks = TaskRepository(dao).allTasks.first()
                    val rituals = RitualRepository(dao).allRituals.first()
                    val today = todayKey()
                    val dayKey = com.rollcall.app.data.dayKeyFromDateKey(today)
                    val classes = appState.routine[dayKey]?.count { it.subjectId.isNotEmpty() } ?: 0
                    val tasksDue = tasks.count { !it.isCompleted && !it.isArchived && it.dueDate == today }
                    val ritualsLeft = rituals.count { !it.isDone }
                    val parts = buildList {
                        if (classes > 0) add("$classes ${if (classes == 1) "class" else "classes"}")
                        add("$tasksDue ${if (tasksDue == 1) "task due" else "tasks due"}")
                        add("$ritualsLeft ${if (ritualsLeft == 1) "ritual left" else "rituals left"}")
                    }
                    service.showHubAlert(
                        title = "Today at a glance",
                        message = parts.joinToString(" · "),
                        notificationId = SanctuaryNotificationService.DIGEST_NOTIFICATION_ID
                    )
                    service.scheduleDailyReminders()
                }
            }

            SanctuaryNotificationService.ACTION_STREAK_CHECK -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val dao = RollCallDatabase.getDatabase(context).attendanceDao()
                    val left = RitualRepository(dao).allRituals.first().count { !it.isDone }
                    if (left > 0) {
                        service.showHubAlert(
                            title = "Keep your streak",
                            message = "$left ${if (left == 1) "ritual is" else "rituals are"} still pending today.",
                            notificationId = SanctuaryNotificationService.STREAK_NOTIFICATION_ID,
                            channelId = SanctuaryNotificationService.RITUAL_CHANNEL_ID
                        )
                    }
                    service.scheduleDailyReminders()
                }
            }
        }
    }
}

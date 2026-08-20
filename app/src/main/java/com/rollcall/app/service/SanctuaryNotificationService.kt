package com.rollcall.app.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.rollcall.app.MainActivity
import com.rollcall.app.R
import com.rollcall.app.data.dayKeyFromDateKey
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.AppState
import com.rollcall.app.model.Ritual
import com.rollcall.app.model.Task
import com.rollcall.app.model.generateSlots
import com.rollcall.app.model.subjectName
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

class SanctuaryNotificationService(private val context: Context) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val classChannel = NotificationChannel(
                HUB_CHANNEL_ID,
                "Sanctuary Hub",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Consolidated sanctuary alerts and reminders"
            }

            notificationManager.createNotificationChannel(classChannel)

            val ritualChannel = NotificationChannel(
                RITUAL_CHANNEL_ID,
                "Habit Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily ritual and habit nudges"
            }

            notificationManager.createNotificationChannel(ritualChannel)
        }
    }

    fun scheduleClassAlarms(state: AppState, leadMinutes: Int = 5, graceMinutes: Int = 0) {
        val today = todayKey()
        val dayKey = dayKeyFromDateKey(today)
        val slots = generateSlots(state.settings)
        val periods = state.routine[dayKey] ?: return
        val now = LocalDateTime.now()

        periods.forEachIndexed { idx, p ->
            if (p.subjectId.isNotEmpty()) {
                val slot = slots.getOrNull(idx) ?: return@forEachIndexed
                val classTime = LocalTime.of(slot.startMinutes / 60, slot.startMinutes % 60)
                val reminderTime = classTime.minusMinutes(leadMinutes.toLong())
                val alarmDateTime = LocalDateTime.of(LocalDate.now(), reminderTime)

                if (alarmDateTime.isAfter(now)) {
                    val intent = Intent(context, NotificationReceiver::class.java).apply {
                        action = ACTION_TRIGGER_REMINDER
                        putExtra(EXTRA_SUBJECT_NAME, state.subjectName(p.subjectId))
                        putExtra(EXTRA_SUBJECT_ID, p.subjectId)
                        putExtra(EXTRA_CLASS_TIME, slot.label)
                        putExtra(EXTRA_PERIOD_ID, p.id)
                    }
                    val pendingIntent = PendingIntent.getBroadcast(
                        context,
                        p.id.hashCode(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    scheduleWake(
                        alarmDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                        pendingIntent
                    )
                }

                // Late nudge: graceMinutes after the class starts, if still unmarked, remind to check in.
                if (graceMinutes > 0) {
                    val nudgeDateTime = LocalDateTime.of(LocalDate.now(), classTime.plusMinutes(graceMinutes.toLong()))
                    if (nudgeDateTime.isAfter(now)) {
                        val nudgeIntent = Intent(context, NotificationReceiver::class.java).apply {
                            action = ACTION_LATE_NUDGE
                            putExtra(EXTRA_SUBJECT_NAME, state.subjectName(p.subjectId))
                            putExtra(EXTRA_SUBJECT_ID, p.subjectId)
                            putExtra(EXTRA_CLASS_TIME, slot.label)
                            putExtra(EXTRA_PERIOD_ID, p.id)
                        }
                        val nudgePending = PendingIntent.getBroadcast(
                            context,
                            ("late_" + p.id).hashCode(),
                            nudgeIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        scheduleWake(
                            nudgeDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                            nudgePending
                        )
                    }
                }
            }
        }
    }

    /** Schedules a reminder at each incomplete task's due date+time (9am if no time set). */
    fun scheduleTaskReminders(tasks: List<Task>) {
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        tasks.forEach { task ->
            if (task.isCompleted || task.isArchived || task.dueDate.isBlank()) return@forEach
            val date = runCatching { LocalDate.parse(task.dueDate) }.getOrNull() ?: return@forEach
            val time = if (task.dueTime.isBlank()) LocalTime.of(9, 0)
                else runCatching { LocalTime.parse(task.dueTime) }.getOrNull() ?: LocalTime.of(9, 0)
            val dueDateTime = LocalDateTime.of(date, time)
            if (!dueDateTime.isAfter(now)) return@forEach

            val intent = Intent(context, NotificationReceiver::class.java).apply {
                action = ACTION_TRIGGER_TASK_REMINDER
                putExtra(EXTRA_TASK_ID, task.id)
                putExtra(EXTRA_TASK_TITLE, task.title)
                putExtra(EXTRA_NOTIFICATION_ID, taskNotificationId(task.id))
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                taskNotificationId(task.id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleWake(dueDateTime.atZone(zone).toInstant().toEpochMilli(), pendingIntent)
        }
    }

    /** Arms the morning digest (7am) and evening streak-at-risk check (8pm) for the next occurrence. */
    fun scheduleDailyReminders() {
        scheduleDailyAt(ACTION_DAILY_DIGEST, LocalTime.of(7, 0), DIGEST_NOTIFICATION_ID)
        scheduleDailyAt(ACTION_STREAK_CHECK, LocalTime.of(20, 0), STREAK_NOTIFICATION_ID)
    }

    private fun scheduleDailyAt(action: String, time: LocalTime, requestCode: Int) {
        val now = LocalDateTime.now()
        var dt = LocalDateTime.of(LocalDate.now(), time)
        if (!dt.isAfter(now)) dt = dt.plusDays(1)
        val intent = Intent(context, NotificationReceiver::class.java).apply { this.action = action }
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleWake(dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pendingIntent)
    }

    fun scheduleHabitReminders(state: AppState) {
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()

        state.rituals.forEach { ritual ->
            scheduleHabitReminder(ritual, now, zone)
        }
    }

    private fun scheduleHabitReminder(ritual: Ritual, now: LocalDateTime, zone: ZoneId) {
        if (ritual.isDone || ritual.reminderMinuteOfDay < 0) return

        val cadence = ritual.cadence.lowercase(Locale.US)
        val reminderHour = ritual.reminderMinuteOfDay / 60
        val reminderMinute = ritual.reminderMinuteOfDay % 60
        var reminderDateTime = now.toLocalDate().atTime(reminderHour, reminderMinute)
        if (!reminderDateTime.isAfter(now)) {
            reminderDateTime = reminderDateTime.plusDays(if (cadence == "weekly") 7 else 1)
        }

        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = ACTION_TRIGGER_RITUAL_REMINDER
            putExtra(EXTRA_RITUAL_ID, ritual.id)
            putExtra(EXTRA_RITUAL_NAME, ritual.name)
            putExtra(EXTRA_RITUAL_ICON, ritual.icon)
            putExtra(EXTRA_RITUAL_GOAL, ritual.goalText)
            putExtra(EXTRA_NOTIFICATION_ID, ritualNotificationId(ritual.id))
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ritualNotificationId(ritual.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleWake(reminderDateTime.atZone(zone).toInstant().toEpochMilli(), pendingIntent)
    }

    /**
     * Schedules a wake-up alarm, degrading gracefully when the user hasn't granted the
     * exact-alarm permission (revocable on Android 12+). Calling setExactAndAllowWhileIdle
     * without that permission throws SecurityException, so we fall back to an inexact wake.
     */
    private fun scheduleWake(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun showHubAlert(
        title: String,
        message: String,
        actions: List<NotificationAction> = emptyList(),
        notificationId: Int = HUB_NOTIFICATION_ID,
        channelId: String = HUB_CHANNEL_ID
    ) {
        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        actions.forEach { action ->
            val actionIntent = Intent(context, NotificationReceiver::class.java).apply {
                this.action = action.action
                action.extras.forEach { (key, value) -> putExtra(key, value) }
            }
            val actionPendingIntent = PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, action.label, actionPendingIntent)
        }

        notificationManager.notify(notificationId, builder.build())
    }

    data class NotificationAction(
        val label: String,
        val action: String,
        val extras: Map<String, String> = emptyMap()
    )

    companion object {
        const val HUB_CHANNEL_ID = "sanctuary_hub"
        const val RITUAL_CHANNEL_ID = "habit_reminders"
        const val HUB_NOTIFICATION_ID = 0

        const val ACTION_TRIGGER_REMINDER = "com.rollcall.app.TRIGGER_REMINDER"
        const val ACTION_MARK_PRESENT = "com.rollcall.app.MARK_PRESENT"
        const val ACTION_TRIGGER_RITUAL_REMINDER = "com.rollcall.app.TRIGGER_RITUAL_REMINDER"
        const val ACTION_MARK_RITUAL_DONE = "com.rollcall.app.MARK_RITUAL_DONE"
        const val ACTION_TRIGGER_TASK_REMINDER = "com.rollcall.app.TRIGGER_TASK_REMINDER"
        const val ACTION_COMPLETE_TASK = "com.rollcall.app.COMPLETE_TASK"
        const val ACTION_DAILY_DIGEST = "com.rollcall.app.DAILY_DIGEST"
        const val ACTION_STREAK_CHECK = "com.rollcall.app.STREAK_CHECK"
        const val ACTION_LATE_NUDGE = "com.rollcall.app.LATE_NUDGE"
        const val DIGEST_NOTIFICATION_ID = 900001
        const val STREAK_NOTIFICATION_ID = 900002
        fun lateNudgeNotificationId(periodId: String): Int = ("late_$periodId").hashCode()
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_PERIOD_ID = "period_id"
        const val EXTRA_SUBJECT_NAME = "subject_name"
        const val EXTRA_SUBJECT_ID = "subject_id"
        const val EXTRA_CLASS_TIME = "class_time"
        const val EXTRA_RITUAL_ID = "ritual_id"
        const val EXTRA_RITUAL_NAME = "ritual_name"
        const val EXTRA_RITUAL_ICON = "ritual_icon"
        const val EXTRA_RITUAL_GOAL = "ritual_goal"
        const val EXTRA_NOTIFICATION_ID = "notification_id"

        private fun ritualNotificationId(ritualId: String): Int = ritualId.hashCode()
        fun taskNotificationId(taskId: String): Int = ("task_$taskId").hashCode()
    }
}

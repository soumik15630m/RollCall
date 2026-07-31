package com.rollcall.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String
)

@Entity(
    tableName = "periods",
    indices = [androidx.room.Index(value = ["day", "slotIndex"])]
)
data class PeriodEntity(
    @PrimaryKey val id: String, // "Mon-0", "Tue-1", etc.
    val day: String,
    val slotIndex: Int,
    val subjectId: String
)

@Entity(
    tableName = "marks",
    indices = [
        androidx.room.Index(value = ["date"]),
        androidx.room.Index(value = ["subjectId"]),
        androidx.room.Index(value = ["date", "periodId"], unique = true)
    ]
)
data class MarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // "yyyy-MM-dd"
    val periodId: String,
    val subjectId: String,
    val status: String // "present", "absent", "noclass"
)

@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey val date: String // "yyyy-MM-dd"
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 0, // Singleton
    val target: Int = 75,
    val semStart: String = "",
    val semEnd: String = "",
    val weeklyOffJson: String = "[\"Sat\",\"Sun\"]",
    val dayStart: String = "09:30",
    val dayEnd: String = "17:30",
    val slotMinutes: Int = 60
)

@Entity(
    tableName = "tasks",
    indices = [
        androidx.room.Index(value = ["dueDate"]),
        androidx.room.Index(value = ["subjectId"]),
        androidx.room.Index(value = ["createdAt"])
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dueDate: String, // "yyyy-MM-dd"
    val dueTime: String = "", // "HH:mm"
    val priority: Int, // 0: Low, 1: Medium, 2: High
    val subjectId: String,
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val estimatedMinutes: Int = 0,
    val recurrenceInterval: String = "none", // "none", "daily", "weekly"
    val createdAt: Long = System.currentTimeMillis(),
    val notes: String = "",
    val completedAt: Long = 0L, // epoch millis of last completion; 0 = never completed
    val labels: String = "" // comma-separated free-text labels
)

@Entity(
    tableName = "subtasks",
    indices = [androidx.room.Index(value = ["taskId"])]
)
data class SubtaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false
)

@Entity(tableName = "rituals")
data class RitualEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // "daily", "weekly"
    val icon: String, // Emoji or resource name
    val streakShields: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val goalText: String = "",
    val cadence: String = "daily",
    val reminderMinuteOfDay: Int = -1,
    val lastMarkedDate: String = "" // "yyyy-MM-dd"
)

@Entity(
    tableName = "ritual_marks",
    indices = [
        androidx.room.Index(value = ["date"]),
        androidx.room.Index(value = ["ritualId"]),
        androidx.room.Index(value = ["ritualId", "date"], unique = true)
    ]
)
data class RitualMarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ritualId: String,
    val date: String // "yyyy-MM-dd"
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val taskId: String? = null, // Linked task
    val durationMillis: Long,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "sanctuary_assets")
data class SanctuaryAssetEntity(
    @PrimaryKey val id: String,
    val type: String, // "stone", "lantern", "bonsai"
    val positionX: Float,
    val positionY: Float,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey val date: String, // "yyyy-MM-dd"
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class SubjectTotalsPojo(
    val subjectId: String,
    val present: Int,
    val absent: Int,
    val noclass: Int,
    val conducted: Int,
    val attended: Int
)

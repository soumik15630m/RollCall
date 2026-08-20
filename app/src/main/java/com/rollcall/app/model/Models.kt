package com.rollcall.app.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** Subjects are stable entities with their own ID. Periods and Marks reference this ID,
 *  never the name string directly — so renaming a subject can never fragment its history,
 *  and two periods can never accidentally merge just because they share a blank/duplicate name. */
@Serializable
@Immutable
data class Subject(
    val id: String,
    val name: String
)

/** A period is one cell in the day/time grid. Its id is deterministic ("Mon-2"), and its
 *  position within routine[day] IS its slot index — the grid is always exactly slots.size
 *  entries long per day, with subjectId == "" meaning that slot is empty. */
@Serializable
@Immutable
data class Period(
    val id: String,
    val subjectId: String
)

/** Attendance outcome for one period. Persisted as its [key] string in the DB and backups. */
enum class AttendanceStatus(val key: String) {
    PRESENT("present"),
    ABSENT("absent"),
    NOCLASS("noclass");

    companion object {
        /** Null for unknown/legacy values so callers can skip rather than crash. */
        fun fromKey(key: String?): AttendanceStatus? = entries.firstOrNull { it.key == key }
    }
}

/** Task importance. Persisted as its [level] int (0/1/2) in the DB. */
enum class TaskPriority(val level: Int) {
    LOW(0),
    MEDIUM(1),
    HIGH(2);

    companion object {
        fun fromLevel(level: Int): TaskPriority = entries.firstOrNull { it.level == level } ?: MEDIUM
    }
}

@Serializable
@Immutable
data class Mark(
    val status: AttendanceStatus,
    val subjectId: String
)

@Serializable
@Immutable
data class Settings(
    val target: Int = 75,
    val semStart: String = "",
    val semEnd: String = "",
    // Days of week that are off by default (excluded from calculations) until the
    // user changes them in Settings. Independent from the one-off `holidays` list.
    val weeklyOff: Set<String> = setOf("Sat", "Sun"),
    // The daily time grid every day shares: e.g. 09:30 to 17:30 in 60-minute slots.
    val dayStart: String = "09:30",
    val dayEnd: String = "17:30",
    val slotMinutes: Int = 60
)

@Serializable
@Immutable
data class AppState(
    val subjects: List<Subject> = emptyList(),
    val routine: Map<String, List<Period>> = emptyMap(),
    val settings: Settings = Settings(),
    val holidays: List<String> = emptyList(), // one-off specific dates (festivals, breaks)
    val attendance: Map<String, Map<String, Mark>> = emptyMap(),
    val tasks: List<Task> = emptyList(),
    val rituals: List<Ritual> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList()
)

@Serializable
@Immutable
data class Task(
    val id: String,
    val title: String,
    val dueDate: String,
    val dueTime: String = "",
    val priority: TaskPriority,
    val subjectId: String,
    val isCompleted: Boolean,
    val isArchived: Boolean = false,
    val estimatedMinutes: Int = 0,
    val recurrenceInterval: String = "none",
    val subtasks: List<Subtask> = emptyList(),
    val notes: String = "",
    val completedAt: Long = 0L,
    val labels: List<String> = emptyList()
)

@Serializable
@Immutable
data class Subtask(
    val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean
)

/** A saved place (campus/room) used for location-based automatic attendance marking. */
@Serializable
@Immutable
data class AttendanceLocation(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 120f,
    // Subjects this place is tied to (only used when per-subject matching is on). Empty = any class.
    val subjectIds: List<String> = emptyList()
)

@Serializable
@Immutable
data class Ritual(
    val id: String,
    val name: String,
    val type: String,
    val icon: String,
    val streakShields: Int,
    val currentStreak: Int,
    val bestStreak: Int = 0,
    val goalText: String = "",
    val cadence: String = "daily",
    val reminderMinuteOfDay: Int = -1,
    val isDone: Boolean
)

@Serializable
@Immutable
data class FocusSession(
    val id: Long,
    val subjectId: String,
    val taskId: String? = null,
    val durationMillis: Long,
    val timestamp: Long
)

@Serializable
@Immutable
data class EcosystemEvent(
    val id: String,
    val timestamp: Long,
    val category: String,
    val title: String,
    val detail: String = ""
)

@Serializable
@Immutable
data class FocusPreset(
    val name: String,
    val subjectId: String,
    val taskId: String? = null,
    val durationMinutes: Int,
    val ambience: String = "none"
)

@Serializable
@Immutable
data class JournalEntry(
    val date: String,
    val content: String
)

@Serializable
@Immutable
data class SanctuaryAsset(
    val id: String,
    val type: String,
    val positionX: Float,
    val positionY: Float
)

val DISPLAY_ORDER = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

val FULL_DAY = mapOf(
    "Mon" to "Monday", "Tue" to "Tuesday", "Wed" to "Wednesday",
    "Thu" to "Thursday", "Fri" to "Friday", "Sat" to "Saturday", "Sun" to "Sunday"
)

fun AppState.subjectName(subjectId: String): String =
    subjects.find { it.id == subjectId }?.name ?: "Untitled"

/** One row of the day/time grid, in minutes-since-midnight plus a display label. */
@Immutable
data class TimeSlot(
    val index: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val label: String // "9:30 \u2013 10:30"
)

fun periodIdFor(day: String, slotIndex: Int): String = "$day-$slotIndex"

private fun parseHm(hm: String): Int {
    val parts = hm.split(":").map { it.toInt() }
    return parts[0] * 60 + parts[1]
}

private fun formatHm(totalMinutes: Int): String {
    val h24 = (totalMinutes / 60) % 24
    val m = totalMinutes % 60
    val suffix = if (h24 < 12) "AM" else "PM"
    var h12 = h24 % 12
    if (h12 == 0) h12 = 12
    return if (m == 0) "$h12$suffix" else "$h12:${m.toString().padStart(2, '0')}$suffix"
}

/** "09:30" -> "9:30 AM", for display in the routine editor. */
fun formatHmLabel(hm: String): String = formatHm(parseHm(hm))

/** Steps a "HH:mm" time by +/- deltaMinutes, clamped to a sane day range. */
fun stepTime(hm: String, deltaMinutes: Int): String {
    val stepped = (parseHm(hm) + deltaMinutes).coerceIn(0, 23 * 60 + 30)
    val h = stepped / 60
    val m = stepped % 60
    return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
}

/** Generates the shared list of time slots from Settings' day-start/end/interval. */
fun generateSlots(settings: Settings): List<TimeSlot> {
    val start = parseHm(settings.dayStart)
    val end = parseHm(settings.dayEnd)
    val step = settings.slotMinutes.coerceAtLeast(15)
    val slots = mutableListOf<TimeSlot>()
    var cursor = start
    var idx = 0
    while (cursor + step <= end && idx < 24) {
        slots.add(TimeSlot(idx, cursor, cursor + step, "${formatHm(cursor)} \u2013 ${formatHm(cursor + step)}"))
        cursor += step
        idx++
    }
    return slots
}

/** Rebuilds routine[day] for every day to have exactly slots.size periods with deterministic
 *  ids, preserving existing subject assignments at matching (day, slotIndex) positions. */
fun rebuildRoutineSkeleton(state: AppState, preserveExisting: Boolean = true): Map<String, List<Period>> {
    val slots = generateSlots(state.settings)
    val newRoutine = mutableMapOf<String, List<Period>>()
    for (day in DISPLAY_ORDER) {
        val oldList = state.routine[day] ?: emptyList()
        val newList = (0 until slots.size).map { slotIndex ->
            val existing = if (preserveExisting && slotIndex < oldList.size) oldList[slotIndex].subjectId else ""
            Period(id = periodIdFor(day, slotIndex), subjectId = existing)
        }
        newRoutine[day] = newList
    }
    return newRoutine
}

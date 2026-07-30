package com.rollcall.app.data

import com.rollcall.app.model.BackupMark
import com.rollcall.app.model.BackupSnapshot
import com.rollcall.app.model.Period
import com.rollcall.app.model.Settings
import com.rollcall.app.model.Subject
import kotlinx.serialization.json.Json
import org.json.JSONObject

/**
 * Parses a backup file into a [BackupSnapshot], accepting both:
 *  - the current schema (kotlinx.serialization JSON with `exportedAt`, tasks, rituals, …), and
 *  - the original attendance-only export from the app this evolved from, where `attendance`
 *    was a nested object `{ date: { periodId: { status, subjectId } } }` and there were no
 *    tasks/rituals/focus fields.
 *
 * Detection is by shape (legacy `attendance` is a JSON object; current is a JSON array), so a
 * user migrating from the old app keeps their entire attendance history.
 */
fun parseBackup(raw: String, json: Json): BackupSnapshot {
    val root = JSONObject(raw)
    val legacy = root.opt("attendance") is JSONObject || !root.has("exportedAt")
    if (!legacy) {
        return json.decodeFromString(BackupSnapshot.serializer(), raw)
    }
    return parseLegacyAttendanceOnly(root)
}

private fun parseLegacyAttendanceOnly(root: JSONObject): BackupSnapshot {
    val subjects = root.optJSONArray("subjects")?.let { arr ->
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Subject(o.optString("id"), o.optString("name"))
        }
    }.orEmpty()

    val routine = mutableMapOf<String, List<Period>>()
    root.optJSONObject("routine")?.let { routineObj ->
        routineObj.keys().forEach { day ->
            val arr = routineObj.optJSONArray(day) ?: return@forEach
            routine[day] = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Period(o.optString("id"), o.optString("subjectId", ""))
            }
        }
    }

    val settingsObj = root.optJSONObject("settings")
    val weeklyOff = settingsObj?.optJSONArray("weeklyOff")?.let { arr ->
        (0 until arr.length()).map { arr.optString(it) }.toSet()
    } ?: setOf("Sat", "Sun")
    val settings = Settings(
        target = settingsObj?.optInt("target", 75) ?: 75,
        semStart = settingsObj?.optString("semStart", "") ?: "",
        semEnd = settingsObj?.optString("semEnd", "") ?: "",
        weeklyOff = weeklyOff,
        dayStart = settingsObj?.optString("dayStart", "09:30") ?: "09:30",
        dayEnd = settingsObj?.optString("dayEnd", "17:30") ?: "17:30",
        slotMinutes = settingsObj?.optInt("slotMinutes", 60) ?: 60
    )

    val holidays = root.optJSONArray("holidays")?.let { arr ->
        (0 until arr.length()).map { arr.optString(it) }
    }.orEmpty()

    val attendance = mutableListOf<BackupMark>()
    root.optJSONObject("attendance")?.let { attObj ->
        attObj.keys().forEach { date ->
            val marksObj = attObj.optJSONObject(date) ?: return@forEach
            marksObj.keys().forEach { periodId ->
                val markObj = marksObj.optJSONObject(periodId) ?: return@forEach
                val status = markObj.optString("status")
                // Old files used "subjectId"; a very early build used "subject".
                val subjectId = when {
                    markObj.has("subjectId") -> markObj.optString("subjectId")
                    else -> markObj.optString("subject", "")
                }
                if (status.isNotBlank()) {
                    attendance.add(BackupMark(date = date, periodId = periodId, subjectId = subjectId, status = status))
                }
            }
        }
    }

    return BackupSnapshot(
        exportedAt = System.currentTimeMillis(),
        subjects = subjects,
        routine = routine,
        settings = settings,
        holidays = holidays,
        attendance = attendance,
        tasks = emptyList(),
        rituals = emptyList(),
        ritualMarks = emptyList(),
        focusSessions = emptyList(),
        sanctuaryAssets = emptyList(),
        journalEntries = emptyList()
    )
}

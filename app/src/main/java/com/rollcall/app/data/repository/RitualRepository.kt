package com.rollcall.app.data.repository

import com.rollcall.app.data.local.AttendanceDao
import com.rollcall.app.data.local.RitualEntity
import com.rollcall.app.data.local.RitualMarkEntity
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.Ritual
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID

class RitualRepository(private val dao: AttendanceDao) {

    val allRituals: Flow<List<Ritual>> = combine(
        dao.getAllRituals(),
        dao.getAllRitualMarks()
    ) { entities, marks ->
        val today = todayKey()
        entities.map { entity ->
            val isDone = marks.any { it.ritualId == entity.id && it.date == today }
            entity.toDomain(isDone)
        }
    }

    val allMarks: Flow<List<RitualMarkEntity>> = dao.getAllRitualMarks()

    suspend fun addRitual(
        name: String,
        type: String,
        icon: String,
        goalText: String = "",
        cadence: String = "daily",
        reminderMinuteOfDay: Int = -1
    ) {
        val id = UUID.randomUUID().toString().take(8)
        dao.insertRitual(
            RitualEntity(
                id = id,
                name = name,
                type = type,
                icon = icon,
                goalText = goalText,
                cadence = cadence,
                reminderMinuteOfDay = reminderMinuteOfDay
            )
        )
    }

    suspend fun markRitualDone(id: String, date: String) {
        dao.insertRitualMark(RitualMarkEntity(ritualId = id, date = date))
        syncRitualProgress(id)
    }

    suspend fun unmarkRitual(id: String, date: String) {
        dao.deleteRitualMark(id, date)
        syncRitualProgress(id)
    }

    suspend fun useShield(id: String) {
        dao.updateStreakShields(id, -1)
    }

    suspend fun addShield(id: String) {
        dao.updateStreakShields(id, 1)
    }

    suspend fun deleteRitual(ritual: Ritual) {
        dao.deleteRitual(ritual.toEntity())
    }

    private suspend fun syncRitualProgress(id: String) {
        val marks = dao.getRitualMarksForRitual(id)
            .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .distinct()
            .sortedDescending()

        if (marks.isEmpty()) {
            dao.updateRitualProgress(id, streak = 0, lastMarkedDate = "")
            return
        }

        var streak = 1
        var cursor = marks.first()
        for (idx in 1 until marks.size) {
            val next = marks[idx]
            if (next == cursor.minusDays(1)) {
                streak++
                cursor = next
            } else {
                break
            }
        }

        val current = dao.getRitualById(id)
        val best = maxOf(streak, current?.currentStreak ?: 0, current?.bestStreak ?: 0)
        dao.updateRitualProgress(id, streak = streak, lastMarkedDate = marks.first().toString())
        if (current != null && best != current.bestStreak) {
            dao.insertRitual(
                RitualEntity(
                    id = current.id,
                    name = current.name,
                    type = current.type,
                    icon = current.icon,
                    streakShields = current.streakShields,
                    currentStreak = streak,
                    bestStreak = best,
                    goalText = current.goalText,
                    cadence = current.cadence,
                    reminderMinuteOfDay = current.reminderMinuteOfDay,
                    lastMarkedDate = marks.first().toString()
                )
            )
        }
    }
}

fun RitualEntity.toDomain(isDone: Boolean) = Ritual(
    id = id,
    name = name,
    type = type,
    icon = icon,
    streakShields = streakShields,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    goalText = goalText,
    cadence = cadence,
    reminderMinuteOfDay = reminderMinuteOfDay,
    isDone = isDone
)

fun Ritual.toEntity() = RitualEntity(
    id = id,
    name = name,
    type = type,
    icon = icon,
    streakShields = streakShields,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    goalText = goalText,
    cadence = cadence,
    reminderMinuteOfDay = reminderMinuteOfDay,
    lastMarkedDate = ""
)

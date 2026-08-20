package com.rollcall.app.data.geo

import com.rollcall.app.data.dayKeyFromDateKey
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.AppState
import com.rollcall.app.model.generateSlots

/** The class scheduled right now, resolved from the routine + time grid. */
data class CurrentClass(
    val periodId: String,
    val subjectId: String,
    val slotLabel: String
)

object GeoAttendance {

    /**
     * Finds the class scheduled at [nowMinutes] (minutes since midnight) today, if any, that hasn't
     * already been marked. The window extends [graceMinutes] past the slot end so you can still be
     * marked if you arrive a little late. Returns null on weekends/holidays, between classes, or
     * once marked.
     */
    fun currentUnmarkedClass(
        state: AppState,
        nowMinutes: Int,
        graceMinutes: Int = 0,
        today: String = todayKey()
    ): CurrentClass? {
        val dayKey = dayKeyFromDateKey(today)
        if (state.holidays.contains(today)) return null
        if (state.settings.weeklyOff.contains(dayKey)) return null

        val slots = generateSlots(state.settings)
        // Pick the latest slot whose [start, end + grace) window contains now — the current class,
        // or the one that just ended if we're still inside its grace window.
        val slot = slots.lastOrNull {
            nowMinutes >= it.startMinutes && nowMinutes < it.endMinutes + graceMinutes
        } ?: return null

        val periods = state.routine[dayKey] ?: return null
        val period = periods.getOrNull(slot.index) ?: return null
        if (period.subjectId.isBlank()) return null

        val alreadyMarked = state.attendance[today]?.containsKey(period.id) == true
        if (alreadyMarked) return null

        return CurrentClass(periodId = period.id, subjectId = period.subjectId, slotLabel = slot.label)
    }

    /** Great-circle distance in metres between two lat/lng points (haversine). */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }
}

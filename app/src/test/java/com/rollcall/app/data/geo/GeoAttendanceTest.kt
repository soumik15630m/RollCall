package com.rollcall.app.data.geo

import com.rollcall.app.model.AppState
import com.rollcall.app.model.AttendanceStatus
import com.rollcall.app.model.Mark
import com.rollcall.app.model.Period
import com.rollcall.app.model.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GeoAttendanceTest {

    private val settings = Settings(dayStart = "09:00", dayEnd = "11:00", slotMinutes = 60)

    private fun stateWithPeriod(subjectId: String = "s1") = AppState(
        settings = settings,
        routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = subjectId), Period(id = "Mon-1", subjectId = "")))
    )

    // A single-slot day, so a grace-window check after the slot ends isn't shadowed by the next
    // slot (currentUnmarkedClass picks the *last* matching slot, and the next slot starting also
    // satisfies "nowMinutes >= start").
    private val singleSlotSettings = Settings(dayStart = "09:00", dayEnd = "10:00", slotMinutes = 60)

    private fun stateWithSingleSlot(subjectId: String = "s1") = AppState(
        settings = singleSlotSettings,
        routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = subjectId)))
    )

    // ---- distanceMeters ----

    @Test
    fun `distanceMeters is zero for identical points`() {
        assertEquals(0.0, GeoAttendance.distanceMeters(12.34, 56.78, 12.34, 56.78), 0.001)
    }

    @Test
    fun `distanceMeters matches a known reference distance`() {
        // Roughly 1 degree of latitude is ~111.19 km.
        val d = GeoAttendance.distanceMeters(0.0, 0.0, 1.0, 0.0)
        assertEquals(111_195.0, d, 500.0)
    }

    // ---- currentUnmarkedClass ----

    @Test
    fun `currentUnmarkedClass finds the class in session`() {
        val state = stateWithPeriod()
        val result = GeoAttendance.currentUnmarkedClass(state, nowMinutes = 9 * 60 + 30, today = "2024-01-01")
        assertNotNull(result)
        assertEquals("Mon-0", result!!.periodId)
        assertEquals("s1", result.subjectId)
    }

    @Test
    fun `currentUnmarkedClass is null outside any slot window`() {
        val state = stateWithPeriod()
        val result = GeoAttendance.currentUnmarkedClass(state, nowMinutes = 8 * 60, today = "2024-01-01")
        assertNull(result)
    }

    @Test
    fun `currentUnmarkedClass respects the grace window after a slot ends`() {
        val state = stateWithSingleSlot()
        // The only slot ends at 10:00 (600 min); 10:10 is within a 15-minute grace window.
        val result = GeoAttendance.currentUnmarkedClass(
            state,
            nowMinutes = 10 * 60 + 10,
            graceMinutes = 15,
            today = "2024-01-01"
        )
        assertNotNull(result)
        assertEquals("Mon-0", result!!.periodId)
    }

    @Test
    fun `currentUnmarkedClass is null once outside the grace window`() {
        val state = stateWithSingleSlot()
        val result = GeoAttendance.currentUnmarkedClass(
            state,
            nowMinutes = 10 * 60 + 20,
            graceMinutes = 15,
            today = "2024-01-01"
        )
        assertNull(result)
    }

    @Test
    fun `currentUnmarkedClass is null on an explicit holiday`() {
        val state = stateWithPeriod().copy(holidays = listOf("2024-01-01"))
        val result = GeoAttendance.currentUnmarkedClass(state, nowMinutes = 9 * 60 + 30, today = "2024-01-01")
        assertNull(result)
    }

    @Test
    fun `currentUnmarkedClass is null on a weekly-off day`() {
        val state = stateWithPeriod().copy(settings = settings.copy(weeklyOff = setOf("Mon")))
        val result = GeoAttendance.currentUnmarkedClass(state, nowMinutes = 9 * 60 + 30, today = "2024-01-01")
        assertNull(result)
    }

    @Test
    fun `currentUnmarkedClass is null for an empty period slot`() {
        val state = stateWithPeriod()
        // Second slot (10:00-11:00) has a blank subjectId.
        val result = GeoAttendance.currentUnmarkedClass(state, nowMinutes = 10 * 60 + 30, today = "2024-01-01")
        assertNull(result)
    }

    @Test
    fun `currentUnmarkedClass is null once the class is already marked`() {
        val state = stateWithPeriod().copy(
            attendance = mapOf("2024-01-01" to mapOf("Mon-0" to Mark(AttendanceStatus.PRESENT, "s1")))
        )
        val result = GeoAttendance.currentUnmarkedClass(state, nowMinutes = 9 * 60 + 30, today = "2024-01-01")
        assertNull(result)
    }
}

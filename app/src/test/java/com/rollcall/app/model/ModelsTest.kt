package com.rollcall.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelsTest {

    // ---- AttendanceStatus / TaskPriority ----

    @Test
    fun `AttendanceStatus fromKey resolves known keys`() {
        assertEquals(AttendanceStatus.PRESENT, AttendanceStatus.fromKey("present"))
        assertEquals(AttendanceStatus.ABSENT, AttendanceStatus.fromKey("absent"))
        assertEquals(AttendanceStatus.NOCLASS, AttendanceStatus.fromKey("noclass"))
    }

    @Test
    fun `AttendanceStatus fromKey returns null for unknown or missing keys`() {
        assertNull(AttendanceStatus.fromKey("bogus"))
        assertNull(AttendanceStatus.fromKey(null))
    }

    @Test
    fun `TaskPriority fromLevel resolves known levels and defaults to MEDIUM`() {
        assertEquals(TaskPriority.LOW, TaskPriority.fromLevel(0))
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromLevel(1))
        assertEquals(TaskPriority.HIGH, TaskPriority.fromLevel(2))
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromLevel(99))
    }

    // ---- subjectName ----

    @Test
    fun `subjectName resolves a known subject`() {
        val state = AppState(subjects = listOf(Subject(id = "s1", name = "Physics")))
        assertEquals("Physics", state.subjectName("s1"))
    }

    @Test
    fun `subjectName falls back to Untitled for an unknown id`() {
        val state = AppState()
        assertEquals("Untitled", state.subjectName("missing"))
    }

    // ---- periodIdFor ----

    @Test
    fun `periodIdFor is deterministic from day and slot index`() {
        assertEquals("Mon-2", periodIdFor("Mon", 2))
    }

    // ---- formatHmLabel / stepTime ----

    @Test
    fun `formatHmLabel renders morning and afternoon times`() {
        assertEquals("9:30AM", formatHmLabel("09:30"))
        assertEquals("5:30PM", formatHmLabel("17:30"))
        assertEquals("12PM", formatHmLabel("12:00"))
        assertEquals("12AM", formatHmLabel("00:00"))
    }

    @Test
    fun `stepTime advances within the same day`() {
        assertEquals("10:30", stepTime("09:30", 60))
    }

    @Test
    fun `stepTime clamps at the start and end of the sane day range`() {
        assertEquals("00:00", stepTime("00:15", -30))
        assertEquals("23:30", stepTime("23:30", 60))
    }

    // ---- generateSlots ----

    @Test
    fun `generateSlots produces back-to-back slots covering the day window`() {
        val slots = generateSlots(Settings(dayStart = "09:00", dayEnd = "11:00", slotMinutes = 60))
        assertEquals(2, slots.size)
        assertEquals(0, slots[0].index)
        assertEquals(9 * 60, slots[0].startMinutes)
        assertEquals(10 * 60, slots[0].endMinutes)
        assertEquals(1, slots[1].index)
        assertEquals(10 * 60, slots[1].startMinutes)
        assertEquals(11 * 60, slots[1].endMinutes)
    }

    @Test
    fun `generateSlots drops a final slot that would overflow the day end`() {
        val slots = generateSlots(Settings(dayStart = "09:00", dayEnd = "10:30", slotMinutes = 60))
        assertEquals(1, slots.size)
    }

    @Test
    fun `generateSlots enforces a minimum slot length of 15 minutes`() {
        val slots = generateSlots(Settings(dayStart = "09:00", dayEnd = "10:00", slotMinutes = 1))
        // Should step by 15 minutes, not 1, giving 4 slots instead of 60.
        assertEquals(4, slots.size)
    }

    // ---- rebuildRoutineSkeleton ----

    @Test
    fun `rebuildRoutineSkeleton creates exactly one period per slot per day`() {
        val state = AppState(settings = Settings(dayStart = "09:00", dayEnd = "11:00", slotMinutes = 60))
        val routine = rebuildRoutineSkeleton(state)
        assertEquals(DISPLAY_ORDER.toSet(), routine.keys)
        for (day in DISPLAY_ORDER) {
            assertEquals(2, routine[day]!!.size)
            assertEquals(periodIdFor(day, 0), routine[day]!![0].id)
        }
    }

    @Test
    fun `rebuildRoutineSkeleton preserves existing subject assignments at matching slots`() {
        val settings = Settings(dayStart = "09:00", dayEnd = "11:00", slotMinutes = 60)
        val state = AppState(
            settings = settings,
            routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = "s1"), Period(id = "Mon-1", subjectId = "s2")))
        )
        val routine = rebuildRoutineSkeleton(state, preserveExisting = true)
        assertEquals("s1", routine["Mon"]!![0].subjectId)
        assertEquals("s2", routine["Mon"]!![1].subjectId)
    }

    @Test
    fun `rebuildRoutineSkeleton clears assignments when preserveExisting is false`() {
        val settings = Settings(dayStart = "09:00", dayEnd = "11:00", slotMinutes = 60)
        val state = AppState(
            settings = settings,
            routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = "s1"), Period(id = "Mon-1", subjectId = "s2")))
        )
        val routine = rebuildRoutineSkeleton(state, preserveExisting = false)
        assertEquals("", routine["Mon"]!![0].subjectId)
        assertEquals("", routine["Mon"]!![1].subjectId)
    }

    @Test
    fun `rebuildRoutineSkeleton drops assignments at slots that no longer exist`() {
        // Old routine had 3 slots, new settings only produce 1.
        val settings = Settings(dayStart = "09:00", dayEnd = "10:00", slotMinutes = 60)
        val state = AppState(
            settings = settings,
            routine = mapOf(
                "Mon" to listOf(
                    Period(id = "Mon-0", subjectId = "s1"),
                    Period(id = "Mon-1", subjectId = "s2"),
                    Period(id = "Mon-2", subjectId = "s3")
                )
            )
        )
        val routine = rebuildRoutineSkeleton(state)
        assertEquals(1, routine["Mon"]!!.size)
        assertEquals("s1", routine["Mon"]!![0].subjectId)
    }
}

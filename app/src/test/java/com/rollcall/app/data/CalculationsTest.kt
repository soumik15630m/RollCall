package com.rollcall.app.data

import com.rollcall.app.model.AppState
import com.rollcall.app.model.AttendanceStatus
import com.rollcall.app.model.Mark
import com.rollcall.app.model.Period
import com.rollcall.app.model.Settings
import com.rollcall.app.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculationsTest {

    // ---- date helpers ----

    @Test
    fun `dayKeyFromDateKey maps known dates to the right weekday`() {
        // 2024-01-01 was a Monday.
        assertEquals("Mon", dayKeyFromDateKey("2024-01-01"))
        assertEquals("Tue", dayKeyFromDateKey("2024-01-02"))
        assertEquals("Sun", dayKeyFromDateKey("2024-01-07"))
    }

    @Test
    fun `addDays moves forward and backward across month boundaries`() {
        assertEquals("2024-02-01", addDays("2024-01-31", 1))
        assertEquals("2024-01-31", addDays("2024-02-01", -1))
    }

    @Test
    fun `parseDateKey and formatDate round-trip`() {
        val key = "2024-03-15"
        assertEquals(key, formatDate(parseDateKey(key)))
    }

    @Test
    fun `prettyDate formats in day month year form`() {
        assertEquals("15 Mar 2024", prettyDate("2024-03-15"))
    }

    @Test
    fun `isHoliday true for explicit holiday`() {
        val state = AppState(holidays = listOf("2024-01-01"))
        assertTrue(isHoliday(state, "2024-01-01"))
    }

    @Test
    fun `isHoliday true for weekly off day`() {
        val state = AppState(settings = Settings(weeklyOff = setOf("Sat", "Sun")))
        assertTrue(isHoliday(state, "2024-01-06")) // Saturday
    }

    @Test
    fun `isHoliday false for an ordinary weekday`() {
        val state = AppState(settings = Settings(weeklyOff = setOf("Sat", "Sun")))
        assertFalse(isHoliday(state, "2024-01-02")) // Tuesday
    }

    // ---- computeConducted ----

    @Test
    fun `computeConducted counts present absent and noclass separately`() {
        val sub = Subject(id = "s1", name = "Maths")
        val state = AppState(
            subjects = listOf(sub),
            attendance = mapOf(
                "2024-01-01" to mapOf("Mon-0" to Mark(AttendanceStatus.PRESENT, "s1")),
                "2024-01-02" to mapOf("Tue-0" to Mark(AttendanceStatus.ABSENT, "s1")),
                "2024-01-03" to mapOf("Wed-0" to Mark(AttendanceStatus.NOCLASS, "s1"))
            )
        )
        val result = computeConducted(state)
        val totals = result.bySubjectId["s1"]!!
        assertEquals(1, totals.present)
        assertEquals(1, totals.absent)
        assertEquals(1, totals.noclass)
        assertEquals(2, totals.conducted) // noclass doesn't count as conducted
        assertEquals(1, totals.attended)
        assertEquals(2, result.total.conducted)
    }

    @Test
    fun `computeConducted includes subjects with zero attendance`() {
        val sub = Subject(id = "s1", name = "Maths")
        val state = AppState(subjects = listOf(sub))
        val result = computeConducted(state)
        assertTrue(result.bySubjectId.containsKey("s1"))
        assertEquals(0, result.bySubjectId["s1"]!!.conducted)
    }

    @Test
    fun `computeConducted ignores marks with blank subjectId`() {
        val state = AppState(
            attendance = mapOf("2024-01-01" to mapOf("Mon-0" to Mark(AttendanceStatus.PRESENT, "")))
        )
        val result = computeConducted(state)
        assertEquals(0, result.total.conducted)
    }

    // ---- computeRemaining ----

    @Test
    fun `computeRemaining is zero when semester end is unset`() {
        val state = AppState(settings = Settings(semEnd = ""))
        assertEquals(0, computeRemaining(state).total)
    }

    @Test
    fun `computeRemaining is zero when semester already ended`() {
        val state = AppState(settings = Settings(semEnd = "2000-01-01"))
        assertEquals(0, computeRemaining(state).total)
    }

    // ---- bunkPlan ----

    @Test
    fun `bunkPlan is Empty when there are no classes at all`() {
        assertEquals(BunkPlan.Empty, bunkPlan(conducted = 0, attended = 0, remaining = 0, target = 75))
    }

    @Test
    fun `bunkPlan is Safe and reports how many can be skipped`() {
        // 80 conducted all attended, 20 remaining, target 75% -> already meets target even if every
        // remaining class is skipped, so canSkip equals the full remaining count.
        val plan = bunkPlan(conducted = 80, attended = 80, remaining = 20, target = 75)
        assertTrue(plan is BunkPlan.Safe)
        assertEquals(20, (plan as BunkPlan.Safe).canSkip)
    }

    @Test
    fun `bunkPlan is Attend when currently below target but recoverable`() {
        // 10 conducted, 5 attended (50%), 10 remaining, target 75% of 20 total = 15 needed -> must attend 10 of 10.
        val plan = bunkPlan(conducted = 10, attended = 5, remaining = 10, target = 75)
        assertTrue(plan is BunkPlan.Attend)
        assertEquals(10, (plan as BunkPlan.Attend).mustAttend)
    }

    @Test
    fun `bunkPlan is Impossible when target can never be reached`() {
        // 100 conducted, 0 attended, 0 remaining -> max achievable is 0%.
        val plan = bunkPlan(conducted = 100, attended = 0, remaining = 0, target = 75)
        assertTrue(plan is BunkPlan.Impossible)
    }

    // ---- pctOf / attendanceRiskLabel / toneForPct ----

    @Test
    fun `pctOf returns zero for zero conducted to avoid division by zero`() {
        assertEquals(0.0, pctOf(0, 0), 0.0001)
    }

    @Test
    fun `pctOf computes a straightforward percentage`() {
        assertEquals(75.0, pctOf(3, 4), 0.0001)
    }

    @Test
    fun `attendanceRiskLabel buckets into Safe Caution and Danger`() {
        assertEquals("Safe", attendanceRiskLabel(80.0, 75))
        assertEquals("Caution", attendanceRiskLabel(72.0, 75))
        assertEquals("Danger", attendanceRiskLabel(50.0, 75))
    }

    @Test
    fun `toneForPct is NEUTRAL when nothing has been conducted yet`() {
        assertEquals(Tone.NEUTRAL, toneForPct(conducted = 0, pct = 0.0, target = 75))
    }

    @Test
    fun `toneForPct is PRESENT at or above target`() {
        assertEquals(Tone.PRESENT, toneForPct(conducted = 10, pct = 80.0, target = 75))
    }

    @Test
    fun `toneForPct is WARN within 8 points below target`() {
        assertEquals(Tone.WARN, toneForPct(conducted = 10, pct = 70.0, target = 75))
    }

    @Test
    fun `toneForPct is ABSENT more than 8 points below target`() {
        assertEquals(Tone.ABSENT, toneForPct(conducted = 10, pct = 50.0, target = 75))
    }

    // ---- simulateBunkScenario ----

    @Test
    fun `simulateBunkScenario clamps skips to the number of future classes`() {
        val scenario = simulateBunkScenario(
            conducted = 0,
            attended = 0,
            futureClasses = 5,
            skippedClasses = 100,
            target = 75
        )
        assertEquals(5, scenario.skippedClasses)
        assertEquals(0, scenario.attendedAfterSkip)
    }

    @Test
    fun `simulateBunkScenario needs zero extra classes when already at target`() {
        val scenario = simulateBunkScenario(
            conducted = 10,
            attended = 10,
            futureClasses = 0,
            skippedClasses = 0,
            target = 75
        )
        assertEquals(0, scenario.neededToRecover)
        assertEquals(100.0, scenario.projectedPct, 0.0001)
    }

    // ---- isPerfectWeek ----

    @Test
    fun `isPerfectWeek true when nothing was scheduled this week`() {
        val state = AppState(settings = Settings(weeklyOff = setOf("Sat", "Sun")))
        assertTrue(isPerfectWeek(state))
    }

    @Test
    fun `isPerfectWeek false when a scheduled class was never marked`() {
        val today = todayKey()
        val dayKey = dayKeyFromDateKey(today)
        val state = AppState(
            settings = Settings(weeklyOff = emptySet()),
            routine = mapOf(dayKey to listOf(Period(id = "$dayKey-0", subjectId = "s1")))
        )
        assertFalse(isPerfectWeek(state))
    }

    @Test
    fun `isPerfectWeek false when a scheduled class was marked absent`() {
        val today = todayKey()
        val dayKey = dayKeyFromDateKey(today)
        val state = AppState(
            settings = Settings(weeklyOff = emptySet()),
            routine = mapOf(dayKey to listOf(Period(id = "$dayKey-0", subjectId = "s1"))),
            attendance = mapOf(today to mapOf("$dayKey-0" to Mark(AttendanceStatus.ABSENT, "s1")))
        )
        assertFalse(isPerfectWeek(state))
    }

    // ---- dayAggregateStatus ----

    @Test
    fun `dayAggregateStatus is BLANK when nothing is scheduled`() {
        val state = AppState()
        assertEquals(DayCellStatus.BLANK, dayAggregateStatus(state, "2024-01-01"))
    }

    @Test
    fun `dayAggregateStatus is HOLIDAY for an explicit holiday with classes scheduled`() {
        val state = AppState(
            holidays = listOf("2024-01-01"),
            routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = "s1")))
        )
        assertEquals(DayCellStatus.HOLIDAY, dayAggregateStatus(state, "2024-01-01"))
    }

    @Test
    fun `dayAggregateStatus is PENDING for a future scheduled day`() {
        val farFuture = addDays(todayKey(), 365)
        val dayKey = dayKeyFromDateKey(farFuture)
        val state = AppState(routine = mapOf(dayKey to listOf(Period(id = "p0", subjectId = "s1"))))
        assertEquals(DayCellStatus.PENDING, dayAggregateStatus(state, farFuture))
    }

    @Test
    fun `dayAggregateStatus is MIXED when some periods present and some absent`() {
        val state = AppState(
            routine = mapOf(
                "Mon" to listOf(
                    Period(id = "Mon-0", subjectId = "s1"),
                    Period(id = "Mon-1", subjectId = "s2")
                )
            ),
            attendance = mapOf(
                "2024-01-01" to mapOf(
                    "Mon-0" to Mark(AttendanceStatus.PRESENT, "s1"),
                    "Mon-1" to Mark(AttendanceStatus.ABSENT, "s2")
                )
            )
        )
        assertEquals(DayCellStatus.MIXED, dayAggregateStatus(state, "2024-01-01"))
    }

    @Test
    fun `dayAggregateStatus is VOID when every period is marked noclass`() {
        val state = AppState(
            routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = "s1"))),
            attendance = mapOf("2024-01-01" to mapOf("Mon-0" to Mark(AttendanceStatus.NOCLASS, "s1")))
        )
        assertEquals(DayCellStatus.VOID, dayAggregateStatus(state, "2024-01-01"))
    }

    // ---- subjectStatusForDate ----

    @Test
    fun `subjectStatusForDate is NOT_SCHEDULED when the subject has no period that day`() {
        val state = AppState(routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = "s1"))))
        assertEquals(SubjectDayStatus.NOT_SCHEDULED, subjectStatusForDate(state, "s2", "2024-01-01"))
    }

    @Test
    fun `subjectStatusForDate reflects the recorded mark`() {
        val state = AppState(
            routine = mapOf("Mon" to listOf(Period(id = "Mon-0", subjectId = "s1"))),
            attendance = mapOf("2024-01-01" to mapOf("Mon-0" to Mark(AttendanceStatus.PRESENT, "s1")))
        )
        assertEquals(SubjectDayStatus.PRESENT, subjectStatusForDate(state, "s1", "2024-01-01"))
    }
}

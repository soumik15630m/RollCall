package com.rollcall.app.data

import com.rollcall.app.model.AppState
import com.rollcall.app.model.AttendanceStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

/**
 * Business Midnight: The day rolls over at 4:00 AM instead of 12:00 AM.
 */
fun todayKey(): String {
    val now = LocalDateTime.now()
    return if (now.toLocalTime().isBefore(LocalTime.of(4, 0))) {
        now.toLocalDate().minusDays(1).format(dtf)
    } else {
        now.toLocalDate().format(dtf)
    }
}

fun formatDate(date: LocalDate): String = date.format(dtf)

fun parseDateKey(key: String): LocalDate = LocalDate.parse(key, dtf)

fun addDays(key: String, n: Int): String = parseDateKey(key).plusDays(n.toLong()).format(dtf)

fun dayKeyFromDateKey(key: String): String {
    val date = parseDateKey(key)
    return when (date.dayOfWeek.value) {
        1 -> "Mon"
        2 -> "Tue"
        3 -> "Wed"
        4 -> "Thu"
        5 -> "Fri"
        6 -> "Sat"
        7 -> "Sun"
        else -> "Mon"
    }
}

fun prettyDate(key: String): String {
    val date = parseDateKey(key)
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
    return date.format(formatter)
}

fun isHoliday(state: AppState, dateKey: String): Boolean {
    if (state.holidays.contains(dateKey)) return true
    return state.settings.weeklyOff.contains(dayKeyFromDateKey(dateKey))
}

data class SubjectTotals(
    var present: Int = 0,
    var absent: Int = 0,
    var noclass: Int = 0,
    var conducted: Int = 0,
    var attended: Int = 0
)

data class ConductedResult(val bySubjectId: Map<String, SubjectTotals>, val total: SubjectTotals)

/**
 * FIXED: Now includes ALL subjects from the subjects list, even if zero attendance.
 */
fun computeConducted(state: AppState): ConductedResult {
    val bySubjectId = state.subjects.associate { it.id to SubjectTotals() }.toMutableMap()
    val total = SubjectTotals()

    for ((_, marks) in state.attendance) {
        for ((_, mark) in marks) {
            val sid = mark.subjectId
            if (sid.isEmpty()) continue
            val t = bySubjectId.getOrPut(sid) { SubjectTotals() }
            when (mark.status) {
                AttendanceStatus.NOCLASS -> {
                    t.noclass++; total.noclass++
                }
                AttendanceStatus.PRESENT -> {
                    t.present++; t.conducted++; t.attended++
                    total.present++; total.conducted++; total.attended++
                }
                AttendanceStatus.ABSENT -> {
                    t.absent++; t.conducted++
                    total.absent++; total.conducted++
                }
            }
        }
    }
    return ConductedResult(bySubjectId, total)
}

data class RemainingResult(val bySubjectId: Map<String, Int>, val total: Int)

fun computeRemaining(state: AppState): RemainingResult {
    val bySubjectId = state.subjects.associate { it.id to 0 }.toMutableMap()
    var total = 0
    val end = state.settings.semEnd
    val start = todayKey()
    if (end.isEmpty() || end < start) return RemainingResult(bySubjectId, 0)

    var cursor = start
    var guard = 0
    while (cursor <= end && guard < 1100) {
        guard++
        if (!isHoliday(state, cursor)) {
            val dayKey = dayKeyFromDateKey(cursor)
            val periods = state.routine[dayKey] ?: emptyList()
            val marksToday = state.attendance[cursor] ?: emptyMap()
            for (p in periods) {
                if (p.subjectId.isEmpty()) continue
                if (marksToday.containsKey(p.id)) continue
                bySubjectId[p.subjectId] = (bySubjectId[p.subjectId] ?: 0) + 1
                total++
            }
        }
        cursor = addDays(cursor, 1)
    }
    return RemainingResult(bySubjectId, total)
}

sealed class BunkPlan {
    data object Empty : BunkPlan()
    data class Safe(val canSkip: Int) : BunkPlan()
    data class Attend(val mustAttend: Int, val remaining: Int) : BunkPlan()
    data class Impossible(val maxPct: Double) : BunkPlan()
}

data class BunkScenario(
    val skippedClasses: Int,
    val attendedAfterSkip: Int,
    val conductedAfterSkip: Int,
    val projectedPct: Double,
    val neededToRecover: Int,
    val maxFutureSkips: Int
)

fun bunkPlan(conducted: Int, attended: Int, remaining: Int, target: Int): BunkPlan {
    val totalFinal = conducted + remaining
    if (totalFinal == 0) return BunkPlan.Empty
    val needed = Math.ceil((target / 100.0) * totalFinal).toInt()
    if (attended >= needed) {
        var canSkip = attended + remaining - needed
        canSkip = canSkip.coerceIn(0, remaining)
        return BunkPlan.Safe(canSkip)
    }
    val shortfall = needed - attended
    if (shortfall <= remaining) {
        return BunkPlan.Attend(shortfall, remaining)
    }
    val maxPct = (attended + remaining).toDouble() / totalFinal * 100.0
    return BunkPlan.Impossible(maxPct)
}

fun simulateBunkScenario(
    conducted: Int,
    attended: Int,
    futureClasses: Int,
    skippedClasses: Int,
    target: Int
): BunkScenario {
    val appliedSkips = skippedClasses.coerceAtLeast(0).coerceAtMost(futureClasses)
    val futureAttended = (futureClasses - appliedSkips).coerceAtLeast(0)
    val attendedAfterSkip = attended + futureAttended
    val conductedAfterSkip = conducted + futureClasses
    val projectedPct = pctOf(attendedAfterSkip, conductedAfterSkip)
    val neededToRecover = if (projectedPct >= target) 0 else {
        var extra = 0
        while (pctOf(attendedAfterSkip + extra, conductedAfterSkip + extra) < target && extra < 1000) {
            extra++
        }
        extra
    }
    val maxFutureSkips = when (val plan = bunkPlan(conducted, attended, futureClasses, target)) {
        is BunkPlan.Safe -> plan.canSkip
        is BunkPlan.Attend -> 0
        is BunkPlan.Impossible -> 0
        BunkPlan.Empty -> 0
    }
    return BunkScenario(
        skippedClasses = appliedSkips,
        attendedAfterSkip = attendedAfterSkip,
        conductedAfterSkip = conductedAfterSkip,
        projectedPct = projectedPct,
        neededToRecover = neededToRecover,
        maxFutureSkips = maxFutureSkips
    )
}

fun attendanceRiskLabel(pct: Double, target: Int): String = when {
    pct >= target -> "Safe"
    pct >= target - 5 -> "Caution"
    else -> "Danger"
}

fun pctOf(a: Int, c: Int): Double = if (c > 0) a.toDouble() / c * 100.0 else 0.0

fun planHeadline(plan: BunkPlan, target: Int): String = when (plan) {
    is BunkPlan.Empty -> "No classes recorded or scheduled yet."
    is BunkPlan.Safe -> {
        if (plan.canSkip == 0) "On the edge \u2014 attend every remaining class to hold $target%."
        else "You can skip ${plan.canSkip} more class${if (plan.canSkip == 1) "" else "es"} and stay at $target%."
    }
    is BunkPlan.Attend -> "Attend at least ${plan.mustAttend} of your next ${plan.remaining} classes to reach $target%."
    is BunkPlan.Impossible -> "Even attending everything left, you'll max out at ${"%.1f".format(plan.maxPct)}% \u2014 below your $target% target."
}

enum class Tone { NEUTRAL, PRESENT, WARN, ABSENT }

fun toneForPct(conducted: Int, pct: Double, target: Int): Tone {
    if (conducted == 0) return Tone.NEUTRAL
    return when {
        pct >= target -> Tone.PRESENT
        pct >= target - 8 -> Tone.WARN
        else -> Tone.ABSENT
    }
}

/**
 * Check if the last 7 days (including today) have 100% attendance.
 * Excludes holidays and no-class days.
 */
fun isPerfectWeek(state: AppState): Boolean {
    val today = todayKey()
    for (i in 0..6) {
        val date = addDays(today, -i)
        if (isHoliday(state, date)) continue

        val dayKey = dayKeyFromDateKey(date)
        val scheduled = state.routine[dayKey]?.filter { it.subjectId.isNotEmpty() } ?: emptyList()
        if (scheduled.isEmpty()) continue

        val marks = state.attendance[date] ?: return false // Missing marks for a scheduled day
        for (p in scheduled) {
            val mark = marks[p.id] ?: return false // Unmarked class
            if (mark.status == AttendanceStatus.ABSENT) return false
        }
    }
    return true
}

enum class DayCellStatus { BLANK, HOLIDAY, PENDING, PRESENT, ABSENT, MIXED, VOID }

fun dayAggregateStatus(state: AppState, dateKey: String): DayCellStatus {
    val dayKey = dayKeyFromDateKey(dateKey)
    val periods = (state.routine[dayKey] ?: emptyList()).filter { it.subjectId.isNotEmpty() }
    if (periods.isEmpty()) return DayCellStatus.BLANK
    if (isHoliday(state, dateKey)) return DayCellStatus.HOLIDAY
    val today = todayKey()
    if (dateKey > today) return DayCellStatus.PENDING
    val marks = state.attendance[dateKey] ?: return DayCellStatus.PENDING
    val countable = periods.mapNotNull { marks[it.id]?.status }.filter { it == AttendanceStatus.PRESENT || it == AttendanceStatus.ABSENT }
    val allVoid = periods.isNotEmpty() && periods.all { marks[it.id]?.status == AttendanceStatus.NOCLASS }
    if (allVoid) return DayCellStatus.VOID
    if (countable.isEmpty()) return DayCellStatus.PENDING
    val allPresent = countable.all { it == AttendanceStatus.PRESENT }
    val allAbsent = countable.all { it == AttendanceStatus.ABSENT }
    return when {
        allPresent -> DayCellStatus.PRESENT
        allAbsent -> DayCellStatus.ABSENT
        else -> DayCellStatus.MIXED
    }
}

enum class SubjectDayStatus { NOT_SCHEDULED, HOLIDAY, PENDING, PRESENT, ABSENT, VOID }

fun subjectStatusForDate(state: AppState, subjectId: String, dateKey: String): SubjectDayStatus {
    val dayKey = dayKeyFromDateKey(dateKey)
    val period = (state.routine[dayKey] ?: emptyList()).find { it.subjectId == subjectId }
        ?: return SubjectDayStatus.NOT_SCHEDULED
    if (isHoliday(state, dateKey)) return SubjectDayStatus.HOLIDAY
    val today = todayKey()
    if (dateKey > today) return SubjectDayStatus.PENDING
    val mark = state.attendance[dateKey]?.get(period.id) ?: return SubjectDayStatus.PENDING
    return when (mark.status) {
        AttendanceStatus.PRESENT -> SubjectDayStatus.PRESENT
        AttendanceStatus.ABSENT -> SubjectDayStatus.ABSENT
        AttendanceStatus.NOCLASS -> SubjectDayStatus.VOID
    }
}

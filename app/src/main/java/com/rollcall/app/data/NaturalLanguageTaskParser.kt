package com.rollcall.app.data

import com.rollcall.app.model.TaskPriority
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Result of interpreting a quick-add string like
 * "Read chapter 4 tomorrow at 5pm !high #Physics".
 * Any field left blank/null means the input didn't specify it.
 */
data class ParsedTaskInput(
    val title: String,
    val dueDate: String = "",
    val dueTime: String = "",
    val priority: TaskPriority? = null,
    val subjectHint: String? = null
)

/**
 * Lightweight natural-language parser for the task quick-add bar. Recognises relative
 * dates (today/tomorrow/weekday/"in N days"), clock times (5pm, 17:30), a `!priority`
 * flag and a `#subject` hint, and strips the recognised tokens out of the title.
 */
object NaturalLanguageTaskParser {

    private val weekdays: Map<String, DayOfWeek> = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY
    )

    fun parse(input: String, today: LocalDate = LocalDate.now()): ParsedTaskInput {
        val words = input.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val titleWords = mutableListOf<String>()
        var dueDate = ""
        var dueTime = ""
        var priority: TaskPriority? = null
        var subjectHint: String? = null

        var i = 0
        while (i < words.size) {
            val w = words[i]
            val lw = w.lowercase().trim('.', ',', '?')
            val next = words.getOrNull(i + 1)?.lowercase()?.trim('.', ',', '?')
            var consumed = 1

            when {
                w.startsWith("#") && w.length > 1 -> subjectHint = w.drop(1)

                w.startsWith("!") && w.length > 1 -> {
                    val p = priorityFor(w.drop(1).lowercase())
                    if (p != null) priority = p else titleWords.add(w)
                }

                lw in setOf("p1", "p2", "p3") -> priority = priorityFor(lw)

                lw == "today" || lw == "tod" -> dueDate = today.toString()
                lw == "tomorrow" || lw == "tmr" || lw == "tom" -> dueDate = today.plusDays(1).toString()

                lw == "next" && next == "week" -> { dueDate = today.plusWeeks(1).toString(); consumed = 2 }
                lw == "next" && next != null && weekdays.containsKey(next) -> {
                    dueDate = upcomingWeekday(today, weekdays.getValue(next)).plusWeeks(1).toString()
                    consumed = 2
                }
                weekdays.containsKey(lw) -> dueDate = upcomingWeekday(today, weekdays.getValue(lw)).toString()

                lw == "in" && next?.toLongOrNull() != null &&
                    words.getOrNull(i + 2)?.lowercase()?.startsWith("day") == true -> {
                    dueDate = today.plusDays(next.toLong()).toString(); consumed = 3
                }
                lw == "in" && next?.toLongOrNull() != null &&
                    words.getOrNull(i + 2)?.lowercase()?.startsWith("week") == true -> {
                    dueDate = today.plusWeeks(next.toLong()).toString(); consumed = 3
                }

                lw == "at" && next != null && parseTime(next) != null -> {
                    dueTime = parseTime(next)!!; consumed = 2
                }
                parseTime(lw) != null -> dueTime = parseTime(lw)!!

                else -> titleWords.add(w)
            }
            i += consumed
        }

        val title = titleWords.joinToString(" ").trim()
        return ParsedTaskInput(
            title = title.ifBlank { input.trim() },
            dueDate = dueDate,
            dueTime = dueTime,
            priority = priority,
            subjectHint = subjectHint
        )
    }

    private fun priorityFor(token: String): TaskPriority? = when (token) {
        "high", "h", "1", "p1", "urgent" -> TaskPriority.HIGH
        "med", "medium", "m", "2", "p2" -> TaskPriority.MEDIUM
        "low", "l", "3", "p3" -> TaskPriority.LOW
        else -> null
    }

    /** Upcoming occurrence of [target] strictly after [from] (never today). */
    private fun upcomingWeekday(from: LocalDate, target: DayOfWeek): LocalDate {
        var days = (target.value - from.dayOfWeek.value + 7) % 7
        if (days == 0) days = 7
        return from.plusDays(days.toLong())
    }

    /** Parses "5pm", "5:30pm", "17:00". Bare numbers without am/pm or ':' are not times. */
    private fun parseTime(token: String): String? {
        val t = token.lowercase().trim('.', ',')
        val m = Regex("""^(\d{1,2})(?::(\d{2}))?(am|pm)?$""").matchEntire(t) ?: return null
        val ampm = m.groupValues[3]
        val hasColon = t.contains(":")
        if (ampm.isEmpty() && !hasColon) return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        if (ampm == "pm" && hour < 12) hour += 12
        if (ampm == "am" && hour == 12) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return "%02d:%02d".format(hour, minute)
    }
}

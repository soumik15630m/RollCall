package com.rollcall.app.data.repository

import com.rollcall.app.data.*
import com.rollcall.app.data.local.*
import com.rollcall.app.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AttendanceRepository(private val dao: AttendanceDao) {

    val subjects: Flow<List<Subject>> = dao.getAllSubjects().map { entities ->
        entities.map { Subject(it.id, it.name) }
    }

    val subjectTotals: Flow<Map<String, com.rollcall.app.data.SubjectTotals>> = dao.getSubjectTotals().map { pojos ->
        pojos.associate {
            it.subjectId to com.rollcall.app.data.SubjectTotals(
                present = it.present,
                absent = it.absent,
                noclass = it.noclass,
                conducted = it.conducted,
                attended = it.attended
            )
        }
    }

    val routine: Flow<Map<String, List<Period>>> = dao.getAllPeriods().map { entities ->
        entities.groupBy { it.day }.mapValues { entry ->
            entry.value.sortedBy { it.slotIndex }.map { Period(it.id, it.subjectId) }
        }
    }

    val marks: Flow<Map<String, Map<String, Mark>>> = dao.getAllMarks().map { entities ->
        entities.groupBy { it.date }.mapValues { entry ->
            entry.value.mapNotNull { e ->
                AttendanceStatus.fromKey(e.status)?.let { status -> e.periodId to Mark(status, e.subjectId) }
            }.toMap()
        }
    }

    val holidays: Flow<List<String>> = dao.getAllHolidays().map { entities ->
        entities.map { it.date }
    }

    val settings: Flow<Settings> = dao.getSettings().map { entity ->
        if (entity == null) Settings()
        else Settings(
            target = entity.target,
            semStart = entity.semStart,
            semEnd = entity.semEnd,
            weeklyOff = try {
                Json.decodeFromString<Set<String>>(entity.weeklyOffJson)
            } catch (e: Exception) {
                setOf("Sat", "Sun")
            },
            dayStart = entity.dayStart,
            dayEnd = entity.dayEnd,
            slotMinutes = entity.slotMinutes
        )
    }

    val appState: Flow<AppState> = combine(
        subjects, routine, settings, holidays, marks
    ) { subjects, routine, settings, holidays, marks ->
        AppState(subjects, routine, settings, holidays, marks)
    }

    // Write operations
    suspend fun addSubject(name: String, id: String) {
        dao.insertSubject(SubjectEntity(id, name))
    }

    suspend fun renameSubject(id: String, newName: String) {
        dao.renameSubject(id, newName)
    }

    suspend fun deleteSubject(subjectId: String) {
        dao.deleteSubject(SubjectEntity(subjectId, ""))
        dao.clearSubjectFromRoutine(subjectId)
        dao.deleteMarksForSubject(subjectId)
        dao.deleteTasksForSubject(subjectId)
        dao.deleteFocusSessionsForSubject(subjectId)
    }

    suspend fun assignSlot(day: String, slotIndex: Int, periodId: String, subjectId: String) {
        dao.updatePeriodSubject(periodId, subjectId)
    }

    suspend fun setMark(date: String, periodId: String, subjectId: String, status: AttendanceStatus) {
        val existingMarks = dao.getMarksForDate(date)
        val existing = existingMarks.find { it.periodId == periodId }
        if (AttendanceStatus.fromKey(existing?.status) == status) {
            deleteMark(date, periodId)
        } else {
            dao.insertMark(MarkEntity(date = date, periodId = periodId, subjectId = subjectId, status = status.key))
        }
    }

    suspend fun updateMark(date: String, periodId: String, subjectId: String, status: AttendanceStatus) {
        dao.insertMark(MarkEntity(date = date, periodId = periodId, subjectId = subjectId, status = status.key))
    }

    suspend fun deleteMark(date: String, periodId: String) {
        dao.deleteMark(date, periodId)
    }

    suspend fun markAllPresent(date: String, periods: List<Period>) {
        periods.forEach { p ->
            if (p.subjectId.isNotEmpty()) {
                dao.insertMark(MarkEntity(date = date, periodId = p.id, subjectId = p.subjectId, status = AttendanceStatus.PRESENT.key))
            }
        }
    }

    suspend fun toggleHoliday(date: String, isHoliday: Boolean) {
        if (isHoliday) {
            removeHoliday(date)
        } else {
            addHoliday(date)
        }
    }

    suspend fun addHoliday(date: String) {
        dao.insertHoliday(HolidayEntity(date))
        dao.clearMarksForDate(date)
    }

    suspend fun addHolidayRange(startDate: String, endDate: String) {
        var cursor = java.time.LocalDate.parse(startDate)
        val end = java.time.LocalDate.parse(endDate)
        while (!cursor.isAfter(end)) {
            addHoliday(cursor.toString())
            cursor = cursor.plusDays(1)
        }
    }

    suspend fun removeHoliday(date: String) {
        dao.deleteHoliday(HolidayEntity(date))
    }

    suspend fun saveSettings(settings: Settings) {
        dao.saveSettings(SettingsEntity(
            target = settings.target,
            semStart = settings.semStart,
            semEnd = settings.semEnd,
            weeklyOffJson = Json.encodeToString(settings.weeklyOff),
            dayStart = settings.dayStart,
            dayEnd = settings.dayEnd,
            slotMinutes = settings.slotMinutes
        ))
    }

    suspend fun rebuildRoutine(settings: Settings, preserveExisting: Boolean, currentRoutine: Map<String, List<Period>>) {
        val slots = generateSlots(settings)
        val newEntities = mutableListOf<PeriodEntity>()
        for (day in DISPLAY_ORDER) {
            val oldDayPeriods = currentRoutine[day] ?: emptyList()
            for (idx in slots.indices) {
                val existingSubjectId = if (preserveExisting && idx < oldDayPeriods.size) {
                    oldDayPeriods[idx].subjectId
                } else ""

                newEntities.add(PeriodEntity(
                    id = periodIdFor(day, idx),
                    day = day,
                    slotIndex = idx,
                    subjectId = existingSubjectId
                ))
            }
        }
        dao.clearRoutine()
        dao.insertPeriods(newEntities)
    }

    /** Cheap check used at launch to decide whether to offer a backup restore (reads 3 small tables). */
    suspend fun hasAnyData(): Boolean {
        if (dao.getAllSubjects().first().isNotEmpty()) return true
        if (dao.getAllMarks().first().isNotEmpty()) return true
        return dao.getAllTasks().first().isNotEmpty()
    }

    suspend fun exportBackup(): BackupSnapshot {
        val subjectList = dao.getAllSubjects().first().map { Subject(it.id, it.name) }
        val routineMap = dao.getAllPeriods().first()
            .groupBy { it.day }
            .mapValues { entry -> entry.value.sortedBy { it.slotIndex }.map { Period(it.id, it.subjectId) } }
        val currentSettings = settings.first()
        val holidayDates = dao.getAllHolidays().first().map { it.date }
        val attendanceMarks = dao.getAllMarks().first().map {
            BackupMark(it.date, it.periodId, it.subjectId, it.status)
        }
        val taskEntities = dao.getAllTasks().first()
        val tasksWithSubtasks = taskEntities.map { task ->
            val subtasks = dao.getSubtasksForTask(task.id).first().map { it.toDomain() }
            task.toDomain(subtasks)
        }
        val ritualEntities = dao.getAllRituals().first()
        val ritualMarks = dao.getAllRitualMarks().first()
        val ritualsWithStatus = ritualEntities.map { ritual ->
            ritual.toDomain(
                isDone = ritualMarks.any { it.ritualId == ritual.id && it.date == todayKey() }
            )
        }
        val focusSessions = dao.getAllFocusSessions().first().map {
            FocusSession(it.id, it.subjectId, it.taskId, it.durationMillis, it.timestamp)
        }
        val sanctuaryAssets = dao.getAllSanctuaryAssets().first().map {
            SanctuaryAsset(it.id, it.type, it.positionX, it.positionY)
        }
        val journalEntries = dao.getAllJournalEntries().first().map {
            JournalEntry(it.date, it.content)
        }

        return BackupSnapshot(
            exportedAt = System.currentTimeMillis(),
            subjects = subjectList,
            routine = routineMap,
            settings = currentSettings,
            holidays = holidayDates,
            attendance = attendanceMarks,
            tasks = tasksWithSubtasks,
            rituals = ritualsWithStatus,
            ritualMarks = ritualMarks.map { BackupRitualMark(it.ritualId, it.date) },
            focusSessions = focusSessions,
            sanctuaryAssets = sanctuaryAssets,
            journalEntries = journalEntries.sortedBy { it.date }
        )
    }

    /**
     * @param attendanceOnly when true, restores only subjects/routine/settings/holidays/marks and
     * leaves tasks, rituals, focus, assets and journal untouched — for merging an old
     * attendance-only backup into an existing ecosystem without wiping the rest.
     */
    suspend fun importBackup(snapshot: BackupSnapshot, attendanceOnly: Boolean = false) {
        dao.clearMarks()
        dao.clearHolidays()
        if (!attendanceOnly) {
            dao.clearSubtasks()
            dao.clearTasks()
            dao.clearRitualMarks()
            dao.clearRituals()
            dao.clearFocusSessions()
            dao.clearSanctuaryAssets()
            dao.clearJournalEntries()
        }
        dao.clearRoutine()
        dao.clearSubjects()

        if (snapshot.subjects.isNotEmpty()) {
            dao.insertSubjects(snapshot.subjects.map { SubjectEntity(it.id, it.name) })
        }
        saveSettings(snapshot.settings)

        val periodEntities = snapshot.routine.flatMap { (day, periods) ->
            periods.mapIndexed { index, period ->
                PeriodEntity(
                    id = period.id.ifBlank { periodIdFor(day, index) },
                    day = day,
                    slotIndex = index,
                    subjectId = period.subjectId
                )
            }
        }
        if (periodEntities.isNotEmpty()) {
            dao.insertPeriods(periodEntities)
        } else {
            rebuildRoutine(snapshot.settings, preserveExisting = false, currentRoutine = emptyMap())
        }

        if (snapshot.holidays.isNotEmpty()) {
            dao.insertHolidays(snapshot.holidays.map { HolidayEntity(it) })
        }
        if (snapshot.attendance.isNotEmpty()) {
            dao.insertMarks(snapshot.attendance.map {
                MarkEntity(date = it.date, periodId = it.periodId, subjectId = it.subjectId, status = it.status)
            })
        }
        if (!attendanceOnly) {
            if (snapshot.tasks.isNotEmpty()) {
                dao.insertTasks(snapshot.tasks.map { it.toEntity() })
                val subtasks = snapshot.tasks.flatMap { task ->
                    task.subtasks.map { SubtaskEntity(it.id, it.taskId, it.title, it.isCompleted) }
                }
                if (subtasks.isNotEmpty()) {
                    dao.insertSubtasks(subtasks)
                }
            }
            if (snapshot.rituals.isNotEmpty()) {
                dao.insertRituals(snapshot.rituals.map { it.toEntity() })
            }
            if (snapshot.ritualMarks.isNotEmpty()) {
                dao.insertRitualMarks(snapshot.ritualMarks.map { RitualMarkEntity(ritualId = it.ritualId, date = it.date) })
            }
            if (snapshot.focusSessions.isNotEmpty()) {
                dao.insertFocusSessions(snapshot.focusSessions.map {
                    FocusSessionEntity(it.id, it.subjectId, it.taskId, it.durationMillis, it.timestamp)
                })
            }
            if (snapshot.sanctuaryAssets.isNotEmpty()) {
                dao.insertSanctuaryAssets(snapshot.sanctuaryAssets.map {
                    SanctuaryAssetEntity(it.id, it.type, it.positionX, it.positionY)
                })
            }
            if (snapshot.journalEntries.isNotEmpty()) {
                dao.insertJournalEntries(snapshot.journalEntries.map { JournalEntryEntity(it.date, it.content) })
            }
        }
    }

    suspend fun importCalendarIcs(rawContent: String): Int {
        val events = parseCalendarEvents(rawContent)
        if (events.isEmpty()) return 0

        val currentSettings = settings.first()
        val slots = generateSlots(currentSettings)
        if (slots.isEmpty()) return 0

        val existingSubjects = dao.getAllSubjects().first().associateBy { it.name.trim().lowercase() }.toMutableMap()
        val dayAssignments = DISPLAY_ORDER.associateWith { MutableList(slots.size) { "" } }.toMutableMap()
        var assignments = 0

        events.forEach { event ->
            val key = event.summary.trim().lowercase()
            val subjectEntity = existingSubjects[key] ?: SubjectEntity(
                id = java.util.UUID.randomUUID().toString().take(8),
                name = event.summary.trim()
            ).also {
                dao.insertSubject(it)
                existingSubjects[key] = it
            }

            event.days.forEach { day ->
                val slotList = dayAssignments[day] ?: return@forEach
                slots.forEach { slot ->
                    if (timesOverlap(slot.startMinutes, slot.endMinutes, event.startTime, event.endTime)) {
                        slotList[slot.index] = subjectEntity.id
                        assignments++
                    }
                }
            }
        }

        val periodEntities = DISPLAY_ORDER.flatMap { day ->
            val assignmentsForDay = dayAssignments[day].orEmpty()
            assignmentsForDay.mapIndexed { index, subjectId ->
                PeriodEntity(
                    id = periodIdFor(day, index),
                    day = day,
                    slotIndex = index,
                    subjectId = subjectId
                )
            }
        }

        dao.clearRoutine()
        dao.insertPeriods(periodEntities)
        return assignments
    }

    suspend fun clearAttendanceData() {
        dao.clearMarks()
        dao.clearHolidays()
    }

    suspend fun clearTaskData() {
        dao.clearTasks()
        dao.clearSubtasks()
    }

    suspend fun clearHabitData() {
        dao.clearRitualMarks()
        dao.clearRituals()
    }

    suspend fun clearFocusData() {
        dao.clearFocusSessions()
    }

    suspend fun clearJournalData() {
        dao.clearJournalEntries()
    }

    suspend fun clearAssetData() {
        dao.clearSanctuaryAssets()
    }

    suspend fun clearAcademicStructure() {
        dao.clearMarks()
        dao.clearHolidays()
        dao.clearTasks()
        dao.clearSubtasks()
        dao.clearRitualMarks()
        dao.clearRituals()
        dao.clearFocusSessions()
        dao.clearSanctuaryAssets()
        dao.clearJournalEntries()
        dao.clearRoutine()
        dao.clearSubjects()
    }

    private fun parseCalendarEvents(rawContent: String): List<CalendarEvent> {
        val unfolded = rawContent
            .replace("\r\n", "\n")
            .lines()
            .fold(mutableListOf<String>()) { acc, line ->
                if ((line.startsWith(" ") || line.startsWith("\t")) && acc.isNotEmpty()) {
                    acc[acc.lastIndex] = acc.last() + line.trimStart()
                } else {
                    acc.add(line)
                }
                acc
            }

        val events = mutableListOf<CalendarEvent>()
        var current = mutableMapOf<String, MutableList<String>>()
        var inEvent = false

        unfolded.forEach { line ->
            when {
                line == "BEGIN:VEVENT" -> {
                    inEvent = true
                    current = mutableMapOf()
                }
                line == "END:VEVENT" -> {
                    buildCalendarEvent(current)?.let(events::add)
                    inEvent = false
                }
                inEvent -> {
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx)
                        val value = line.substring(idx + 1)
                        current.getOrPut(key) { mutableListOf() }.add(value)
                    }
                }
            }
        }
        return events
    }

    private fun buildCalendarEvent(fields: Map<String, List<String>>): CalendarEvent? {
        val summary = fields.entries.firstOrNull { it.key.startsWith("SUMMARY") }?.value?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null
        val dtStart = fields.entries.firstOrNull { it.key.startsWith("DTSTART") }?.value?.firstOrNull() ?: return null
        val dtEnd = fields.entries.firstOrNull { it.key.startsWith("DTEND") }?.value?.firstOrNull()
        val startTime = parseCalendarTime(dtStart) ?: return null
        val endTime = parseCalendarTime(dtEnd) ?: startTime.plusMinutes(60)
        if (!endTime.isAfter(startTime)) return null

        val rrule = fields.entries.firstOrNull { it.key.startsWith("RRULE") }?.value?.firstOrNull()
        val days = parseByDay(rrule).ifEmpty {
            parseCalendarDateTime(dtStart)?.dayOfWeek?.let(::mapDayOfWeek)?.let(::listOf) ?: emptyList()
        }
        if (days.isEmpty()) return null

        return CalendarEvent(summary, startTime, endTime, days)
    }

    private fun parseByDay(rrule: String?): List<String> {
        if (rrule.isNullOrBlank()) return emptyList()
        val byDay = rrule.split(';').firstOrNull { it.startsWith("BYDAY=") } ?: return emptyList()
        return byDay.removePrefix("BYDAY=").split(',').mapNotNull {
            when (it.trim()) {
                "MO" -> "Mon"
                "TU" -> "Tue"
                "WE" -> "Wed"
                "TH" -> "Thu"
                "FR" -> "Fri"
                "SA" -> "Sat"
                "SU" -> "Sun"
                else -> null
            }
        }
    }

    private fun parseCalendarDateTime(value: String): LocalDateTime? {
        val token = value.substringAfterLast(':')
        return when {
            token.length >= 15 -> runCatching {
                LocalDateTime.parse(token.take(15), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
            }.getOrNull()
            token.length >= 13 -> runCatching {
                LocalDateTime.parse(token.take(13), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmm"))
            }.getOrNull()
            else -> null
        }
    }

    private fun parseCalendarTime(value: String?): LocalTime? {
        val token = value?.substringAfterLast(':') ?: return null
        if (!token.contains('T') || token.length < 13) return null
        val timeToken = token.substringAfter('T').takeWhile { it.isDigit() }
        return when (timeToken.length) {
            4 -> LocalTime.parse(timeToken, DateTimeFormatter.ofPattern("HHmm"))
            6 -> LocalTime.parse(timeToken, DateTimeFormatter.ofPattern("HHmmss"))
            else -> null
        }
    }

    private fun timesOverlap(
        slotStartMinutes: Int,
        slotEndMinutes: Int,
        eventStart: LocalTime,
        eventEnd: LocalTime
    ): Boolean {
        val eventStartMinutes = eventStart.hour * 60 + eventStart.minute
        val eventEndMinutes = eventEnd.hour * 60 + eventEnd.minute
        return eventStartMinutes < slotEndMinutes && eventEndMinutes > slotStartMinutes
    }

    private fun mapDayOfWeek(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    private data class CalendarEvent(
        val summary: String,
        val startTime: LocalTime,
        val endTime: LocalTime,
        val days: List<String>
    )
}

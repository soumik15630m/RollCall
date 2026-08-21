package com.rollcall.app.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.core.content.ContextCompat
import android.os.Build
import android.app.NotificationManager
import com.rollcall.app.data.pctOf
import com.rollcall.app.data.preferences.UserPreferencesRepository
import com.rollcall.app.data.repository.*
import com.rollcall.app.model.*
import com.rollcall.app.service.FocusForegroundService
import com.rollcall.app.service.SanctuaryNotificationService
import com.rollcall.app.ui.util.FocusAmbiencePlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

sealed class NextClassStatus {
    object SanctuaryRest : NextClassStatus()
    data class Active(val period: Period, val subjectName: String, val isActiveNow: Boolean) : NextClassStatus()
}

/** Four-pillar snapshot of overall ecosystem health (0–100 each). */
data class EcosystemHealth(
    val attendance: Int = 100,
    val rituals: Int = 100,
    val tasks: Int = 100,
    val focus: Int = 0,
    val overall: Int = 0
)

/** Phase of a running focus timer. Only [WORK] blocks are banked as focus time. */
enum class FocusPhase { WORK, SHORT_BREAK, LONG_BREAK }

@HiltViewModel
class AttendanceViewModel @Inject constructor(
    private val repository: AttendanceRepository,
    private val taskRepository: TaskRepository,
    private val ritualRepository: RitualRepository,
    private val focusRepository: FocusRepository,
    private val journalRepository: JournalRepository,
    private val sanctuaryAssetRepository: SanctuaryAssetRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context
) : androidx.lifecycle.ViewModel() {

    private val appContext = context
    private val notificationService = SanctuaryNotificationService(context)
    private val focusAmbiencePlayer = FocusAmbiencePlayer(context)
    private val backupJson = Json { prettyPrint = true; ignoreUnknownKeys = true }

    val shouldShowOnboarding: StateFlow<Boolean> = userPreferencesRepository.shouldShowOnboarding
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val preferencesLoaded: StateFlow<Boolean> = userPreferencesRepository.preferencesLoaded
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val sanctuaryName: StateFlow<String> = userPreferencesRepository.sanctuaryName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val focusAmbience: StateFlow<String> = userPreferencesRepository.focusAmbience
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "none")

    val focusDurationMinutes: StateFlow<Int> = userPreferencesRepository.focusDurationMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 25)

    val focusPresets: StateFlow<List<FocusPreset>> = userPreferencesRepository.focusPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reducedMotion: StateFlow<Boolean> = userPreferencesRepository.reducedMotion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val selectedTheme: StateFlow<String> = userPreferencesRepository.selectedTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "japandi")

    val themeMode: StateFlow<String> = userPreferencesRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    val customTheme: StateFlow<String> = userPreferencesRepository.customTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val fontScale: StateFlow<Float> = userPreferencesRepository.fontScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val reminderLeadMinutes: StateFlow<Int> = userPreferencesRepository.reminderLeadMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 5)

    val weekStartMonday: StateFlow<Boolean> = userPreferencesRepository.weekStartMonday
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val quietStartHour: StateFlow<Int> = userPreferencesRepository.quietStartHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1)

    val quietEndHour: StateFlow<Int> = userPreferencesRepository.quietEndHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1)

    val cornerRadius: StateFlow<Int> = userPreferencesRepository.cornerRadius
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 24)

    val accentIntensity: StateFlow<Float> = userPreferencesRepository.accentIntensity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val densityScale: StateFlow<Float> = userPreferencesRepository.densityScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val lastExportedAt: StateFlow<Long> = userPreferencesRepository.lastExportedAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val sectionBackgrounds: StateFlow<Map<String, String>> = userPreferencesRepository.sectionBackgrounds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val hapticsEnabled: StateFlow<Boolean> = userPreferencesRepository.hapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val focusDailyGoal: StateFlow<Int> = userPreferencesRepository.focusDailyGoal
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 60)

    val taskViewMode: StateFlow<String> = userPreferencesRepository.taskViewMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Active")

    val taskSortMode: StateFlow<String> = userPreferencesRepository.taskSortMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "DueDate")

    val taskDensity: StateFlow<String> = userPreferencesRepository.taskDensity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Balanced")

    val homeCompactMode: StateFlow<Boolean> = userPreferencesRepository.homeCompactMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val homeSummaryOrder: StateFlow<String> = userPreferencesRepository.homeSummaryOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Balanced")

    val defaultOpeningScreen: StateFlow<String> = userPreferencesRepository.defaultOpeningScreen
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "home")

    val ritualsShowCompleted: StateFlow<Boolean> = userPreferencesRepository.ritualsShowCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val ritualsDensity: StateFlow<String> = userPreferencesRepository.ritualsDensity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Balanced")

    val calendarCompactLegend: StateFlow<Boolean> = userPreferencesRepository.calendarCompactLegend
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val calendarCompactMonth: StateFlow<Boolean> = userPreferencesRepository.calendarCompactMonth
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val sanctuaryCompactLogs: StateFlow<Boolean> = userPreferencesRepository.sanctuaryCompactLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val sanctuarySectionOrder: StateFlow<String> = userPreferencesRepository.sanctuarySectionOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Subjects first")

    val focusShowAssets: StateFlow<Boolean> = userPreferencesRepository.focusShowAssets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val pomodoroEnabled: StateFlow<Boolean> = userPreferencesRepository.pomodoroEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val pomodoroWorkMinutes: StateFlow<Int> = userPreferencesRepository.pomodoroWorkMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 25)

    val pomodoroBreakMinutes: StateFlow<Int> = userPreferencesRepository.pomodoroBreakMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 5)

    val pomodoroLongBreakMinutes: StateFlow<Int> = userPreferencesRepository.pomodoroLongBreakMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 15)

    val pomodoroCycles: StateFlow<Int> = userPreferencesRepository.pomodoroCycles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 4)

    val focusStrictMode: StateFlow<Boolean> = userPreferencesRepository.focusStrictMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _ecosystemEvents = MutableStateFlow<List<EcosystemEvent>>(emptyList())
    val ecosystemEvents: StateFlow<List<EcosystemEvent>> = _ecosystemEvents.asStateFlow()

    // One-shot milestone celebrations (goal reached, all tasks cleared, streaks). The UI hosts a
    // transient confetti overlay that collects these.
    private val _celebration = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val celebration = _celebration.asSharedFlow()

    fun celebrate(message: String) {
        _celebration.tryEmit(message)
    }

    private fun recordEcosystemEvent(
        category: String,
        title: String,
        detail: String = ""
    ) {
        _ecosystemEvents.update { current ->
            val next = listOf(
                EcosystemEvent(
                    id = UUID.randomUUID().toString(),
                    timestamp = System.currentTimeMillis(),
                    category = category,
                    title = title,
                    detail = detail
                )
            ) + current
            next.take(20)
        }
    }

    fun setOnboardingShown() {
        viewModelScope.launch {
            userPreferencesRepository.setOnboardingShown()
        }
    }

    fun setSanctuaryName(name: String) {
        viewModelScope.launch {
            userPreferencesRepository.setSanctuaryName(name)
        }
    }

    fun setFocusAmbience(value: String) {
        viewModelScope.launch {
            userPreferencesRepository.setFocusAmbience(value)
            if (_isFocusRunning.value) {
                focusAmbiencePlayer.play(value)
            }
        }
    }

    fun setFocusDuration(minutes: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setFocusDurationMinutes(minutes)
            if (!_isFocusRunning.value && !_isFocusPaused.value) {
                _focusTimeLeft.value = minutes.coerceIn(5, 180) * 60 * 1000L
                _focusSessionDurationMillis.value = _focusTimeLeft.value
            }
        }
    }

    fun setSelectedTheme(theme: String) {
        viewModelScope.launch { userPreferencesRepository.setSelectedTheme(theme) }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { userPreferencesRepository.setThemeMode(mode) }
    }

    fun setCustomTheme(json: String) {
        viewModelScope.launch { userPreferencesRepository.setCustomTheme(json) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { userPreferencesRepository.setFontScale(scale) }
    }

    fun setReminderLeadMinutes(minutes: Int) {
        viewModelScope.launch { userPreferencesRepository.setReminderLeadMinutes(minutes) }
    }

    fun setWeekStartMonday(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setWeekStartMonday(enabled) }
    }

    fun setQuietHours(startHour: Int, endHour: Int) {
        viewModelScope.launch { userPreferencesRepository.setQuietHours(startHour, endHour) }
    }

    fun setCornerRadius(dp: Int) {
        viewModelScope.launch { userPreferencesRepository.setCornerRadius(dp) }
    }

    fun setAccentIntensity(value: Float) {
        viewModelScope.launch { userPreferencesRepository.setAccentIntensity(value) }
    }

    fun setDensityScale(value: Float) {
        viewModelScope.launch { userPreferencesRepository.setDensityScale(value) }
    }

    fun markBackupExported() {
        viewModelScope.launch { userPreferencesRepository.setLastExportedAt(System.currentTimeMillis()) }
    }

    fun setSectionBackground(section: String, uri: String?) {
        viewModelScope.launch { userPreferencesRepository.setSectionBackground(section, uri) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setFocusDailyGoal(minutes: Int) {
        viewModelScope.launch { userPreferencesRepository.setFocusDailyGoal(minutes) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setReducedMotion(enabled)
        }
    }

    fun setTaskViewMode(mode: String) {
        viewModelScope.launch {
            userPreferencesRepository.setTaskViewMode(mode)
        }
    }

    fun setTaskSortMode(mode: String) {
        viewModelScope.launch {
            userPreferencesRepository.setTaskSortMode(mode)
        }
    }

    fun setTaskDensity(density: String) {
        viewModelScope.launch {
            userPreferencesRepository.setTaskDensity(density)
        }
    }

    fun setHomeCompactMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setHomeCompactMode(enabled)
        }
    }

    fun setHomeSummaryOrder(order: String) {
        viewModelScope.launch {
            userPreferencesRepository.setHomeSummaryOrder(order)
        }
    }

    fun setDefaultOpeningScreen(routeKey: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultOpeningScreen(routeKey)
        }
    }

    fun setRitualsShowCompleted(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setRitualsShowCompleted(enabled)
        }
    }

    fun setRitualsDensity(density: String) {
        viewModelScope.launch {
            userPreferencesRepository.setRitualsDensity(density)
        }
    }

    fun setCalendarCompactLegend(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setCalendarCompactLegend(enabled)
        }
    }

    fun setCalendarCompactMonth(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setCalendarCompactMonth(enabled)
        }
    }

    fun setSanctuaryCompactLogs(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setSanctuaryCompactLogs(enabled)
        }
    }

    fun setSanctuarySectionOrder(order: String) {
        viewModelScope.launch {
            userPreferencesRepository.setSanctuarySectionOrder(order)
        }
    }

    fun setFocusShowAssets(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setFocusShowAssets(enabled)
        }
    }

    fun setPomodoroEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setPomodoroEnabled(enabled) }
    }

    fun setPomodoroWorkMinutes(minutes: Int) {
        viewModelScope.launch { userPreferencesRepository.setPomodoroWorkMinutes(minutes) }
    }

    fun setPomodoroBreakMinutes(minutes: Int) {
        viewModelScope.launch { userPreferencesRepository.setPomodoroBreakMinutes(minutes) }
    }

    fun setPomodoroLongBreakMinutes(minutes: Int) {
        viewModelScope.launch { userPreferencesRepository.setPomodoroLongBreakMinutes(minutes) }
    }

    fun setPomodoroCycles(cycles: Int) {
        viewModelScope.launch { userPreferencesRepository.setPomodoroCycles(cycles) }
    }

    fun setFocusStrictMode(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setFocusStrictMode(enabled) }
    }

    /** Strict-mode abort: end the session and forfeit the in-progress block (nothing banked). */
    fun abortFocusStrict() {
        finishFocusSession(savePartial = false, resetTimer = true)
    }

    fun saveFocusPreset(name: String, subjectId: String, taskId: String?, durationMinutes: Int) {
        val trimmed = name.trim()
        if (trimmed.isBlank() || subjectId.isBlank()) return
        viewModelScope.launch {
            val next = focusPresets.value.toMutableList()
            next.removeAll { it.name.equals(trimmed, ignoreCase = true) }
            next.add(
                FocusPreset(
                    name = trimmed,
                    subjectId = subjectId,
                    taskId = taskId,
                    durationMinutes = durationMinutes.coerceIn(5, 180),
                    ambience = focusAmbience.value
                )
            )
            userPreferencesRepository.saveFocusPresets(next)
        }
    }

    fun removeFocusPreset(name: String) {
        viewModelScope.launch {
            userPreferencesRepository.saveFocusPresets(
                focusPresets.value.filterNot { it.name == name }
            )
        }
    }

    val state: StateFlow<AppState> = repository.appState
        .onEach {
            notificationService.scheduleClassAlarms(it, reminderLeadMinutes.value, attendanceGraceMinutes.value)
            notificationService.scheduleHabitReminders(it)
            notificationService.scheduleDailyReminders()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppState())

    val subjects: StateFlow<List<Subject>> = repository.subjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<Settings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    val routine: StateFlow<Map<String, List<Period>>> = repository.routine
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val holidays: StateFlow<List<String>> = repository.holidays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<Map<String, Map<String, Mark>>> = repository.marks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val tasks: StateFlow<List<Task>> = taskRepository.allTasks
        .onEach { notificationService.scheduleTaskReminders(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rituals: StateFlow<List<Ritual>> = ritualRepository.allRituals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ritualMarks: StateFlow<List<com.rollcall.app.data.local.RitualMarkEntity>> = ritualRepository.allMarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusSessions: StateFlow<List<FocusSession>> = focusRepository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sanctuaryAssets: StateFlow<List<SanctuaryAsset>> = sanctuaryAssetRepository.allAssets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subjectTotals: StateFlow<Map<String, com.rollcall.app.data.SubjectTotals>> = repository.subjectTotals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val conductedTotal: StateFlow<com.rollcall.app.data.SubjectTotals> = subjectTotals.map { totals ->
        totals.values.fold(com.rollcall.app.data.SubjectTotals()) { acc, t ->
            acc.attended += t.attended
            acc.conducted += t.conducted
            acc
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.rollcall.app.data.SubjectTotals())

    val overallPct: StateFlow<Int> = conductedTotal.map {
        pctOf(it.attended, it.conducted).toInt()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 100)

    val canAffordSkip: StateFlow<Boolean> = combine(conductedTotal, settings) { total, currentSettings ->
        if (total.conducted == 0) false
        else (total.attended.toFloat() / total.conducted) * 100 > currentSettings.target
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isPerfectWeek: StateFlow<Boolean> = state.map { com.rollcall.app.data.isPerfectWeek(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val harmonyScore: StateFlow<Int> = combine(subjectTotals, rituals, tasks) { totals, ritualList, taskList ->
        val attendancePct = if (totals.isNotEmpty()) {
            val total = totals.values.fold(com.rollcall.app.data.SubjectTotals()) { acc, t ->
                acc.attended += t.attended
                acc.conducted += t.conducted
                acc
            }
            pctOf(total.attended, total.conducted)
        } else 100.0

        val ritualsPct = if (ritualList.isNotEmpty()) {
            (ritualList.count { it.isDone }.toDouble() / ritualList.size) * 100
        } else 100.0

        val tasksPct = if (taskList.isNotEmpty()) {
            (taskList.count { it.isCompleted }.toDouble() / taskList.size) * 100
        } else 100.0

        ((attendancePct + ritualsPct + tasksPct) / 3).toInt()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 100)

    /** Unified four-pillar ecosystem health: attendance, rituals, tasks and today's focus. */
    val ecosystemHealth: StateFlow<EcosystemHealth> =
        combine(subjectTotals, rituals, tasks, focusSessions, focusDailyGoal) { totals, ritualList, taskList, sessions, goalMinutes ->
            val attendance = if (totals.isNotEmpty()) {
                val agg = totals.values.fold(com.rollcall.app.data.SubjectTotals()) { acc, t ->
                    acc.attended += t.attended; acc.conducted += t.conducted; acc
                }
                pctOf(agg.attended, agg.conducted)
            } else 100.0
            val ritualsPct = if (ritualList.isNotEmpty()) {
                ritualList.count { it.isDone }.toDouble() / ritualList.size * 100
            } else 100.0
            val tasksPct = if (taskList.isNotEmpty()) {
                taskList.count { it.isCompleted }.toDouble() / taskList.size * 100
            } else 100.0
            val today = java.time.LocalDate.now()
            val focusMinToday = sessions.filter {
                java.time.Instant.ofEpochMilli(it.timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == today
            }.sumOf { it.durationMillis } / 60000.0
            val focusPct = (focusMinToday / goalMinutes.coerceAtLeast(1) * 100).coerceIn(0.0, 100.0)
            EcosystemHealth(
                attendance = attendance.toInt(),
                rituals = ritualsPct.toInt(),
                tasks = tasksPct.toInt(),
                focus = focusPct.toInt(),
                overall = ((attendance + ritualsPct + tasksPct + focusPct) / 4).toInt()
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EcosystemHealth())

    /** Plain-language cross-pillar insights surfaced on the ecosystem hub. */
    val insights: StateFlow<List<String>> =
        combine(subjects, subjectTotals, tasks, focusSessions) { subjectList, totals, taskList, sessions ->
            val zone = java.time.ZoneId.systemDefault()
            val out = mutableListOf<String>()

            // Best focus weekday over history.
            if (sessions.isNotEmpty()) {
                val byDow = sessions.groupBy {
                    java.time.Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate().dayOfWeek
                }.mapValues { (_, s) -> s.sumOf { it.durationMillis } }
                byDow.maxByOrNull { it.value }?.let { (dow, millis) ->
                    if (millis > 0) {
                        val name = dow.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
                        out += "You focus most on ${name}s — ${millis / 60000} min banked there."
                    }
                }
            }

            // Strongest attended subject.
            val best = totals.entries
                .filter { it.value.conducted >= 3 }
                .maxByOrNull { it.value.attended.toDouble() / it.value.conducted }
            if (best != null) {
                val name = subjectList.firstOrNull { it.id == best.key }?.name
                val pct = (best.value.attended.toDouble() / best.value.conducted * 100).toInt()
                if (name != null) out += "$name is your strongest subject at $pct% attendance."
            }

            // This week's throughput.
            val weekAgo = java.time.LocalDate.now().minusDays(6)
            val weekFocus = sessions.filter {
                !java.time.Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate().isBefore(weekAgo)
            }.sumOf { it.durationMillis } / 60000
            val weekTasks = taskList.count {
                it.completedAt > 0L &&
                    !java.time.Instant.ofEpochMilli(it.completedAt).atZone(zone).toLocalDate().isBefore(weekAgo)
            }
            if (weekFocus > 0 || weekTasks > 0) {
                out += "Past 7 days: ${weekFocus} min focused · $weekTasks task${if (weekTasks == 1) "" else "s"} done."
            }

            // Overdue nudge.
            val today = com.rollcall.app.data.todayKey()
            val overdue = taskList.count { !it.isArchived && !it.isCompleted && it.dueDate.isNotBlank() && it.dueDate < today }
            if (overdue > 0) {
                out += "$overdue task${if (overdue == 1) " is" else "s are"} overdue — a quick sweep clears the backlog."
            }

            out.take(4)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentStatus: StateFlow<NextClassStatus> = combine(state, attendance, settings) { appState, marks, currentSettings ->
        val today = com.rollcall.app.data.todayKey()
        val dayKey = com.rollcall.app.data.dayKeyFromDateKey(today)
        val isHoliday = appState.holidays.contains(today)
        val isWeekend = currentSettings.weeklyOff.contains(dayKey)

        if (isHoliday || isWeekend) {
            return@combine NextClassStatus.SanctuaryRest
        }

        val scheduledToday = appState.routine[dayKey] ?: emptyList()
        val marksToday = marks[today] ?: emptyMap()
        val slots = generateSlots(currentSettings)

        val next = scheduledToday.filter { it.subjectId.isNotEmpty() }.find { p ->
            !marksToday.containsKey(p.id)
        }

        if (next != null) {
            val subject = appState.subjects.find { it.id == next.subjectId }
            val slotIdx = scheduledToday.indexOf(next)
            val currentSlot = slots.getOrNull(slotIdx)
            val now = java.time.LocalTime.now()
            val nowMins = now.hour * 60 + now.minute
            val isActive = currentSlot != null && nowMins in currentSlot.startMinutes..currentSlot.endMinutes

            NextClassStatus.Active(next, subject?.name ?: "Unknown", isActive)
        } else {
            NextClassStatus.SanctuaryRest
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NextClassStatus.SanctuaryRest)

    private val _focusTimeLeft = MutableStateFlow(25 * 60 * 1000L)
    val focusTimeLeft = _focusTimeLeft.asStateFlow()

    private val _focusSessionDurationMillis = MutableStateFlow(25 * 60 * 1000L)
    val focusSessionDurationMillis = _focusSessionDurationMillis.asStateFlow()

    private val _isFocusRunning = MutableStateFlow(false)
    val isFocusRunning = _isFocusRunning.asStateFlow()

    private val _isFocusPaused = MutableStateFlow(false)
    val isFocusPaused = _isFocusPaused.asStateFlow()

    private val _focusPhase = MutableStateFlow(FocusPhase.WORK)
    val focusPhase = _focusPhase.asStateFlow()

    // Number of work sessions completed in the current Pomodoro set.
    private val _pomodoroCycle = MutableStateFlow(0)
    val pomodoroCycle = _pomodoroCycle.asStateFlow()

    var focusSubjectId = ""
    var focusTaskId: String? = null

    private val _focusHeartbeat = MutableSharedFlow<Unit>()
    val focusHeartbeat = _focusHeartbeat.asSharedFlow()

    private var focusJob: kotlinx.coroutines.Job? = null
    private var previousInterruptionFilter: Int? = null
    private var currentFocusStartMillis: Long = 0L

    fun startFocusTimer(subjectId: String, taskId: String? = null, durationMinutes: Int? = null) {
        focusSubjectId = subjectId
        focusTaskId = taskId
        _focusPhase.value = FocusPhase.WORK
        _pomodoroCycle.value = 0
        val sessionMinutes = if (pomodoroEnabled.value) {
            pomodoroWorkMinutes.value.coerceIn(5, 180)
        } else {
            (durationMinutes ?: focusDurationMinutes.value).coerceIn(5, 180)
        }
        _focusSessionDurationMillis.value = sessionMinutes * 60 * 1000L
        _focusTimeLeft.value = _focusSessionDurationMillis.value
        _isFocusPaused.value = false
        currentFocusStartMillis = System.currentTimeMillis()
        _isFocusRunning.value = true
        startFocusService()
        enableFocusDnd()
        focusAmbiencePlayer.play(focusAmbience.value)
        launchCountdownJob()
    }

    private fun launchCountdownJob() {
        focusJob?.cancel()
        focusJob = viewModelScope.launch {
            var secondCounter = 0
            while (_focusTimeLeft.value > 0 && _isFocusRunning.value) {
                delay(1000L)
                _focusTimeLeft.value -= 1000L
                secondCounter++
                if (secondCounter >= 60) {
                    _focusHeartbeat.emit(Unit)
                    secondCounter = 0
                }
            }
            if (_focusTimeLeft.value <= 0) {
                onTimerReachedZero()
            }
        }
    }

    /** Called when the active countdown hits zero. Handles Pomodoro phase transitions. */
    private fun onTimerReachedZero() {
        if (!pomodoroEnabled.value) {
            finishFocusSession(savePartial = true, resetTimer = true)
            return
        }
        if (_focusPhase.value == FocusPhase.WORK) {
            // A full work block completed — bank it, then advance to a break.
            saveFocusSession(focusSubjectId, focusTaskId, _focusSessionDurationMillis.value)
        }
        advancePomodoroPhase()
    }

    /** Moves work -> (short|long) break, or break -> work, and starts that phase's timer. */
    private fun advancePomodoroPhase() {
        if (_focusPhase.value == FocusPhase.WORK) {
            val completed = _pomodoroCycle.value + 1
            _pomodoroCycle.value = completed
            val cyclesBeforeLong = pomodoroCycles.value.coerceAtLeast(1)
            val isLong = completed % cyclesBeforeLong == 0
            _focusPhase.value = if (isLong) FocusPhase.LONG_BREAK else FocusPhase.SHORT_BREAK
            startPhaseTimer(if (isLong) pomodoroLongBreakMinutes.value else pomodoroBreakMinutes.value)
        } else {
            _focusPhase.value = FocusPhase.WORK
            startPhaseTimer(pomodoroWorkMinutes.value)
        }
    }

    private fun startPhaseTimer(minutes: Int) {
        val ms = minutes.coerceIn(1, 180) * 60 * 1000L
        _focusSessionDurationMillis.value = ms
        _focusTimeLeft.value = ms
        currentFocusStartMillis = System.currentTimeMillis()
        _isFocusPaused.value = false
        _isFocusRunning.value = true
        viewModelScope.launch { _focusHeartbeat.emit(Unit) }
        launchCountdownJob()
    }

    /** Manually end the current Pomodoro phase (skip break, or cut a work block short). */
    fun skipFocusPhase() {
        if (!pomodoroEnabled.value) return
        if (!_isFocusRunning.value && !_isFocusPaused.value) return
        focusJob?.cancel()
        if (_focusPhase.value == FocusPhase.WORK) {
            val elapsed = (_focusSessionDurationMillis.value - _focusTimeLeft.value).coerceAtLeast(0L)
            if (elapsed > 0L) saveFocusSession(focusSubjectId, focusTaskId, elapsed)
        }
        advancePomodoroPhase()
    }

    fun stopFocusTimer() {
        finishFocusSession(savePartial = true, resetTimer = true)
    }

    fun pauseFocusTimer() {
        if (!_isFocusRunning.value) return
        _isFocusRunning.value = false
        _isFocusPaused.value = true
        focusJob?.cancel()
        stopFocusService()
        restoreFocusDnd()
        focusAmbiencePlayer.stop()
    }

    fun resumeFocusTimer() {
        if (!_isFocusPaused.value || _focusTimeLeft.value <= 0L) return
        _isFocusPaused.value = false
        _isFocusRunning.value = true
        startFocusService()
        enableFocusDnd()
        focusAmbiencePlayer.play(focusAmbience.value)
        launchCountdownJob()
    }

    fun toggleFocusTimer() {
        when {
            _isFocusRunning.value -> pauseFocusTimer()
            _isFocusPaused.value -> resumeFocusTimer()
            else -> startFocusTimer(focusSubjectId, focusTaskId)
        }
    }

    private val _focusRequest = MutableSharedFlow<Pair<String, String?>>()
    val focusRequest = _focusRequest.asSharedFlow()

    private val _inkRippleTrigger = MutableSharedFlow<String>()
    val inkRippleTrigger = _inkRippleTrigger.asSharedFlow()

    private val _dangerTrigger = MutableSharedFlow<Unit>()
    val dangerTrigger = _dangerTrigger.asSharedFlow()

    fun setMark(dateKey: String, periodId: String, subjectId: String, target: AttendanceStatus) {
        viewModelScope.launch {
            repository.setMark(dateKey, periodId, subjectId, target)
            val subjectName = subjects.value.find { it.id == subjectId }?.name ?: subjectId
            recordEcosystemEvent(
                category = "Attendance",
                title = "Marked $subjectName as ${target.key}",
                detail = "$dateKey · $periodId"
            )

            // Ecological Ripples
            if (target == AttendanceStatus.PRESENT) {
                // Ritual Reward: Study
                val studyRitual = rituals.value.find { it.name.contains("Study", ignoreCase = true) }
                studyRitual?.let { ritualRepository.markRitualDone(it.id, dateKey) }

                // Reward Synergy: Shield Charge on Excellent Attendance
                val cdAfter = repository.subjectTotals.first()[subjectId]
                if (cdAfter != null && (cdAfter.attended.toFloat() / cdAfter.conducted) * 100 > 85) {
                    val targetRitual = rituals.value.randomOrNull()
                    targetRitual?.let { ritualRepository.addShield(it.id) }
                }
            }

            if (target == AttendanceStatus.ABSENT) {
                // Danger Haptic Trigger
                val cdAfter = repository.subjectTotals.first()[subjectId]
                if (cdAfter != null && (cdAfter.attended.toFloat() / cdAfter.conducted) * 100 < settings.value.target) {
                    _dangerTrigger.emit(Unit)
                }
            }
        }
    }

    fun updateMark(dateKey: String, periodId: String, subjectId: String, target: AttendanceStatus) {
        viewModelScope.launch {
            repository.updateMark(dateKey, periodId, subjectId, target)
        }
    }

    fun deleteMark(date: String, periodId: String) {
        viewModelScope.launch {
            repository.deleteMark(date, periodId)
            recordEcosystemEvent("Attendance", "Removed attendance mark", "$date · $periodId")
        }
    }

    fun markAllPresent(dateKey: String, periods: List<Period>) {
        viewModelScope.launch {
            repository.markAllPresent(dateKey, periods)
            recordEcosystemEvent("Attendance", "Marked routine present", dateKey)
        }
    }

    fun toggleOneOffHoliday(dateKey: String, isHoliday: Boolean) {
        viewModelScope.launch {
            repository.toggleHoliday(dateKey, isHoliday)
            recordEcosystemEvent(
                "Calendar",
                if (isHoliday) "Removed holiday override" else "Added holiday override",
                dateKey
            )
        }
    }

    fun addHolidayRange(startDate: String, endDate: String) {
        viewModelScope.launch {
            repository.addHolidayRange(startDate, endDate)
            recordEcosystemEvent("Calendar", "Added holiday range", "$startDate to $endDate")
        }
    }

    fun removeHoliday(dateKey: String) {
        viewModelScope.launch {
            repository.removeHoliday(dateKey)
            recordEcosystemEvent("Calendar", "Removed holiday override", dateKey)
        }
    }

    fun setWeeklyOff(day: String, isOff: Boolean) {
        viewModelScope.launch {
            val currentSettings = state.value.settings
            val newWeeklyOff = currentSettings.weeklyOff.toMutableSet()
            if (isOff) newWeeklyOff.add(day) else newWeeklyOff.remove(day)
            repository.saveSettings(currentSettings.copy(weeklyOff = newWeeklyOff))
            recordEcosystemEvent("Settings", if (isOff) "Added weekly off day" else "Removed weekly off day", day)
        }
    }

    fun updateTimeGrid(dayStart: String, dayEnd: String, slotMinutes: Int) {
        viewModelScope.launch {
            val newSettings = state.value.settings.copy(
                dayStart = dayStart,
                dayEnd = dayEnd,
                slotMinutes = slotMinutes
            )
            repository.saveSettings(newSettings)
            repository.rebuildRoutine(newSettings, preserveExisting = false, state.value.routine)
            recordEcosystemEvent("Settings", "Updated time grid", "$dayStart-$dayEnd · ${slotMinutes}m slots")
        }
    }

    fun addSubject(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        if (state.value.subjects.any { it.name.equals(trimmed, ignoreCase = true) }) return null
        val id = UUID.randomUUID().toString().take(8)
        viewModelScope.launch {
            repository.addSubject(trimmed, id)
            recordEcosystemEvent("Subjects", "Added subject", trimmed)
        }
        return id
    }

    fun renameSubject(subjectId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renameSubject(subjectId, trimmed)
            recordEcosystemEvent("Subjects", "Renamed subject", trimmed)
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId)
            recordEcosystemEvent("Subjects", "Deleted subject", subjectId)
        }
    }

    fun assignSlot(day: String, slotIndex: Int, subjectId: String) {
        viewModelScope.launch {
            val periods = state.value.routine[day] ?: emptyList()
            if (slotIndex !in periods.indices) return@launch
            val existing = periods[slotIndex]
            val nextSubjectId = if (existing.subjectId == subjectId) "" else subjectId
            repository.assignSlot(day, slotIndex, periodIdFor(day, slotIndex), nextSubjectId)
            recordEcosystemEvent("Routine", "Updated routine slot", "$day · ${slotIndex + 1}")
        }
    }

    fun updateTarget(target: Int) {
        viewModelScope.launch {
            repository.saveSettings(state.value.settings.copy(target = target.coerceIn(0, 100)))
            recordEcosystemEvent("Settings", "Changed attendance target", "$target%")
        }
    }

    fun updateSemStart(date: String) {
        viewModelScope.launch {
            repository.saveSettings(state.value.settings.copy(semStart = date))
        }
    }

    fun updateSemEnd(date: String) {
        viewModelScope.launch {
            repository.saveSettings(state.value.settings.copy(semEnd = date))
        }
    }

    // ---- Tasks ----

    fun addTask(
        title: String,
        dueDate: String,
        dueTime: String,
        priority: TaskPriority,
        subjectId: String,
        estimatedMinutes: Int = 0,
        recurrenceInterval: String = "none",
        notes: String = "",
        labels: String = ""
    ) {
        viewModelScope.launch {
            taskRepository.addTask(title, dueDate, dueTime, priority, subjectId, estimatedMinutes, recurrenceInterval, notes, labels)
            recordEcosystemEvent("Tasks", "Added task", title)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(task)
            recordEcosystemEvent("Tasks", "Updated task", task.title)
        }
    }

    fun toggleTaskCompletion(id: String, isCompleted: Boolean) {
        viewModelScope.launch {
            val task = tasks.value.find { it.id == id }
            taskRepository.toggleTaskCompletion(id, isCompleted)
            task?.let {
                recordEcosystemEvent("Tasks", if (isCompleted) "Completed task" else "Reopened task", it.title)
            }

            if (isCompleted && task != null) {
                val remainingTasks = tasks.value.filter { it.subjectId == task.subjectId && !it.isCompleted && it.id != id }
                if (remainingTasks.isEmpty()) {
                    _inkRippleTrigger.emit(task.subjectId)
                }

                // Celebrate clearing every task that was due today (across all subjects).
                val todayKey = com.rollcall.app.data.todayKey()
                val dueToday = tasks.value.filter { !it.isArchived && it.dueDate == todayKey && it.id != id }
                if (dueToday.isNotEmpty() && dueToday.all { it.isCompleted } &&
                    (task.dueDate == todayKey)
                ) {
                    celebrate("All of today's tasks cleared! 🎉")
                }
            }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            taskRepository.deleteTask(task)
            recordEcosystemEvent("Tasks", "Deleted task", task.title)
        }
    }

    fun restoreTask(task: Task) {
        viewModelScope.launch {
            taskRepository.restoreTask(task)
            recordEcosystemEvent("Tasks", "Restored task", task.title)
        }
    }

    fun archiveTask(id: String) {
        viewModelScope.launch {
            taskRepository.archiveTask(id)
            recordEcosystemEvent("Tasks", "Archived task", id)
        }
    }

    fun unarchiveTask(id: String) {
        viewModelScope.launch {
            taskRepository.unarchiveTask(id)
            recordEcosystemEvent("Tasks", "Unarchived task", id)
        }
    }

    fun addSubtask(taskId: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            taskRepository.addSubtask(taskId, title.trim())
            recordEcosystemEvent("Tasks", "Added subtask", title.trim())
        }
    }

    fun toggleSubtask(id: String, isCompleted: Boolean) {
        viewModelScope.launch {
            taskRepository.toggleSubtask(id, isCompleted)
            recordEcosystemEvent("Tasks", if (isCompleted) "Completed subtask" else "Reopened subtask", id)
        }
    }

    fun deleteSubtask(id: String) {
        viewModelScope.launch {
            taskRepository.deleteSubtask(id)
            recordEcosystemEvent("Tasks", "Deleted subtask", id)
        }
    }

    fun archiveCompletedTasks() {
        viewModelScope.launch {
            tasks.value.filter { it.isCompleted && !it.isArchived }.forEach {
                taskRepository.archiveTask(it.id)
            }
        }
    }

    // ---- Rituals ----

    fun addRitual(
        name: String,
        type: String,
        icon: String,
        goalText: String = "",
        cadence: String = "daily",
        reminderMinuteOfDay: Int = -1
    ) {
        viewModelScope.launch {
            ritualRepository.addRitual(name, type, icon, goalText, cadence, reminderMinuteOfDay)
            recordEcosystemEvent("Rituals", "Added ritual", name)
        }
    }

    fun markRitualDone(id: String, date: String) {
        viewModelScope.launch {
            val isAlreadyDone = ritualMarks.value.any { it.ritualId == id && it.date == date }
            if (isAlreadyDone) {
                ritualRepository.unmarkRitual(id, date)
                recordEcosystemEvent("Rituals", "Unmarked ritual", id)
            } else {
                ritualRepository.markRitualDone(id, date)
                recordEcosystemEvent("Rituals", "Completed ritual", id)
            }
        }
    }

    fun requestFocus(subjectId: String, taskId: String? = null) {
        viewModelScope.launch {
            _focusRequest.emit(subjectId to taskId)
        }
    }

    fun useRitualShield(id: String) {
        viewModelScope.launch {
            ritualRepository.useShield(id)
            recordEcosystemEvent("Rituals", "Used ritual shield", id)
        }
    }

    fun deleteRitual(ritual: Ritual) {
        viewModelScope.launch {
            ritualRepository.deleteRitual(ritual)
            recordEcosystemEvent("Rituals", "Deleted ritual", ritual.name)
        }
    }

    // ---- Focus ----

    fun saveFocusSession(subjectId: String, taskId: String? = null, durationMillis: Long) {
        viewModelScope.launch {
            val totalBefore = focusSessions.value.sumOf { it.durationMillis }
            // Today's minutes before this session, to detect crossing the daily goal.
            val zone = java.time.ZoneId.systemDefault()
            val todayDate = java.time.LocalDate.now()
            val todayBeforeMin = focusSessions.value.filter {
                java.time.Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() == todayDate
            }.sumOf { it.durationMillis } / 60000L
            focusRepository.saveSession(subjectId, taskId, durationMillis)
            val totalAfter = totalBefore + durationMillis
            recordEcosystemEvent(
                "Focus",
                "Saved focus session",
                "${durationMillis / 60000}m"
            )

            val goal = focusDailyGoal.value.toLong()
            val todayAfterMin = todayBeforeMin + durationMillis / 60000L
            if (goal > 0 && todayBeforeMin < goal && todayAfterMin >= goal) {
                celebrate("Daily focus goal reached — ${goal}m! 🌱")
            }

            // Ritualized Focus: Mark Study/Focus rituals
            val studyRitual = rituals.value.find { it.name.contains("Study", ignoreCase = true) || it.name.contains("Focus", ignoreCase = true) }
            studyRitual?.let { ritualRepository.markRitualDone(it.id, com.rollcall.app.data.todayKey()) }

            // If a taskId was provided and duration > 20 mins, mark it as completed?
            if (taskId != null && durationMillis > 20 * 60 * 1000L) {
                toggleTaskCompletion(taskId, true)
            }

            val assetsBefore = totalBefore / 3600000
            val assetsAfter = totalAfter / 3600000

            if (assetsAfter > assetsBefore) {
                // Determine Tier based on total hours
                val totalHours = totalAfter / 3600000
                val type = when {
                    totalHours >= 100 -> "torii"
                    totalHours >= 50 -> "bonsai"
                    totalHours >= 10 -> "lantern"
                    else -> "stone"
                }

                sanctuaryAssetRepository.addAsset(
                    type = type,
                    x = (10..90).random().toFloat() / 100f,
                    y = (10..90).random().toFloat() / 100f
                )
            }
        }
    }

    private fun finishFocusSession(savePartial: Boolean, resetTimer: Boolean) {
        val sessionMillis = _focusSessionDurationMillis.value
        val elapsed = (sessionMillis - _focusTimeLeft.value).coerceAtLeast(0L)
        // Only work blocks count toward focus time; break time is never banked.
        val wasWorkPhase = _focusPhase.value == FocusPhase.WORK
        _isFocusRunning.value = false
        _isFocusPaused.value = false
        focusJob?.cancel()
        stopFocusService()
        restoreFocusDnd()
        focusAmbiencePlayer.stop()

        if (savePartial && elapsed > 0L && wasWorkPhase) {
            saveFocusSession(focusSubjectId, focusTaskId, elapsed)
        }

        _focusPhase.value = FocusPhase.WORK
        _pomodoroCycle.value = 0

        if (resetTimer) {
            val baseMinutes = if (pomodoroEnabled.value) pomodoroWorkMinutes.value else focusDurationMinutes.value
            val resetTo = baseMinutes.coerceIn(5, 180) * 60 * 1000L
            _focusSessionDurationMillis.value = resetTo
            _focusTimeLeft.value = resetTo
        }
    }

    fun getJournalEntry(date: String): Flow<JournalEntry?> {
        return journalRepository.getEntryForDate(date)
    }

    fun saveJournalEntry(date: String, content: String) {
        viewModelScope.launch {
            journalRepository.saveEntry(date, content)
        }
    }

    suspend fun exportBackupJson(): String {
        return backupJson.encodeToString(repository.exportBackup())
    }

    suspend fun importBackupJson(raw: String, attendanceOnly: Boolean = false) {
        // Accepts both the current backup schema and the legacy attendance-only export.
        repository.importBackup(com.rollcall.app.data.parseBackup(raw, backupJson), attendanceOnly)
    }

    // ---- Location-based automatic attendance ----

    private val locationProvider = com.rollcall.app.data.geo.LocationProvider(appContext)
    private val geofenceManager = com.rollcall.app.service.GeofenceManager(appContext)

    val attendanceLocations: StateFlow<List<com.rollcall.app.model.AttendanceLocation>> =
        userPreferencesRepository.attendanceLocations
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autoMarkEnabled: StateFlow<Boolean> = userPreferencesRepository.autoMarkEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val autoMarkBackground: StateFlow<Boolean> = userPreferencesRepository.autoMarkBackground
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val attendanceGraceMinutes: StateFlow<Int> = userPreferencesRepository.attendanceGraceMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    val locationPerSubject: StateFlow<Boolean> = userPreferencesRepository.locationPerSubject
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setAttendanceGraceMinutes(minutes: Int) {
        viewModelScope.launch { userPreferencesRepository.setAttendanceGraceMinutes(minutes) }
    }

    fun setLocationPerSubject(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setLocationPerSubject(enabled) }
    }

    fun setAutoMarkEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoMarkEnabled(enabled)
            // Disabling the feature entirely also tears down any background geofences.
            if (!enabled) {
                userPreferencesRepository.setAutoMarkBackground(false)
                geofenceManager.clear()
            }
        }
    }

    fun setAutoMarkBackground(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoMarkBackground(enabled)
            if (enabled) geofenceManager.register(userPreferencesRepository.attendanceLocations.first())
            else geofenceManager.clear()
        }
    }

    /** Captures the current GPS position as a saved place. onResult(false) if no fix/permission. */
    fun addCurrentLocationAsFence(name: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val loc = locationProvider.currentLocation()
            if (loc == null) { onResult(false); return@launch }
            val list = userPreferencesRepository.attendanceLocations.first().toMutableList()
            list.add(
                com.rollcall.app.model.AttendanceLocation(
                    id = UUID.randomUUID().toString().take(8),
                    name = name.ifBlank { "Location ${list.size + 1}" },
                    latitude = loc.latitude,
                    longitude = loc.longitude
                )
            )
            userPreferencesRepository.saveAttendanceLocations(list)
            if (userPreferencesRepository.autoMarkBackground.first()) {
                geofenceManager.clear()
                geofenceManager.register(list)
            }
            onResult(true)
        }
    }

    /** Updates a saved place (rename / radius). Re-registers geofences if background marking is on. */
    fun updateAttendanceLocation(updated: com.rollcall.app.model.AttendanceLocation) {
        viewModelScope.launch {
            val list = userPreferencesRepository.attendanceLocations.first().map {
                if (it.id == updated.id) updated else it
            }
            userPreferencesRepository.saveAttendanceLocations(list)
            if (userPreferencesRepository.autoMarkBackground.first()) {
                geofenceManager.clear()
                geofenceManager.register(list)
            }
        }
    }

    /** Best-effort current lat/lng for centering the map picker. */
    fun fetchCurrentLatLng(onResult: (Double?, Double?) -> Unit) {
        viewModelScope.launch {
            val loc = locationProvider.currentLocation()
            onResult(loc?.latitude, loc?.longitude)
        }
    }

    /** Adds a place chosen on the map (opt-in picker). */
    fun addPickedLocation(name: String, latitude: Double, longitude: Double, radiusMeters: Float) {
        viewModelScope.launch {
            val list = userPreferencesRepository.attendanceLocations.first().toMutableList()
            list.add(
                com.rollcall.app.model.AttendanceLocation(
                    id = UUID.randomUUID().toString().take(8),
                    name = name.ifBlank { "Location ${list.size + 1}" },
                    latitude = latitude,
                    longitude = longitude,
                    radiusMeters = radiusMeters.coerceIn(50f, 500f)
                )
            )
            userPreferencesRepository.saveAttendanceLocations(list)
            if (userPreferencesRepository.autoMarkBackground.first()) {
                geofenceManager.clear()
                geofenceManager.register(list)
            }
        }
    }

    fun removeAttendanceLocation(id: String) {
        viewModelScope.launch {
            val list = userPreferencesRepository.attendanceLocations.first().filterNot { it.id == id }
            userPreferencesRepository.saveAttendanceLocations(list)
            geofenceManager.clear()
            if (list.isNotEmpty() && userPreferencesRepository.autoMarkBackground.first()) {
                geofenceManager.register(list)
            }
        }
    }

    /** The class scheduled right now that hasn't been marked yet (for the foreground check-in card). */
    fun currentUnmarkedClass(): com.rollcall.app.data.geo.CurrentClass? {
        val now = java.time.LocalTime.now()
        return com.rollcall.app.data.geo.GeoAttendance.currentUnmarkedClass(
            state.value, now.hour * 60 + now.minute, attendanceGraceMinutes.value
        )
    }

    /** Verifies the user is within a saved place and marks the given class present. */
    fun checkInWithLocation(periodId: String, subjectId: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val loc = locationProvider.currentLocation()
            if (loc == null) { onResult(false); return@launch }
            val perSubject = userPreferencesRepository.locationPerSubject.first()
            val fences = userPreferencesRepository.attendanceLocations.first().filter {
                // When per-subject matching is on, only consider places tied to this subject (or to none).
                !perSubject || it.subjectIds.isEmpty() || it.subjectIds.contains(subjectId)
            }
            val within = fences.any {
                com.rollcall.app.data.geo.GeoAttendance.distanceMeters(
                    loc.latitude, loc.longitude, it.latitude, it.longitude
                ) <= it.radiusMeters
            }
            if (within) {
                repository.setMark(com.rollcall.app.data.todayKey(), periodId, subjectId, AttendanceStatus.PRESENT)
                recordEcosystemEvent("Attendance", "Checked in by location", subjectId)
                onResult(true)
            } else onResult(false)
        }
    }

    // ---- In-app OTA updates ----

    private val appUpdater = com.rollcall.app.data.update.AppUpdater(appContext)
    val currentVersionName: String get() = appUpdater.currentVersionName
    val currentVersionCode: Int get() = appUpdater.currentVersionCode

    fun checkForUpdate(onResult: (com.rollcall.app.data.update.UpdateInfo?) -> Unit) {
        viewModelScope.launch { onResult(appUpdater.check()) }
    }

    fun downloadUpdate(info: com.rollcall.app.data.update.UpdateInfo) {
        appUpdater.downloadAndInstall(info)
    }

    // ---- .stk local backup (full snapshot + preferences, overwriting file in Downloads) ----

    private val stkBackup = com.rollcall.app.data.backup.StkBackupManager(appContext)

    val backupFrequency: StateFlow<String> = userPreferencesRepository.backupFrequency
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "off")

    val lastAutoBackupAt: StateFlow<Long> = userPreferencesRepository.lastAutoBackupAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    /** Whether backups are passphrase-encrypted (a passphrase has been set on this device). */
    val backupEncrypted: StateFlow<Boolean> = userPreferencesRepository.backupPassphraseEnc
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setBackupFrequency(value: String) {
        viewModelScope.launch {
            userPreferencesRepository.setBackupFrequency(value)
            // Turning a schedule on triggers an immediate first backup so there's always a file.
            if (value != "off") runStkBackup()
        }
    }

    /** Sets (or with a blank value, clears) the passphrase used to encrypt backups. */
    fun setBackupPassphrase(passphrase: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val trimmed = passphrase.trim()
            if (trimmed.isBlank()) {
                userPreferencesRepository.setBackupPassphraseEnc("")
                onResult(true)
                return@launch
            }
            val sealed = com.rollcall.app.data.backup.BackupCrypto.sealPassphrase(trimmed)
            if (sealed == null) { onResult(false); return@launch }
            userPreferencesRepository.setBackupPassphraseEnc(sealed)
            // Re-write the current backup so it's immediately protected.
            if (userPreferencesRepository.backupFrequency.first() != "off") runStkBackup()
            onResult(true)
        }
    }

    private suspend fun storedPassphrase(): String? {
        val sealed = userPreferencesRepository.backupPassphraseEnc.first()
        return if (sealed.isBlank()) null else com.rollcall.app.data.backup.BackupCrypto.openPassphrase(sealed)
    }

    /** Builds the full backup payload: all data plus every preference. */
    private suspend fun buildStkPayload(): String {
        val snapshot = repository.exportBackup().copy(
            preferences = userPreferencesRepository.exportPreferences()
        )
        return backupJson.encodeToString(snapshot)
    }

    private suspend fun runStkBackup(): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val ok = runCatching {
            val bytes = stkBackup.wrap(buildStkPayload(), storedPassphrase())
            stkBackup.write(bytes)
        }.getOrDefault(false)
        if (ok) userPreferencesRepository.setLastAutoBackupAt(System.currentTimeMillis())
        ok
    }

    fun backupNowStk(onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(runStkBackup()) }
    }

    /** Outcome of a restore attempt. NEEDS_PASSPHRASE means the file is encrypted and the UI must ask. */
    enum class RestoreResult { SUCCESS, FAILED, NEEDS_PASSPHRASE }

    /**
     * Restores the local .stk. Pass [passphrase] to decrypt an encrypted backup; when null, a stored
     * passphrase (if any) is tried first. Returns NEEDS_PASSPHRASE when the file is encrypted and no
     * working passphrase was available.
     */
    fun restoreFromStk(passphrase: String? = null, onResult: (RestoreResult) -> Unit) {
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val bytes = stkBackup.read() ?: return@runCatching RestoreResult.FAILED
                    val effective = passphrase ?: if (stkBackup.isEncrypted(bytes)) storedPassphrase() else null
                    if (stkBackup.isEncrypted(bytes) && effective.isNullOrBlank()) {
                        return@runCatching RestoreResult.NEEDS_PASSPHRASE
                    }
                    val payload = stkBackup.unwrap(bytes, effective)
                        ?: return@runCatching if (stkBackup.isEncrypted(bytes)) RestoreResult.NEEDS_PASSPHRASE else RestoreResult.FAILED
                    val snapshot = com.rollcall.app.data.parseBackup(payload, backupJson)
                    repository.importBackup(snapshot, attendanceOnly = false)
                    userPreferencesRepository.importPreferences(snapshot.preferences)
                    RestoreResult.SUCCESS
                }.getOrDefault(RestoreResult.FAILED)
            }
            onResult(result) // back on the main dispatcher for Toast/Compose
        }
    }

    /** Runs an automatic backup if the chosen frequency has elapsed since the last one. */
    fun runAutoBackupIfDue() {
        viewModelScope.launch {
            val freq = userPreferencesRepository.backupFrequency.first()
            if (freq == "off") return@launch
            val intervalMs = when (freq) {
                "daily" -> 24L * 3600_000
                "3days" -> 3 * 24L * 3600_000
                "weekly" -> 7 * 24L * 3600_000
                else -> return@launch
            }
            val last = userPreferencesRepository.lastAutoBackupAt.first()
            if (System.currentTimeMillis() - last >= intervalMs) runStkBackup()
        }
    }

    /** True when a valid .stk backup exists but this install has no data yet (fresh reinstall). */
    /** The user chose "Not now" on the launch restore prompt; stop asking on this install. */
    fun dismissRestorePrompt() {
        viewModelScope.launch { userPreferencesRepository.setRestorePromptDismissed(true) }
    }

    fun checkRestoreOnLaunch(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (userPreferencesRepository.restorePromptDismissed.first()) { onResult(false); return@launch }
            val available = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    // Only offer a restore when a backup file exists AND this install is empty.
                    // Both checks are cheap (a MediaStore query + three small table reads).
                    if (!stkBackup.exists()) return@runCatching false
                    !repository.hasAnyData()
                }.getOrDefault(false)
            }
            onResult(available)
        }
    }

    suspend fun importCalendarIcs(raw: String): Int {
        return repository.importCalendarIcs(raw)
    }

    fun resetAttendanceData() {
        viewModelScope.launch { repository.clearAttendanceData() }
    }

    fun resetTaskData() {
        viewModelScope.launch { repository.clearTaskData() }
    }

    fun resetHabitData() {
        viewModelScope.launch { repository.clearHabitData() }
    }

    fun resetFocusData() {
        viewModelScope.launch { repository.clearFocusData() }
    }

    fun resetJournalData() {
        viewModelScope.launch { repository.clearJournalData() }
    }

    fun resetAssetData() {
        viewModelScope.launch { repository.clearAssetData() }
    }

    fun resetAllContent() {
        viewModelScope.launch { repository.clearAcademicStructure() }
    }

    private fun startFocusService() {
        val intent = android.content.Intent(appContext, FocusForegroundService::class.java)
        ContextCompat.startForegroundService(appContext, intent)
    }

    private fun stopFocusService() {
        appContext.stopService(android.content.Intent(appContext, FocusForegroundService::class.java))
    }

    private fun enableFocusDnd() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val notificationManager = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (!notificationManager.isNotificationPolicyAccessGranted) return
        if (previousInterruptionFilter == null) {
            previousInterruptionFilter = notificationManager.currentInterruptionFilter
        }
        notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }

    private fun restoreFocusDnd() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val notificationManager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val previous = previousInterruptionFilter ?: return
        if (notificationManager.isNotificationPolicyAccessGranted) {
            notificationManager.setInterruptionFilter(previous)
        }
        previousInterruptionFilter = null
    }
}

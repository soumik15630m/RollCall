package com.rollcall.app.ui.screens

import com.rollcall.app.model.AttendanceStatus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import com.rollcall.app.R
import com.rollcall.app.data.*
import com.rollcall.app.model.AppState
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.EmptyState
import com.rollcall.app.ui.components.PanControl
import com.rollcall.app.ui.components.SanctuaryHeader
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.animation.*
import androidx.compose.animation.core.*

enum class CalendarMode { LEDGER, TACTICAL, SPIRIT }

private val MONTHS = arrayOf("January","February","March","April","May","June","July","August","September","October","November","December")
private val WK_LABELS = listOf("S","M","T","W","T","F","S")

fun monthKey(year: Int, month0: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day)

fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, strokeWidth: Dp = 1.2.dp): Modifier = this.drawBehind {
    val stroke = Stroke(
        width = strokeWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
    )
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
        style = stroke
    )
}

private data class AgendaItem(
    val sortMinutes: Int,
    val label: String,
    val title: String,
    val detail: String,
    val accent: Color,
    val completed: Boolean = false
)

private fun minuteLabel(minutes: Int): String {
    val safe = minutes.coerceIn(0, 23 * 60 + 59)
    val time = LocalTime.of(safe / 60, safe % 60)
    return time.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun CalendarScreen(
    viewModel: AttendanceViewModel,
    initialMode: String = "LEDGER",
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val rituals by viewModel.rituals.collectAsStateWithLifecycle()
    val ritualMarks by viewModel.ritualMarks.collectAsStateWithLifecycle()
    val compactLegend by viewModel.calendarCompactLegend.collectAsStateWithLifecycle()
    val compactMonth by viewModel.calendarCompactMonth.collectAsStateWithLifecycle()
    val weekStartMonday by viewModel.weekStartMonday.collectAsStateWithLifecycle()

    var viewDate by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var selectedDate by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(CalendarMode.valueOf(initialMode)) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "main-session-hero"),
                animatedVisibilityScope = animatedVisibilityScope
            ).sessionHeroParallax()
        }
    } else Modifier

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        SanctuaryHeader(
            title = "Calendar",
            subtitle = "Ledger / Tactical / Spirit",
            onSettingsClick = onOpenSettings,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope
        )

        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            // Mode Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceMuted),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CalendarMode.values().forEach { m ->
                    val active = mode == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                SanctuaryHaptics.tick(haptic)
                                mode = m
                            }
                            .background(if (active) Sage else Color.Transparent)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = m.name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Oatmeal else (colors.inkFaint),
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavCircle("\u2039", haptic) { viewDate = viewDate.minusMonths(1) }
                Text(
                    text = "${MONTHS[viewDate.monthValue - 1]} ${viewDate.year}",
                    fontFamily = DisplayFont,
                    fontSize = 20.sp,
                    color = colors.ink,
                    fontWeight = FontWeight.Medium
                )
                NavCircle("\u203a", haptic) { viewDate = viewDate.plusMonths(1) }
            }

            Spacer(modifier = Modifier.height(16.dp))

            BentoCard(
                modifier = heroModifier
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    (if (weekStartMonday) listOf("M", "T", "W", "T", "F", "S", "S") else WK_LABELS).forEach { l ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = l,
                                fontSize = 11.sp,
                                color = colors.inkFaint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                MonthGrid(
                    state = state,
                    tasks = tasks,
                    rituals = rituals,
                    ritualMarks = ritualMarks,
                    year = viewDate.year,
                    month = viewDate.monthValue,
                    mode = mode,
                    compactMonth = compactMonth,
                    weekStartMonday = weekStartMonday,
                    onTapDay = { dateKey -> selectedDate = dateKey }
                )
            }
        }

        if (!compactLegend) {
            AnimatedContent(targetState = mode, label = "legend_transition") { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (m) {
                        CalendarMode.LEDGER -> {
                            LegendDot(Sage, "Present")
                            LegendDot(Terracotta, "Absent")
                            LegendDot(Slate, "No class")
                        }
                        CalendarMode.TACTICAL -> {
                            LegendDot(Terracotta, "Deadline")
                            LegendDot(Sage, "Focus Session")
                        }
                        CalendarMode.SPIRIT -> {
                            LegendDot(Sage, "All Rituals Done")
                            LegendDot(Sand, "Streak Chain")
                        }
                    }
                }
            }
        }
        Text(
            "- - -  Holiday",
            fontSize = 12.sp,
            color = Sand,
            modifier = Modifier.padding(top = 8.dp),
            fontFamily = BodyFont
        )
        Spacer(modifier = Modifier.height(120.dp))
    }

    if (selectedDate != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedDate = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.inkFaint) }
        ) {
            DateDetailSheetContent(state = state, dateKey = selectedDate!!, viewModel = viewModel)
        }
    }
}

@Composable
private fun NavCircle(symbol: String, haptic: androidx.compose.ui.hapticfeedback.HapticFeedback, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.surfaceMuted)
            .clickable {
                SanctuaryHaptics.tick(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 18.sp,
            color = colors.ink
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val isDark = isSystemInDarkTheme()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = colors.inkDim,
            fontFamily = BodyFont
        )
    }
}

@Composable
private fun MonthGrid(
    state: AppState,
    tasks: List<com.rollcall.app.model.Task>,
    rituals: List<com.rollcall.app.model.Ritual>,
    ritualMarks: List<com.rollcall.app.data.local.RitualMarkEntity>,
    year: Int,
    month: Int,
    mode: CalendarMode,
    compactMonth: Boolean,
    weekStartMonday: Boolean,
    onTapDay: (String) -> Unit
) {
    val firstOfMonth = LocalDate.of(year, month, 1)
    // dayOfWeek.value: Mon=1..Sun=7. Sunday-first puts Sunday in column 0; Monday-first shifts by one.
    val startOffset = if (weekStartMonday) {
        firstOfMonth.dayOfWeek.value - 1
    } else {
        if (firstOfMonth.dayOfWeek.value == 7) 0 else firstOfMonth.dayOfWeek.value
    }
    val daysInMonth = firstOfMonth.lengthOfMonth()
    val today = todayKey()

    val cells = mutableListOf<Int?>()
    repeat(startOffset) { cells.add(null) }
    for (d in 1..daysInMonth) cells.add(d)

    LazyVerticalGrid(
        columns = GridCells.Fixed(7),
        modifier = Modifier
            .fillMaxWidth()
            .height((((cells.size + 6) / 7) * if (compactMonth) 40 else 48).dp),
        horizontalArrangement = Arrangement.spacedBy(if (compactMonth) 4.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactMonth) 4.dp else 8.dp),
        userScrollEnabled = false
    ) {
        items(cells.size) { i ->
            val day = cells[i]
            if (day == null) {
                Box(modifier = Modifier.aspectRatio(1f))
            } else {
                val dk = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

                // Mode-Specific Logic
                val attendanceStatus = dayAggregateStatus(state, dk)
                val hasTask = tasks.any { it.dueDate == dk && !it.isCompleted }
                val allRitualsDone = rituals.isNotEmpty() && rituals.all { ritual ->
                    ritualMarks.any { it.ritualId == ritual.id && it.date == dk }
                }

                DayCell(
                    day = day,
                    mode = mode,
                    attendanceStatus = attendanceStatus,
                    hasTask = hasTask,
                    allRitualsDone = allRitualsDone,
                    isToday = dk == today,
                    onClick = { onTapDay(dk) }
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    mode: CalendarMode,
    attendanceStatus: DayCellStatus,
    hasTask: Boolean,
    allRitualsDone: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(12.dp)

    val bgColor by animateColorAsState(
        targetValue = when (mode) {
            CalendarMode.LEDGER -> attendanceStatus.fillColor(colors)
            CalendarMode.SPIRIT -> if (allRitualsDone) Sage.copy(alpha = 0.2f) else Color.Transparent
            else -> Color.Transparent
        },
        label = "cell_bg"
    )

    var mod: Modifier = Modifier
        .aspectRatio(1f)
        .clip(shape)
        .background(bgColor)

    mod = if (attendanceStatus == DayCellStatus.HOLIDAY && mode == CalendarMode.LEDGER) {
        mod.dashedBorder(Sand, 12.dp)
    } else {
        mod.border(if (isToday) 2.dp else 1.dp, if (isToday) Sand else (colors.surfaceMuted), shape)
    }

    val haptic = LocalHapticFeedback.current
    Box(modifier = mod.clickable {
        SanctuaryHaptics.tick(haptic)
        onClick()
    }, contentAlignment = Alignment.Center) {
        Text(
            text = "$day",
            fontFamily = MonoFont,
            fontSize = 13.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) colors.warn else (if (mode == CalendarMode.LEDGER) attendanceStatus.textColor(colors) else (colors.ink))
        )

        // Tactical Indicator
        if (mode == CalendarMode.TACTICAL && hasTask) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Terracotta)
            )
        }
    }
}

@Composable
private fun DateDetailSheetContent(state: AppState, dateKey: String, viewModel: AttendanceViewModel) {
    val date = parseDateKey(dateKey)
    val dayKey = dayKeyFromDateKey(dateKey)
    val allSlotsThatDay = state.routine[dayKey] ?: emptyList()
    val slots = com.rollcall.app.model.generateSlots(state.settings)
    val scheduled = allSlotsThatDay.filter { it.subjectId.isNotEmpty() }
    val holiday = isHoliday(state, dateKey)
    val marks = state.attendance[dateKey] ?: emptyMap()

    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val dateTasks = tasks.filter { it.dueDate == dateKey }

    val rituals by viewModel.rituals.collectAsStateWithLifecycle()
    val ritualMarks by viewModel.ritualMarks.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessions.collectAsStateWithLifecycle()
    val dateSessions = focusSessions.filter {
        java.time.Instant.ofEpochMilli(it.timestamp)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate().toString() == dateKey
    }

    val agendaItems = buildList {
        allSlotsThatDay.forEachIndexed { idx, period ->
            if (period.subjectId.isEmpty()) return@forEachIndexed
            val slot = slots.getOrNull(idx) ?: return@forEachIndexed
            val status = marks[period.id]?.status
            add(
                AgendaItem(
                    sortMinutes = slot.startMinutes,
                    label = slot.label,
                    title = state.subjectName(period.subjectId),
                    detail = when (status) {
                        AttendanceStatus.PRESENT -> "Attendance logged as present"
                        AttendanceStatus.ABSENT -> "Attendance logged as absent"
                        AttendanceStatus.NOCLASS -> "Attendance marked no class"
                        null -> "Attendance not yet marked"
                    },
                    accent = when (status) {
                        AttendanceStatus.PRESENT -> colors.present
                        AttendanceStatus.ABSENT -> colors.absent
                        AttendanceStatus.NOCLASS -> colors.void
                        null -> colors.warn
                    },
                    completed = status == AttendanceStatus.PRESENT
                )
            )
        }

        dateTasks.forEachIndexed { idx, task ->
            val taskMinutes = task.dueTime.takeIf { it.isNotBlank() }?.let {
                runCatching {
                    val parsed = LocalTime.parse(it)
                    parsed.hour * 60 + parsed.minute
                }.getOrNull()
            } ?: (12 * 60 + idx)
            add(
                AgendaItem(
                    sortMinutes = taskMinutes,
                    label = if (task.dueTime.isNotBlank()) task.dueTime else "All day",
                    title = task.title,
                    detail = "Task due${if (task.estimatedMinutes > 0) " · ${task.estimatedMinutes}m estimate" else ""}",
                    accent = Terracotta,
                    completed = task.isCompleted
                )
            )
        }

        rituals.forEachIndexed { idx, ritual ->
            val ritualTime = ritual.reminderMinuteOfDay.takeIf { it >= 0 } ?: (18 * 60 + idx)
            val isDone = ritualMarks.any { it.ritualId == ritual.id && it.date == dateKey }
            add(
                AgendaItem(
                    sortMinutes = ritualTime,
                    label = if (ritual.reminderMinuteOfDay >= 0) minuteLabel(ritual.reminderMinuteOfDay) else "Anytime",
                    title = ritual.name,
                    detail = if (ritual.goalText.isNotBlank()) ritual.goalText else "Habit check-in",
                    accent = if (isDone) Sage else Sand,
                    completed = isDone
                )
            )
        }

        dateSessions.forEach { session ->
            val localTime = java.time.Instant.ofEpochMilli(session.timestamp)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalTime()
            val title = tasks.firstOrNull { it.id == session.taskId }?.title
                ?: state.subjectName(session.subjectId)
            add(
                AgendaItem(
                    sortMinutes = localTime.hour * 60 + localTime.minute,
                    label = minuteLabel(localTime.hour * 60 + localTime.minute),
                    title = title,
                    detail = "Focus session · ${session.durationMillis / 60000}m",
                    accent = Slate,
                    completed = true
                )
            )
        }
    }.sortedWith(compareBy<AgendaItem> { it.sortMinutes }.thenBy { it.title.lowercase(Locale.US) })

    val isToday = dateKey == todayKey()
    val isDark = isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .heightIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US),
            fontFamily = DisplayFont,
            fontSize = 24.sp,
            color = colors.ink,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, Locale.US)} ${date.year}" + if (isToday) " \u00b7 today" else "",
            fontSize = 14.sp,
            color = colors.inkDim,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
            fontFamily = BodyFont
        )

        // 0. DAY AGENDA
        Text("DAY AGENDA", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        if (agendaItems.isEmpty()) {
            EmptyState(text = "Nothing scheduled for this day yet.")
        } else {
            agendaItems.forEach { item ->
                BentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.width(76.dp)) {
                            Text(
                                text = item.label.uppercase(Locale.US),
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = colors.inkFaint
                            )
                            if (item.completed) {
                                Text(
                                    text = "DONE",
                                    fontSize = 10.sp,
                                    color = item.accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.ink
                            )
                            Text(
                                text = item.detail,
                                fontSize = 13.sp,
                                color = colors.inkDim,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(item.accent.copy(alpha = if (item.completed) 1f else 0.65f))
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 1. ATTENDANCE SECTION
        Text("ATTENDANCE", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        if (holiday) {
            EmptyState(text = "Marked as a day off.")
        } else if (scheduled.isEmpty()) {
            EmptyState(text = "No classes scheduled.")
        } else {
            allSlotsThatDay.forEachIndexed { idx, p ->
                if (p.subjectId.isEmpty()) return@forEachIndexed
                val status = marks[p.id]?.status
                val timeLabel = slots.getOrNull(idx)?.label ?: ""

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(timeLabel.uppercase(), fontFamily = MonoFont, fontSize = 10.sp, color = colors.inkFaint)
                        Text(state.subjectName(p.subjectId), fontSize = 16.sp, color = colors.ink)
                    }
                    PanControl(status = status) { target ->
                        SanctuaryHaptics.tick(haptic)
                        viewModel.setMark(dateKey, p.id, p.subjectId, target)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2. TASKS SECTION
        Text("TASKS DUE", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Terracotta, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        if (dateTasks.isEmpty()) {
            Text("No tasks due this day.", fontSize = 13.sp, color = colors.inkDim)
        } else {
            dateTasks.forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Checkbox(
                        checked = task.isCompleted,
                        onCheckedChange = {
                            SanctuaryHaptics.success(haptic)
                            viewModel.toggleTaskCompletion(task.id, it)
                        },
                        colors = CheckboxDefaults.colors(checkedColor = Sage)
                    )
                    Text(task.title, fontSize = 15.sp, color = colors.ink)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 3. RITUALS SECTION
        Text("RITUALS", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Sand, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            rituals.forEach { ritual ->
                val isDone = ritualMarks.any { it.ritualId == ritual.id && it.date == dateKey }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isDone) Sage.copy(alpha = 0.2f) else (colors.surfaceMuted))
                        .clickable {
                            SanctuaryHaptics.tick(haptic)
                            viewModel.markRitualDone(ritual.id, dateKey)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(ritual.icon, fontSize = 20.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 4. FOCUS SECTION
        if (dateSessions.isNotEmpty()) {
            Text("FOCUS SESSIONS", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Slate, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            val totalMins = dateSessions.sumOf { it.durationMillis } / 60000
            Text("Total: ${totalMins}m spent in sanctuary focus.", fontSize = 14.sp, color = colors.ink)
            Spacer(modifier = Modifier.height(24.dp))
        }

        // 5. JOURNAL SECTION
        val journalEntry by viewModel.getJournalEntry(dateKey).collectAsState(null)
        if (journalEntry != null) {
            Text("EVENING REFLECTION", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            BentoCard {
                Text(journalEntry!!.content, fontSize = 14.sp, color = colors.ink, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            }
        }

        Spacer(modifier = Modifier.height(48.dp))
    }
}

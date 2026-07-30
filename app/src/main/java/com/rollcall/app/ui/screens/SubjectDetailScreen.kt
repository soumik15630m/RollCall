package com.rollcall.app.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.R
import com.rollcall.app.data.*
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SubjectDetailScreen(
    viewModel: AttendanceViewModel,
    subjectId: String,
    onBack: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val state by viewModel.state.collectAsState()
    val subjectTotals by viewModel.subjectTotals.collectAsState()
    val haptic = LocalHapticFeedback.current
    val remaining = computeRemaining(state)
    val cd = subjectTotals[subjectId] ?: com.rollcall.app.data.SubjectTotals()
    val rem = remaining.bySubjectId[subjectId] ?: 0
    val pct = pctOf(cd.attended, cd.conducted)
    val plan = bunkPlan(cd.conducted, cd.attended, rem, state.settings.target)
    var skipPreview by remember { mutableStateOf(1) }
    val color = toneForPct(cd.conducted, pct, state.settings.target).toColor()
    val isDark = isSystemInDarkTheme()

    var viewDate by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    SanctuaryHaptics.tick(haptic)
                    onBack()
                }
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = if (isDark) InkDimDark else InkDim,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.subjects_title),
                fontSize = 15.sp,
                color = if (isDark) InkDimDark else InkDim,
                fontFamily = BodyFont
            )
        }

        with(sharedTransitionScope) {
            Text(
                text = state.subjectName(subjectId),
                fontFamily = DisplayFont,
                fontSize = 32.sp,
                color = if (isDark) InkDark else Ink,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.sharedElement(
                    rememberSharedContentState(key = "subject-name-$subjectId"),
                    animatedVisibilityScope = animatedVisibilityScope
                )
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text(
                text = "${pct.toInt()}%",
                fontFamily = MonoFont,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = "  ${cd.attended} / ${cd.conducted} attended",
                fontSize = 15.sp,
                color = if (isDark) InkFaintDark else InkFaint,
                modifier = Modifier.padding(bottom = 8.dp),
                fontFamily = BodyFont
            )
        }

        BentoCard(modifier = Modifier.padding(vertical = 20.dp)) {
            Text(
                text = planHeadline(plan, state.settings.target),
                fontSize = 15.sp,
                color = if (isDark) InkDark else Ink,
                lineHeight = 22.sp,
                fontFamily = BodyFont
            )
        }

        BentoCard(modifier = Modifier.padding(bottom = 20.dp)) {
            Text(
                text = "BUNK SIMULATOR",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 10.dp)
            )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 4).forEach { n ->
                        FilterChip(
                        selected = skipPreview == n,
                        onClick = {
                            SanctuaryHaptics.tick(haptic)
                            skipPreview = n
                        },
                        label = { Text("Skip $n") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            val scenario = simulateBunkScenario(cd.conducted, cd.attended, rem, skipPreview, state.settings.target)
            Text(
                text = "If you skip ${scenario.skippedClasses} class${if (scenario.skippedClasses == 1) "" else "es"}, you land at ${"%.1f".format(scenario.projectedPct)}% and would need ${scenario.neededToRecover} straight present${if (scenario.neededToRecover == 1) "" else "s"} to recover.",
                fontSize = 14.sp,
                color = if (isDark) InkDark else Ink,
                lineHeight = 21.sp,
                fontFamily = BodyFont
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Safe skip today: ${scenario.maxFutureSkips} | Risk: ${attendanceRiskLabel(scenario.projectedPct, state.settings.target)}",
                fontSize = 12.sp,
                color = if (isDark) InkFaintDark else InkFaint,
                fontFamily = MonoFont
            )
        }

        EfficiencyScoreSection(viewModel = viewModel, subjectId = subjectId)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BreakdownItem(stringResource(R.string.present), cd.present, Sage, Modifier.weight(1f))
            BreakdownItem(stringResource(R.string.absent), cd.absent, Terracotta, Modifier.weight(1f))
            BreakdownItem(stringResource(R.string.noclass), cd.noclass, Slate, Modifier.weight(1f))
            BreakdownItem(stringResource(R.string.left), rem, Sand, Modifier.weight(1f))
        }

        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.clickable {
                    SanctuaryHaptics.tick(haptic)
                    viewDate = viewDate.minusMonths(1)
                }.padding(8.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Month",
                        tint = if (isDark) InkDimDark else InkDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "${MONTHS[viewDate.monthValue - 1]} ${viewDate.year}",
                    fontFamily = DisplayFont,
                    fontSize = 18.sp,
                    color = if (isDark) InkDark else Ink,
                    fontWeight = FontWeight.Medium
                )
                Box(modifier = Modifier.clickable {
                    SanctuaryHaptics.tick(haptic)
                    viewDate = viewDate.plusMonths(1)
                }.padding(8.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Month",
                        tint = if (isDark) InkDimDark else InkDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                listOf("S","M","T","W","T","F","S").forEach { l ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = l,
                            fontSize = 11.sp,
                            color = if (isDark) InkFaintDark else InkFaint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            SubjectMiniGrid(
                state = state,
                subjectId = subjectId,
                year = viewDate.year,
                month = viewDate.monthValue
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        SubjectTasksSection(viewModel = viewModel, subjectId = subjectId)

        Spacer(modifier = Modifier.height(120.dp))
    }
}

@Composable
private fun EfficiencyScoreSection(viewModel: AttendanceViewModel, subjectId: String) {
    val tasks by viewModel.tasks.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()
    val isDark = isSystemInDarkTheme()

    val subjectTasks = tasks.filter { it.subjectId == subjectId && it.isCompleted }
    val totalEstimated = subjectTasks.sumOf { it.estimatedMinutes }

    val subjectSessions = focusSessions.filter { it.subjectId == subjectId }
    val totalActual = subjectSessions.sumOf { it.durationMillis } / 60000 // Convert to mins

    if (totalEstimated > 0) {
        val efficiency = (totalEstimated.toFloat() / totalActual.coerceAtLeast(1)).coerceIn(0f, 2f)

        BentoCard(modifier = Modifier.padding(bottom = 20.dp)) {
            Text(
                text = "EFFICIENCY SCORE",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "%.1fx".format(efficiency),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (efficiency >= 1f) Sage else Terracotta,
                    fontFamily = MonoFont
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Actual vs. Estimated",
                        fontSize = 14.sp,
                        color = if (isDark) InkDark else Ink,
                        fontFamily = BodyFont
                    )
                    Text(
                        text = "${totalActual}m spent / ${totalEstimated}m planned",
                        fontSize = 12.sp,
                        color = if (isDark) InkFaintDark else InkFaint,
                        fontFamily = MonoFont
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectTasksSection(viewModel: AttendanceViewModel, subjectId: String) {
    val state by viewModel.state.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val subjectTasks = tasks.filter { it.subjectId == subjectId }
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "COURSE TASKS",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = {
                    SanctuaryHaptics.success(haptic)
                    showAddDialog = true
                },
                modifier = Modifier
                    .size(32.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Sage.copy(alpha = 0.1f))
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Add,
                    contentDescription = "Add Task",
                    tint = Sage,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (subjectTasks.isEmpty()) {
            Text(
                text = "No tasks specific to this course yet.",
                fontSize = 14.sp,
                color = if (isDark) InkFaintDark else InkFaint,
                fontFamily = BodyFont,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            subjectTasks.forEach { task ->
                SubjectTaskItem(task = task, onToggle = { viewModel.toggleTaskCompletion(task.id, it) })
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showAddDialog) {
        val subject = state.subjects.firstOrNull { it.id == subjectId }
        TaskEditorDialog(
            subjects = subject?.let(::listOf).orEmpty(),
            initialSubjectId = subjectId,
            onDismiss = { showAddDialog = false },
            onAdd = { draft ->
                viewModel.addTask(
                    title = draft.title,
                    dueDate = draft.dueDate,
                    dueTime = draft.dueTime,
                    priority = draft.priority,
                    subjectId = draft.subjectId,
                    estimatedMinutes = draft.estimatedMinutes,
                    recurrenceInterval = draft.recurrenceInterval
                )
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SubjectTaskItem(task: com.rollcall.app.model.Task, onToggle: (Boolean) -> Unit) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    BentoCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            androidx.compose.material3.IconButton(onClick = {
                SanctuaryHaptics.tick(haptic)
                onToggle(!task.isCompleted)
            }) {
                androidx.compose.material3.Icon(
                    imageVector = if (task.isCompleted) androidx.compose.material.icons.Icons.Default.CheckCircle else androidx.compose.material.icons.Icons.Outlined.Circle,
                    contentDescription = "Toggle completion",
                    tint = if (task.isCompleted) Sage else (if (isDark) InkFaintDark else InkFaint),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = task.title,
                fontSize = 15.sp,
                color = if (isDark) InkDark else Ink,
                fontWeight = FontWeight.Medium,
                fontFamily = BodyFont,
                style = androidx.compose.ui.text.TextStyle(
                    textDecoration = if (task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                )
            )
        }
    }
}

private val MONTHS = arrayOf("January","February","March","April","May","June","July","August","September","October","November","December")

@Composable
private fun BreakdownItem(label: String, value: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.1f))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$value",
            fontFamily = MonoFont,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = if (isDark) InkFaintDark else InkFaint,
            modifier = Modifier.padding(top = 4.dp),
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun SubjectMiniGrid(state: com.rollcall.app.model.AppState, subjectId: String, year: Int, month: Int) {
    val isDark = isSystemInDarkTheme()
    val firstOfMonth = LocalDate.of(year, month, 1)
    val startOffset = if (firstOfMonth.dayOfWeek.value == 7) 0 else firstOfMonth.dayOfWeek.value
    val daysInMonth = firstOfMonth.lengthOfMonth()

    val cells = mutableListOf<Int?>()
    repeat(startOffset) { cells.add(null) }
    for (d in 1..daysInMonth) cells.add(d)

    LazyVerticalGrid(
        columns = GridCells.Fixed(7),
        modifier = Modifier
            .fillMaxWidth()
            .height((((cells.size + 6) / 7) * 44).dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        userScrollEnabled = false
    ) {
        items(cells.size) { i ->
            val day = cells[i]
            if (day == null) {
                Box(modifier = Modifier.aspectRatio(1f))
            } else {
                val dk = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
                val status = subjectStatusForDate(state, subjectId, dk)
                val shape = RoundedCornerShape(10.dp)
                var mod: Modifier = Modifier
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(status.fillColor(isDark))

                mod = if (status == SubjectDayStatus.HOLIDAY) {
                    mod.dashedBorder(Sand, 10.dp)
                } else {
                    mod.border(1.dp, if (isDark) CharcoalSoft else Stone, shape)
                }

                Box(modifier = mod, contentAlignment = Alignment.Center) {
                    Text(
                        text = "$day",
                        fontFamily = MonoFont,
                        fontSize = 12.sp,
                        color = status.textColor()
                    )
                }
            }
        }
    }
}

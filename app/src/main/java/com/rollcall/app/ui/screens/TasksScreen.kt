package com.rollcall.app.ui.screens

import com.rollcall.app.model.TaskPriority

import com.rollcall.app.ui.theme.colors

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.model.Task
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.EmptyState
import com.rollcall.app.ui.components.SanctuaryHeader
import com.rollcall.app.ui.components.inkStrike
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.theme.LocalReducedMotion
import com.rollcall.app.ui.theme.CalmMotion
import com.rollcall.app.ui.theme.BodyFont
import com.rollcall.app.ui.theme.CharcoalSoft
import com.rollcall.app.ui.theme.Ink
import com.rollcall.app.ui.theme.InkDark
import com.rollcall.app.ui.theme.InkDim
import com.rollcall.app.ui.theme.InkDimDark
import com.rollcall.app.ui.theme.InkFaint
import com.rollcall.app.ui.theme.InkFaintDark
import com.rollcall.app.ui.theme.MonoFont
import com.rollcall.app.ui.theme.Oatmeal
import com.rollcall.app.ui.theme.Sage
import com.rollcall.app.ui.theme.Stone
import com.rollcall.app.ui.theme.Terracotta
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TasksScreen(
    viewModel: AttendanceViewModel,
    onOpenCalendar: () -> Unit,
    initialSubjectFilter: String? = null,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val taskViewModeName by viewModel.taskViewMode.collectAsStateWithLifecycle()
    val taskSortModeName by viewModel.taskSortMode.collectAsStateWithLifecycle()
    val taskDensity by viewModel.taskDensity.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var selectedTask by remember { mutableStateOf<Task?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var quickAddText by remember { mutableStateOf("") }
    var selectedSubjectFilter by remember(initialSubjectFilter) { mutableStateOf(initialSubjectFilter) }
    // Local mirrors so the chips highlight instantly on tap, independent of the DataStore
    // write→read round-trip (kept in sync if the pref changes elsewhere).
    val persistedViewMode = taskViewModeFromName(taskViewModeName)
    val persistedSortMode = taskSortModeFromName(taskSortModeName)
    var viewMode by remember { mutableStateOf(persistedViewMode) }
    var sortMode by remember { mutableStateOf(persistedSortMode) }
    LaunchedEffect(persistedViewMode) { viewMode = persistedViewMode }
    LaunchedEffect(persistedSortMode) { sortMode = persistedSortMode }
    val listSpacing = when (taskDensity) {
        "Airy" -> 16.dp
        "Compact" -> 8.dp
        else -> 12.dp
    }
    val listPaddingTop = when (taskDensity) {
        "Airy" -> 12.dp
        "Compact" -> 6.dp
        else -> 8.dp
    }
    val listPaddingBottom = when (taskDensity) {
        "Airy" -> 160.dp
        "Compact" -> 120.dp
        else -> 140.dp
    }
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "main-session-hero"),
                animatedVisibilityScope = animatedVisibilityScope
            ).sessionHeroParallax()
        }
    } else Modifier

    val visibleTasks by remember(tasks, selectedSubjectFilter, searchQuery, viewMode, sortMode, state.subjects) {
        derivedStateOf {
            val query = searchQuery.trim().lowercase()
            tasks.asSequence()
                .filter { selectedSubjectFilter.isNullOrBlank() || it.subjectId == selectedSubjectFilter }
                .filter { task ->
                    when (viewMode) {
                        TaskViewMode.All -> true
                        TaskViewMode.Active -> !task.isArchived && !task.isCompleted
                        TaskViewMode.Completed -> task.isCompleted && !task.isArchived
                        TaskViewMode.Archived -> task.isArchived
                        TaskViewMode.Overdue -> !task.isArchived && !task.isCompleted && isOverdue(task)
                        TaskViewMode.Upcoming -> !task.isArchived && !task.isCompleted && isUpcoming(task)
                    }
                }
                .filter { task ->
                    query.isBlank() ||
                        task.title.lowercase().contains(query) ||
                        state.subjectName(task.subjectId).lowercase().contains(query) ||
                        task.labels.any { it.lowercase().contains(query) }
                }
                .sortedWith(taskComparator(sortMode) { id -> state.subjectName(id) })
                .toList()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    SanctuaryHaptics.success(haptic)
                    showAddDialog = true
                },
                // Lift clear of the floating island that content now flows under.
                modifier = Modifier.navigationBarsPadding().padding(bottom = 92.dp),
                containerColor = Sage,
                contentColor = Oatmeal,
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Task")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            SanctuaryHeader(
                title = "Tactical Tasks",
                subtitle = "Active Intentions",
                onActionClick = onOpenCalendar,
                onSettingsClick = onOpenSettings,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )

            BentoCard(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .then(heroModifier)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search tasks or subjects") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        AnimatedVisibility(visible = searchQuery.isNotBlank()) {
                            IconButton(onClick = {
                                SanctuaryHaptics.tick(haptic)
                                searchQuery = ""
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    }
                )

                val submitQuickAdd = {
                    val raw = quickAddText.trim()
                    if (raw.isNotBlank() && state.subjects.isNotEmpty()) {
                        val parsed = com.rollcall.app.data.NaturalLanguageTaskParser.parse(raw)
                        val resolvedSubject = parsed.subjectHint?.let { hint ->
                            state.subjects.firstOrNull { it.name.equals(hint, ignoreCase = true) }
                                ?: state.subjects.firstOrNull { it.name.contains(hint, ignoreCase = true) }
                        }?.id ?: selectedSubjectFilter ?: state.subjects.first().id
                        SanctuaryHaptics.success(haptic)
                        viewModel.addTask(
                            title = parsed.title,
                            dueDate = parsed.dueDate,
                            dueTime = parsed.dueTime,
                            priority = parsed.priority ?: TaskPriority.MEDIUM,
                            subjectId = resolvedSubject
                        )
                        quickAddText = ""
                    }
                }
                OutlinedTextField(
                    value = quickAddText,
                    onValueChange = { quickAddText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    singleLine = true,
                    placeholder = { Text("Quick add: \"Essay tomorrow 5pm !high #History\"") },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                    trailingIcon = {
                        AnimatedVisibility(visible = quickAddText.isNotBlank()) {
                            IconButton(onClick = submitQuickAdd) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Add task", tint = Sage)
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submitQuickAdd() }),
                    supportingText = {
                        Text(
                            "Type naturally — dates (tomorrow, fri, in 3 days), times (5pm), !high, #Subject",
                            fontSize = 11.sp,
                            color = colors.inkFaint
                        )
                    }
                )

                if (!selectedSubjectFilter.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            SanctuaryHaptics.tick(haptic)
                            selectedSubjectFilter = null
                        },
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    ) {
                        Text("Viewing ${state.subjectName(selectedSubjectFilter!!)}", fontSize = 12.sp, color = Sage)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPill(
                        label = "All Subjects",
                        active = selectedSubjectFilter == null,
                        onClick = { selectedSubjectFilter = null }
                    )
                    state.subjects.forEach { subject ->
                        FilterPill(
                            label = subject.name,
                            active = selectedSubjectFilter == subject.id,
                            onClick = {
                                // Toggle: re-tapping the active subject clears the filter.
                                // (FilterPill already fires the haptic — don't double it.)
                                selectedSubjectFilter = if (selectedSubjectFilter == subject.id) null else subject.id
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    enumValues<TaskViewMode>().forEach { mode ->
                        FilterPill(
                            label = mode.label,
                            active = viewMode == mode,
                            onClick = {
                                // Toggle: re-tapping the active view clears it back to All (everything).
                                val next = if (viewMode == mode) TaskViewMode.All else mode
                                viewMode = next
                                viewModel.setTaskViewMode(next.name)
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Sort:",
                        fontSize = 11.sp,
                        color = colors.inkFaint,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    enumValues<TaskSortMode>().forEach { mode ->
                        FilterPill(
                            label = mode.label,
                            active = sortMode == mode,
                            onClick = {
                                // Toggle: re-tapping the active sort returns to the default (Due date).
                                val next = if (sortMode == mode) TaskSortMode.DueDate else mode
                                sortMode = next
                                viewModel.setTaskSortMode(next.name)
                            }
                        )
                    }
                }
            }

            ProductivityStats(
                tasks = tasks,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )

            if (visibleTasks.isEmpty()) {
                EmptyState(text = "No tasks match this view. Tap + to add one.")
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = listPaddingTop),
                    verticalArrangement = Arrangement.spacedBy(listSpacing)
                ) {
                    items(
                    count = visibleTasks.size,
                    key = { visibleTasks[it].id }
                ) { index ->
                    val task = visibleTasks[index]
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                            SwipeToDismissBoxValue.StartToEnd -> {
                                        SanctuaryHaptics.success(haptic)
                                        viewModel.toggleTaskCompletion(task.id, true)
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = "Task completed",
                                                actionLabel = null
                                            )
                                        }
                                        true
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        // Swipe left to archive, with an undo.
                                        if (task.isArchived) return@rememberSwipeToDismissBoxState false
                                        SanctuaryHaptics.cost(haptic)
                                        viewModel.archiveTask(task.id)
                                        scope.launch {
                                            val undo = snackbarHostState.showSnackbar(
                                                message = "Task archived",
                                                actionLabel = "Undo"
                                            )
                                            if (undo == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                                viewModel.unarchiveTask(task.id)
                                            }
                                        }
                                        true
                                    }
                                    else -> false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromEndToStart = !task.isArchived,
                            backgroundContent = {
                                val towardEnd = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(
                                            if (towardEnd) Sage.copy(alpha = 0.2f) else Terracotta.copy(alpha = 0.18f)
                                        ),
                                    contentAlignment = if (towardEnd) Alignment.CenterStart else Alignment.CenterEnd
                                ) {
                                    Text(
                                        text = if (towardEnd) "  Complete" else "Archive  ",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (towardEnd) Sage else Terracotta
                                    )
                                }
                            },
                            content = {
                                TaskItem(
                                    task = task,
                                    subjectName = state.subjectName(task.subjectId),
                                    density = taskDensity,
                                    viewModel = viewModel,
                                    onToggle = { viewModel.toggleTaskCompletion(task.id, it) },
                                    onOpen = { selectedTask = task }
                                )
                            }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(listPaddingBottom)) }
                }
            }
        }
    }

    if (showAddDialog) {
        TaskEditorDialog(
            subjects = state.subjects,
            onDismiss = { showAddDialog = false },
            initialSubjectId = selectedSubjectFilter ?: state.subjects.firstOrNull()?.id.orEmpty(),
            onAdd = { draft ->
                SanctuaryHaptics.success(haptic)
                viewModel.addTask(
                    title = draft.title,
                    dueDate = draft.dueDate,
                    dueTime = draft.dueTime,
                    priority = draft.priority,
                    subjectId = draft.subjectId,
                    estimatedMinutes = draft.estimatedMinutes,
                    recurrenceInterval = draft.recurrenceInterval,
                    notes = draft.notes,
                    labels = draft.labels.joinToString(",")
                )
                showAddDialog = false
            }
        )
    }

    editingTask?.let { task ->
        TaskEditorDialog(
            subjects = state.subjects,
            onDismiss = { editingTask = null },
            initialDraft = TaskDraft(
                title = task.title,
                subjectId = task.subjectId,
                dueDate = task.dueDate,
                dueTime = task.dueTime,
                priority = task.priority,
                estimatedMinutes = task.estimatedMinutes,
                recurrenceInterval = task.recurrenceInterval,
                notes = task.notes,
                labels = task.labels
            ),
            titleText = "Edit Task",
            confirmText = "Save",
            onAdd = { draft ->
                viewModel.updateTask(
                    task.copy(
                        title = draft.title,
                        subjectId = draft.subjectId,
                        dueDate = draft.dueDate,
                        dueTime = draft.dueTime,
                        priority = draft.priority,
                        estimatedMinutes = draft.estimatedMinutes,
                        recurrenceInterval = draft.recurrenceInterval,
                        notes = draft.notes,
                        labels = draft.labels
                    )
                )
                editingTask = null
            }
        )
    }

    selectedTask?.let { task ->
        TaskDetailSheet(
            task = task,
            subjectName = state.subjectName(task.subjectId),
            onDismiss = { selectedTask = null },
            onEdit = {
                selectedTask = null
                editingTask = task
            },
            onToggleCompletion = { completed ->
                viewModel.toggleTaskCompletion(task.id, completed)
            },
            onArchiveToggle = {
                if (task.isArchived) {
                    viewModel.unarchiveTask(task.id)
                    scope.launch {
                        snackbarHostState.showSnackbar(message = "Task restored")
                    }
                } else {
                    viewModel.archiveTask(task.id)
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "Task archived",
                            actionLabel = "Undo"
                        )
                        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                            viewModel.unarchiveTask(task.id)
                        }
                    }
                }
            },
            onDelete = {
                viewModel.deleteTask(task)
                scope.launch {
                    val undo = snackbarHostState.showSnackbar(
                        message = "Task deleted",
                        actionLabel = "Undo"
                    )
                    if (undo == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                        viewModel.restoreTask(task)
                    }
                }
                selectedTask = null
            }
        )
    }
}

@Composable
private fun ProductivityStats(tasks: List<Task>, modifier: Modifier = Modifier) {
    val today = remember { LocalDate.now() }
    val zone = remember { java.time.ZoneId.systemDefault() }

    val completedDates = remember(tasks) {
        tasks.filter { it.completedAt > 0L }
            .map { java.time.Instant.ofEpochMilli(it.completedAt).atZone(zone).toLocalDate() }
    }
    // Nothing completed yet → don't take up space.
    if (completedDates.isEmpty()) return

    val perDay = remember(completedDates) { completedDates.groupingBy { it }.eachCount() }
    val doneToday = perDay[today] ?: 0
    val week = remember(perDay) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val weekCounts = week.map { perDay[it] ?: 0 }
    val weekTotal = weekCounts.sum()
    val maxDay = (weekCounts.maxOrNull() ?: 0).coerceAtLeast(1)

    // Completion streak: consecutive days ending today (or yesterday) with ≥1 completion.
    val streak = remember(perDay) {
        var count = 0
        var cursor = today
        if ((perDay[cursor] ?: 0) == 0) cursor = cursor.minusDays(1) // today can still be in progress
        while ((perDay[cursor] ?: 0) > 0) {
            count++
            cursor = cursor.minusDays(1)
        }
        count
    }

    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    BentoCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    SanctuaryHaptics.tick(haptic)
                    expanded = !expanded
                }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PRODUCTIVITY", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = colors.inkFaint
            )
        }
        if (!expanded) {
            Text(
                "$doneToday today · $weekTotal this week${if (streak > 0) " · ${streak}d streak" else ""}",
                fontSize = 12.sp,
                color = colors.inkFaint,
                modifier = Modifier.padding(top = 4.dp)
            )
            return@BentoCard
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatBlock(doneToday.toString(), "today")
            StatBlock(weekTotal.toString(), "this week")
            StatBlock(if (streak > 0) "${streak}d" else "—", "streak")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(46.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            weekCounts.forEachIndexed { i, count ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((4f + (count.toFloat() / maxDay) * 30f).dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (count > 0) Sage else colors.surfaceMuted)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        week[i].dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US).take(1),
                        fontSize = 8.sp,
                        color = colors.inkFaint
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.ink, fontFamily = MonoFont)
        Text(label, fontSize = 10.sp, color = colors.inkFaint)
    }
}

@Composable
private fun FilterPill(label: String, active: Boolean, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Sage else colors.surfaceMuted)
            .semantics { role = Role.Button }
            .clickable {
                SanctuaryHaptics.tick(haptic)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (active) Oatmeal else colors.ink,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun TaskItem(
    task: Task,
    onToggle: (Boolean) -> Unit,
    subjectName: String,
    density: String,
    viewModel: AttendanceViewModel,
    onOpen: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val isUrgent = task.priority == TaskPriority.HIGH && !task.isCompleted
    var subtasksExpanded by remember(task.id, density) {
        mutableStateOf(task.subtasks.isNotEmpty() && density != "Compact")
    }
    var newSubtaskTitle by remember(task.id) { mutableStateOf("") }

    val cardPadding = when (density) {
        "Airy" -> 24.dp
        "Compact" -> 16.dp
        else -> 20.dp
    }
    val sectionGap = when (density) {
        "Airy" -> 14.dp
        "Compact" -> 8.dp
        else -> 12.dp
    }
    val rowPadding = when (density) {
        "Airy" -> 18.dp
        "Compact" -> 12.dp
        else -> 16.dp
    }
    val chipSpacing = when (density) {
        "Airy" -> 10.dp
        "Compact" -> 6.dp
        else -> 8.dp
    }

    val settleAlpha by animateFloatAsState(
        targetValue = if (task.isCompleted) 0.7f else 1f,
        animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseCrisp),
        label = "task_settle_alpha"
    )
    val settleScale by animateFloatAsState(
        targetValue = if (task.isCompleted) 0.992f else 1f,
        animationSpec = CalmMotion.GentleSpring,
        label = "task_settle_scale"
    )
    // Only urgent rows animate, and the value is read in the draw phase (below) rather than
    // here — so the pulse never recomposes the row, even while scrolling the list.
    val urgencyPulse: androidx.compose.runtime.State<Float>? = if (isUrgent && !LocalReducedMotion.current) {
        val infiniteTransition = rememberInfiniteTransition(label = "urgency_pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )
    } else null

    BentoCard(
        modifier = Modifier
            .padding(vertical = rowPadding)
            .graphicsLayer {
                alpha = settleAlpha
                scaleX = settleScale
                scaleY = settleScale
            }
            .then(
                if (isUrgent) Modifier.drawWithContent {
                    drawContent()
                    val a = urgencyPulse?.value ?: 0.08f
                    val stroke = 2.dp.toPx()
                    drawRoundRect(
                        color = Terracotta.copy(alpha = a),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(24.dp.toPx()),
                        style = Stroke(width = stroke)
                    )
                } else Modifier
            ),
        contentPadding = cardPadding,
        onClick = onOpen
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onToggle(!task.isCompleted)
                }) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = "Toggle completion",
                        tint = if (task.isCompleted) Sage else colors.inkFaint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        fontSize = 16.sp,
                        color = colors.ink,
                        fontWeight = FontWeight.Medium,
                        fontFamily = BodyFont,
                        modifier = Modifier.inkStrike(task.isCompleted, Sage)
                    )
                    Text(
                        text = subjectName,
                        fontSize = 12.sp,
                        color = colors.inkFaint,
                        fontFamily = MonoFont
                    )
                    if (task.estimatedMinutes > 0 || task.recurrenceInterval != "none") {
                        Text(
                            text = buildString {
                                if (task.estimatedMinutes > 0) append("${task.estimatedMinutes}m")
                                if (task.recurrenceInterval != "none") {
                                    if (isNotEmpty()) append(" · ")
                                    append(task.recurrenceInterval.replaceFirstChar { it.uppercase() })
                                }
                            },
                            fontSize = 11.sp,
                            color = colors.inkDim,
                            fontFamily = MonoFont
                        )
                    }
                    if (task.labels.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            task.labels.forEach { label ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Sage.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("#$label", fontSize = 10.sp, color = Sage, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                if (!task.isCompleted && task.dueTime.isNotEmpty()) {
                    val remaining = calculateTimeRemaining(task.dueDate, task.dueTime)
                    if (remaining.isNotEmpty()) {
                        Text(
                            text = remaining,
                            fontSize = 10.sp,
                            color = Terracotta,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                IconButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    subtasksExpanded = !subtasksExpanded
                }) {
                    Icon(
                        imageVector = if (subtasksExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (subtasksExpanded) "Hide subtasks" else "Show subtasks",
                        tint = colors.inkFaint
                    )
                }
            }

            if (task.subtasks.isNotEmpty()) {
                val progress = task.subtasks.count { it.isCompleted }.toFloat() / task.subtasks.size
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = sectionGap)
                        .height(2.dp),
                    color = Sage,
                    trackColor = colors.surfaceMuted
                )
            }

            if (subtasksExpanded) {
                Spacer(modifier = Modifier.height(sectionGap))
                task.subtasks.forEach { subtask ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = subtask.isCompleted,
                            onCheckedChange = {
                                SanctuaryHaptics.tick(haptic)
                                viewModel.toggleSubtask(subtask.id, it)
                            },
                            colors = CheckboxDefaults.colors(checkedColor = Sage)
                        )
                        Text(
                            text = subtask.title,
                            modifier = Modifier.weight(1f),
                            fontSize = 13.sp,
                            color = colors.ink
                        )
                        IconButton(onClick = {
                            SanctuaryHaptics.cost(haptic)
                            viewModel.deleteSubtask(subtask.id)
                        }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete subtask",
                                tint = colors.inkFaint
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSubtaskTitle,
                        onValueChange = { newSubtaskTitle = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Add subtask") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(chipSpacing))
                    Button(
                        onClick = {
                            SanctuaryHaptics.success(haptic)
                            viewModel.addSubtask(task.id, newSubtaskTitle)
                            newSubtaskTitle = ""
                            subtasksExpanded = true
                        },
                        enabled = newSubtaskTitle.isNotBlank()
                    ) {
                        Text("Add")
                    }
                }
            }
        }
    }
}

private fun calculateTimeRemaining(date: String, time: String): String {
    return runCatching {
        val deadline = LocalDateTime.parse("${date}T$time")
        val now = LocalDateTime.now()
        val duration = java.time.Duration.between(now, deadline)
        if (duration.isNegative) "OVERDUE"
        else if (duration.toHours() < 24) "${duration.toHours()}h ${duration.toMinutes() % 60}m"
        else ""
    }.getOrDefault("")
}

private fun isOverdue(task: Task): Boolean {
    if (task.dueDate.isBlank() || task.dueTime.isBlank()) return false
    return runCatching {
        LocalDateTime.of(LocalDate.parse(task.dueDate), LocalTime.parse(task.dueTime))
            .isBefore(LocalDateTime.now())
    }.getOrDefault(false)
}

private fun isUpcoming(task: Task): Boolean {
    if (task.dueDate.isBlank()) return false
    return runCatching {
        val dueDate = LocalDate.parse(task.dueDate)
        val today = LocalDate.now()
        dueDate.isAfter(today) || dueDate.isEqual(today)
    }.getOrDefault(false)
}

private fun taskComparator(
    sortMode: TaskSortMode,
    subjectName: (String) -> String
): Comparator<Task> = when (sortMode) {
    TaskSortMode.DueDate -> compareBy<Task> { it.dueDate.ifBlank { "9999-12-31" } }
        .thenBy { it.dueTime.ifBlank { "23:59" } }
        .thenBy { it.title.lowercase() }
    TaskSortMode.Priority -> compareByDescending<Task> { it.priority }
        .thenBy { it.dueDate.ifBlank { "9999-12-31" } }
    TaskSortMode.Subject -> compareBy<Task> { subjectName(it.subjectId).lowercase() }
        .thenBy { it.title.lowercase() }
    TaskSortMode.Effort -> compareByDescending<Task> { it.estimatedMinutes }
        .thenBy { it.title.lowercase() }
    TaskSortMode.Recent -> compareByDescending<Task> { it.isCompleted }
        .thenByDescending { it.isArchived }
        .thenByDescending { it.dueDate }
}

enum class TaskViewMode(val label: String) {
    Active("Active"),
    Upcoming("Upcoming"),
    Overdue("Overdue"),
    Completed("Completed"),
    Archived("Archived"),
    All("All")
}

enum class TaskSortMode(val label: String) {
    DueDate("Due"),
    Priority("Priority"),
    Subject("Subject"),
    Effort("Effort"),
    Recent("Recent")
}

private fun taskViewModeFromName(name: String): TaskViewMode = runCatching {
    TaskViewMode.valueOf(name)
}.getOrElse {
    TaskViewMode.Active
}

private fun taskSortModeFromName(name: String): TaskSortMode = runCatching {
    TaskSortMode.valueOf(name)
}.getOrElse {
    TaskSortMode.DueDate
}

data class TaskDraft(
    val title: String,
    val subjectId: String,
    val dueDate: String,
    val dueTime: String,
    val priority: TaskPriority,
    val estimatedMinutes: Int,
    val recurrenceInterval: String,
    val notes: String = "",
    val labels: List<String> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorDialog(
    subjects: List<com.rollcall.app.model.Subject>,
    onDismiss: () -> Unit,
    initialSubjectId: String = subjects.firstOrNull()?.id ?: "",
    initialDraft: TaskDraft? = null,
    titleText: String = "New Task",
    confirmText: String = "Add",
    onAdd: (TaskDraft) -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val fallbackDraft = TaskDraft(
        title = "",
        subjectId = initialSubjectId.ifBlank { subjects.firstOrNull()?.id ?: "" },
        dueDate = LocalDate.now().toString(),
        dueTime = "",
        priority = TaskPriority.MEDIUM,
        estimatedMinutes = 0,
        recurrenceInterval = "none"
    )
    val seed = initialDraft ?: fallbackDraft

    var title by remember(initialDraft) { mutableStateOf(seed.title) }
    var selectedSubjectId by remember(initialDraft, initialSubjectId, subjects) {
        mutableStateOf(seed.subjectId.ifBlank { initialSubjectId.ifBlank { subjects.firstOrNull()?.id ?: "" } })
    }
    var dueDate by remember(initialDraft) { mutableStateOf(seed.dueDate) }
    var dueTime by remember(initialDraft) { mutableStateOf(seed.dueTime) }
    var priority by remember(initialDraft) { mutableStateOf(seed.priority) }
    var estimatedMinutes by remember(initialDraft) { mutableStateOf(seed.estimatedMinutes.toString()) }
    var recurrenceInterval by remember(initialDraft) { mutableStateOf(seed.recurrenceInterval) }
    var notes by remember(initialDraft) { mutableStateOf(seed.notes) }
    var labelsText by remember(initialDraft) { mutableStateOf(seed.labels.joinToString(", ")) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = labelsText,
                    onValueChange = { labelsText = it },
                    label = { Text("Labels (comma separated)") },
                    placeholder = { Text("exam, revision") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            SanctuaryHaptics.tick(haptic)
                            showDatePicker = true
                        },
                    readOnly = true,
                    label = { Text("Due date") }
                )
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { dueTime = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Due time (HH:mm)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = estimatedMinutes,
                    onValueChange = { estimatedMinutes = it.filter(Char::isDigit).take(4) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Estimated minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Text("Priority")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TaskPriority.LOW to "Low", TaskPriority.MEDIUM to "Medium", TaskPriority.HIGH to "High").forEach { (value, label) ->
                        FilterPill(label = label, active = priority == value, onClick = { priority = value })
                    }
                }
                Text("Recurrence")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "none" to "None",
                        "daily" to "Daily",
                        "weekdays" to "Weekdays",
                        "weekly" to "Weekly",
                        "biweekly" to "Biweekly",
                        "monthly" to "Monthly"
                    ).forEach { (value, label) ->
                        FilterPill(label = label, active = recurrenceInterval == value, onClick = { recurrenceInterval = value })
                    }
                }
                Text("Tag to Subject:")
                subjects.forEach { subject ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                SanctuaryHaptics.tick(haptic)
                                selectedSubjectId = subject.id
                            }
                            .padding(vertical = 8.dp)
                    ) {
                        RadioButton(
                            selected = selectedSubjectId == subject.id,
                            onClick = {
                                SanctuaryHaptics.tick(haptic)
                                selectedSubjectId = subject.id
                            }
                        )
                        Text(subject.name, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    SanctuaryHaptics.success(haptic)
                    onAdd(
                        TaskDraft(
                            title = title.trim(),
                            subjectId = selectedSubjectId,
                            dueDate = dueDate,
                            dueTime = dueTime,
                            priority = priority,
                            estimatedMinutes = estimatedMinutes.toIntOrNull() ?: 0,
                            recurrenceInterval = recurrenceInterval,
                            notes = notes.trim(),
                            labels = labelsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        )
                    )
                },
                enabled = title.isNotBlank() && selectedSubjectId.isNotBlank()
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = runCatching {
                LocalDate.parse(dueDate)
                    .atStartOfDay(java.time.ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    SanctuaryHaptics.success(haptic)
                    pickerState.selectedDateMillis?.let { millis ->
                        dueDate = java.time.Instant.ofEpochMilli(millis)
                            .atZone(java.time.ZoneOffset.UTC)
                            .toLocalDate()
                            .toString()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    SanctuaryHaptics.neutral(haptic)
                    showDatePicker = false
                }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskDetailSheet(
    task: Task,
    subjectName: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleCompletion: (Boolean) -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(task.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.ink)
            Text(subjectName, fontSize = 12.sp, color = Sage, fontFamily = MonoFont)
            Text(
                text = buildString {
                    append("Due: ")
                    append(if (task.dueDate.isBlank()) "No date" else task.dueDate)
                    if (task.dueTime.isNotBlank()) append(" • ${task.dueTime}")
                },
                fontSize = 13.sp,
                color = colors.inkDim
            )
            Text(
                text = buildString {
                    append(
                        when (task.priority) {
                            TaskPriority.HIGH -> "High priority"
                            TaskPriority.MEDIUM -> "Medium priority"
                            TaskPriority.LOW -> "Low priority"
                        }
                    )
                    if (task.estimatedMinutes > 0) append(" • ${task.estimatedMinutes}m")
                    if (task.recurrenceInterval != "none") {
                        append(" • ${task.recurrenceInterval.replaceFirstChar { it.uppercase() }}")
                    }
                },
                fontSize = 12.sp,
                color = colors.inkDim
            )

            if (task.labels.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    task.labels.forEach { label ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Sage.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("#$label", fontSize = 12.sp, color = Sage, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    fontSize = 13.sp,
                    color = colors.ink,
                    fontFamily = BodyFont,
                    lineHeight = 19.sp
                )
            }

            if (task.subtasks.isNotEmpty()) {
                val completed = task.subtasks.count { it.isCompleted }
                LinearProgressIndicator(
                    progress = { completed.toFloat() / task.subtasks.size },
                    modifier = Modifier.fillMaxWidth(),
                    color = Sage
                )
                Text(
                    text = "$completed of ${task.subtasks.size} subtasks done",
                    fontSize = 11.sp,
                    color = colors.inkFaint
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onEdit()
                }) { Text("Edit") }
                FilledTonalButton(onClick = {
                    SanctuaryHaptics.success(haptic)
                    onToggleCompletion(!task.isCompleted)
                }) {
                    Text(if (task.isCompleted) "Reopen" else "Complete")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onArchiveToggle()
                }) {
                    Text(if (task.isArchived) "Unarchive" else "Archive")
                }
                OutlinedButton(onClick = {
                    SanctuaryHaptics.cost(haptic)
                    onDelete()
                }) {
                    Text("Delete")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

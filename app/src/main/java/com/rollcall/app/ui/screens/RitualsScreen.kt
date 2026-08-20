package com.rollcall.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.Ritual
import com.rollcall.app.ui.components.*
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.theme.CalmMotion
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun RitualsScreen(
    viewModel: AttendanceViewModel,
    onOpenCalendar: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rituals by viewModel.rituals.collectAsStateWithLifecycle()
    val ritualMarks by viewModel.ritualMarks.collectAsStateWithLifecycle()
    val showCompletedRituals by viewModel.ritualsShowCompleted.collectAsStateWithLifecycle()
    val ritualsDensity by viewModel.ritualsDensity.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    val visibleRituals = remember(rituals, showCompletedRituals) {
        if (showCompletedRituals) rituals else rituals.filterNot { it.isDone }
    }
    var selectedRitualId by remember(visibleRituals) { mutableStateOf(visibleRituals.firstOrNull()?.id) }
    val haptic = LocalHapticFeedback.current
    val gridMinSize = when (ritualsDensity) {
        "Airy" -> 174.dp
        "Compact" -> 122.dp
        else -> 146.dp
    }
    val gridGap = when (ritualsDensity) {
        "Airy" -> 18.dp
        "Compact" -> 10.dp
        else -> 14.dp
    }
    val gridHeight = when (ritualsDensity) {
        "Airy" -> 500.dp
        "Compact" -> 360.dp
        else -> 420.dp
    }
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "main-session-hero"),
                animatedVisibilityScope = animatedVisibilityScope
            ).sessionHeroParallax()
        }
    } else Modifier

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            SanctuaryHeader(
                title = "Daily Rituals",
                subtitle = "Mindful Habits",
                onActionClick = onOpenCalendar,
                onSettingsClick = onOpenSettings,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )

            if (rituals.isEmpty()) {
                EmptyState(text = "No rituals yet. Tap + to add one.")
            } else if (visibleRituals.isEmpty()) {
                EmptyState(text = "Completed rituals are hidden in this view.")
            } else {
                BentoCard(modifier = heroModifier) {
                    RitualSelectionStrip(
                        rituals = visibleRituals,
                        selectedRitualId = selectedRitualId,
                        onSelect = {
                            SanctuaryHaptics.tick(haptic)
                            selectedRitualId = it
                        }
                    )
                    RitualProgressCard(
                        rituals = visibleRituals,
                        ritualMarks = ritualMarks,
                        selectedRitualId = selectedRitualId,
                        density = ritualsDensity
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    HabitHeatmap(ritualMarks)
                }
                Spacer(modifier = Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(gridMinSize),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = gridHeight),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = if (ritualsDensity == "Airy") 12.dp else 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                    verticalArrangement = Arrangement.spacedBy(gridGap),
                    userScrollEnabled = false
                ) {
                    items(visibleRituals, key = { it.id }) { ritual ->
                        RitualItem(
                            ritual = ritual,
                            viewModel = viewModel,
                            onMark = {
                                SanctuaryHaptics.tick(haptic)
                                viewModel.markRitualDone(ritual.id, todayKey())
                                if (visibleRituals.all { it.isDone || it.id == ritual.id }) {
                                    SanctuaryHaptics.apex(haptic)
                                }
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                SanctuaryHaptics.success(haptic)
                showAddDialog = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // Lift clear of the floating island that content now flows under.
                .navigationBarsPadding()
                .padding(bottom = 100.dp, end = 24.dp),
            containerColor = Sage,
            contentColor = Oatmeal,
            shape = RoundedCornerShape(20.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Ritual")
        }
    }

    if (showAddDialog) {
        AddRitualDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, icon, goalText, cadence, reminderMinuteOfDay ->
                viewModel.addRitual(name, cadence, icon, goalText, cadence, reminderMinuteOfDay)
                showAddDialog = false
            }
        )
    }
}

/** 12-week habit consistency heatmap: cells shaded by how many rituals were completed each day. */
@Composable
private fun HabitHeatmap(marks: List<com.rollcall.app.data.local.RitualMarkEntity>) {
    val weeks = 12
    val today = java.time.LocalDate.now()
    val currentMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val startMonday = currentMonday.minusWeeks((weeks - 1).toLong())

    val countByDate: Map<String, Int> = remember(marks) {
        marks.groupingBy { it.date }.eachCount()
    }
    val maxCount = (countByDate.values.maxOrNull() ?: 0).coerceAtLeast(1)

    Column {
        Text(
            text = "CONSISTENCY · 12 WEEKS",
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            color = colors.inkFaint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(weeks) { week ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(7) { day ->
                        val date = startMonday.plusDays((week * 7 + day).toLong())
                        val count = if (date.isAfter(today)) -1 else (countByDate[date.toString()] ?: 0)
                        val cellColor = when {
                            count < 0 -> Color.Transparent
                            count == 0 -> colors.surfaceMuted
                            else -> Sage.copy(alpha = (0.35f + 0.65f * (count.toFloat() / maxCount)).coerceIn(0.35f, 1f))
                        }
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(cellColor)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Less", fontSize = 9.sp, color = colors.inkFaint)
            listOf(
                colors.surfaceMuted,
                Sage.copy(alpha = 0.45f),
                Sage.copy(alpha = 0.7f),
                Sage
            ).forEach { c ->
                Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(c))
            }
            Text("More", fontSize = 9.sp, color = colors.inkFaint)
        }
    }
}

@Composable
private fun RitualItem(ritual: Ritual, viewModel: AttendanceViewModel, onMark: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val shimmerOffset = rememberAcademicShimmerOffset()

    // Squish Elasticity
    var isPressed by remember { mutableStateOf(false) }
    val squishScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = CalmMotion.PressSpring,
        label = "ritual_squish_scale"
    )

    // Bloom Animation State
    var showBloom by remember { mutableStateOf(false) }
    val bloomScale by animateFloatAsState(
        targetValue = if (showBloom) 1.12f else 0f,
        animationSpec = CalmMotion.SoftSpring,
        label = "ritual_bloom_scale"
    )
    val bloomAlpha by animateFloatAsState(
        targetValue = if (showBloom) 0f else 0.24f,
        animationSpec = tween(650, easing = CalmMotion.EaseSoft),
        label = "ritual_bloom_alpha"
    )

    LaunchedEffect(ritual.isDone) {
        if (ritual.isDone) {
            showBloom = true
            delay(1000)
            showBloom = false
        }
    }

    BentoCard(
        modifier = Modifier
            .graphicsLayer {
                scaleX = squishScale
                scaleY = squishScale
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press) isPressed = true
                        if (event.type == PointerEventType.Release || event.type == PointerEventType.Exit) isPressed = false
                    }
                }
            },
        onClick = onMark
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            // Floating Particles for long streaks
            if (ritual.currentStreak >= 14) {
                ParticleEffect(
                    modifier = Modifier.fillMaxSize(),
                    color = Sage
                )
            }

            // Zen Badge (Streak)
            if (ritual.currentStreak > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-8).dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceMuted)
                        .then(if (ritual.currentStreak > 12) Modifier.academicShimmer { shimmerOffset.value } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "🔥 ${ritual.currentStreak}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Sage,
                        fontFamily = MonoFont
                    )
                }
            }

            // Particle Bloom
            if (bloomScale > 0f) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .scale(bloomScale)
                        .alpha(bloomAlpha)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Sage)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Streak Shields (If available)
                if (ritual.streakShields > 0 && !ritual.isDone) {
                    IconButton(
                        onClick = {
                            SanctuaryHaptics.success(haptic)
                            viewModel.useRitualShield(ritual.id)
                        },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .offset(x = (-12).dp, y = (-12).dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f))
                    ) {
                        Text("🛡️", fontSize = 12.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (ritual.isDone) Sage.copy(alpha = 0.2f) else (colors.surfaceMuted)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = ritual.icon,
                        fontSize = 32.sp
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = ritual.name,
                    fontSize = 16.sp,
                    color = colors.ink,
                    fontWeight = FontWeight.Medium,
                    fontFamily = BodyFont
                )
                if (ritual.isDone) {
                    Text(
                        text = "COMPLETED",
                        fontSize = 10.sp,
                        color = Sage,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RitualSelectionStrip(
    rituals: List<Ritual>,
    selectedRitualId: String?,
    onSelect: (String) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
        Text(
            text = "HABITS",
            fontSize = 10.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rituals.forEach { ritual ->
                FilterChip(
                    selected = selectedRitualId == ritual.id,
                    onClick = { onSelect(ritual.id) },
                    label = { Text(ritual.name) }
                )
            }
        }
    }
}

@Composable
private fun RitualProgressCard(
    rituals: List<Ritual>,
    ritualMarks: List<com.rollcall.app.data.local.RitualMarkEntity>,
    selectedRitualId: String?,
    density: String
) {
    val ritual = rituals.firstOrNull { it.id == selectedRitualId } ?: return
    val isDark = isSystemInDarkTheme()
    val today = todayKey()
    val currentMonth = java.time.LocalDate.now().withDayOfMonth(1)
    val monthStart = currentMonth
    val monthEnd = currentMonth.plusMonths(1).minusDays(1)
    val selectedMarks = ritualMarks.filter { it.ritualId == ritual.id }
    val selectedDates = selectedMarks.map { it.date }.toSet()
    val successCount = selectedMarks.count { it.date >= monthStart.toString() && it.date <= monthEnd.toString() }
    val monthDays = (0 until monthEnd.dayOfMonth).map { monthStart.plusDays(it.toLong()) }

    BentoCard(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(
            text = ritual.name.uppercase(),
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = ritual.goalText.ifBlank { "Keep the streak alive with a steady local habit." },
            fontSize = 14.sp,
            color = colors.ink,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Current streak ${ritual.currentStreak} · Best ${ritual.bestStreak} · Shields ${ritual.streakShields}",
            fontSize = 12.sp,
            fontFamily = MonoFont,
            color = colors.inkFaint
        )
        Text(
            text = "Cadence: ${ritual.cadence.replaceFirstChar { it.uppercase() }}${if (ritual.reminderMinuteOfDay >= 0) " · Reminder ${formatReminderTime(ritual.reminderMinuteOfDay)}" else ""}",
            fontSize = 12.sp,
            fontFamily = MonoFont,
            color = colors.inkFaint,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(if (density == "Compact") 4.dp else 6.dp)) {
            repeat(7) { idx ->
                Text(
                    text = listOf("M", "T", "W", "T", "F", "S", "S")[idx],
                    fontSize = if (density == "Compact") 9.sp else 10.sp,
                    color = colors.inkFaint,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(if (density == "Compact") 4.dp else 6.dp)) {
            monthDays.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(if (density == "Compact") 4.dp else 6.dp), modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        val dateKey = date.toString()
                        val marked = selectedDates.contains(dateKey)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(if (density == "Compact") 6.dp else 8.dp))
                                .background(
                                    when {
                                        marked -> Sage.copy(alpha = 0.28f)
                                        dateKey == today -> Sage.copy(alpha = 0.10f)
                                        else -> colors.surfaceMuted
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                fontSize = if (density == "Compact") 9.sp else 10.sp,
                                color = if (marked) Sage else colors.ink
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "This month: $successCount check-ins",
            fontSize = 12.sp,
            color = colors.inkDim,
            fontFamily = MonoFont
        )
    }
}

@Composable
private fun AddRitualDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("\ud83d\udca7") } // Default water icon
    var goalText by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf("daily") }
    var reminderHour by remember { mutableStateOf("") }
    var reminderMinute by remember { mutableStateOf("") }
    val templates = listOf(
        Triple("Water", "💧", "Stay hydrated every day."),
        Triple("Study", "📚", "Do one focused study session."),
        Triple("Walk", "🚶", "Take a daily walk."),
        Triple("Read", "📖", "Read for 20 minutes.")
    )

    // Floating Icon Preview
    val infiniteTransition = rememberInfiniteTransition(label = "icon_preview")
    val previewScale = infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "preview_scale"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Ritual") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer {
                            val s = previewScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(Sage.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = icon, fontSize = 40.sp)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    templates.forEach { (templateName, templateIcon, templateGoal) ->
                        FilterChip(
                            selected = name == templateName,
                            onClick = {
                                SanctuaryHaptics.tick(haptic)
                                name = templateName
                                icon = templateIcon
                                goalText = templateGoal
                                cadence = "daily"
                            },
                            label = { Text(templateName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ritual Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                TextField(
                    value = icon,
                    onValueChange = { icon = it },
                    label = { Text("Icon (Emoji)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("Goal text") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("daily" to "Daily", "weekly" to "Weekly", "monthly" to "Monthly").forEach { (value, label) ->
                        FilterChip(
                            selected = cadence == value,
                            onClick = {
                                SanctuaryHaptics.tick(haptic)
                                cadence = value
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reminderHour,
                        onValueChange = { reminderHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Reminder HH") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reminderMinute,
                        onValueChange = { reminderMinute = it.filter(Char::isDigit).take(2) },
                        label = { Text("MM") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                SanctuaryHaptics.success(haptic)
                val reminderMinuteOfDay = runCatching {
                    val hh = reminderHour.toIntOrNull() ?: -1
                    val mm = reminderMinute.toIntOrNull() ?: -1
                    if (hh in 0..23 && mm in 0..59) hh * 60 + mm else -1
                }.getOrDefault(-1)
                onAdd(name, icon, goalText, cadence, reminderMinuteOfDay)
            }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                SanctuaryHaptics.neutral(haptic)
                onDismiss()
            }) {
                Text("Cancel")
            }
        }
    )
}

private fun formatReminderTime(minuteOfDay: Int): String {
    if (minuteOfDay < 0) return "off"
    val hh = minuteOfDay / 60
    val mm = minuteOfDay % 60
    return "%02d:%02d".format(hh, mm)
}

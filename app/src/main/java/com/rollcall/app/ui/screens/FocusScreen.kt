package com.rollcall.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.academicShimmer
import com.rollcall.app.ui.components.SanctuaryHeader
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.ui.theme.LocalReducedMotion
import com.rollcall.app.ui.theme.CalmMotion
import com.rollcall.app.ui.theme.*
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FocusScreen(
    viewModel: AttendanceViewModel,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val assets by viewModel.sanctuaryAssets.collectAsStateWithLifecycle()
    val focusAmbience by viewModel.focusAmbience.collectAsStateWithLifecycle()
    val focusDurationMinutes by viewModel.focusDurationMinutes.collectAsStateWithLifecycle()
    val focusPresets by viewModel.focusPresets.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessions.collectAsStateWithLifecycle()
    val showAssets by viewModel.focusShowAssets.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotion.current

    val timeLeft by viewModel.focusTimeLeft.collectAsStateWithLifecycle()
    val isRunning by viewModel.isFocusRunning.collectAsStateWithLifecycle()
    val isPaused by viewModel.isFocusPaused.collectAsStateWithLifecycle()
    val sessionDurationMillis by viewModel.focusSessionDurationMillis.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var selectedSubjectId by remember {
        mutableStateOf(viewModel.focusSubjectId.takeIf { it.isNotEmpty() } ?: state.subjects.firstOrNull()?.id ?: "")
    }
    var selectedTaskId by remember { mutableStateOf(viewModel.focusTaskId) }
    var selectedDurationMinutes by remember(focusDurationMinutes) { mutableStateOf(focusDurationMinutes) }
    var customDurationText by remember(focusDurationMinutes) { mutableStateOf(focusDurationMinutes.toString()) }
    var presetName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.focusRequest.collect { (subjectId, taskId) ->
            selectedSubjectId = subjectId
            selectedTaskId = taskId
            viewModel.startFocusTimer(subjectId, taskId, selectedDurationMinutes)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxWidth = maxWidth
        val maxHeight = maxHeight
        val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    rememberSharedContentState(key = "main-session-hero"),
                    animatedVisibilityScope = animatedVisibilityScope
                ).sessionHeroParallax()
            }
        } else Modifier

        if (showAssets) {
            // Background Assets (Sanctuary Garden)
            assets.forEach { asset ->
                AssetItem(asset = asset, maxWidth = maxWidth, maxHeight = maxHeight)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            SanctuaryHeader(
                title = "Focus Sanctuary",
                subtitle = "Deep Work",
                onSettingsClick = onOpenSettings,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )

            Spacer(modifier = Modifier.height(12.dp))
            BentoCard(modifier = heroModifier) {
                AnimatedContent(
                    targetState = isRunning || isPaused,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(CalmMotion.QuickDurationMs, easing = CalmMotion.EaseCrisp)) +
                            scaleIn(initialScale = 0.99f, animationSpec = tween(CalmMotion.QuickDurationMs, easing = CalmMotion.EaseCrisp)))
                            .togetherWith(
                                fadeOut(animationSpec = tween(CalmMotion.QuickDurationMs, easing = CalmMotion.EaseCrisp)) +
                                    scaleOut(targetScale = 1.005f, animationSpec = tween(CalmMotion.QuickDurationMs, easing = CalmMotion.EaseCrisp))
                            )
                    },
                    label = "focus_config_transition"
                ) { running ->
                    if (!running) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FocusConfig(
                                subjects = state.subjects,
                                tasks = tasks,
                                selectedSubjectId = selectedSubjectId,
                                onSubjectSelect = { selectedSubjectId = it; selectedTaskId = null },
                                selectedTaskId = selectedTaskId,
                                onTaskSelect = { selectedTaskId = it }
                            )
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }

                Text(
                    text = "Focus Sanctuary",
                    fontFamily = DisplayFont,
                    fontSize = 24.sp,
                    color = if (isDark) InkDark else Ink,
                    fontWeight = FontWeight.Medium
                )

                if (focusAmbience != "none") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Sage.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Sage.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "Ambience: ${focusAmbience.replaceFirstChar { it.uppercase() }}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = Sage,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                DurationPickerRow(
                    selectedMinutes = selectedDurationMinutes,
                    customText = customDurationText,
                    enabled = !isRunning && !isPaused,
                    onPresetSelect = { minutes ->
                        selectedDurationMinutes = minutes
                        customDurationText = minutes.toString()
                        viewModel.setFocusDuration(minutes)
                    },
                    onCustomTextChange = { value ->
                        customDurationText = value
                        value.toIntOrNull()?.let { parsed ->
                            if (parsed in 5..180) selectedDurationMinutes = parsed
                        }
                    },
                    onApplyCustom = {
                        val parsed = customDurationText.toIntOrNull()?.coerceIn(5, 180)
                        if (parsed != null) {
                            selectedDurationMinutes = parsed
                            viewModel.setFocusDuration(parsed)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))
                FocusPresetStrip(
                    presets = focusPresets,
                    onPresetClick = { preset ->
                        selectedSubjectId = preset.subjectId
                        selectedTaskId = preset.taskId
                        selectedDurationMinutes = preset.durationMinutes
                        customDurationText = preset.durationMinutes.toString()
                        viewModel.setFocusDuration(preset.durationMinutes)
                        viewModel.setFocusAmbience(preset.ambience)
                    },
                    onPresetDelete = { viewModel.removeFocusPreset(it) }
                )

                if (!isRunning && !isPaused) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = presetName,
                            onValueChange = { presetName = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Preset name") }
                        )
                        Button(
                            onClick = {
                                viewModel.saveFocusPreset(presetName, selectedSubjectId, selectedTaskId, selectedDurationMinutes)
                                presetName = ""
                            },
                            enabled = presetName.isNotBlank() && selectedSubjectId.isNotBlank()
                        ) {
                            Text("Save")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            Box(contentAlignment = Alignment.Center) {
                // Timer Pulse animation
                val infiniteTransition = rememberInfiniteTransition(label = "timer_pulse")
                val pulseWidthState: androidx.compose.runtime.State<Float>? = if (reducedMotion) null else {
                    infiniteTransition.animateFloat(
                        initialValue = 7.2f,
                        targetValue = 8.3f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(2800, easing = EaseInOutSine),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulse_width"
                    )
                }

                Canvas(modifier = Modifier.size(240.dp)) {
                    val pulseWidth = pulseWidthState?.value ?: 7.6f
                    drawArc(
                        color = Sage.copy(alpha = 0.1f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val sweep = if (sessionDurationMillis > 0) {
                        (timeLeft.toFloat() / sessionDurationMillis.toFloat()) * 360f
                    } else 0f
                    drawArc(
                        color = Sage,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = pulseWidth.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Glow Trace Head
                    if (sweep > 0) {
                        val angleRad = Math.toRadians((sweep - 90).toDouble())
                        val radius = size.width / 2
                        val x = (center.x + Math.cos(angleRad) * radius).toFloat()
                        val y = (center.y + Math.sin(angleRad) * radius).toFloat()

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Sage, Color.Transparent),
                                center = androidx.compose.ui.geometry.Offset(x, y),
                                radius = 10.dp.toPx()
                            ),
                            radius = 10.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(x, y)
                        )
                    }
                }

                val minutes = (timeLeft / 1000) / 60
                val seconds = (timeLeft / 1000) % 60
                Text(
                    text = "%02d:%02d".format(minutes, seconds),
                    fontFamily = MonoFont,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) InkDark else Ink
                )
            }

            Spacer(modifier = Modifier.height(64.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                when {
                    isRunning -> {
                        Button(onClick = {
                            SanctuaryHaptics.tick(haptic)
                            viewModel.pauseFocusTimer()
                        }) { Text("Pause") }
                        Button(onClick = {
                            SanctuaryHaptics.cost(haptic)
                            viewModel.stopFocusTimer()
                        }) { Text("Stop") }
                    }
                    isPaused -> {
                        Button(onClick = {
                            SanctuaryHaptics.success(haptic)
                            viewModel.resumeFocusTimer()
                        }) { Text("Resume") }
                        OutlinedButton(onClick = {
                            SanctuaryHaptics.cost(haptic)
                            viewModel.stopFocusTimer()
                        }) { Text("Discard") }
                    }
                    else -> {
                        IconButton(
                            onClick = {
                                SanctuaryHaptics.success(haptic)
                                viewModel.startFocusTimer(selectedSubjectId, selectedTaskId, selectedDurationMinutes)
                            },
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Sage)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Start",
                                tint = Oatmeal,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            FocusHistorySection(viewModel = viewModel, focusSessions = focusSessions)
        }
    }
}

@Composable
private fun FocusConfig(
    subjects: List<com.rollcall.app.model.Subject>,
    tasks: List<com.rollcall.app.model.Task>,
    selectedSubjectId: String,
    onSubjectSelect: (String) -> Unit,
    selectedTaskId: String?,
    onTaskSelect: (String?) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val subjectTasks = tasks.filter { it.subjectId == selectedSubjectId && !it.isCompleted }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "I AM WORKING ON",
            fontSize = 10.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Subject Selector (Simple Row for now)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            subjects.forEach { subject ->
                val active = subject.id == selectedSubjectId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) Sage else (if (isDark) CharcoalSoft else Stone))
                        .clickable {
                            SanctuaryHaptics.tick(haptic)
                            onSubjectSelect(subject.id)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = subject.name,
                        fontSize = 12.sp,
                        color = if (active) Oatmeal else (if (isDark) InkDark else Ink)
                    )
                }
            }
        }

        if (subjectTasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "SPECIFIC TASK",
                fontSize = 10.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                subjectTasks.forEach { task ->
                    val active = task.id == selectedTaskId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) Sage.copy(alpha = 0.2f) else Color.Transparent)
                            .border(1.dp, if (active) Sage else (if (isDark) InkFaintDark else InkFaint), RoundedCornerShape(12.dp))
                            .clickable {
                                SanctuaryHaptics.tick(haptic)
                                onTaskSelect(if (active) null else task.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = task.title,
                            fontSize = 12.sp,
                            color = if (active) Sage else (if (isDark) InkDimDark else InkDim)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationPickerRow(
    selectedMinutes: Int,
    customText: String,
    enabled: Boolean,
    onPresetSelect: (Int) -> Unit,
    onCustomTextChange: (String) -> Unit,
    onApplyCustom: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "SESSION LENGTH",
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
            listOf(15, 25, 45, 50).forEach { minutes ->
                FilterChip(
                    selected = selectedMinutes == minutes,
                    onClick = {
                        if (enabled) {
                            SanctuaryHaptics.tick(haptic)
                            onPresetSelect(minutes)
                        }
                    },
                    enabled = enabled,
                    label = { Text("${minutes}m") }
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customText,
                onValueChange = { onCustomTextChange(it.filter(Char::isDigit).take(3)) },
                enabled = enabled,
                modifier = Modifier.width(120.dp),
                singleLine = true,
                label = { Text("Custom") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Button(
                onClick = {
                    SanctuaryHaptics.success(haptic)
                    onApplyCustom()
                },
                enabled = enabled && customText.toIntOrNull() != null
            ) {
                Text("Apply")
            }
        }
        Text(
            text = if (isDark) "Local only" else "Local only",
            fontSize = 10.sp,
            color = if (isDark) InkFaintDark else InkFaint,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun FocusPresetStrip(
    presets: List<com.rollcall.app.model.FocusPreset>,
    onPresetClick: (com.rollcall.app.model.FocusPreset) -> Unit,
    onPresetDelete: (String) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    if (presets.isEmpty()) return

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "PRESETS",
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
            presets.forEach { preset ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isDark) CharcoalSoft else Stone,
                    border = BorderStroke(1.dp, Sage.copy(alpha = 0.18f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        TextButton(onClick = {
                            SanctuaryHaptics.tick(haptic)
                            onPresetClick(preset)
                        }) {
                            Text(
                                text = "${preset.name} · ${preset.durationMinutes}m",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Sage
                            )
                        }
                        IconButton(onClick = {
                            SanctuaryHaptics.cost(haptic)
                            onPresetDelete(preset.name)
                        }, modifier = Modifier.size(28.dp)) {
                            Text("×", color = if (isDark) InkDark else Ink, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusHistorySection(
    viewModel: AttendanceViewModel,
    focusSessions: List<com.rollcall.app.model.FocusSession>
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()
    if (focusSessions.isEmpty()) {
        BentoCard {
            Text(
                text = "No focus sessions yet. Start one to build your rhythm.",
                fontSize = 14.sp,
                color = if (isDark) InkFaintDark else InkFaint,
                fontFamily = BodyFont
            )
        }
        return
    }

    val today = com.rollcall.app.data.todayKey()
    val weekStart = com.rollcall.app.data.addDays(today, -6)
    val todayMillis = focusSessions.filter { sessionDate(it.timestamp) == today }.sumOf { it.durationMillis }
    val weekMillis = focusSessions.filter { sessionDate(it.timestamp) >= weekStart }.sumOf { it.durationMillis }
    val recent = focusSessions.take(5)

    BentoCard {
        Text(
            text = "SESSION HISTORY",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        Text(
            text = "Today: ${formatDuration(todayMillis)}  ·  7 days: ${formatDuration(weekMillis)}",
            fontSize = 12.sp,
            color = if (isDark) InkDimDark else InkDim,
            fontFamily = MonoFont
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(recent, key = { it.id }) { session ->
                val subject = state.subjectName(session.subjectId)
                val task = session.taskId?.let { taskId -> tasks.find { it.id == taskId }?.title }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) CharcoalSoft else Stone
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subject,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) InkDark else Ink
                            )
                            Text(
                                text = listOfNotNull(task, sessionDate(session.timestamp)).joinToString(" · "),
                                fontSize = 10.sp,
                                color = if (isDark) InkFaintDark else InkFaint,
                                fontFamily = MonoFont
                            )
                        }
                        Text(
                            text = formatDuration(session.durationMillis),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Sage,
                            fontFamily = MonoFont
                        )
                    }
                }
            }
        }
    }
}

private fun sessionDate(timestamp: Long): String {
    return Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toString()
}

private fun formatDuration(durationMillis: Long): String {
    val minutes = (durationMillis / 60000).toInt()
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    return when {
        hours > 0 && remainingMinutes > 0 -> "${hours}h ${remainingMinutes}m"
        hours > 0 -> "${hours}h"
        else -> "${remainingMinutes}m"
    }
}

@Composable
private fun AssetItem(
    asset: com.rollcall.app.model.SanctuaryAsset,
    maxWidth: androidx.compose.ui.unit.Dp,
    maxHeight: androidx.compose.ui.unit.Dp
) {
    val emoji = when (asset.type) {
        "stone" -> "\ud83e\udea8"
        "lantern" -> "\ud83c\udfee"
        "bonsai" -> "\ud83e\udeb4"
        "torii" -> "\u26e9\ufe0f"
        else -> "\ud83e\udea8"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "asset_breathing")
    val reducedMotion = LocalReducedMotion.current
    val breathingState: androidx.compose.runtime.State<Float>? = if (reducedMotion) null else infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_alpha"
    )
    val driftState: androidx.compose.runtime.State<Float>? = if (reducedMotion) null else infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(8200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift_y"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = maxWidth * asset.positionX,
                top = maxHeight * asset.positionY
            )
            .graphicsLayer { translationY = (driftState?.value ?: 0f).dp.toPx() }
    ) {
        Text(
            text = emoji,
            fontSize = 24.sp,
            modifier = Modifier.graphicsLayer { alpha = breathingState?.value ?: 0.16f }
        )
    }
}

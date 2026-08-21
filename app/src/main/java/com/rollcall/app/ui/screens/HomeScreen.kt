package com.rollcall.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.*
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.PanControl
import com.rollcall.app.ui.components.SanctuaryHeader
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.theme.LocalReducedMotion
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import com.rollcall.app.viewmodel.NextClassStatus

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    viewModel: AttendanceViewModel,
    onNavigateToFocus: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenRituals: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sanctuaryName by viewModel.sanctuaryName.collectAsStateWithLifecycle()
    val rituals by viewModel.rituals.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val homeCompactMode by viewModel.homeCompactMode.collectAsStateWithLifecycle()
    val homeSummaryOrder by viewModel.homeSummaryOrder.collectAsStateWithLifecycle()

    val harmonyScore by viewModel.harmonyScore.collectAsStateWithLifecycle()
    val overallPct by viewModel.overallPct.collectAsStateWithLifecycle()
    val currentStatus by viewModel.currentStatus.collectAsStateWithLifecycle()

    val timeLeft by viewModel.focusTimeLeft.collectAsStateWithLifecycle()
    val isRunning by viewModel.isFocusRunning.collectAsStateWithLifecycle()

    val isDark = isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val today = todayKey()
    val marksToday = attendance[today] ?: emptyMap()
    val topTask = tasks.find { !it.isCompleted }

    val focusSessions by viewModel.focusSessions.collectAsStateWithLifecycle()
    val todayFocusHours by remember(focusSessions, today) {
        derivedStateOf {
            val totalMillis = focusSessions.filter {
                val sessionDate = java.time.Instant.ofEpochMilli(it.timestamp)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate()
                    .toString()
                sessionDate == today
            }.sumOf { it.durationMillis }
            "%.1fh".format(totalMillis.toFloat() / 3600000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        SanctuaryHeader(
            title = "The Unity Hub",
            subtitle = if (sanctuaryName.isBlank()) "Your Sanctuary at a Glance" else "${sanctuaryName}'s Sanctuary at a Glance",
            onSettingsClick = onOpenSettings,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope
        )

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            HarmonyPulse(score = harmonyScore)

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "TODAY AT A GLANCE",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp),
            )

            val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedElement(
                        rememberSharedContentState(key = "main-session-hero"),
                        animatedVisibilityScope = animatedVisibilityScope
                    ).sessionHeroParallax()
                }
            } else Modifier
            BentoCard(
                modifier = Modifier.fillMaxWidth().then(heroModifier)
            ) {
                val order = homeSummarySections(homeSummaryOrder)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    order.forEachIndexed { index, section ->
                        when (section) {
                            "Routine" -> SummaryRow(
                                title = "Routine",
                                subtitle = when (currentStatus) {
                                    is NextClassStatus.Active -> (currentStatus as NextClassStatus.Active).subjectName
                                    NextClassStatus.SanctuaryRest -> "No active class right now"
                                },
                                action = {
                                    if (currentStatus is NextClassStatus.Active) {
                                        val nextClass = (currentStatus as NextClassStatus.Active).period
                                        val status = marksToday[nextClass.id]?.status
                                        PanControl(status = status) { target ->
                                            SanctuaryHaptics.tick(haptic)
                                            viewModel.setMark(today, nextClass.id, nextClass.subjectId, target)
                                        }
                                    } else {
                                        Text(
                                            text = "REST",
                                            fontSize = 11.sp,
                                            fontFamily = MonoFont,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.inkFaint
                                        )
                                    }
                                }
                            )
                            "Habits" -> SummaryRow(
                                title = "Habits",
                                subtitle = if (rituals.isEmpty()) "No habits set" else "${rituals.count { it.isDone }}/${rituals.size} done",
                                action = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rituals.take(3).forEach { ritual ->
                                            AssistChip(
                                                onClick = {
                                                    SanctuaryHaptics.tick(haptic)
                                                    viewModel.markRitualDone(ritual.id, today)
                                                },
                                                label = { Text(ritual.icon, fontSize = 12.sp) },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = if (ritual.isDone) Sage.copy(alpha = 0.18f) else colors.surfaceMuted,
                                                    labelColor = if (ritual.isDone) Sage else colors.ink
                                                )
                                            )
                                        }
                                        if (rituals.size > 3) {
                                            AssistChip(
                                                onClick = onOpenRituals,
                                                label = { Text("+${rituals.size - 3}", fontSize = 11.sp) },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = colors.surfaceMuted,
                                                    labelColor = Sage
                                                )
                                            )
                                        }
                                    }
                                }
                            )
                            "Tasks" -> SummaryRow(
                                title = "Tasks",
                                subtitle = topTask?.title ?: "No active tasks",
                                action = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (topTask != null) {
                                            Checkbox(
                                                checked = topTask.isCompleted,
                                                onCheckedChange = {
                                                    SanctuaryHaptics.success(haptic)
                                                    viewModel.toggleTaskCompletion(topTask.id, it)
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = Sage),
                                            )
                                        }
                                        TextButton(onClick = onOpenTasks) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Add")
                                        }
                                    }
                                }
                            )
                            "Focus" -> SummaryRow(
                                title = "Focus",
                                subtitle = if (isRunning) {
                                    val minutes = (timeLeft / 1000) / 60
                                    val seconds = (timeLeft / 1000) % 60
                                    "%02d:%02d left".format(minutes, seconds)
                                } else {
                                    "Start a focus timer"
                                },
                                action = {
                                    if (isRunning) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clickable {
                                                    SanctuaryHaptics.tick(haptic)
                                                    onNavigateToFocus()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                progress = { (timeLeft.toFloat() / (25 * 60 * 1000L)) },
                                                modifier = Modifier.fillMaxSize(),
                                                color = Sage,
                                                strokeWidth = 3.dp,
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                SanctuaryHaptics.success(haptic)
                                                val sid = (currentStatus as? NextClassStatus.Active)?.period?.subjectId ?: state.subjects.firstOrNull()?.id ?: ""
                                                viewModel.requestFocus(sid, topTask?.id)
                                                onNavigateToFocus()
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Sage),
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Start")
                                        }
                                    }
                                }
                            )
                        }
                        if (index != order.lastIndex) {
                            HorizontalDivider(color = if (isDark) InkFaintDark.copy(alpha = 0.2f) else InkFaint.copy(alpha = 0.15f))
                        }
                    }
                }
            }

            if (!homeCompactMode) {
                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "ECOSYSTEM STATUS",
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    color = Sage,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatusCard(
                        title = "Attendance",
                        // Avoid a misleading "100%" before any subject/class exists.
                        value = if (state.subjects.isEmpty()) "-" else "$overallPct%",
                        color = Sage,
                        modifier = Modifier.weight(1f),
                    )
                    StatusCard(
                        title = "Tasks",
                        value = "${tasks.count { !it.isCompleted }} Left",
                        color = Terracotta,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatusCard(
                        title = "Rituals",
                        value = "${rituals.count { it.isDone }}/${rituals.size}",
                        color = Sand,
                        modifier = Modifier.weight(1f),
                    )
                    StatusCard(
                        title = "Focus",
                        value = todayFocusHours,
                        color = Slate,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Compact home mode",
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        color = Sage,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your dashboard is trimmed down to the essentials for a quieter landing.",
                        fontSize = 13.sp,
                        color = colors.inkDim,
                        fontFamily = BodyFont,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(140.dp))
        }
    }
}

@Composable
private fun HarmonyPulse(score: Int) {
    val reducedMotion = LocalReducedMotion.current
    val pulseAlphaState: androidx.compose.runtime.State<Float>? = if (reducedMotion) null else {
        val infiniteTransition = rememberInfiniteTransition(label = "harmony_pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3000, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse_alpha",
        )
    }

    BentoCard {
        Column {
            Text(
                text = "SANCTUARY HARMONY",
                fontSize = 10.sp,
                letterSpacing = 2.sp,
                color = Sage,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSystemInDarkTheme()) CharcoalSoft else Stone),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = (score / 100f).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .drawBehind { drawRect(Sage.copy(alpha = pulseAlphaState?.value ?: 0.9f)) },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    score >= 90 -> "Your sanctuary is in perfect balance."
                    score >= 70 -> "You are maintaining steady growth."
                    else -> "Focus on your rituals to restore harmony."
                },
                fontSize = 14.sp,
                color = if (isSystemInDarkTheme()) InkDimDark else InkDim,
                fontFamily = BodyFont,
            )
        }
    }
}

@Composable
private fun SummaryRow(
    title: String,
    subtitle: String,
    action: @Composable RowScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                fontSize = 9.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                fontFamily = BodyFont
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = action
        )
    }
}

@Composable
private fun StatusCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    BentoCard(modifier = modifier) {
        Column {
            Text(
                text = title.uppercase(),
                fontSize = 9.sp,
                letterSpacing = 1.5.sp,
                color = colors.inkFaint,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                color = color,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun homeSummarySections(order: String): List<String> = when (order) {
    "Tasks first" -> listOf("Tasks", "Focus", "Routine", "Habits")
    "Focus first" -> listOf("Focus", "Routine", "Tasks", "Habits")
    "Rituals first" -> listOf("Habits", "Routine", "Tasks", "Focus")
    else -> listOf("Routine", "Habits", "Tasks", "Focus")
}

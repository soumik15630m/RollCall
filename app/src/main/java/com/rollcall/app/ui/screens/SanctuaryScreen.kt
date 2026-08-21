package com.rollcall.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.data.dayKeyFromDateKey
import com.rollcall.app.data.todayKey
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.SanctuaryHeader
import com.rollcall.app.ui.components.rememberCountUp
import com.rollcall.app.ui.theme.*
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun SanctuaryScreen(
    viewModel: AttendanceViewModel,
    onOpenRoutine: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val isDark = isSystemInDarkTheme()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val compactLogs by viewModel.sanctuaryCompactLogs.collectAsStateWithLifecycle()
    val sectionOrder by viewModel.sanctuarySectionOrder.collectAsStateWithLifecycle()
    val ecosystemEvents by viewModel.ecosystemEvents.collectAsStateWithLifecycle()
    val ecosystemHealth by viewModel.ecosystemHealth.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessions.collectAsStateWithLifecycle()
    val focusWeek = remember(focusSessions) {
        val today = LocalDate.now()
        (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            (focusSessions.filter {
                Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() == day
            }.sumOf { it.durationMillis } / 60000L).toInt()
        }
    }
    var openSubjectId by remember { mutableStateOf<String?>(null) }
    val heroModifier = with(sharedTransitionScope) {
        Modifier.sharedElement(
            rememberSharedContentState(key = "main-session-hero"),
            animatedVisibilityScope = animatedVisibilityScope
        ).sessionHeroParallax()
    }

    AnimatedContent(
        targetState = openSubjectId,
        transitionSpec = {
            (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
             scaleIn(initialScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioMediumBouncy)))
                .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)))
        },
        label = "sanctuary_transition"
    ) { targetId ->
            if (targetId == null) {
                Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                SanctuaryHeader(
                    title = "The Sanctuary",
                    subtitle = "Growth & Resilience",
                    onSettingsClick = onOpenSettings,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope
                )

                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    BentoCard(modifier = heroModifier) {
                        Text(
                            text = "ECOSYSTEM STATUS",
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            color = Sage,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                compactLogs -> "Logs are tucked away for a calmer ecosystem."
                                sectionOrder == "Logs first" -> "Logs lead the sanctuary today."
                                sectionOrder == "Settings first" -> "Settings come forward for quick tuning."
                                else -> "Subjects lead with the rest of the ecosystem behind them."
                            },
                            fontSize = 14.sp,
                            color = colors.ink,
                            fontFamily = BodyFont,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Subjects", "Logs", "Settings").forEach { label ->
                                AssistChip(
                                    onClick = {},
                                    enabled = false,
                                    label = { Text(label, fontSize = 11.sp) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        disabledContainerColor = colors.surfaceMuted,
                                        disabledLabelColor = colors.ink
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    BentoCard {
                        Text("ECOSYSTEM HEALTH", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "${rememberCountUp(ecosystemHealth.overall)}",
                                fontFamily = DisplayFont, fontSize = 44.sp, fontWeight = FontWeight.Bold,
                                color = colors.ink
                            )
                            Text("/100", fontSize = 14.sp, color = colors.inkFaint, modifier = Modifier.padding(bottom = 8.dp, start = 2.dp))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        HealthPillar("Attendance", ecosystemHealth.attendance, Sage)
                        HealthPillar("Rituals", ecosystemHealth.rituals, Terracotta)
                        HealthPillar("Tasks", ecosystemHealth.tasks, Slate)
                        HealthPillar("Focus today", ecosystemHealth.focus, Sand)
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    BentoCard {
                        Text("FOCUS THIS WEEK", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${focusWeek.sum()} min over 7 days", fontSize = 12.sp, color = colors.inkFaint)
                        Spacer(modifier = Modifier.height(12.dp))
                        WeeklyBars(focusWeek)
                    }

                    if (insights.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        BentoCard {
                            Text("INSIGHTS", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(10.dp))
                            insights.forEachIndexed { i, line ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("•", fontSize = 14.sp, color = Sage, modifier = Modifier.padding(end = 8.dp))
                                    Text(line, fontSize = 13.sp, color = colors.ink, fontFamily = BodyFont, lineHeight = 19.sp)
                                }
                                if (i < insights.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }

                    val today = todayKey()
                    val dayKey = dayKeyFromDateKey(today)
                    val scheduledToday = state.routine[dayKey]?.count { it.subjectId.isNotBlank() } ?: 0
                    val markedToday = state.attendance[today]?.size ?: 0
                    val openTasks = state.tasks.count { !it.isCompleted && !it.isArchived }
                    val completedRituals = state.rituals.count { it.isDone }
                    val focusSessionsToday = state.focusSessions.count {
                        Instant.ofEpochMilli(it.timestamp)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate() == LocalDate.now()
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    BentoCard {
                        Text(
                            text = "ECOSYSTEM SNAPSHOT",
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            color = Sage,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "Routine $scheduledToday",
                                "Marked $markedToday",
                                "Tasks $openTasks",
                                "Habits $completedRituals",
                                "Focus $focusSessionsToday"
                            ).forEach { chip ->
                                AssistChip(
                                    onClick = {},
                                    enabled = false,
                                    label = { Text(chip, fontSize = 11.sp) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        disabledContainerColor = colors.surfaceMuted,
                                        disabledLabelColor = colors.ink
                                    )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when {
                                openTasks == 0 && completedRituals > 0 -> "The ecosystem is unusually quiet and cohesive."
                                markedToday >= scheduledToday && scheduledToday > 0 -> "Attendance is keeping pace with today’s routine."
                                focusSessionsToday > 0 -> "Focus work has already left a calm footprint today."
                                else -> "The ecosystem is still gathering momentum."
                            },
                            fontSize = 13.sp,
                            color = colors.inkDim,
                            fontFamily = BodyFont,
                            lineHeight = 18.sp
                        )
                    }

                    if (ecosystemEvents.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        BentoCard {
                            Text(
                                text = "RECENT ECOLOGICAL SHIFTS",
                                fontSize = 11.sp,
                                letterSpacing = 1.5.sp,
                                color = Sage,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ecosystemEvents.take(4).forEach { event ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = event.title,
                                                fontSize = 14.sp,
                                                color = colors.ink,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (event.detail.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = event.detail,
                                                    fontSize = 12.sp,
                                                    color = colors.inkFaint
                                                )
                                            }
                                        }
                                        Text(
                                            text = event.category.uppercase(),
                                            fontSize = 10.sp,
                                            letterSpacing = 1.sp,
                                            color = Sage,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    val sections = when (sectionOrder) {
                        "Logs first" -> listOf("logs", "subjects", "settings")
                        "Settings first" -> listOf("settings", "subjects", "logs")
                        else -> listOf("subjects", "logs", "settings")
                    }

                    sections.forEachIndexed { index, section ->
                        when (section) {
                            "subjects" -> SubjectsScreen(
                                viewModel = viewModel,
                                onOpenSubject = { openSubjectId = it },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                embedded = true
                            )
                            "logs" -> if (!compactLogs) LogsScreen(viewModel = viewModel, embedded = true)
                            "settings" -> SettingsSheetContent(
                                viewModel = viewModel,
                                onOpenRoutine = onOpenRoutine,
                                currentRoute = "sanctuary",
                                embedded = true
                            )
                        }

                        if (index != sections.lastIndex) {
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(140.dp))
                }
            }
        } else {
            SubjectDetailScreen(
                viewModel = viewModel,
                subjectId = targetId,
                onBack = { openSubjectId = null },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }
}

@Composable
private fun HealthPillar(label: String, value: Int, color: Color) {
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = colors.inkDim)
            Text("$value%", fontSize = 12.sp, fontFamily = MonoFont, color = color, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(colors.surfaceMuted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((value.coerceIn(0, 100)) / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun WeeklyBars(minutes: List<Int>) {
    val max = (minutes.maxOrNull() ?: 0).coerceAtLeast(1)
    val today = LocalDate.now()
    val labels = (6 downTo 0).map {
        today.minusDays(it.toLong()).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).take(1)
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(92.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        minutes.forEachIndexed { i, m ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((6f + (m.toFloat() / max) * 58f).dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (m > 0) Sage else colors.surfaceMuted)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(labels[i], fontSize = 9.sp, color = colors.inkFaint)
            }
        }
    }
}

package com.rollcall.app.ui.screens

import com.rollcall.app.model.AttendanceStatus

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.R
import com.rollcall.app.data.*
import com.rollcall.app.model.FULL_DAY
import com.rollcall.app.model.generateSlots
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.EmptyState
import com.rollcall.app.ui.components.GhostButton
import com.rollcall.app.ui.components.PanControl
import com.rollcall.app.ui.components.SanctuaryHeader
import com.rollcall.app.ui.sessionHeroParallax
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import com.rollcall.app.viewmodel.NextClassStatus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun TodayScreen(
    viewModel: AttendanceViewModel,
    onOpenCalendar: () -> Unit,
    onOpenTasks: (String) -> Unit,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val routine by viewModel.routine.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()

    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val currentStatus by viewModel.currentStatus.collectAsStateWithLifecycle()
    val autoMarkEnabled by viewModel.autoMarkEnabled.collectAsStateWithLifecycle()

    var currentDateKey by remember { mutableStateOf(todayKey()) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current

    // Re-evaluate the "class now" check-in prompt about once a minute — but only while the feature
    // is on, so devices that don't use it never pay for the periodic wake-up.
    var minuteTick by remember { mutableStateOf(0) }
    LaunchedEffect(autoMarkEnabled) {
        if (!autoMarkEnabled) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(60_000)
            minuteTick++
        }
    }
    var checkingIn by remember { mutableStateOf(false) }

    val dayKey = remember(currentDateKey) { dayKeyFromDateKey(currentDateKey) }
    val allSlotsToday = routine[dayKey] ?: emptyList()
    val slots = remember(settings) { generateSlots(settings) }
    val scheduled = remember(allSlotsToday) { allSlotsToday.filter { it.subjectId.isNotEmpty() } }

    val holiday = remember(holidays, currentDateKey) { holidays.contains(currentDateKey) }
    val marks = attendance[currentDateKey] ?: emptyMap()
    val isToday = currentDateKey == todayKey()
    val checkInCandidate = if (autoMarkEnabled && isToday) {
        remember(attendance, minuteTick) { viewModel.currentUnmarkedClass() }
    } else null
    val isDark = isSystemInDarkTheme()
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "main-session-hero"),
                animatedVisibilityScope = animatedVisibilityScope
            ).sessionHeroParallax()
        }
    } else Modifier

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        SanctuaryHeader(
            title = stringResource(R.string.app_name),
            subtitle = "Routine",
            onActionClick = onOpenCalendar,
            onSettingsClick = onOpenSettings,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope
        )

        BentoCard(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .then(heroModifier)
        ) {
            DateNavigation(
                currentDateKey = currentDateKey,
                isToday = isToday,
                onDateChange = remember { { currentDateKey = it } }
            )
        }

        if (holiday) {
            EmptyState(text = "Routine paused for today.")
        } else if (scheduled.isEmpty()) {
            EmptyState(text = "No routine scheduled today.")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (checkInCandidate != null) {
                    item {
                        BentoCard {
                            Text("CLASS NOW", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${subjects.find { it.id == checkInCandidate.subjectId }?.name ?: "Class"} - ${checkInCandidate.slotLabel}",
                                fontSize = 15.sp,
                                color = colors.ink,
                                fontFamily = BodyFont
                            )
                            Text(
                                text = "Check in and RollCall will confirm you're at a saved place, then mark you present.",
                                fontSize = 12.sp,
                                color = colors.inkFaint,
                                fontFamily = BodyFont,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                            )
                            Button(
                                onClick = {
                                    if (checkingIn) return@Button
                                    checkingIn = true
                                    SanctuaryHaptics.tick(haptic)
                                    viewModel.checkInWithLocation(checkInCandidate.periodId, checkInCandidate.subjectId) { ok ->
                                        checkingIn = false
                                        if (ok) SanctuaryHaptics.success(haptic)
                                        android.widget.Toast.makeText(
                                            context,
                                            if (ok) "Marked present." else "You don't seem to be at a saved place.",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                enabled = !checkingIn,
                                colors = ButtonDefaults.buttonColors(containerColor = Sage, contentColor = Oatmeal)
                            ) { Text(if (checkingIn) "Checking…" else "Check in with location") }
                        }
                    }
                }

                item {
                    Text(
                        text = "ROUTINE",
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        color = Sage,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                itemsIndexed(allSlotsToday, key = { _, p -> p.id }) { idx, p ->
                    if (p.subjectId.isEmpty()) return@itemsIndexed
                    val status = marks[p.id]?.status
                    val timeLabel = slots.getOrNull(idx)?.label ?: ""

                    val subjectName = remember(subjects, p.subjectId) {
                        subjects.find { it.id == p.subjectId }?.name ?: ""
                    }
                    BentoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = timeLabel.uppercase(),
                                    fontFamily = MonoFont,
                                    fontSize = 10.sp,
                                    color = colors.inkFaint,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = subjectName,
                                    fontSize = 17.sp,
                                    color = colors.ink,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = BodyFont,
                                    modifier = Modifier.clickable { onOpenTasks(p.subjectId) }
                                )
                            }
                            PanControl(status = status) { target ->
                                SanctuaryHaptics.tick(haptic)
                                viewModel.setMark(currentDateKey, p.id, p.subjectId, target)
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(120.dp))
                }
            }
        }
    }
}

@Composable
private fun DateNavigation(currentDateKey: String, isToday: Boolean, onDateChange: (String) -> Unit) {
    val isDark = isSystemInDarkTheme()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = { onDateChange(addDays(currentDateKey, -1)) }) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Previous Day",
                tint = colors.inkFaint
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val dayKey = dayKeyFromDateKey(currentDateKey)
            Text(
                text = (FULL_DAY[dayKey] ?: dayKey) + if (isToday) " (Today)" else "",
                fontFamily = DisplayFont,
                fontSize = 22.sp,
                color = colors.ink,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = prettyDate(currentDateKey),
                fontSize = 13.sp,
                color = colors.inkDim,
                modifier = Modifier.padding(top = 2.dp),
                fontFamily = BodyFont
            )
        }

        IconButton(onClick = { onDateChange(addDays(currentDateKey, 1)) }) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Next Day",
                tint = colors.inkFaint
            )
        }
    }
}

@Composable
private fun JournalSection(viewModel: AttendanceViewModel, date: String) {
    val entry by viewModel.getJournalEntry(date).collectAsState(initial = null)
    var text by remember(entry) { mutableStateOf(entry?.content ?: "") }
    val isDark = isSystemInDarkTheme()

    BentoCard {
        Text(
            text = "EVENING REFLECTION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Text(
            text = "What was the highlight of your sanctuary today?",
            fontSize = 15.sp,
            color = colors.ink,
            fontFamily = BodyFont,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        TextField(
            value = text,
            onValueChange = {
                text = it
                viewModel.saveJournalEntry(date, it)
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter your reflection...") },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            )
        )
    }
}

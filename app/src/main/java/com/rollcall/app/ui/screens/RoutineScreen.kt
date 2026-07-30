package com.rollcall.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.model.formatHmLabel
import com.rollcall.app.model.generateSlots
import com.rollcall.app.model.stepTime
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.EmptyState
import com.rollcall.app.ui.theme.*
import com.rollcall.app.viewmodel.AttendanceViewModel

private val INTERVAL_OPTIONS = listOf(30, 45, 60, 90)

@Composable
fun RoutineScreen(viewModel: AttendanceViewModel, onBack: () -> Unit, onOpenSubject: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val slots = generateSlots(state.settings)
    var newSubjectName by remember { mutableStateOf("") }
    val isDark = isSystemInDarkTheme()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBack() }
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
                text = "Settings",
                fontSize = 15.sp,
                color = if (isDark) InkDimDark else InkDim,
                fontFamily = BodyFont
            )
        }

        Text(
            text = "Weekly routine",
            fontFamily = DisplayFont,
            fontSize = 28.sp,
            color = if (isDark) InkDark else Ink,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        BentoCard {
            Text(
                text = "TIME GRID",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TimeStepper(
                    label = formatHmLabel(state.settings.dayStart),
                    onMinus = { viewModel.updateTimeGrid(stepTime(state.settings.dayStart, -30), state.settings.dayEnd, state.settings.slotMinutes) },
                    onPlus = { viewModel.updateTimeGrid(stepTime(state.settings.dayStart, 30), state.settings.dayEnd, state.settings.slotMinutes) }
                )
                Text(
                    text = "to",
                    fontSize = 14.sp,
                    color = if (isDark) InkFaintDark else InkFaint,
                    fontFamily = BodyFont
                )
                TimeStepper(
                    label = formatHmLabel(state.settings.dayEnd),
                    onMinus = { viewModel.updateTimeGrid(state.settings.dayStart, stepTime(state.settings.dayEnd, -30), state.settings.slotMinutes) },
                    onPlus = { viewModel.updateTimeGrid(state.settings.dayStart, stepTime(state.settings.dayEnd, 30), state.settings.slotMinutes) }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "CLASS DURATION",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INTERVAL_OPTIONS.forEach { mins ->
                    val active = state.settings.slotMinutes == mins
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) MaterialTheme.colorScheme.primary else (if (isDark) CharcoalSoft else Stone))
                            .clickable { viewModel.updateTimeGrid(state.settings.dayStart, state.settings.dayEnd, mins) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "${mins}m",
                            fontSize = 13.sp,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else (if (isDark) InkDark else Ink),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = MonoFont
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "${slots.size} classes a day \u00b7 changing this resets assignments.",
                fontSize = 12.sp,
                color = if (isDark) InkFaintDark else InkFaint,
                lineHeight = 18.sp,
                fontFamily = BodyFont
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "SUBJECTS",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            modifier = Modifier.padding(bottom = 8.dp),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Add a subject, then tap to assign its timetable.",
            fontSize = 14.sp,
            color = if (isDark) InkDimDark else InkDim,
            modifier = Modifier.padding(bottom = 16.dp),
            fontFamily = BodyFont
        )

        if (state.subjects.isEmpty()) {
            EmptyState(text = "No subjects yet.")
        } else {
            state.subjects.sortedBy { it.name }.forEach { subject ->
                val count = state.routine.values.sumOf { list -> list.count { it.subjectId == subject.id } }
                BentoCard(
                    onClick = { onOpenSubject(subject.id) },
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = subject.name,
                                fontSize = 17.sp,
                                color = if (isDark) InkDark else Ink,
                                fontWeight = FontWeight.Medium,
                                fontFamily = BodyFont
                            )
                            Text(
                                text = if (count == 0) "Not scheduled" else "$count class${if (count == 1) "" else "es"} a week",
                                fontSize = 12.sp,
                                color = if (isDark) InkFaintDark else InkFaint,
                                modifier = Modifier.padding(top = 2.dp),
                                fontFamily = BodyFont
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (isDark) InkFaintDark else InkFaint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            IconButton(
                                onClick = { viewModel.deleteSubject(subject.id) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) CharcoalSoft else Stone)
                            ) {
                                Text(
                                    text = "\u00d7",
                                    fontSize = 18.sp,
                                    color = if (isDark) InkFaintDark else InkFaint
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = newSubjectName,
                    onValueChange = { newSubjectName = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = if (isDark) InkDark else Ink,
                        fontSize = 16.sp,
                        fontFamily = BodyFont
                    ),
                    cursorBrush = SolidColor(Sage),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) CharcoalSoft else Stone)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    decorationBox = { inner ->
                        Box {
                            if (newSubjectName.isEmpty()) Text(
                                text = "New subject name",
                                color = if (isDark) InkFaintDark else InkFaint,
                                fontSize = 16.sp,
                                fontFamily = BodyFont
                            )
                            inner()
                        }
                    }
                )
            }
            Button(
                onClick = {
                    val id = viewModel.addSubject(newSubjectName)
                    if (id != null) { newSubjectName = ""; onOpenSubject(id) }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Sage,
                    contentColor = Oatmeal
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(text = "Add", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(140.dp))
    }
}

@Composable
private fun TimeStepper(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StepperButton("\u2212", onMinus)
        Text(
            text = label,
            fontFamily = MonoFont,
            fontSize = 16.sp,
            color = if (isDark) InkDark else Ink,
            fontWeight = FontWeight.Bold
        )
        StepperButton("+", onPlus)
    }
}

@Composable
private fun StepperButton(symbol: String, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (isDark) CharcoalSoft else Stone)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 18.sp,
            color = if (isDark) InkDark else Ink,
            fontWeight = FontWeight.Medium
        )
    }
}

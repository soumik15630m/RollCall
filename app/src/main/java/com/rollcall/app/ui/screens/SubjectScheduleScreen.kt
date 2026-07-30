package com.rollcall.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.model.DISPLAY_ORDER
import com.rollcall.app.model.generateSlots
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.theme.*
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.util.Locale

@Composable
fun SubjectScheduleScreen(viewModel: AttendanceViewModel, subjectId: String, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val slots = generateSlots(state.settings)
    var renaming by remember { mutableStateOf(false) }
    var nameDraft by remember(subjectId) { mutableStateOf(state.subjectName(subjectId)) }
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
                tint = colors.inkDim,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Routine",
                fontSize = 15.sp,
                color = colors.inkDim,
                fontFamily = BodyFont
            )
        }

        if (renaming) {
            BasicTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = colors.ink,
                    fontFamily = DisplayFont,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(Sage),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                    viewModel.renameSubject(subjectId, nameDraft); renaming = false
                })
            )
            Text(
                text = "Tap elsewhere when done",
                fontSize = 12.sp,
                color = colors.inkFaint,
                modifier = Modifier.clickable {
                    viewModel.renameSubject(subjectId, nameDraft); renaming = false
                }.padding(bottom = 16.dp),
                fontFamily = BodyFont
            )
        } else {
            Text(
                text = state.subjectName(subjectId),
                fontFamily = DisplayFont,
                fontSize = 28.sp,
                color = colors.ink,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { renaming = true }.padding(bottom = 4.dp)
            )
            Text(
                text = "Tap name to rename \u00b7 tap cells to assign",
                fontSize = 13.sp,
                color = colors.inkDim,
                modifier = Modifier.padding(bottom = 24.dp),
                fontFamily = BodyFont
            )
        }

        if (slots.isEmpty()) {
            Text(
                text = "Set a valid time range in Routine first.",
                fontSize = 15.sp,
                color = colors.inkDim,
                fontFamily = BodyFont
            )
        } else {
            BentoCard {
                // Day header row
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Box(modifier = Modifier.width(52.dp))
                    DISPLAY_ORDER.forEach { day ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = day.take(2),
                                fontSize = 11.sp,
                                color = colors.inkFaint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                slots.forEach { slot ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(52.dp)) {
                            Text(
                                text = String.format(Locale.US, "%d:%02d", slot.startMinutes / 60, slot.startMinutes % 60),
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = colors.inkFaint
                            )
                        }
                        DISPLAY_ORDER.forEach { day ->
                            val period = state.routine[day]?.getOrNull(slot.index)
                            val occupant = period?.subjectId ?: ""
                            val isThis = occupant == subjectId
                            val isOther = occupant.isNotEmpty() && !isThis

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isThis -> Sage.copy(alpha = 0.2f)
                                                isOther -> colors.surfaceMuted
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (isThis) Sage else (colors.surfaceMuted),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { viewModel.assignSlot(day, slot.index, subjectId) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isThis) {
                                        Text(
                                            text = "\u2713",
                                            fontSize = 14.sp,
                                            color = Sage,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else if (isOther) {
                                        Text(
                                            text = state.subjectName(occupant).take(2).uppercase(),
                                            fontSize = 9.sp,
                                            color = colors.inkFaint,
                                            fontFamily = MonoFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Tapping a cell reassigned it to this subject.",
                fontSize = 12.sp,
                color = colors.inkFaint,
                lineHeight = 18.sp,
                fontFamily = BodyFont
            )
        }
        Spacer(modifier = Modifier.height(140.dp))
    }
}

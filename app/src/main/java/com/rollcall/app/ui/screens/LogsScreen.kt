package com.rollcall.app.ui.screens

import com.rollcall.app.model.AttendanceStatus

import com.rollcall.app.ui.theme.colors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.data.prettyDate
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.EmptyState
import com.rollcall.app.ui.theme.BodyFont
import com.rollcall.app.ui.theme.DisplayFont
import com.rollcall.app.ui.theme.Ink
import com.rollcall.app.ui.theme.InkDark
import com.rollcall.app.ui.theme.InkDim
import com.rollcall.app.ui.theme.InkDimDark
import com.rollcall.app.ui.theme.InkFaint
import com.rollcall.app.ui.theme.InkFaintDark
import com.rollcall.app.ui.theme.MonoFont
import com.rollcall.app.ui.theme.Sage
import com.rollcall.app.ui.theme.Slate
import com.rollcall.app.ui.theme.Terracotta
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel

@Composable
fun LogsScreen(viewModel: AttendanceViewModel, embedded: Boolean = false) {
    val state by viewModel.state.collectAsState()
    val isDark = isSystemInDarkTheme()
    var editingEntry by remember { mutableStateOf<LogEntry?>(null) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val allLogs = state.attendance.flatMap { (date, marks) ->
        marks.map { (periodId, mark) ->
            LogEntry(date = date, periodId = periodId, subjectId = mark.subjectId, status = mark.status)
        }
    }.sortedByDescending { it.date }

    val onEdit: (LogEntry) -> Unit = { editingEntry = it }
    val onDelete: (LogEntry) -> Unit = { entry ->
        SanctuaryHaptics.neutral(haptic)
        viewModel.deleteMark(entry.date, entry.periodId)
    }

    // fillMaxSize() would become infinite height when embedded in Sanctuary's scroll, which
    // blows up the graphics-layer allocation — so wrap content height when embedded.
    Column(modifier = if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                text = "Attendance Logs",
                fontFamily = DisplayFont,
                fontSize = 28.sp,
                color = colors.ink,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Chronological history of all marked classes",
                fontSize = 14.sp,
                color = colors.inkDim,
                fontFamily = BodyFont
            )
        }

        if (allLogs.isEmpty()) {
            EmptyState(text = "No attendance logs found.")
        } else if (embedded) {
            // Hosted inside Sanctuary's own scroll — render as a plain column so we don't
            // nest two vertical scroll containers (which crashes at measure time).
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                allLogs.forEach { entry ->
                    LogRow(entry, state.subjectName(entry.subjectId), isDark, { onEdit(entry) }, { onDelete(entry) })
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(allLogs, key = { "${it.date}-${it.periodId}" }) { entry ->
                    LogRow(entry, state.subjectName(entry.subjectId), isDark, { onEdit(entry) }, { onDelete(entry) })
                }
                item { Spacer(modifier = Modifier.height(120.dp)) }
            }
        }
    }

    editingEntry?.let { entry ->
        MarkEditDialog(
            entry = entry,
            subjectName = state.subjectName(entry.subjectId),
            onDismiss = { editingEntry = null },
            onDelete = {
                viewModel.deleteMark(entry.date, entry.periodId)
                editingEntry = null
            },
            onSave = { newStatus ->
                viewModel.updateMark(entry.date, entry.periodId, entry.subjectId, newStatus)
                editingEntry = null
            }
        )
    }
}

@Composable
private fun LogRow(
    entry: LogEntry,
    subjectName: String,
    isDark: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prettyDate(entry.date),
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = colors.inkFaint,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subjectName,
                    fontSize = 16.sp,
                    color = colors.ink,
                    fontWeight = FontWeight.Medium,
                    fontFamily = BodyFont
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusColor = when (entry.status) {
                    AttendanceStatus.PRESENT -> colors.present
                    AttendanceStatus.ABSENT -> colors.absent
                    AttendanceStatus.NOCLASS -> colors.void
                }
                Text(
                    text = entry.status.key.uppercase(),
                    fontFamily = MonoFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )

                Spacer(modifier = Modifier.width(12.dp))

                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit mark",
                        tint = colors.inkFaint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete mark",
                        tint = colors.inkFaint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

data class LogEntry(
    val date: String,
    val periodId: String,
    val subjectId: String,
    val status: AttendanceStatus
)

@Composable
private fun MarkEditDialog(
    entry: LogEntry,
    subjectName: String,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (AttendanceStatus) -> Unit
) {
    var selectedStatus by remember(entry) { mutableStateOf(entry.status) }
    val isDark = isSystemInDarkTheme()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Attendance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(subjectName, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    prettyDate(entry.date),
                    fontSize = 12.sp,
                    color = colors.inkDim
                )
                AttendanceStatus.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedStatus = option }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedStatus == option,
                            onClick = { selectedStatus = option }
                        )
                        Text(
                            text = option.key.replaceFirstChar { it.uppercase() },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selectedStatus) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

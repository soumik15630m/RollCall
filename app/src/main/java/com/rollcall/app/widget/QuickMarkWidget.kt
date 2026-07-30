package com.rollcall.app.widget

import com.rollcall.app.model.AttendanceStatus

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rollcall.app.data.dayKeyFromDateKey
import com.rollcall.app.data.isHoliday
import com.rollcall.app.data.todayKey
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.local.SettingsEntity
import com.rollcall.app.model.AppState
import com.rollcall.app.model.Period
import com.rollcall.app.model.Settings
import com.rollcall.app.model.Subject
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.theme.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class QuickMarkWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: android.content.Context, id: androidx.glance.GlanceId) {
        val db = RollCallDatabase.getDatabase(context)
        val dao = db.attendanceDao()

        // Load state from Room
        val subjects = dao.getAllSubjects().first().map { Subject(it.id, it.name) }
        val routine = dao.getAllPeriods().first().groupBy { it.day }.mapValues { e -> e.value.map { Period(it.id, it.subjectId) } }
        val settingsEntity = dao.getSettings().first() ?: SettingsEntity()
        val settings = Settings(
            target = settingsEntity.target,
            weeklyOff = try { Json.decodeFromString(settingsEntity.weeklyOffJson) } catch(e: Exception) { setOf("Sat", "Sun") }
        )
        val marks = dao.getAllMarks().first().groupBy { it.date }.mapValues { e -> e.value.mapNotNull { m -> com.rollcall.app.model.AttendanceStatus.fromKey(m.status)?.let { s -> m.periodId to com.rollcall.app.model.Mark(s, m.subjectId) } }.toMap() }
        val holidays = dao.getAllHolidays().first().map { it.date }

        val state = AppState(subjects, routine, settings, holidays, marks)

        provideContent {
            QuickMarkContent(state)
        }
    }
}

class QuickMarkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickMarkWidget()
}

@Composable
private fun QuickMarkContent(state: AppState) {
    val dk = todayKey()
    val dayKey = dayKeyFromDateKey(dk)
    val periods = (state.routine[dayKey] ?: emptyList()).filter { it.subjectId.isNotEmpty() }.take(4)
    val holiday = isHoliday(state, dk)
    val marks = state.attendance[dk] ?: emptyMap()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Charcoal))
            .cornerRadius(16.dp)
            .padding(12.dp)
    ) {
        Text("TODAY \u00b7 QUICK MARK", style = TextStyle(color = ColorProvider(Sand), fontSize = 10.sp, fontWeight = FontWeight.Bold))
        Spacer(modifier = GlanceModifier.height(8.dp))

        if (holiday) {
            Text("Day off", style = TextStyle(color = ColorProvider(InkFaintDark), fontSize = 12.sp))
        } else if (periods.isEmpty()) {
            Text("No classes today", style = TextStyle(color = ColorProvider(InkFaintDark), fontSize = 12.sp))
        } else {
            periods.forEach { p ->
                val status = marks[p.id]?.status
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Box(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            state.subjectName(p.subjectId),
                            style = TextStyle(color = ColorProvider(InkDark), fontSize = 12.sp),
                            maxLines = 1
                        )
                    }
                    MiniPan(dateKey = dk, period = p, currentStatus = status)
                }
            }
        }
    }
}

@Composable
private fun MiniPan(dateKey: String, period: Period, currentStatus: AttendanceStatus?) {
    Row {
        MiniSeg("P", "present", currentStatus, dateKey, period, Sage)
        Spacer(modifier = GlanceModifier.width(3.dp))
        MiniSeg("A", "absent", currentStatus, dateKey, period, Terracotta)
        Spacer(modifier = GlanceModifier.width(3.dp))
        MiniSeg("N", "noclass", currentStatus, dateKey, period, Slate)
    }
}

@Composable
private fun MiniSeg(label: String, value: String, current: AttendanceStatus?, dateKey: String, period: Period, activeColor: Color) {
    val active = current?.key == value
    Box(
        modifier = GlanceModifier
            .size(22.dp, 22.dp)
            .background(ColorProvider(if (active) activeColor.copy(alpha = 0.28f) else CharcoalSoft))
            .cornerRadius(6.dp)
            .clickable(
                actionRunCallback<MarkActionCallback>(
                    actionParametersOf(
                        MarkActionCallback.dateKeyParam to dateKey,
                        MarkActionCallback.periodIdParam to period.id,
                        MarkActionCallback.subjectIdParam to period.subjectId,
                        MarkActionCallback.targetParam to value
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = TextStyle(fontSize = 9.sp, color = ColorProvider(if (active) activeColor else InkFaintDark), fontWeight = FontWeight.Bold))
    }
}

package com.rollcall.app.widget

import com.rollcall.app.model.AttendanceStatus

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rollcall.app.data.*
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

class SubjectsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: android.content.Context, id: androidx.glance.GlanceId) {
        val db = RollCallDatabase.getDatabase(context)
        val dao = db.attendanceDao()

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
            SubjectsWidgetContent(state)
        }
    }
}

class SubjectsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SubjectsWidget()
}

@Composable
private fun SubjectsWidgetContent(state: AppState) {
    val conducted = computeConducted(state)
    val remaining = computeRemaining(state)
    val subjectIds = state.subjects.map { it.id }.sortedBy { state.subjectName(it) }.take(6)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Charcoal))
            .cornerRadius(16.dp)
            .padding(12.dp)
    ) {
        Text("SUBJECTS", style = TextStyle(color = ColorProvider(Sand), fontSize = 10.sp, fontWeight = FontWeight.Bold))
        Spacer(modifier = GlanceModifier.height(8.dp))

        if (subjectIds.isEmpty()) {
            Text("No data yet", style = TextStyle(color = ColorProvider(InkFaintDark), fontSize = 12.sp))
        } else {
            subjectIds.forEach { sid ->
                val cd = conducted.bySubjectId[sid] ?: SubjectTotals()
                val rem = remaining.bySubjectId[sid] ?: 0
                val pct = pctOf(cd.attended, cd.conducted)
                val plan = bunkPlan(cd.conducted, cd.attended, rem, state.settings.target)
                val color = toneForPct(cd.conducted, pct, state.settings.target).toColor()
                val tail = when (plan) {
                    is BunkPlan.Safe -> "skip ${plan.canSkip}"
                    is BunkPlan.Attend -> "need ${plan.mustAttend}"
                    is BunkPlan.Impossible -> "capped"
                    else -> "\u2014"
                }
                Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Box(modifier = GlanceModifier.defaultWeight()) {
                        Text(state.subjectName(sid), style = TextStyle(color = ColorProvider(InkDark), fontSize = 12.sp), maxLines = 1)
                    }
                    Text("${pct.toInt()}% \u00b7 $tail", style = TextStyle(color = ColorProvider(color), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

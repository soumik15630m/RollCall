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
import androidx.glance.layout.Alignment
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
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rollcall.app.data.dayAggregateStatus
import com.rollcall.app.data.todayKey
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.local.SettingsEntity
import com.rollcall.app.model.AppState
import com.rollcall.app.model.Period
import com.rollcall.app.model.Settings
import com.rollcall.app.model.Subject
import com.rollcall.app.ui.theme.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.Locale

class CalendarWidget : GlanceAppWidget() {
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
            CalendarWidgetContent(state)
        }
    }
}

class CalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalendarWidget()
}

private val MONTHS = arrayOf("January","February","March","April","May","June","July","August","September","October","November","December")
private val WK_LABELS = listOf("S","M","T","W","T","F","S")
private val ROW_HEIGHT = 26.dp

@Composable
private fun CalendarWidgetContent(state: AppState) {
    val now = LocalDate.now()
    val year = now.year
    val month = now.monthValue
    val today = todayKey()

    val firstOfMonth = LocalDate.of(year, month, 1)
    val startOffset = if (firstOfMonth.dayOfWeek.value == 7) 0 else firstOfMonth.dayOfWeek.value
    val daysInMonth = firstOfMonth.lengthOfMonth()

    val cells = mutableListOf<Int?>()
    repeat(startOffset) { cells.add(null) }
    for (d in 1..daysInMonth) cells.add(d)
    while (cells.size % 7 != 0) cells.add(null)

    val widgetBg = ColorProvider(Charcoal)
    val accent = ColorProvider(Sage)
    val textSecondary = ColorProvider(InkFaintDark)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(widgetBg)
            .cornerRadius(16.dp)
            .padding(10.dp)
    ) {
        Text(
            text = "${MONTHS[month - 1]} $year",
            style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.height(6.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            WK_LABELS.forEach { l ->
                Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Text(l, style = TextStyle(color = textSecondary, fontSize = 8.sp))
                }
            }
        }
        Spacer(modifier = GlanceModifier.height(3.dp))

        val weeks = cells.chunked(7)
        weeks.forEach { week ->
            Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp)) {
                week.forEach { day ->
                    Box(
                        modifier = GlanceModifier.defaultWeight().height(ROW_HEIGHT).padding(1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) {
                            val dk = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
                            val status = dayAggregateStatus(state, dk)
                            val isToday = dk == today

                            val statusColor = ColorProvider(status.fillColor(isDark = true))

                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .fillMaxSize()
                                    .cornerRadius(5.dp)
                                    .background(statusColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$day",
                                    style = TextStyle(
                                        color = if (isToday) accent else ColorProvider(status.textColor()),
                                        fontSize = 8.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

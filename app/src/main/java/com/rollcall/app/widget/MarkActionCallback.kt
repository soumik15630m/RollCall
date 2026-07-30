package com.rollcall.app.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.rollcall.app.data.local.MarkEntity
import com.rollcall.app.data.local.RollCallDatabase

class MarkActionCallback : ActionCallback {

    companion object {
        val dateKeyParam = ActionParameters.Key<String>("dateKey")
        val periodIdParam = ActionParameters.Key<String>("periodId")
        val subjectIdParam = ActionParameters.Key<String>("subjectId")
        val targetParam = ActionParameters.Key<String>("target")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val dateKey = parameters[dateKeyParam] ?: return
        val periodId = parameters[periodIdParam] ?: return
        val subjectId = parameters[subjectIdParam] ?: return
        val target = parameters[targetParam] ?: return

        val db = RollCallDatabase.getDatabase(context)
        val dao = db.attendanceDao()

        val existingMarks = dao.getMarksForDate(dateKey)
        val existing = existingMarks.find { it.periodId == periodId }

        if (existing?.status == target) {
            dao.deleteMark(dateKey, periodId)
        } else {
            dao.insertMark(MarkEntity(date = dateKey, periodId = periodId, subjectId = subjectId, status = target))
        }

        QuickMarkWidget().updateAll(context)
        SubjectsWidget().updateAll(context)
        CalendarWidget().updateAll(context)
    }
}

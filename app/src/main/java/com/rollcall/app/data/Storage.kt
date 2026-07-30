package com.rollcall.app.data

import android.content.Context
import com.rollcall.app.model.AppState
import com.rollcall.app.model.DISPLAY_ORDER
import com.rollcall.app.model.Mark
import com.rollcall.app.model.Period
import com.rollcall.app.model.Settings
import com.rollcall.app.model.Subject
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val FILE_NAME = "rollcall_state.json"

fun loadState(context: Context): AppState {
    return try {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return AppState()
        jsonToState(file.readText()) ?: AppState()
    } catch (e: Exception) {
        AppState()
    }
}

fun saveState(context: Context, state: AppState) {
    try {
        val file = File(context.filesDir, FILE_NAME)
        file.writeText(stateToJson(state))
    } catch (e: Exception) {
        // Best-effort persistence; ignore failures (e.g. low storage).
    }
}

fun stateToJson(state: AppState): String {
    val root = JSONObject()

    val subjectsArr = JSONArray()
    for (s in state.subjects) {
        val so = JSONObject()
        so.put("id", s.id)
        so.put("name", s.name)
        subjectsArr.put(so)
    }
    root.put("subjects", subjectsArr)

    val routineObj = JSONObject()
    for (day in DISPLAY_ORDER) {
        val periods = state.routine[day] ?: emptyList()
        val arr = JSONArray()
        for (p in periods) {
            val po = JSONObject()
            po.put("id", p.id)
            po.put("subjectId", p.subjectId)
            arr.put(po)
        }
        routineObj.put(day, arr)
    }
    root.put("routine", routineObj)

    val settingsObj = JSONObject()
    settingsObj.put("target", state.settings.target)
    settingsObj.put("semStart", state.settings.semStart)
    settingsObj.put("semEnd", state.settings.semEnd)
    settingsObj.put("dayStart", state.settings.dayStart)
    settingsObj.put("dayEnd", state.settings.dayEnd)
    settingsObj.put("slotMinutes", state.settings.slotMinutes)
    val weeklyOffArr = JSONArray()
    state.settings.weeklyOff.forEach { weeklyOffArr.put(it) }
    settingsObj.put("weeklyOff", weeklyOffArr)
    root.put("settings", settingsObj)

    val holidaysArr = JSONArray()
    state.holidays.forEach { holidaysArr.put(it) }
    root.put("holidays", holidaysArr)

    val attendanceObj = JSONObject()
    for ((date, marks) in state.attendance) {
        val marksObj = JSONObject()
        for ((periodId, mark) in marks) {
            val mo = JSONObject()
            mo.put("status", mark.status)
            mo.put("subjectId", mark.subjectId)
            marksObj.put(periodId, mo)
        }
        attendanceObj.put(date, marksObj)
    }
    root.put("attendance", attendanceObj)

    return root.toString()
}

fun jsonToState(text: String): AppState? {
    return try {
        val root = JSONObject(text)

        val subjects = mutableListOf<Subject>()
        val subjectsArr = root.optJSONArray("subjects") ?: JSONArray()
        for (i in 0 until subjectsArr.length()) {
            val so = subjectsArr.getJSONObject(i)
            subjects.add(Subject(so.getString("id"), so.getString("name")))
        }

        val routine = mutableMapOf<String, List<Period>>()
        val routineObj = root.optJSONObject("routine") ?: JSONObject()
        for (day in DISPLAY_ORDER) {
            val arr = routineObj.optJSONArray(day) ?: JSONArray()
            val list = mutableListOf<Period>()
            for (i in 0 until arr.length()) {
                val po = arr.getJSONObject(i)
                list.add(Period(po.getString("id"), po.optString("subjectId", "")))
            }
            routine[day] = list
        }

        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val weeklyOffArr = settingsObj.optJSONArray("weeklyOff")
        val weeklyOff: Set<String> = if (weeklyOffArr != null) {
            (0 until weeklyOffArr.length()).map { weeklyOffArr.getString(it) }.toSet()
        } else {
            setOf("Sat", "Sun")
        }
        val settings = Settings(
            target = settingsObj.optInt("target", 75),
            semStart = settingsObj.optString("semStart", ""),
            semEnd = settingsObj.optString("semEnd", ""),
            weeklyOff = weeklyOff,
            dayStart = settingsObj.optString("dayStart", "09:30"),
            dayEnd = settingsObj.optString("dayEnd", "17:30"),
            slotMinutes = settingsObj.optInt("slotMinutes", 60)
        )

        val holidaysArr = root.optJSONArray("holidays") ?: JSONArray()
        val holidays = mutableListOf<String>()
        for (i in 0 until holidaysArr.length()) holidays.add(holidaysArr.getString(i))

        val attendanceObj = root.optJSONObject("attendance") ?: JSONObject()
        val attendance = mutableMapOf<String, Map<String, Mark>>()
        val dateKeys = attendanceObj.keys()
        for (dateKey in dateKeys) {
            val marksObj = attendanceObj.getJSONObject(dateKey)
            val marks = mutableMapOf<String, Mark>()
            val periodIds = marksObj.keys()
            for (pid in periodIds) {
                val mo = marksObj.getJSONObject(pid)
                val subjectId = if (mo.has("subjectId")) mo.getString("subjectId") else mo.optString("subject", "")
                marks[pid] = Mark(mo.getString("status"), subjectId)
            }
            attendance[dateKey] = marks
        }

        AppState(subjects = subjects, routine = routine, settings = settings, holidays = holidays, attendance = attendance)
    } catch (e: Exception) {
        null
    }
}

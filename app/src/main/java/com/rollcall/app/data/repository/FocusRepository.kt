package com.rollcall.app.data.repository

import com.rollcall.app.data.local.AttendanceDao
import com.rollcall.app.data.local.FocusSessionEntity
import com.rollcall.app.model.FocusSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FocusRepository(private val dao: AttendanceDao) {

    val allSessions: Flow<List<FocusSession>> = dao.getAllFocusSessions().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun saveSession(subjectId: String, taskId: String? = null, durationMillis: Long) {
        dao.insertFocusSession(FocusSessionEntity(subjectId = subjectId, taskId = taskId, durationMillis = durationMillis))
    }
}

fun FocusSessionEntity.toDomain() = FocusSession(
    id = id,
    subjectId = subjectId,
    taskId = taskId,
    durationMillis = durationMillis,
    timestamp = timestamp
)

package com.rollcall.app.data.repository

import com.rollcall.app.data.local.AttendanceDao
import com.rollcall.app.data.local.JournalEntryEntity
import com.rollcall.app.model.JournalEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class JournalRepository(private val dao: AttendanceDao) {

    fun getEntryForDate(date: String): Flow<JournalEntry?> =
        dao.getJournalEntryForDate(date).map { entity ->
            entity?.let { JournalEntry(it.date, it.content) }
        }

    suspend fun saveEntry(date: String, content: String) {
        dao.insertJournalEntry(JournalEntryEntity(date, content))
    }
}

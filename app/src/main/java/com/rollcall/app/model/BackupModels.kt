package com.rollcall.app.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupMark(
    val date: String,
    val periodId: String,
    val subjectId: String,
    val status: String
)

@Serializable
data class BackupRitualMark(
    val ritualId: String,
    val date: String
)

@Serializable
data class BackupSnapshot(
    val exportedAt: Long = 0L,
    val subjects: List<Subject> = emptyList(),
    val routine: Map<String, List<Period>> = emptyMap(),
    val settings: Settings = Settings(),
    val holidays: List<String> = emptyList(),
    val attendance: List<BackupMark> = emptyList(),
    // Defaults keep imports tolerant of older/newer files that omit some sections.
    val tasks: List<Task> = emptyList(),
    val rituals: List<Ritual> = emptyList(),
    val ritualMarks: List<BackupRitualMark> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val sanctuaryAssets: List<SanctuaryAsset> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList()
)

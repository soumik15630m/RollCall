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
    val exportedAt: Long,
    val subjects: List<Subject>,
    val routine: Map<String, List<Period>>,
    val settings: Settings,
    val holidays: List<String>,
    val attendance: List<BackupMark>,
    val tasks: List<Task>,
    val rituals: List<Ritual>,
    val ritualMarks: List<BackupRitualMark>,
    val focusSessions: List<FocusSession>,
    val sanctuaryAssets: List<SanctuaryAsset>,
    val journalEntries: List<JournalEntry>
)

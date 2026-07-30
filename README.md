# Roll Call — Android

Offline attendance, schedule, task, ritual, focus, journal, and widget app built with Kotlin, Jetpack Compose, Room, WorkManager, and Glance.

## Current feature set

- Today ledger with per-class `Present` / `Absent` / `No class`, bulk mark-all-present, and one-off holiday toggles
- Monthly calendar views for attendance, tasks, rituals, focus sessions, and journal history
- Subject drill-down with attendance breakdown, leave planning, course tasks, and efficiency score
- Routine editor with configurable day start/end, slot duration, subject list, and subject timetable assignment
- Task system with:
  - subject tagging
  - due date and optional due time
  - priority
  - estimated minutes
  - recurrence (`none`, `daily`, `weekly`)
  - subtasks with add / complete / delete
- Ritual tracking with streak display, shield inventory, and persisted streak recalculation
- Focus timer with persisted sessions and a foreground notification while a session is active
- Sanctuary screen combining subjects, logs, and settings
- Journal entries for daily reflection
- Class reminder notifications scheduled from the local timetable
- Three Glance home-screen widgets: Quick Mark, Subjects, and Calendar
- Backup and restore through JSON files
- Weekly timetable import from `.ics` calendar files

## Storage

App data is stored locally in a Room database inside the app sandbox.

The JSON flow in Settings is for backup and restore, not the primary live database.

## Settings

Settings currently include:

- target attendance
- semester start and end
- weekly off-days
- one-off holiday range entry
- routine editor shortcut
- `.ics` timetable import
- notification enable flow
- CSV attendance export
- JSON backup export
- JSON backup restore
- widget guide

## Notifications

- Class reminders are scheduled locally with `AlarmManager`
- A daily `WorkManager` refresh re-schedules alarms
- On Android 13+ you may need to grant notification permission
- On Android 12+ exact alarm access may be requested depending on device settings

## Running the project

1. Open the `RollCall-Android` folder in Android Studio.
2. Let Gradle sync.
3. Run on an emulator or device.

## Repo note

This repository currently does not include a `./gradlew` wrapper script, so command-line verification through the project wrapper is not available until that script is restored.

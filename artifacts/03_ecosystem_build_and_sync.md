# Ecosystem Build and Sync

This document explains how the Roll Call ecosystem is assembled, how local state flows through the app, and how the different modules stay synchronized without a server.

## 1. Core Architecture

- The app is local-first.
- The source of truth lives in repositories backed by Room and DataStore.
- The ViewModel is the coordination layer between storage and UI.
- Screens collect `StateFlow` and `Flow` streams directly from the ViewModel.

## 2. Storage Layers

### Room-backed domain data

- Attendance data, subjects, routine, holidays, tasks, subtasks, rituals, ritual marks, focus sessions, sanctuary assets, and journal entries are stored in the local database.

### Preferences

- Onboarding, sanctuary name, focus ambience, focus duration, and focus presets are stored in DataStore.

## 3. Repository Roles

- `AttendanceRepository` owns the academic core:
  - subjects
  - routine
  - marks
  - holidays
  - settings
- `TaskRepository` owns tasks and subtasks.
- `RitualRepository` owns rituals and ritual marks.
- `FocusRepository` owns focus sessions.
- `JournalRepository` owns journal entries.
- `SanctuaryAssetRepository` owns background assets.
- `UserPreferencesRepository` owns persistent UI and focus preferences.

## 4. ViewModel Coordination

- The main ViewModel exposes combined flows for the UI.
- It merges repository streams into:
  - app state
  - subject totals
  - overall attendance
  - harmony score
  - current class status
  - rituals
  - tasks
  - focus sessions
  - sanctuary assets
- This lets screens react to local changes immediately.

## 5. Sync Behavior

### Attendance sync

- When attendance changes, totals and subject-level analytics update immediately.
- The Today and Calendar screens read from the same state.

### Task sync

- Task creation, editing, completion, archiving, restoration, and deletion all update the same repository stream.
- Subtasks stay attached to their parent task and are removed with it when needed.

### Ritual sync

- Marking a ritual done updates the ritual mark table.
- The repository recomputes current streak and best streak.
- Ritual cards and calendar views reflect the new state immediately.

### Focus sync

- Starting, pausing, resuming, and finishing a session updates the shared timer state.
- Saved sessions become part of history and can unlock sanctuary assets.

### Backup and restore sync

- Backup export serializes the full app state.
- Restore rehydrates the local database from that serialized state.
- Section resets clear only the chosen domain.

## 6. Notification Sync

- Class reminders are scheduled locally from the current app state.
- Habit reminders are also scheduled locally from ritual data.
- The boot receiver reschedules both after device restart.
- Notification actions can write directly back into the local database.

## 7. Calendar Sync

- The calendar day sheet aggregates from the same repositories:
  - attendance
  - tasks
  - rituals
  - focus sessions
  - journal
- This means the agenda is not a duplicate dataset.
- It is a live view over the same local state.

## 8. Why This Works Well

- There is no server dependency.
- The app remains functional offline.
- The user can create, update, back up, restore, and reset the ecosystem entirely on-device.
- The architecture keeps the product predictable and easy to reason about.


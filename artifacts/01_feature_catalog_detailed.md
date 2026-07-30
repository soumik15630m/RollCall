# Roll Call Feature Catalog

This document is the detailed, user-facing catalog of what the app contains today. It focuses on the actual product surface, screen by screen, including the small interactions that make each feature feel complete.

## 1. App Shell

- The app opens into a shared navigation shell.
- Major destinations are Home, Today, Tasks, Focus, Rituals, and Sanctuary.
- A downward swipe can open the search hub.
- Tab switches and key actions use haptic confirmation.
- Several screens participate in shared element transitions.

## 2. Onboarding

- The onboarding flow introduces the sanctuary concept.
- The user sets a sanctuary name.
- The user sets an attendance target.
- The flow explains the academic and ritual system before the main app appears.

## 3. Home

- Home acts as the command center.
- It shows the current harmony score.
- It shows the next class or a rest state if no class is active.
- It shows the top open task.
- It shows a live focus session card when focus is running.
- The main focus button can launch a new session with the selected subject and task.
- Home also shows the ecosystem status cards for attendance, tasks, rituals, and focus.

## 4. Today

- Today is the attendance operating room.
- It shows the date, routine, and daily class list.
- Each class can be marked present, absent, or no class.
- A mark-all-present action exists.
- The current day can be toggled as a one-off holiday.
- Task counts can be surfaced per subject.
- Evening journal entry input appears after the configured time window.

## 5. Tasks

- Tasks support create, edit, archive, restore, delete, and complete.
- Tasks can be filtered by subject.
- Tasks can be searched locally.
- Tasks can be sorted by due date, priority, subject, effort, or recency.
- Views include active, upcoming, overdue, completed, archived, and all.
- Each task can have subtasks.
- Each task can carry:
  - due date
  - due time
  - priority
  - estimated minutes
  - recurrence interval
  - subject tag
- Swipe-to-complete is available for quick action.
- Task detail sheets expose archive, reopen, edit, and delete controls.

## 6. Focus

- Focus mode supports subject-linked sessions.
- Focus mode supports task-linked sessions.
- Focus can start, pause, resume, stop, or be discarded.
- Session duration can be chosen from presets or entered manually.
- Users can save reusable presets with subject, task, duration, and ambience.
- Focus history is available in the screen.
- The timer persists across navigation because the state lives in the ViewModel.

## 7. Rituals

- Rituals are local habits with streak tracking.
- Rituals can be marked done by tapping the card.
- Rituals support streak shields.
- Rituals support goal text, cadence, and reminder time.
- Rituals show:
  - current streak
  - best streak
  - shield count
  - completion state
- Ritual cards animate with press, bloom, shimmer, and particle effects.
- The ritual creation dialog includes templates and a reminder time input.

## 8. Calendar

- Calendar has three modes:
  - LEDGER
  - TACTICAL
  - SPIRIT
- The month grid summarizes attendance, deadlines, and habit completion.
- The day detail sheet contains:
  - a unified agenda
  - attendance rows
  - tasks due
  - rituals
  - focus sessions
  - journal entries
- Mode switches and day cells are interactive and haptically confirmed.

## 9. Sanctuary

- Sanctuary is the visual long-term layer of the app.
- Focus sessions can grow the sanctuary through asset unlocks.
- Assets are layered as a calm background.
- The shell and visual language reinforce a local-first, academic-monastic feel.

## 10. Search Hub

- The search hub routes quickly to core destinations.
- Commands exist for today, tasks, focus, rituals, and settings.
- It behaves like a compact command launcher rather than a full text search engine.

## 11. What Is Especially Strong

- The app is already strong in:
  - attendance tracking
  - task management
  - ritual streaks
  - focus sessions
  - local-only scheduling and backup
- The product identity is consistent across screens.
- The app has a clear offline-first architecture.


# Settings and Controls Reference

This document lists the settings surface in detail, including the exact sections, buttons, chips, and toggles that exist in the current app.

## 1. Quota

### Target attendance

- A numeric field allows editing the attendance target.
- The value is stored locally in preferences and applied to attendance calculations.
- It accepts typed input and clamps to sane numeric values.

### Semester start

- A date picker field sets the semester start date.
- The field opens a local date picker dialog.
- The selected date is stored as a local key string.

### Semester end

- A second date picker field sets the semester end date.
- It behaves the same way as semester start.

## 2. Weekly Off Days

- The section presents day chips for the full week.
- Each day chip toggles whether that weekday is treated as off by default.
- These days are excluded from the normal attendance calculation logic.
- The chip state is stored in settings and reflected across the app.

## 3. One-Off Holidays

### Bulk add range

- Two date fields define a from/to holiday range.
- A Bulk Add button adds the entire range as one-off holidays.
- This is intended for festivals, breaks, or special class cancellations.

### Holiday list

- Existing holiday dates are displayed as chips.
- Each holiday chip has a remove button.
- The remove button clears only that specific date.

## 4. Routine

### Weekly timetable

- An Edit button opens the routine editor.
- This is where the weekly class grid can be changed.

### Calendar file import

- An Import button opens a local file picker.
- Supported file types include `.ics` and plain text variants.
- This imports recurring class blocks from a calendar source.

## 5. Widgets

- This section is informational rather than interactive.
- It explains how to add app widgets from the system home screen.
- The visible widget types are:
  - Quick Mark
  - Subjects
  - Calendar

## 6. System Sentry

### Notification reminders

- An Enable button requests notification permission when needed.
- It also checks whether exact alarms are allowed on supported Android versions.
- This is the path for class reminders and habit reminders to function reliably.

### Do Not Disturb

- A Grant Access button opens the device DND access page when required.
- If access is already granted, the app shows a local confirmation instead.

### Focus ambience

- The section shows selectable ambience chips.
- The current choices are:
  - Off
  - Rain
  - Wind
  - Sanctuary
- The selected ambience is stored locally and used by the focus screen.

## 7. Your Data

### Export CSV

- Exports attendance data as a CSV string.
- Uses a standard share flow.

### Backup JSON

- Exports the full local backup as a JSON file.
- Uses the local file creation flow.

### Restore JSON

- Restores from a local JSON backup file.
- Uses a local file picker and import pipeline.

### Reset buttons

- Reset Attendance clears marks and holiday overrides.
- Reset Tasks clears tasks and subtasks.
- Reset Habits clears rituals and ritual marks.
- Reset Focus clears focus sessions.
- Reset Journal clears journal entries.
- Reset All Content clears the full content set.

### Reset confirmation

- Every reset action opens a confirmation dialog.
- The dialog offers Reset and Cancel.
- The reset warning explains exactly what will be removed.

## 8. Control Behavior Notes

- The settings screen uses local haptics on the most important actions.
- Date picker interactions are local and immediate.
- The app does not depend on a server for any settings action.


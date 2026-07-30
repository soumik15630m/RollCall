# Micro-Interactions and Local Behaviors

This document captures the small, device-local behaviors that make the app feel polished without relying on AI or server logic.

## 1. Haptics

- Important taps use light haptic confirmation.
- Success actions use stronger success feedback.
- Destructive actions use cost or danger style feedback.
- Neutral dismissals use softer feedback.

## 2. Press Feedback

- Several cards use press-squish animation.
- Shared cards relax slightly on press.
- Ritual cards have an extra tactile squish behavior.
- Main action buttons feel less flat because their press state is visible.

## 3. Motion and Animation

- The app already uses animated content transitions in several screens.
- Rituals can bloom when completed.
- Focus uses a pulsing timer arc.
- The calendar uses animated state changes for day backgrounds.
- The home and task cards animate on state changes rather than just snapping.

## 4. Visual Micro-States

- Active class rows are highlighted in Today.
- Urgent tasks show a pulse border.
- Completed tasks settle visually with lower alpha and a softer scale.
- Ritual streaks can show:
  - badge
  - shimmer
  - particles
  - completion label

## 5. Undo and Recovery

- Task archive and delete flows use snackbars with undo.
- Restoration is immediate when undo is tapped.
- Reset actions require a confirmation dialog.

## 6. Empty States

- Empty screens use centered helper text.
- When there is nothing to show, the app says so clearly rather than leaving blank space.

## 7. Local Time and Date Behaviors

- Date pickers are local and immediate.
- Calendar day cells are derived from the current month view.
- Focus history groups sessions by local date.
- Habit reminders use local clock time.

## 8. Micro-Interaction Notes by Screen

### Home

- Quick focus launch is tactile.
- Next-class and top-task interactions are direct and simple.

### Today

- Attendance marks are immediate.
- Mark-all and holiday controls are fast.

### Tasks

- Filters, search clearing, card taps, subtask actions, and swipe complete all feel intentional.

### Focus

- Start, pause, resume, stop, and preset selection all have distinct feedback.

### Rituals

- Habit taps, shield use, template picks, cadence chips, and add-dialog actions all respond locally.

### Calendar

- Mode switches, month navigation, and day cell taps are all actively acknowledged.


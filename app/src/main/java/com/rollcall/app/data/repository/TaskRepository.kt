package com.rollcall.app.data.repository

import com.rollcall.app.data.local.AttendanceDao
import com.rollcall.app.data.local.SubtaskEntity
import com.rollcall.app.data.local.TaskEntity
import com.rollcall.app.model.Subtask
import com.rollcall.app.model.Task
import com.rollcall.app.model.TaskPriority
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TaskRepository(private val dao: AttendanceDao) {

    val allTasks: Flow<List<Task>> = dao.getAllTasks().flatMapLatest { taskEntities ->
        val flows = taskEntities.map { entity ->
            dao.getSubtasksForTask(entity.id).map { subtaskEntities ->
                entity.toDomain(subtaskEntities.map { it.toDomain() })
            }
        }
        if (flows.isEmpty()) kotlinx.coroutines.flow.flowOf(emptyList())
        else combine(flows) { it.toList() }
    }

    suspend fun addTask(title: String, dueDate: String, dueTime: String, priority: TaskPriority, subjectId: String, estimatedMinutes: Int = 0, recurrenceInterval: String = "none", notes: String = "", labels: String = "") {
        val id = UUID.randomUUID().toString().take(8)
        dao.insertTask(TaskEntity(id, title, dueDate, dueTime, priority.level, subjectId, estimatedMinutes = estimatedMinutes, recurrenceInterval = recurrenceInterval, notes = notes, labels = labels))

        // Schedule Proximity Nudge if high priority
        if (priority == TaskPriority.HIGH) {
            // Schedule WorkManager or Alarm
        }
    }

    suspend fun deleteTask(task: Task) {
        dao.deleteTask(task.toEntity())
        dao.deleteSubtasksForTask(task.id)
    }

    suspend fun restoreTask(task: Task) {
        dao.insertTask(task.toEntity())
        dao.insertSubtasks(task.subtasks.map { it.toEntity() })
    }

    suspend fun updateTask(task: Task) {
        dao.updateTaskDetails(
            id = task.id,
            title = task.title,
            dueDate = task.dueDate,
            dueTime = task.dueTime,
            priority = task.priority.level,
            subjectId = task.subjectId,
            isCompleted = task.isCompleted,
            isArchived = task.isArchived,
            estimatedMinutes = task.estimatedMinutes,
            recurrenceInterval = task.recurrenceInterval,
            notes = task.notes,
            labels = task.labels.joinToString(",")
        )
    }

    suspend fun toggleTaskCompletion(id: String, isCompleted: Boolean) {
        val task = dao.getTaskById(id)
        dao.updateTaskStatus(id, isCompleted, if (isCompleted) System.currentTimeMillis() else 0L)
        if (isCompleted && task != null && task.recurrenceInterval != "none" && task.dueDate.isNotBlank()) {
            createRecurringSuccessor(task)
        }
    }

    // Subtasks
    suspend fun addSubtask(taskId: String, title: String) {
        val id = UUID.randomUUID().toString().take(8)
        dao.insertSubtask(SubtaskEntity(id, taskId, title))
    }

    suspend fun archiveTask(id: String) {
        dao.archiveTask(id)
    }

    suspend fun unarchiveTask(id: String) {
        dao.unarchiveTask(id)
    }

    suspend fun toggleSubtask(id: String, isCompleted: Boolean) {
        dao.updateSubtaskStatus(id, isCompleted)
    }

    suspend fun deleteSubtask(id: String) {
        dao.deleteSubtaskById(id)
    }

    private suspend fun createRecurringSuccessor(task: TaskEntity) {
        val currentDue = runCatching { LocalDate.parse(task.dueDate) }.getOrNull() ?: return
        val nextDue = when (task.recurrenceInterval) {
            "daily" -> currentDue.plusDays(1)
            "weekdays" -> {
                var d = currentDue.plusDays(1)
                while (d.dayOfWeek == java.time.DayOfWeek.SATURDAY || d.dayOfWeek == java.time.DayOfWeek.SUNDAY) {
                    d = d.plusDays(1)
                }
                d
            }
            "weekly" -> currentDue.plusWeeks(1)
            "biweekly" -> currentDue.plusWeeks(2)
            "monthly" -> currentDue.plusMonths(1)
            else -> return
        }
        val successor = task.copy(
            id = UUID.randomUUID().toString().take(8),
            dueDate = nextDue.toString(),
            isCompleted = false,
            isArchived = false,
            createdAt = System.currentTimeMillis()
        )
        dao.insertTask(successor)
    }
}

fun TaskEntity.toDomain(subtasks: List<Subtask>) = Task(
    id = id,
    title = title,
    dueDate = dueDate,
    dueTime = dueTime,
    priority = TaskPriority.fromLevel(priority),
    subjectId = subjectId,
    isCompleted = isCompleted,
    isArchived = isArchived,
    estimatedMinutes = estimatedMinutes,
    recurrenceInterval = recurrenceInterval,
    subtasks = subtasks,
    notes = notes,
    completedAt = completedAt,
    labels = labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }
)

fun Task.toEntity() = TaskEntity(
    id = id,
    title = title,
    dueDate = dueDate,
    dueTime = dueTime,
    priority = priority.level,
    subjectId = subjectId,
    isCompleted = isCompleted,
    isArchived = isArchived,
    estimatedMinutes = estimatedMinutes,
    recurrenceInterval = recurrenceInterval,
    notes = notes,
    completedAt = completedAt,
    labels = labels.joinToString(",")
)

fun SubtaskEntity.toDomain() = Subtask(
    id = id,
    taskId = taskId,
    title = title,
    isCompleted = isCompleted
)

fun Subtask.toEntity() = SubtaskEntity(
    id = id,
    taskId = taskId,
    title = title,
    isCompleted = isCompleted
)

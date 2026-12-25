package com.example.domain

import com.example.data.model.TaskCategory
import com.example.data.model.TaskFilter
import com.example.data.model.TaskSort
import com.example.data.model.TaskStats
import com.example.data.model.TodoTask
import com.google.firebase.Timestamp
import java.util.Calendar

object TaskDomain {

    fun computeStats(tasks: List<TodoTask>, nowMillis: Long = System.currentTimeMillis()): TaskStats {
        var active = 0
        var completed = 0
        var starred = 0
        var today = 0
        for (task in tasks) {
            if (task.completed) {
                completed++
            } else {
                active++
                if (task.dueDateMillis != null && isSameDayOrOverdue(task.dueDateMillis, nowMillis)) {
                    today++
                }
            }
            if (task.starred && !task.completed) {
                starred++
            }
        }
        return TaskStats(
            total = tasks.size,
            active = active,
            completed = completed,
            starred = starred,
            today = today
        )
    }

    fun filterAndSort(
        tasks: List<TodoTask>,
        filter: TaskFilter,
        category: TaskCategory?,
        query: String,
        sort: TaskSort,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TodoTask> {
        val trimmedQuery = query.trim().lowercase()
        val filtered = tasks.filter { task ->
            val matchesFilter = when (filter) {
                TaskFilter.ALL -> true
                TaskFilter.ACTIVE -> !task.completed
                TaskFilter.COMPLETED -> task.completed
                TaskFilter.STARRED -> task.starred
                TaskFilter.TODAY -> task.dueDateMillis != null && isSameDayOrOverdue(task.dueDateMillis, nowMillis)
            }
            val matchesCategory = category == null || task.parsedCategory == category
            val matchesQuery = trimmedQuery.isEmpty() ||
                task.title.lowercase().contains(trimmedQuery) ||
                task.notes.lowercase().contains(trimmedQuery)
            matchesFilter && matchesCategory && matchesQuery
        }

        val comparator = when (sort) {
            TaskSort.SMART -> compareBy<TodoTask>(
                { it.completed },
                { !it.starred },
                { -it.parsedPriority.rank },
                { it.dueDateMillis ?: Long.MAX_VALUE },
                { -(it.createdAt ?: Timestamp(0, 0)).seconds }
            )
            TaskSort.DUE_DATE -> compareBy<TodoTask>(
                { it.completed },
                { it.dueDateMillis ?: Long.MAX_VALUE },
                { -it.parsedPriority.rank }
            )
            TaskSort.PRIORITY -> compareBy<TodoTask>(
                { it.completed },
                { -it.parsedPriority.rank },
                { !it.starred },
                { it.dueDateMillis ?: Long.MAX_VALUE }
            )
            TaskSort.NEWEST -> compareBy<TodoTask>(
                { it.completed },
                { -(it.createdAt ?: Timestamp(0, 0)).seconds }
            )
        }
        return filtered.sortedWith(comparator)
    }

    fun startOfDayMillis(offsetDays: Int = 0, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, offsetDays)
        }
        return cal.timeInMillis
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = aMillis }
        val b = Calendar.getInstance().apply { timeInMillis = bMillis }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun isOverdue(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return dueMillis < startOfDayMillis(0, nowMillis)
    }

    fun isSameDayOrOverdue(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return dueMillis < startOfDayMillis(1, nowMillis)
    }
}

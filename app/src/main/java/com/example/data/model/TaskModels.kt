package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromName(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class TaskCategory {
    INBOX,
    WORK,
    PERSONAL,
    ERRANDS,
    HEALTH;

    companion object {
        fun fromName(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: INBOX
    }
}

enum class TaskPriority(val rank: Int) {
    LOW(0),
    MEDIUM(1),
    HIGH(2);

    companion object {
        fun fromName(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskFilter {
    ALL,
    TODAY,
    ACTIVE,
    STARRED,
    COMPLETED
}

enum class TaskSort {
    SMART,
    DUE_DATE,
    PRIORITY,
    NEWEST;

    companion object {
        fun fromName(raw: String?): TaskSort =
            entries.firstOrNull { it.name == raw } ?: SMART
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class TodoTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val category: String = TaskCategory.INBOX.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val completed: Boolean = false,
    val starred: Boolean = false,
    val dueDateMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: TaskCategory
        get() = TaskCategory.fromName(category)

    val parsedPriority: TaskPriority
        get() = TaskPriority.fromName(priority)
}

@Immutable
data class TaskDraft(
    val id: String? = null,
    val title: String = "",
    val notes: String = "",
    val category: TaskCategory = TaskCategory.INBOX,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDateMillis: Long? = null,
    val starred: Boolean = false,
    val completed: Boolean = false
)

@Immutable
data class TaskStats(
    val total: Int = 0,
    val active: Int = 0,
    val completed: Int = 0,
    val starred: Int = 0,
    val today: Int = 0
) {
    val progress: Float
        get() = if (total == 0) 0f else completed.toFloat() / total.toFloat()
}

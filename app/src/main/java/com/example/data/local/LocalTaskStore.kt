package com.example.data.local

import android.content.Context
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.TodoTask
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Lightweight local JSON persistence for signed-out guest tasks.
 * Ensures the app works immediately on first launch with zero auth gate
 * and preserves user tasks for seamless upload once signed in with Google.
 */
class LocalTaskStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "guest_tasks.json")
    private val mutex = Mutex()
    private val _tasks = MutableStateFlow<List<TodoTask>>(emptyList())
    private var loaded = false

    val tasksFlow: Flow<List<TodoTask>> = _tasks.asStateFlow()

    suspend fun ensureLoaded(): List<TodoTask> = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        _tasks.value
    }

    suspend fun addTask(
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueDateMillis: Long?,
        starred: Boolean
    ): TodoTask = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val now = Timestamp.now()
        val task = TodoTask(
            id = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = LOCAL_OWNER,
            title = title.trim(),
            notes = notes.trim(),
            category = category.name,
            priority = priority.name,
            completed = false,
            starred = starred,
            dueDateMillis = dueDateMillis,
            createdAt = now,
            updatedAt = now
        )
        val updated = listOf(task) + _tasks.value
        _tasks.value = updated
        writeToDisk(updated)
        task
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueDateMillis: Long?,
        starred: Boolean,
        completed: Boolean
    ) = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val now = Timestamp.now()
        val updated = _tasks.value.map { task ->
            if (task.id == taskId) {
                task.copy(
                    title = title.trim(),
                    notes = notes.trim(),
                    category = category.name,
                    priority = priority.name,
                    dueDateMillis = dueDateMillis,
                    starred = starred,
                    completed = completed,
                    updatedAt = now
                )
            } else {
                task
            }
        }
        _tasks.value = updated
        writeToDisk(updated)
    }

    suspend fun toggleCompleted(taskId: String, completed: Boolean) = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val now = Timestamp.now()
        val updated = _tasks.value.map { task ->
            if (task.id == taskId) task.copy(completed = completed, updatedAt = now) else task
        }
        _tasks.value = updated
        writeToDisk(updated)
    }

    suspend fun toggleStarred(taskId: String, starred: Boolean) = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val now = Timestamp.now()
        val updated = _tasks.value.map { task ->
            if (task.id == taskId) task.copy(starred = starred, updatedAt = now) else task
        }
        _tasks.value = updated
        writeToDisk(updated)
    }

    suspend fun updateReminderTime(taskId: String, dueDateMillis: Long?) = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val now = Timestamp.now()
        val updated = _tasks.value.map { task ->
            if (task.id == taskId) task.copy(dueDateMillis = dueDateMillis, updatedAt = now) else task
        }
        _tasks.value = updated
        writeToDisk(updated)
    }

    suspend fun deleteTask(taskId: String) = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val updated = _tasks.value.filterNot { it.id == taskId }
        _tasks.value = updated
        writeToDisk(updated)
    }

    suspend fun restoreTask(task: TodoTask) = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        if (_tasks.value.any { it.id == task.id }) return@withLock
        val updated = listOf(task) + _tasks.value
        _tasks.value = updated
        writeToDisk(updated)
    }

    suspend fun clearCompleted(): Int = mutex.withLock {
        if (!loaded) {
            _tasks.value = readFromDisk()
            loaded = true
        }
        val before = _tasks.value.size
        val updated = _tasks.value.filterNot { it.completed }
        _tasks.value = updated
        writeToDisk(updated)
        before - updated.size
    }

    suspend fun clearAll() = mutex.withLock {
        _tasks.value = emptyList()
        loaded = true
        withContext(Dispatchers.IO) {
            if (file.exists()) file.delete()
        }
    }

    private suspend fun readFromDisk(): List<TodoTask> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        try {
            val content = file.readText()
            if (content.isBlank()) return@withContext emptyList()
            val array = JSONArray(content)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val createdSec = obj.optLong("createdAtSec", 0L)
                    val updatedSec = obj.optLong("updatedAtSec", createdSec)
                    val due = if (obj.has("dueDateMillis") && !obj.isNull("dueDateMillis")) {
                        obj.optLong("dueDateMillis").takeIf { it >= 0L }
                    } else {
                        null
                    }
                    add(
                        TodoTask(
                            id = id,
                            userId = LOCAL_OWNER,
                            title = title,
                            notes = obj.optString("notes", ""),
                            category = TaskCategory.fromName(obj.optString("category")).name,
                            priority = TaskPriority.fromName(obj.optString("priority")).name,
                            completed = obj.optBoolean("completed", false),
                            starred = obj.optBoolean("starred", false),
                            dueDateMillis = due,
                            createdAt = Timestamp(createdSec, 0),
                            updatedAt = Timestamp(updatedSec, 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun writeToDisk(tasks: List<TodoTask>) = withContext(Dispatchers.IO) {
        try {
            val array = JSONArray()
            tasks.forEach { task ->
                val obj = JSONObject().apply {
                    put("id", task.id)
                    put("title", task.title)
                    put("notes", task.notes)
                    put("category", task.parsedCategory.name)
                    put("priority", task.parsedPriority.name)
                    put("completed", task.completed)
                    put("starred", task.starred)
                    if (task.dueDateMillis != null) {
                        put("dueDateMillis", task.dueDateMillis)
                    }
                    put("createdAtSec", task.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                    put("updatedAtSec", task.updatedAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                }
                array.put(obj)
            }
            file.writeText(array.toString())
        } catch (_: Exception) {
            // Keep in-memory state intact if disk write fails
        }
    }

    companion object {
        const val LOCAL_OWNER = "local_guest"
    }
}

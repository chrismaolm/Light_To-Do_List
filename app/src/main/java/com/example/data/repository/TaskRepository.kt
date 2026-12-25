package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.TodoTask
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun tasksCollection(uid: String) =
        db.collection("users").document(uid).collection("tasks")

    fun observeTasks(userId: String): Flow<List<TodoTask>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/tasks"
        emitAll(
            tasksCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TodoTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTask(
        userId: String,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueDateMillis: Long?,
        starred: Boolean = false
    ): Result<String> {
        var docPath = "users/$userId/tasks"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= MAX_TITLE_LENGTH) {
                "Task title must be 1..$MAX_TITLE_LENGTH characters"
            }
            val cleanNotes = notes.trim().takeIf { it.isNotEmpty() }
            require(cleanNotes == null || cleanNotes.length <= MAX_NOTES_LENGTH) {
                "Task notes must be <= $MAX_NOTES_LENGTH characters"
            }
            require(dueDateMillis == null || dueDateMillis >= 0L) {
                "Due date must be non-negative"
            }

            val docRef = tasksCollection(uid).document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", cleanTitle)
                if (cleanNotes != null) put("notes", cleanNotes)
                put("category", category.name)
                put("priority", priority.name)
                put("completed", false)
                put("starred", starred)
                if (dueDateMillis != null) put("dueDateMillis", dueDateMillis)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCompleted(userId: String, taskId: String, completed: Boolean): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank" }
            tasksCollection(uid).document(taskId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleStarred(userId: String, taskId: String, starred: Boolean): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank" }
            tasksCollection(uid).document(taskId).update(
                mapOf(
                    "starred" to starred,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReminderTime(
        userId: String,
        taskId: String,
        dueDateMillis: Long?
    ): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank" }
            require(dueDateMillis == null || dueDateMillis >= 0L) {
                "Reminder time must be non-negative"
            }
            tasksCollection(uid).document(taskId).update(
                mapOf(
                    "dueDateMillis" to (dueDateMillis ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueDateMillis: Long?,
        starred: Boolean,
        completed: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank" }
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= MAX_TITLE_LENGTH) {
                "Task title must be 1..$MAX_TITLE_LENGTH characters"
            }
            val cleanNotes = notes.trim()
            require(cleanNotes.length <= MAX_NOTES_LENGTH) {
                "Task notes must be <= $MAX_NOTES_LENGTH characters"
            }
            require(dueDateMillis == null || dueDateMillis >= 0L) {
                "Due date must be non-negative"
            }

            val payload = buildMap<String, Any> {
                put("title", cleanTitle)
                put("notes", if (cleanNotes.isEmpty()) FieldValue.delete() else cleanNotes)
                put("category", category.name)
                put("priority", priority.name)
                put("completed", completed)
                put("starred", starred)
                put("dueDateMillis", dueDateMillis ?: FieldValue.delete())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            tasksCollection(uid).document(taskId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank" }
            tasksCollection(uid).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreTask(userId: String, task: TodoTask): Result<Unit> {
        val docPath = "users/$userId/tasks/${task.id}"
        return try {
            val uid = requireUserId(userId)
            val docRef = if (task.id.isNotBlank()) {
                tasksCollection(uid).document(task.id)
            } else {
                tasksCollection(uid).document()
            }
            val cleanNotes = task.notes.trim().takeIf { it.isNotEmpty() }
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", task.title.trim().take(MAX_TITLE_LENGTH))
                if (cleanNotes != null) put("notes", cleanNotes.take(MAX_NOTES_LENGTH))
                put("category", task.parsedCategory.name)
                put("priority", task.parsedPriority.name)
                put("completed", task.completed)
                put("starred", task.starred)
                val due = task.dueDateMillis
                if (due != null && due >= 0L) put("dueDateMillis", due)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCompleted(userId: String, taskIds: List<String>): Result<Int> {
        val path = "users/$userId/tasks"
        return try {
            val uid = requireUserId(userId)
            val validIds = taskIds.filter { it.isNotBlank() }
            if (validIds.isEmpty()) return Result.success(0)
            validIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(tasksCollection(uid).document(id))
                }
                batch.commit().await()
            }
            Result.success(validIds.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_NOTES_LENGTH = 1000
    }
}

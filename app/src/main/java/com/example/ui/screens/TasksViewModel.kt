package com.example.ui.screens

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.LocalTaskStore
import com.example.data.model.TaskDraft
import com.example.data.model.TaskStats
import com.example.data.model.TodoTask
import com.example.data.preferences.SearchHistoryStore
import com.example.data.repository.TaskRepository
import com.example.domain.TaskDomain
import com.example.reminders.ReminderScheduler
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TasksFeedState {
    data object Loading : TasksFeedState

    @Immutable
    data class Success(
        val allTasks: List<TodoTask>,
        val allTasksSorted: List<TodoTask>,
        val activeTasks: List<TodoTask>,
        val completedTasks: List<TodoTask>,
        val stats: TaskStats
    ) : TasksFeedState

    @Immutable
    data class Error(val message: String) : TasksFeedState
}

@Immutable
data class TaskFeedbackEvent(
    val messageRes: Int,
    val countArg: Int? = null,
    val undoTask: TodoTask? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModel(
    private val appContext: Context,
    private val repository: TaskRepository,
    private val localTaskStore: LocalTaskStore,
    private val searchHistoryStore: SearchHistoryStore,
    private val currentUserId: String?
) : ViewModel() {

    private val isCloudMode: Boolean
        get() = !currentUserId.isNullOrBlank()

    private val retryTrigger = MutableStateFlow(0)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = Channel<TaskFeedbackEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val searchHistory: StateFlow<List<String>> = searchHistoryStore.historyFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    init {
        if (isCloudMode && currentUserId != null) {
            migrateLocalTasksIfAny(currentUserId)
        } else {
            viewModelScope.launch {
                localTaskStore.ensureLoaded()
            }
        }
    }

    private fun migrateLocalTasksIfAny(uid: String) {
        viewModelScope.launch {
            val guestTasks = localTaskStore.ensureLoaded()
            if (guestTasks.isEmpty()) return@launch
            var migratedCount = 0
            var allSucceeded = true
            for (task in guestTasks) {
                val res = repository.addTask(
                    userId = uid,
                    title = task.title,
                    notes = task.notes,
                    category = task.parsedCategory,
                    priority = task.parsedPriority,
                    dueDateMillis = task.dueDateMillis,
                    starred = false
                )
                res.onSuccess { newId ->
                    migratedCount++
                    ReminderScheduler.cancel(appContext, task.id)
                    if (task.completed) {
                        repository.toggleCompleted(uid, newId, true)
                    } else if ((task.dueDateMillis ?: 0L) > System.currentTimeMillis()) {
                        ReminderScheduler.schedule(appContext, newId, task.title, task.dueDateMillis!!)
                    }
                }.onFailure {
                    allSucceeded = false
                }
            }
            if (allSucceeded) {
                localTaskStore.clearAll()
            }
            if (migratedCount > 0) {
                _events.send(
                    TaskFeedbackEvent(
                        messageRes = R.string.snackbar_synced_guest,
                        countArg = migratedCount
                    )
                )
            }
        }
    }

    private val rawTasksState: StateFlow<RawTasksResult> = retryTrigger
        .flatMapLatest {
            val uid = currentUserId
            if (uid.isNullOrBlank()) {
                flow {
                    localTaskStore.ensureLoaded()
                    emitAll(localTaskStore.tasksFlow.map<List<TodoTask>, RawTasksResult> {
                        RawTasksResult.Success(it)
                    })
                }
            } else {
                repository.observeTasks(uid)
                    .map<List<TodoTask>, RawTasksResult> { RawTasksResult.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing tasks", rootError)
                        emit(RawTasksResult.Error(rootError.message ?: "Sync failed"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = RawTasksResult.Loading
        )

    val feedState: StateFlow<TasksFeedState> = rawTasksState
        .map { raw ->
            when (raw) {
                is RawTasksResult.Loading -> TasksFeedState.Loading
                is RawTasksResult.Error -> TasksFeedState.Error(raw.message)
                is RawTasksResult.Success -> {
                    ReminderScheduler.reconcile(appContext, raw.tasks)

                    val newestFirst = compareByDescending<TodoTask> {
                        (it.createdAt ?: Timestamp(0, 0)).seconds
                    }.thenByDescending {
                        (it.createdAt ?: Timestamp(0, 0)).nanoseconds
                    }
                    // Prioritize incomplete tasks with scheduled reminders (earliest first),
                    // then regular tasks newest-first.
                    val activeComparator = compareBy<TodoTask> {
                        if (it.dueDateMillis != null) 0 else 1
                    }.thenBy {
                        it.dueDateMillis ?: Long.MAX_VALUE
                    }.then(newestFirst)

                    val active = raw.tasks.filter { !it.completed }.sortedWith(activeComparator)
                    val completed = raw.tasks.filter { it.completed }.sortedWith(newestFirst)
                    val allSorted = active + completed
                    val stats = TaskDomain.computeStats(raw.tasks)
                    TasksFeedState.Success(
                        allTasks = raw.tasks,
                        allTasksSorted = allSorted,
                        activeTasks = active,
                        completedTasks = completed,
                        stats = stats
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TasksFeedState.Loading
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun recordSearchQuery(query: String) {
        viewModelScope.launch {
            searchHistoryStore.addQuery(query)
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch {
            searchHistoryStore.removeQuery(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchHistoryStore.clearAll()
        }
    }

    fun saveDraft(draft: TaskDraft, onSuccess: () -> Unit = {}) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val uid = currentUserId
            val result: Result<String?> = if (uid.isNullOrBlank()) {
                runCatching {
                    if (draft.id == null) {
                        localTaskStore.addTask(
                            title = draft.title,
                            notes = draft.notes,
                            category = draft.category,
                            priority = draft.priority,
                            dueDateMillis = draft.dueDateMillis,
                            starred = false
                        ).id
                    } else {
                        localTaskStore.updateTask(
                            taskId = draft.id,
                            title = draft.title,
                            notes = draft.notes,
                            category = draft.category,
                            priority = draft.priority,
                            dueDateMillis = draft.dueDateMillis,
                            starred = false,
                            completed = draft.completed
                        )
                        draft.id
                    }
                }
            } else {
                if (draft.id == null) {
                    repository.addTask(
                        userId = uid,
                        title = draft.title,
                        notes = draft.notes,
                        category = draft.category,
                        priority = draft.priority,
                        dueDateMillis = draft.dueDateMillis,
                        starred = false
                    )
                } else {
                    repository.updateTask(
                        userId = uid,
                        taskId = draft.id,
                        title = draft.title,
                        notes = draft.notes,
                        category = draft.category,
                        priority = draft.priority,
                        dueDateMillis = draft.dueDateMillis,
                        starred = false,
                        completed = draft.completed
                    ).map { draft.id }
                }
            }
            _isSaving.value = false
            result.onSuccess { savedId ->
                if (!savedId.isNullOrBlank()) {
                    val reminderAt = draft.dueDateMillis
                    if (!draft.completed && reminderAt != null && reminderAt > System.currentTimeMillis()) {
                        ReminderScheduler.schedule(appContext, savedId, draft.title.trim(), reminderAt)
                        _events.send(TaskFeedbackEvent(R.string.snackbar_reminder_scheduled))
                    } else {
                        ReminderScheduler.cancel(appContext, savedId)
                        _events.send(
                            TaskFeedbackEvent(
                                if (draft.id == null) R.string.snackbar_added
                                else R.string.snackbar_saved
                            )
                        )
                    }
                }
                onSuccess()
            }.onFailure {
                _events.send(TaskFeedbackEvent(R.string.error_write_failed))
            }
        }
    }

    fun updateReminder(task: TodoTask, reminderAtMillis: Long?) {
        viewModelScope.launch {
            val uid = currentUserId
            val result = if (uid.isNullOrBlank()) {
                runCatching { localTaskStore.updateReminderTime(task.id, reminderAtMillis) }
            } else {
                repository.updateReminderTime(uid, task.id, reminderAtMillis)
            }
            result.onSuccess {
                if (!task.completed && reminderAtMillis != null && reminderAtMillis > System.currentTimeMillis()) {
                    ReminderScheduler.schedule(appContext, task.id, task.title, reminderAtMillis)
                    _events.send(TaskFeedbackEvent(R.string.snackbar_reminder_scheduled))
                } else {
                    ReminderScheduler.cancel(appContext, task.id)
                    _events.send(TaskFeedbackEvent(R.string.snackbar_reminder_cleared))
                }
            }.onFailure {
                _events.send(TaskFeedbackEvent(R.string.error_write_failed))
            }
        }
    }

    fun toggleComplete(task: TodoTask) {
        viewModelScope.launch {
            val next = !task.completed
            val uid = currentUserId
            val result = if (uid.isNullOrBlank()) {
                runCatching { localTaskStore.toggleCompleted(task.id, next) }
            } else {
                repository.toggleCompleted(uid, task.id, next)
            }
            result.onSuccess {
                if (next) {
                    ReminderScheduler.cancel(appContext, task.id)
                } else if ((task.dueDateMillis ?: 0L) > System.currentTimeMillis()) {
                    ReminderScheduler.schedule(appContext, task.id, task.title, task.dueDateMillis!!)
                }
                _events.send(
                    TaskFeedbackEvent(
                        if (next) R.string.snackbar_completed
                        else R.string.snackbar_reopened
                    )
                )
            }.onFailure {
                _events.send(TaskFeedbackEvent(R.string.error_write_failed))
            }
        }
    }

    fun deleteTask(task: TodoTask, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val uid = currentUserId
            val result = if (uid.isNullOrBlank()) {
                runCatching { localTaskStore.deleteTask(task.id) }
            } else {
                repository.deleteTask(uid, task.id)
            }
            result.onSuccess {
                ReminderScheduler.cancel(appContext, task.id)
                _events.send(
                    TaskFeedbackEvent(
                        messageRes = R.string.snackbar_deleted,
                        undoTask = task
                    )
                )
                onSuccess()
            }.onFailure {
                _events.send(TaskFeedbackEvent(R.string.error_write_failed))
            }
        }
    }

    fun undoDelete(task: TodoTask) {
        viewModelScope.launch {
            val uid = currentUserId
            val result = if (uid.isNullOrBlank()) {
                runCatching { localTaskStore.restoreTask(task) }
            } else {
                repository.restoreTask(uid, task)
            }
            result.onSuccess {
                if (!task.completed && (task.dueDateMillis ?: 0L) > System.currentTimeMillis()) {
                    ReminderScheduler.schedule(appContext, task.id, task.title, task.dueDateMillis!!)
                }
            }.onFailure {
                _events.send(TaskFeedbackEvent(R.string.error_write_failed))
            }
        }
    }

    fun clearCompleted() {
        val current = rawTasksState.value
        if (current !is RawTasksResult.Success) return
        val completedIds = current.tasks.filter { it.completed }.map { it.id }
        if (completedIds.isEmpty()) return
        viewModelScope.launch {
            val uid = currentUserId
            val result = if (uid.isNullOrBlank()) {
                runCatching { localTaskStore.clearCompleted() }
            } else {
                repository.clearCompleted(uid, completedIds)
            }
            result.onSuccess { count ->
                completedIds.forEach { id -> ReminderScheduler.cancel(appContext, id) }
                _events.send(
                    TaskFeedbackEvent(
                        messageRes = R.string.snackbar_cleared,
                        countArg = count
                    )
                )
            }.onFailure {
                _events.send(TaskFeedbackEvent(R.string.error_write_failed))
            }
        }
    }

    private sealed interface RawTasksResult {
        data object Loading : RawTasksResult
        data class Success(val tasks: List<TodoTask>) : RawTasksResult
        data class Error(val message: String) : RawTasksResult
    }

    private companion object {
        const val TAG = "TasksViewModel"
    }
}

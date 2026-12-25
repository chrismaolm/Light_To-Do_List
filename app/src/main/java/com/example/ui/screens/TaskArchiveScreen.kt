package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.TaskDraft
import com.example.ui.components.CompactFilterBar
import com.example.ui.components.CompactFilterOption
import com.example.ui.components.ConfirmGlassDialog
import com.example.ui.components.FeedbackIconButton
import com.example.ui.components.FloatingToastHost
import com.example.ui.components.FloatingToastVariant
import com.example.ui.components.FrostedGlassHost
import com.example.ui.components.HapticTier
import com.example.ui.components.ReminderPickerGlassDialog
import com.example.ui.components.SwipeableTaskItem
import com.example.ui.components.TaskDetailGlassDialog
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.TaskListSkeleton
import com.example.ui.components.jellyOverscroll
import com.example.ui.components.rememberFloatingToastController
import com.example.ui.components.rememberReduceMotion
import com.example.ui.components.rememberTopBarRevealState
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors

enum class ArchiveMode {
    ALL,
    COMPLETED,
    REMINDERS;

    companion object {
        fun fromArg(arg: String?): ArchiveMode = when (arg) {
            "completed" -> COMPLETED
            "reminders" -> REMINDERS
            else -> ALL
        }
    }
}

/**
 * Titleless Archive screen with CompactFilterBar (transparent unselected, 9dp micro-chip selected),
 * jelly elastic overscroll (including empty state), overflow menu, and FloatingToastHost.
 */
@Composable
fun TaskArchiveScreen(
    mode: ArchiveMode,
    onModeChange: (ArchiveMode) -> Unit,
    viewModel: TasksViewModel,
    onBack: (() -> Unit)? = null,
    scrollToTopTrigger: Int = 0
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val context = LocalContext.current
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current
    val toastController = rememberFloatingToastController()
    val undoLabel = stringResource(R.string.action_undo)

    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editorDraft by remember { mutableStateOf(TaskDraft()) }
    var revealedTaskId by remember { mutableStateOf<String?>(null) }
    var detailTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderTargetTaskId by rememberSaveable { mutableStateOf<String?>(null) }

    val successState = feedState as? TasksFeedState.Success
    val allTasks = successState?.allTasks.orEmpty()
    val detailTask = remember(allTasks, detailTaskId) {
        detailTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }
    val pendingDeleteTask = remember(allTasks, pendingDeleteTaskId) {
        pendingDeleteTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }
    val reminderTargetTask = remember(allTasks, reminderTargetTaskId) {
        reminderTargetTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }

    val totalCount = successState?.stats?.total ?: 0
    val completedCount = successState?.stats?.completed ?: 0
    val reminderCount = remember(successState) {
        successState?.activeTasks?.count { it.dueDateMillis != null } ?: 0
    }

    val listState = rememberLazyListState()
    val topBarReveal = rememberTopBarRevealState(reduceMotion)
    val topBarOffsetPx = remember(density) { with(density) { 48.dp.toPx() } }
    val topBarAlpha = animateFloatAsState(
        targetValue = if (topBarReveal.visible) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 200),
        label = "archiveTopBarAlpha"
    )

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            topBarReveal.showImmediately()
            if (listState.firstVisibleItemIndex > 12) {
                listState.scrollToItem(8)
            }
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            revealedTaskId = null
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = if (event.countArg != null) {
                context.getString(event.messageRes, event.countArg)
            } else {
                context.getString(event.messageRes)
            }
            val variant = when (event.messageRes) {
                R.string.error_write_failed -> FloatingToastVariant.ERROR
                R.string.snackbar_saved,
                R.string.snackbar_completed,
                R.string.snackbar_reminder_scheduled -> FloatingToastVariant.SUCCESS
                else -> FloatingToastVariant.CAPSULE
            }
            val undoTask = event.undoTask
            toastController.show(
                message = message,
                variant = variant,
                actionLabel = if (undoTask != null) undoLabel else null,
                onAction = undoTask?.let { t -> { viewModel.undoDelete(t) } }
            )
        }
    }

    val anyOverlayOpen = showClearConfirm || showEditor || detailTask != null ||
        pendingDeleteTask != null || reminderTargetTask != null

    val filterOptions = listOf(
        CompactFilterOption(ArchiveMode.ALL, stringResource(R.string.filter_all), totalCount),
        CompactFilterOption(ArchiveMode.COMPLETED, stringResource(R.string.filter_completed), completedCount),
        CompactFilterOption(ArchiveMode.REMINDERS, stringResource(R.string.filter_reminders), reminderCount)
    )

    FrostedGlassHost(
        blurActive = anyOverlayOpen,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .nestedScroll(topBarReveal.nestedScrollConnection),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                ) {
                    val topInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                        .asPaddingValues().calculateTopPadding()

                    when (val state = feedState) {
                        is TasksFeedState.Loading -> {
                            TaskListSkeleton(
                                modifier = Modifier.padding(top = topInset + 60.dp)
                            )
                        }

                        is TasksFeedState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .jellyOverscroll()
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.error_load_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is TasksFeedState.Success -> {
                            val list = remember(state, mode) {
                                when (mode) {
                                    ArchiveMode.ALL -> state.allTasksSorted
                                    ArchiveMode.COMPLETED -> state.completedTasks
                                    ArchiveMode.REMINDERS -> state.activeTasks.filter { it.dueDateMillis != null }
                                }
                            }
                            if (list.isEmpty()) {
                                val (emptyIcon, emptyRes) = when (mode) {
                                    ArchiveMode.ALL -> Icons.Rounded.AllInclusive to R.string.empty_all_title
                                    ArchiveMode.COMPLETED -> Icons.Rounded.CheckCircleOutline to R.string.empty_completed_title
                                    ArchiveMode.REMINDERS -> Icons.Rounded.Alarm to R.string.empty_reminders_title
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .jellyOverscroll()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(AppShapes.Pill)
                                            .background(semantic.islandSurface, AppShapes.Pill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = emptyIcon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(emptyRes),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .jellyOverscroll()
                                        .testTag("archive_tasks_list"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = topInset + 60.dp,
                                        bottom = 36.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = list,
                                        key = { it.id },
                                        contentType = { "task_card" }
                                    ) { task ->
                                        SwipeableTaskItem(
                                            task = task,
                                            isRevealed = revealedTaskId == task.id,
                                            onRevealChange = { reveal ->
                                                revealedTaskId = if (reveal) task.id
                                                else if (revealedTaskId == task.id) null
                                                else revealedTaskId
                                            },
                                            onToggleComplete = {
                                                revealedTaskId = null
                                                viewModel.toggleComplete(task)
                                            },
                                            onClick = {
                                                revealedTaskId = null
                                                detailTaskId = task.id
                                            },
                                            onEdit = {
                                                revealedTaskId = null
                                                editorDraft = TaskDraft(
                                                    id = task.id,
                                                    title = task.title,
                                                    notes = task.notes,
                                                    category = task.parsedCategory,
                                                    priority = task.parsedPriority,
                                                    dueDateMillis = task.dueDateMillis,
                                                    starred = false,
                                                    completed = task.completed
                                                )
                                                showEditor = true
                                            },
                                            onRequestReminder = {
                                                revealedTaskId = null
                                                reminderTargetTaskId = task.id
                                            },
                                            onRequestDelete = {
                                                revealedTaskId = null
                                                pendingDeleteTaskId = task.id
                                            },
                                            onSwipeStart = {
                                                if (revealedTaskId != task.id) revealedTaskId = null
                                            },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Titleless translucent top bar with CompactFilterBar + optional naked clear icon
                    val stickyBackdrop = MaterialTheme.colorScheme.background
                    val barAlpha = if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12) 0.84f else 0f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = topBarAlpha.value
                                translationY = (1f - topBarAlpha.value) * -topBarOffsetPx
                            }
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to stickyBackdrop.copy(alpha = barAlpha),
                                        0.86f to stickyBackdrop.copy(alpha = barAlpha),
                                        1f to Color.Transparent
                                    )
                                )
                            )
                            .padding(
                                start = if (onBack != null) 4.dp else 12.dp,
                                end = 8.dp,
                                top = topInset + 4.dp,
                                bottom = 4.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (onBack != null) {
                            FeedbackIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onBackground,
                                iconSize = 22.dp,
                                onClick = onBack,
                                modifier = Modifier.testTag("archive_back_button")
                            )
                        }
                        CompactFilterBar(
                            options = filterOptions,
                            selected = mode,
                            onSelect = onModeChange,
                            modifier = Modifier.weight(1f)
                        )
                        if (mode == ArchiveMode.COMPLETED && completedCount > 0) {
                            FeedbackIconButton(
                                icon = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.action_clear_completed),
                                tint = MaterialTheme.colorScheme.error,
                                enabled = topBarAlpha.value > 0.05f,
                                hapticTier = HapticTier.REJECT,
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.testTag("archive_clear_button")
                            )
                        }
                    }

                    FloatingToastHost(
                        controller = toastController,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 86.dp)
                    )
                }
            }
        },
        overlay = {
            TaskEditorSheet(
                visible = showEditor,
                initialDraft = editorDraft,
                isSaving = isSaving,
                onDismiss = { showEditor = false },
                onSubmit = { draft ->
                    viewModel.saveDraft(draft) {
                        showEditor = false
                    }
                }
            )
            TaskDetailGlassDialog(
                task = detailTask,
                onDismiss = { detailTaskId = null },
                onToggleComplete = { task -> viewModel.toggleComplete(task) },
                onEdit = { task ->
                    detailTaskId = null
                    editorDraft = TaskDraft(
                        id = task.id,
                        title = task.title,
                        notes = task.notes,
                        category = task.parsedCategory,
                        priority = task.parsedPriority,
                        dueDateMillis = task.dueDateMillis,
                        starred = false,
                        completed = task.completed
                    )
                    showEditor = true
                },
                onRequestDelete = { task ->
                    detailTaskId = null
                    pendingDeleteTaskId = task.id
                },
                onChangeReminder = { task, millis ->
                    viewModel.updateReminder(task, millis)
                }
            )
            ReminderPickerGlassDialog(
                visible = reminderTargetTask != null,
                currentMillis = reminderTargetTask?.dueDateMillis,
                onSelectReminder = { millis ->
                    reminderTargetTask?.let { viewModel.updateReminder(it, millis) }
                },
                onDismiss = { reminderTargetTaskId = null }
            )
            ConfirmGlassDialog(
                visible = pendingDeleteTask != null,
                icon = Icons.Rounded.DeleteOutline,
                message = stringResource(R.string.dialog_delete_message),
                confirmLabel = stringResource(R.string.action_delete),
                isDestructive = true,
                onConfirm = {
                    val target = pendingDeleteTask
                    pendingDeleteTaskId = null
                    if (target != null) {
                        viewModel.deleteTask(target)
                    }
                },
                onDismiss = { pendingDeleteTaskId = null }
            )
            ConfirmGlassDialog(
                visible = showClearConfirm,
                icon = Icons.Rounded.DeleteSweep,
                message = stringResource(R.string.dialog_clear_completed_count, completedCount),
                confirmLabel = stringResource(R.string.action_confirm),
                isDestructive = true,
                onConfirm = {
                    showClearConfirm = false
                    viewModel.clearCompleted()
                },
                onDismiss = { showClearConfirm = false }
            )
        }
    )
}

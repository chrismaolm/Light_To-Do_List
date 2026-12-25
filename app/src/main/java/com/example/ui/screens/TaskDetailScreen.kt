package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.TaskDraft
import com.example.ui.components.ConfirmGlassDialog
import com.example.ui.components.FeedbackIconButton
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.FrostedGlassHost
import com.example.ui.components.HapticTier
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.formatCreatedTimeLabel
import com.example.ui.components.jellyOverscroll
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors

@Composable
fun TaskDetailScreen(
    taskId: String,
    viewModel: TasksViewModel,
    onNavigateBack: () -> Unit
) {
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current

    val task = remember(feedState, taskId) {
        (feedState as? TasksFeedState.Success)?.allTasks?.firstOrNull { it.id == taskId }
    }

    var showEditor by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val blurActive = showEditor || showDeleteConfirm

    FrostedGlassHost(
        blurActive = blurActive,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Titleless top bar with naked transparent icon buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FeedbackIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("detail_back_button")
                        )

                        if (task != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FeedbackIconButton(
                                    icon = Icons.Rounded.EditNote,
                                    contentDescription = stringResource(R.string.cd_edit),
                                    onClick = { showEditor = true },
                                    modifier = Modifier.testTag("detail_edit_button")
                                )
                                FeedbackIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    onClick = { showDeleteConfirm = true },
                                    tint = MaterialTheme.colorScheme.error,
                                    hapticTier = HapticTier.REJECT,
                                    modifier = Modifier.testTag("detail_delete_button")
                                )
                            }
                        }
                    }

                    if (task == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .jellyOverscroll()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            FeedbackPillButton(onClick = onNavigateBack) {
                                Text(
                                    text = stringResource(R.string.cd_back),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .jellyOverscroll()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppShapes.Card)
                                    .background(semantic.islandSurface, AppShapes.Card)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (task.completed) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )

                                if (task.notes.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(AppShapes.CardInner)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow, AppShapes.CardInner)
                                            .padding(14.dp)
                                    ) {
                                        Text(
                                            text = task.notes,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Text(
                                text = formatCreatedTimeLabel(
                                    (task.createdAt?.toDate()?.time) ?: System.currentTimeMillis()
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(horizontal = 6.dp)
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                            ) {
                                FeedbackPillButton(
                                    onClick = { viewModel.toggleComplete(task) },
                                    containerColor = if (task.completed) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    contentColor = if (task.completed) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    elevation = 2.dp,
                                    modifier = Modifier.testTag("detail_toggle_complete_button"),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (task.completed) {
                                            Icons.Rounded.RadioButtonUnchecked
                                        } else {
                                            Icons.Rounded.CheckCircle
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(
                                            if (task.completed) R.string.cd_incomplete else R.string.cd_complete
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                FeedbackPillButton(
                                    onClick = { showEditor = true },
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    elevation = 0.dp,
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.cd_edit),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        overlay = {
            if (task != null) {
                TaskEditorSheet(
                    visible = showEditor,
                    initialDraft = TaskDraft(
                        id = task.id,
                        title = task.title,
                        notes = task.notes,
                        category = task.parsedCategory,
                        priority = task.parsedPriority,
                        dueDateMillis = task.dueDateMillis,
                        starred = false,
                        completed = task.completed
                    ),
                    isSaving = isSaving,
                    onDismiss = { showEditor = false },
                    onSubmit = { draft ->
                        viewModel.saveDraft(draft) {
                            showEditor = false
                        }
                    }
                )
                ConfirmGlassDialog(
                    visible = showDeleteConfirm,
                    icon = Icons.Rounded.DeleteOutline,
                    message = stringResource(R.string.dialog_delete_message),
                    confirmLabel = stringResource(R.string.action_delete),
                    isDestructive = true,
                    onConfirm = {
                        showDeleteConfirm = false
                        viewModel.deleteTask(task) {
                            onNavigateBack()
                        }
                    },
                    onDismiss = { showDeleteConfirm = false }
                )
            }
        }
    )
}

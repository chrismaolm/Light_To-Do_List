package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TaskSort
import com.example.data.model.TodoTask
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import java.util.Calendar

/**
 * Titleless, close-button-less, borderless frosted-glass confirmation dialog.
 * Renders a crisp semantic icon, concise message, and wrapContentWidth pill actions.
 */
@Composable
fun ConfirmGlassDialog(
    visible: Boolean,
    icon: ImageVector,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    FrostedGlassDialog(visible = visible, onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(AppShapes.Pill)
                .background(
                    if (isDestructive) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    AppShapes.Pill
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedbackPillButton(
                onClick = onDismiss,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.78f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                elevation = 0.dp,
                hapticTier = HapticTier.TICK,
                modifier = Modifier.testTag("dialog_cancel_button"),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FeedbackPillButton(
                onClick = onConfirm,
                containerColor = if (isDestructive) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (isDestructive) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                elevation = 2.dp,
                hapticTier = if (isDestructive) HapticTier.REJECT else HapticTier.CONFIRM,
                modifier = Modifier.testTag("dialog_confirm_button"),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SortGlassDialog(
    visible: Boolean,
    currentSort: TaskSort,
    onSelectSort: (TaskSort) -> Unit,
    onDismiss: () -> Unit
) {
    FrostedGlassDialog(visible = visible, onDismiss = onDismiss) {
        Icon(
            imageVector = Icons.Rounded.Sort,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TaskSort.entries.forEach { sort ->
                val selected = sort == currentSort
                val interactionSource = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyScale(interactionSource, pressedScale = 0.97f)
                        .clip(AppShapes.Input)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                            },
                            AppShapes.Input
                        )
                        .bouncyClickable(
                            debounceMs = 150L,
                            hapticTier = HapticTier.TICK,
                            interactionSource = interactionSource,
                            onClick = {
                                onSelectSort(sort)
                                onDismiss()
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = sort.label(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Borderless, dividerless, titleless frosted-glass task detail dialog.
 */
@Composable
fun TaskDetailGlassDialog(
    task: TodoTask?,
    onDismiss: () -> Unit,
    onToggleComplete: (TodoTask) -> Unit,
    onEdit: (TodoTask) -> Unit,
    onRequestDelete: (TodoTask) -> Unit,
    onChangeReminder: ((TodoTask, Long?) -> Unit)? = null
) {
    val cachedTask = remember { mutableStateOf<TodoTask?>(null) }
    if (task != null) {
        cachedTask.value = task
    }
    val displayTask = task ?: cachedTask.value
    val semantic = LocalSemanticColors.current
    var showReminderPicker by remember(task?.id) { mutableStateOf(false) }

    FrostedGlassDialog(
        visible = task != null,
        onDismiss = onDismiss
    ) {
        if (displayTask != null) {
            val checkInteraction = remember { MutableInteractionSource() }
            val completeDesc = stringResource(
                if (displayTask.completed) R.string.cd_incomplete else R.string.cd_complete
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_dialog_checkbox")
                            .semantics { contentDescription = completeDesc }
                            .bouncyScale(checkInteraction, pressedScale = 0.88f)
                            .clip(AppShapes.IconButton)
                            .bouncyClickable(
                                debounceMs = 180L,
                                hapticTier = HapticTier.CONFIRM,
                                role = Role.Checkbox,
                                interactionSource = checkInteraction,
                                onClick = { onToggleComplete(displayTask) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (displayTask.completed) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (displayTask.completed) {
                                semantic.completedCheck
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Text(
                        text = displayTask.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (displayTask.completed) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            }
                        ),
                        color = if (displayTask.completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 12.dp, end = 6.dp)
                    )
                }

                if (displayTask.notes.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.CardInner)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
                                AppShapes.CardInner
                            )
                            .padding(14.dp)
                    ) {
                        Text(
                            text = displayTask.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val reminderMillis = displayTask.dueDateMillis
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (reminderMillis != null) {
                        val (reminderLabel, isPast) = formatReminderLabel(reminderMillis, compact = true)
                        val overdueActive = isPast && !displayTask.completed
                        val pillInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .bouncyScale(pillInteraction, pressedScale = 0.95f)
                                .clip(AppShapes.Pill)
                                .background(
                                    if (overdueActive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    AppShapes.Pill
                                )
                                .then(
                                    if (onChangeReminder != null && !displayTask.completed) {
                                        Modifier.bouncyClickable(
                                            debounceMs = 200L,
                                            hapticTier = HapticTier.TICK,
                                            interactionSource = pillInteraction,
                                            onClick = { showReminderPicker = true }
                                        )
                                    } else Modifier
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("detail_dialog_reminder_pill"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = if (overdueActive) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (overdueActive) {
                                    "$reminderLabel · ${stringResource(R.string.reminder_expired)}"
                                } else {
                                    reminderLabel
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overdueActive) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else if (onChangeReminder != null && !displayTask.completed) {
                        val addInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .bouncyScale(addInteraction, pressedScale = 0.95f)
                                .clip(AppShapes.Pill)
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f),
                                    AppShapes.Pill
                                )
                                .bouncyClickable(
                                    debounceMs = 200L,
                                    hapticTier = HapticTier.TICK,
                                    interactionSource = addInteraction,
                                    onClick = { showReminderPicker = true }
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("detail_dialog_reminder_add"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AlarmAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.reminder_add),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }

                    Text(
                        text = formatCreatedTimeLabel(
                            (displayTask.createdAt?.toDate()?.time) ?: System.currentTimeMillis()
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeedbackPillButton(
                        onClick = { onEdit(displayTask) },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        elevation = 0.dp,
                        hapticTier = HapticTier.TICK,
                        modifier = Modifier.testTag("detail_dialog_edit_button"),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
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
                    FeedbackPillButton(
                        onClick = { onRequestDelete(displayTask) },
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        elevation = 0.dp,
                        hapticTier = HapticTier.REJECT,
                        modifier = Modifier.testTag("detail_dialog_delete_button"),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_delete),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    if (displayTask != null && onChangeReminder != null) {
        ReminderPickerGlassDialog(
            visible = showReminderPicker && task != null,
            currentMillis = displayTask.dueDateMillis,
            onSelectReminder = { millis -> onChangeReminder(displayTask, millis) },
            onDismiss = { showReminderPicker = false }
        )
    }
}

/**
 * Titleless, close-button-less reminder picker frosted dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderPickerGlassDialog(
    visible: Boolean,
    currentMillis: Long?,
    onSelectReminder: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val tonightMillis = remember(visible) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val tomorrowMorningMillis = remember(visible) {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val openCustomPicker: () -> Unit = {
        val base = Calendar.getInstance().apply {
            timeInMillis = if (currentMillis != null && currentMillis > now) currentMillis else now + 30L * 60_000L
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val picked = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth, hourOfDay, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        if (picked > System.currentTimeMillis()) {
                            onSelectReminder(picked)
                            onDismiss()
                        } else {
                            Toast.makeText(
                                context,
                                context.getString(R.string.reminder_past_warning),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    base.get(Calendar.HOUR_OF_DAY),
                    base.get(Calendar.MINUTE),
                    true
                ).show()
            },
            base.get(Calendar.YEAR),
            base.get(Calendar.MONTH),
            base.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.minDate = System.currentTimeMillis() - 1000L
        }.show()
    }

    FrostedGlassDialog(visible = visible, onDismiss = onDismiss) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        val presets = buildList {
            add(stringResource(R.string.reminder_in_10m) to (now + 10L * 60_000L))
            add(stringResource(R.string.reminder_in_1h) to (now + 60L * 60_000L))
            if (tonightMillis > now + 60_000L) {
                add(stringResource(R.string.reminder_tonight) to tonightMillis)
            }
            add(stringResource(R.string.reminder_tomorrow_morning) to tomorrowMorningMillis)
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (label, millis) ->
                FeedbackPillButton(
                    onClick = {
                        onSelectReminder(millis)
                        onDismiss()
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    elevation = 0.dp,
                    hapticTier = HapticTier.TICK,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedbackPillButton(
                onClick = openCustomPicker,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                elevation = 2.dp,
                hapticTier = HapticTier.CONFIRM,
                modifier = Modifier.testTag("reminder_custom_button"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.reminder_custom),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (currentMillis != null) {
                FeedbackPillButton(
                    onClick = {
                        onSelectReminder(null)
                        onDismiss()
                    },
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    elevation = 0.dp,
                    hapticTier = HapticTier.REJECT,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reminder_clear),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

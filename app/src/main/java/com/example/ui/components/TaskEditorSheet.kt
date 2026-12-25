package com.example.ui.components

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TaskDraft
import com.example.data.repository.TaskRepository
import com.example.reminders.NotificationHelper
import com.example.ui.theme.AppShapes
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * Frictionless borderless floating-island task editor bottom sheet.
 * - Delayed focus stabilization prevents keyboard jitter/drop on slide-in.
 * - Inline expandable one-tap alarm presets replace nested modal dialogs.
 * - Zero redundant title, zero '×' close button, adaptive wrapContentWidth pill actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    visible: Boolean,
    initialDraft: TaskDraft,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (TaskDraft) -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val reduceMotion = rememberReduceMotion()
    val isEditing = initialDraft.id != null

    var title by remember(visible, initialDraft) { mutableStateOf(initialDraft.title) }
    var reminderMillis by remember(visible, initialDraft) { mutableStateOf(initialDraft.dueDateMillis) }
    var showReminderPresets by remember(visible) { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                context.getString(R.string.notification_permission_denied),
                Toast.LENGTH_SHORT
            ).show()
        }
        showReminderPresets = true
    }

    val titleTooLong = title.length > TaskRepository.MAX_TITLE_LENGTH
    val canSubmit = title.trim().isNotEmpty() && !titleTooLong && !isSaving
    val focusRequester = remember { FocusRequester() }

    val submitCurrent: () -> Unit = {
        if (canSubmit) {
            keyboardController?.hide()
            onSubmit(
                initialDraft.copy(
                    title = title.trim(),
                    dueDateMillis = reminderMillis
                )
            )
        }
    }

    // Wait until the bottom sheet entrance settles before focusing & raising IME
    LaunchedEffect(visible) {
        if (visible) {
            delay(160L)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
            }
        }
    }

    val now = System.currentTimeMillis()
    val tonightMillis = remember(visible, showReminderPresets) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val tomorrowMorningMillis = remember(visible, showReminderPresets) {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val openCustomPicker: () -> Unit = {
        keyboardController?.hide()
        val base = Calendar.getInstance().apply {
            val cur = reminderMillis
            timeInMillis = if (cur != null && cur > now) cur else now + 30L * 60_000L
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
                            reminderMillis = picked
                            showReminderPresets = false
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

    FrostedGlassSheet(
        visible = visible,
        onDismiss = {
            keyboardController?.hide()
            onDismiss()
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Borderless floating-island text input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Input)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                        AppShapes.Input
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = { next ->
                        if (next.length <= TaskRepository.MAX_TITLE_LENGTH + 10) {
                            title = next
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    minLines = 2,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitCurrent() }
                    ),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.field_title_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("editor_title_input")
                )
            }

            if (titleTooLong) {
                Text(
                    text = stringResource(R.string.validation_title_long),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Reminder toggle chip + inline quick-preset drawer (zero nested modal)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val pillInteraction = remember { MutableInteractionSource() }
                    val hasReminder = reminderMillis != null
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .bouncyScale(pillInteraction, pressedScale = 0.96f)
                            .clip(AppShapes.Pill)
                            .background(
                                if (hasReminder) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                                AppShapes.Pill
                            )
                            .bouncyClickable(
                                debounceMs = 180L,
                                hapticTier = HapticTier.TICK,
                                interactionSource = pillInteraction,
                                onClick = {
                                    if (!showReminderPresets &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !NotificationHelper.hasNotificationPermission(context)
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        showReminderPresets = !showReminderPresets
                                    }
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("editor_reminder_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (hasReminder) Icons.Rounded.Alarm else Icons.Rounded.AlarmAdd,
                            contentDescription = null,
                            tint = if (hasReminder) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (reminderMillis != null) {
                                formatReminderLabel(reminderMillis!!, compact = false).first
                            } else {
                                stringResource(R.string.reminder_add)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (hasReminder) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (reminderMillis != null) {
                        FeedbackIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.reminder_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconSize = 18.dp,
                            onClick = { reminderMillis = null },
                            modifier = Modifier.testTag("editor_reminder_clear")
                        )
                    }
                }

                // Compact balanced action pills aligned cleanly
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeedbackPillButton(
                        onClick = {
                            keyboardController?.hide()
                            onDismiss()
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        elevation = 0.dp,
                        hapticTier = HapticTier.TICK,
                        modifier = Modifier.testTag("editor_cancel_button"),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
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
                        onClick = submitCurrent,
                        enabled = canSubmit,
                        elevation = 2.dp,
                        modifier = Modifier.testTag("editor_submit_button"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isEditing) R.string.action_save else R.string.action_create
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showReminderPresets,
                enter = if (reduceMotion) fadeIn(tween(0))
                else expandVertically(tween(190)) + fadeIn(tween(160)),
                exit = if (reduceMotion) fadeOut(tween(0))
                else shrinkVertically(tween(150)) + fadeOut(tween(120))
            ) {
                val presets = buildList {
                    add(stringResource(R.string.reminder_in_10m) to (now + 10L * 60_000L))
                    add(stringResource(R.string.reminder_in_1h) to (now + 60L * 60_000L))
                    if (tonightMillis > now + 60_000L) {
                        add(stringResource(R.string.reminder_tonight) to tonightMillis)
                    }
                    add(stringResource(R.string.reminder_tomorrow_morning) to tomorrowMorningMillis)
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (label, millis) ->
                        val chipInteraction = remember(label) { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .bouncyScale(chipInteraction, pressedScale = 0.95f)
                                .clip(AppShapes.FilterTab)
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                    AppShapes.FilterTab
                                )
                                .bouncyClickable(
                                    debounceMs = 150L,
                                    hapticTier = HapticTier.TICK,
                                    interactionSource = chipInteraction,
                                    onClick = {
                                        reminderMillis = millis
                                        showReminderPresets = false
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    val customInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .bouncyScale(customInteraction, pressedScale = 0.95f)
                            .clip(AppShapes.FilterTab)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                AppShapes.FilterTab
                            )
                            .bouncyClickable(
                                debounceMs = 180L,
                                hapticTier = HapticTier.CONFIRM,
                                interactionSource = customInteraction,
                                onClick = openCustomPicker
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("editor_reminder_custom_chip"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.reminder_custom),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

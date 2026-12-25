package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TodoTask
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeableTaskItem(
    task: TodoTask,
    isRevealed: Boolean,
    onRevealChange: (Boolean) -> Unit,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    onRequestReminder: (() -> Unit)? = null,
    onSwipeStart: () -> Unit = {}
) {
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val revealWidthPx = remember(density) { with(density) { 64.dp.toPx() } }
    val maxDragPx = revealWidthPx * 1.15f
    val offsetX = remember { Animatable(if (isRevealed) -revealWidthPx else 0f) }

    LaunchedEffect(isRevealed, reduceMotion) {
        val target = if (isRevealed) -revealWidthPx else 0f
        if (reduceMotion) {
            offsetX.snapTo(target)
        } else {
            offsetX.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
            )
        }
    }

    val revealProgress = (-offsetX.value / revealWidthPx).coerceIn(0f, 1f)
    val deleteInteraction = remember(task.id) { MutableInteractionSource() }
    val deleteDesc = stringResource(R.string.cd_delete)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Borderless, shadowless trailing delete icon pill
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(64.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (revealProgress > 0.04f) {
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(48.dp)
                        .testTag("task_swipe_delete_${task.id}")
                        .semantics { contentDescription = deleteDesc }
                        .graphicsLayer {
                            alpha = revealProgress
                            val scale = 0.72f + 0.28f * revealProgress
                            scaleX = scale
                            scaleY = scale
                        }
                        .bouncyScale(deleteInteraction, pressedScale = 0.88f)
                        .clip(AppShapes.IconButton)
                        .background(MaterialTheme.colorScheme.errorContainer, AppShapes.IconButton)
                        .bouncyClickable(
                            debounceMs = 260L,
                            hapticTier = HapticTier.REJECT,
                            interactionSource = deleteInteraction,
                            onClick = {
                                onRevealChange(false)
                                onRequestDelete()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        TaskItemCard(
            task = task,
            onToggleComplete = {
                if (isRevealed) {
                    onRevealChange(false)
                } else {
                    onToggleComplete()
                }
            },
            onClick = {
                if (isRevealed) {
                    onRevealChange(false)
                } else {
                    onClick()
                }
            },
            onEdit = onEdit,
            onRequestReminder = onRequestReminder,
            onRequestDelete = onRequestDelete,
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(task.id, revealWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            onSwipeStart()
                        },
                        onDragEnd = {
                            val shouldReveal = offsetX.value < -revealWidthPx * 0.4f
                            onRevealChange(shouldReveal)
                            scope.launch {
                                val target = if (shouldReveal) -revealWidthPx else 0f
                                if (reduceMotion) {
                                    offsetX.snapTo(target)
                                } else {
                                    offsetX.animateTo(
                                        targetValue = target,
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            val shouldReveal = offsetX.value < -revealWidthPx * 0.4f
                            onRevealChange(shouldReveal)
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = if (shouldReveal) -revealWidthPx else 0f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                                )
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            scope.launch {
                                val next = (offsetX.value + dragAmount).coerceIn(-maxDragPx, 0f)
                                offsetX.snapTo(next)
                            }
                        }
                    )
                }
        )
    }
}

/**
 * Pure floating-island task card: zero border, zero shadow, single-line title,
 * Rounded Material Symbols checkbox, tonal adaptive alarm capsule, and 3-dot overflow menu.
 */
@Composable
fun TaskItemCard(
    task: TodoTask,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    onRequestReminder: (() -> Unit)? = null,
    onRequestDelete: (() -> Unit)? = null
) {
    val semantic = LocalSemanticColors.current
    val reduceMotion = rememberReduceMotion()
    var menuExpanded by remember(task.id) { mutableStateOf(false) }

    val cardBg by animateColorAsState(
        targetValue = if (task.completed) {
            semantic.islandSurface.copy(alpha = 0.62f)
        } else {
            semantic.islandSurface
        },
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "cardBg"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (task.completed) 0.54f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "cardAlpha"
    )
    val checkTint by animateColorAsState(
        targetValue = if (task.completed) {
            semantic.completedCheck
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(if (reduceMotion) 0 else 160),
        label = "checkTint"
    )

    val completeDesc = stringResource(
        if (task.completed) R.string.cd_incomplete else R.string.cd_complete
    )
    val cardInteraction = remember(task.id) { MutableInteractionSource() }
    val checkInteraction = remember(task.id) { MutableInteractionSource() }

    val showOverflow = onEdit != null || onRequestReminder != null || onRequestDelete != null
    val editLabel = stringResource(R.string.cd_edit)
    val reminderLabelStr = stringResource(R.string.reminder_add)
    val toggleLabel = stringResource(
        if (task.completed) R.string.cd_incomplete else R.string.cd_complete
    )
    val deleteLabel = stringResource(R.string.action_delete)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_item_card_${task.id}")
            .bouncyScale(cardInteraction, pressedScale = 0.985f)
            .clip(AppShapes.Card)
            .background(cardBg, AppShapes.Card)
            .bouncyClickable(
                debounceMs = 260L,
                hapticTier = HapticTier.NONE,
                interactionSource = cardInteraction,
                onClick = onClick
            )
            .padding(start = 6.dp, end = if (showOverflow) 4.dp else 18.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 48dp bounded circular touch target checkbox (zero border!)
        Box(
            modifier = Modifier
                .size(48.dp)
                .testTag("task_checkbox_${task.id}")
                .semantics { contentDescription = completeDesc }
                .bouncyScale(checkInteraction, pressedScale = 0.88f)
                .clip(AppShapes.IconButton)
                .bouncyClickable(
                    debounceMs = 180L,
                    hapticTier = HapticTier.CONFIRM,
                    role = Role.Checkbox,
                    interactionSource = checkInteraction,
                    onClick = onToggleComplete
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (task.completed) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.RadioButtonUnchecked
                },
                contentDescription = null,
                tint = checkTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = task.title,
            style = MaterialTheme.typography.titleMedium.copy(
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = contentAlpha }
                .padding(vertical = 8.dp)
        )

        val reminderMillis = task.dueDateMillis
        if (reminderMillis != null && !task.completed) {
            val (label, isPast) = formatReminderLabel(reminderMillis, compact = true)
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .background(
                        if (isPast) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        AppShapes.Pill
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = if (isPast) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isPast) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (showOverflow) {
            Box {
                FeedbackIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                    iconSize = 20.dp,
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("task_more_${task.id}")
                )
                val actions = buildList {
                    if (onEdit != null) {
                        add(OverflowMenuAction(Icons.Rounded.EditNote, editLabel, onClick = onEdit))
                    }
                    if (onRequestReminder != null && !task.completed) {
                        add(OverflowMenuAction(Icons.Rounded.Alarm, reminderLabelStr, onClick = onRequestReminder))
                    }
                    add(
                        OverflowMenuAction(
                            icon = if (task.completed) Icons.Rounded.RadioButtonUnchecked else Icons.Rounded.CheckCircle,
                            label = toggleLabel,
                            onClick = onToggleComplete
                        )
                    )
                    if (onRequestDelete != null) {
                        add(
                            OverflowMenuAction(
                                icon = Icons.Rounded.DeleteOutline,
                                label = deleteLabel,
                                isDestructive = true,
                                onClick = onRequestDelete
                            )
                        )
                    }
                }
                ItemOverflowMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    actions = actions
                )
            }
        }
    }
}

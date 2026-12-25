package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.TaskSort
import com.example.domain.TaskDomain
import com.example.ui.theme.LocalSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun TaskCategory.icon(): ImageVector = when (this) {
    TaskCategory.INBOX -> Icons.Rounded.Inbox
    TaskCategory.WORK -> Icons.Rounded.WorkOutline
    TaskCategory.PERSONAL -> Icons.Rounded.PersonOutline
    TaskCategory.ERRANDS -> Icons.Rounded.ShoppingBag
    TaskCategory.HEALTH -> Icons.Rounded.FavoriteBorder
}

@Composable
fun TaskCategory.label(): String = stringResource(
    when (this) {
        TaskCategory.INBOX -> R.string.cat_inbox
        TaskCategory.WORK -> R.string.cat_work
        TaskCategory.PERSONAL -> R.string.cat_personal
        TaskCategory.ERRANDS -> R.string.cat_errands
        TaskCategory.HEALTH -> R.string.cat_health
    }
)

@Composable
fun TaskPriority.label(): String = stringResource(
    when (this) {
        TaskPriority.LOW -> R.string.priority_low
        TaskPriority.MEDIUM -> R.string.priority_medium
        TaskPriority.HIGH -> R.string.priority_high
    }
)

@Composable
fun TaskPriority.color(): Color {
    val semantic = LocalSemanticColors.current
    return when (this) {
        TaskPriority.LOW -> semantic.priorityLow
        TaskPriority.MEDIUM -> semantic.priorityMedium
        TaskPriority.HIGH -> semantic.priorityHigh
    }
}

@Composable
fun TaskSort.label(): String = stringResource(
    when (this) {
        TaskSort.SMART -> R.string.sort_smart
        TaskSort.DUE_DATE -> R.string.sort_due_date
        TaskSort.PRIORITY -> R.string.sort_priority
        TaskSort.NEWEST -> R.string.sort_newest
    }
)

@Composable
fun formatDueDateLabel(dueMillis: Long): Pair<String, Boolean> {
    val now = System.currentTimeMillis()
    return when {
        TaskDomain.isOverdue(dueMillis, now) -> {
            val fmt = SimpleDateFormat("M/d", Locale.getDefault())
            "${stringResource(R.string.due_overdue)} ${fmt.format(Date(dueMillis))}" to true
        }
        TaskDomain.isSameDay(dueMillis, now) -> stringResource(R.string.due_today) to false
        TaskDomain.isSameDay(dueMillis, TaskDomain.startOfDayMillis(1, now)) ->
            stringResource(R.string.due_tomorrow) to false
        else -> {
            val fmt = SimpleDateFormat("M月d日", Locale.getDefault())
            fmt.format(Date(dueMillis)) to false
        }
    }
}

fun formatTimestamp(millis: Long): String {
    val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    return fmt.format(Date(millis))
}

@Composable
fun formatCreatedTimeLabel(millis: Long): String {
    val now = System.currentTimeMillis()
    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    val dateFmt = SimpleDateFormat("M月d日 HH:mm", Locale.getDefault())
    val yearFmt = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.getDefault())
    val calNow = java.util.Calendar.getInstance().apply { timeInMillis = now }
    val calTarget = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return when {
        TaskDomain.isSameDay(millis, now) ->
            stringResource(R.string.detail_created_today, timeFmt.format(Date(millis)))
        TaskDomain.isSameDay(millis, TaskDomain.startOfDayMillis(-1, now)) ->
            stringResource(R.string.detail_created_yesterday, timeFmt.format(Date(millis)))
        calNow.get(java.util.Calendar.YEAR) == calTarget.get(java.util.Calendar.YEAR) ->
            stringResource(R.string.detail_created_date, dateFmt.format(Date(millis)))
        else ->
            stringResource(R.string.detail_created_date, yearFmt.format(Date(millis)))
    }
}

@Composable
fun formatReminderLabel(reminderMillis: Long, compact: Boolean = false): Pair<String, Boolean> {
    val now = System.currentTimeMillis()
    val isPast = reminderMillis <= now
    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    val dateFmt = SimpleDateFormat("M/d HH:mm", Locale.getDefault())
    val label = when {
        TaskDomain.isSameDay(reminderMillis, now) ->
            if (compact) timeFmt.format(Date(reminderMillis))
            else "${stringResource(R.string.due_today)} ${timeFmt.format(Date(reminderMillis))}"
        TaskDomain.isSameDay(reminderMillis, TaskDomain.startOfDayMillis(1, now)) ->
            if (compact) "${stringResource(R.string.due_tomorrow)} ${timeFmt.format(Date(reminderMillis))}"
            else "${stringResource(R.string.due_tomorrow)} ${timeFmt.format(Date(reminderMillis))}"
        else -> dateFmt.format(Date(reminderMillis))
    }
    return label to isPast
}

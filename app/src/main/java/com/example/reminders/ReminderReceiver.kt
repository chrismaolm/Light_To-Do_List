package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.data.local.LocalTaskStore
import com.example.data.repository.TaskRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(NotificationHelper.EXTRA_TASK_ID).orEmpty()
        val title = intent.getStringExtra(NotificationHelper.EXTRA_TASK_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.app_name)
        if (taskId.isBlank()) return

        when (intent.action) {
            NotificationHelper.ACTION_TRIGGER_REMINDER -> {
                val triggerAt = intent.getLongExtra(
                    NotificationHelper.EXTRA_TRIGGER_AT,
                    System.currentTimeMillis()
                )
                ReminderScheduler.removeFiredEntry(context, taskId)
                NotificationHelper.showReminderNotification(
                    context = context,
                    taskId = taskId,
                    title = title,
                    triggerAtMillis = triggerAt
                )
            }

            NotificationHelper.ACTION_SNOOZE_TASK -> {
                NotificationHelper.cancelNotification(context, taskId)
                val nextTrigger = System.currentTimeMillis() + SNOOZE_DURATION_MS
                ReminderScheduler.schedule(context, taskId, title, nextTrigger)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val user = Firebase.auth.currentUser
                        if (user == null || taskId.startsWith("local_")) {
                            LocalTaskStore(context.applicationContext).updateReminderTime(taskId, nextTrigger)
                        } else {
                            val dbId = context.getString(R.string.firestore_database_id)
                            val repo = TaskRepository(FirebaseFirestore.getInstance(dbId))
                            repo.updateReminderTime(user.uid, taskId, nextTrigger)
                        }
                    } catch (_: Exception) {
                        // Alarm is already rescheduled even if background store sync fails
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            NotificationHelper.ACTION_COMPLETE_TASK -> {
                NotificationHelper.cancelNotification(context, taskId)
                ReminderScheduler.cancel(context, taskId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val user = Firebase.auth.currentUser
                        if (user == null || taskId.startsWith("local_")) {
                            LocalTaskStore(context.applicationContext).toggleCompleted(taskId, true)
                        } else {
                            val dbId = context.getString(R.string.firestore_database_id)
                            val repo = TaskRepository(FirebaseFirestore.getInstance(dbId))
                            repo.toggleCompleted(user.uid, taskId, true)
                        }
                    } catch (_: Exception) {
                        // Gracefully ignore background completion failure
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private companion object {
        const val SNOOZE_DURATION_MS = 10L * 60L * 1000L
    }
}

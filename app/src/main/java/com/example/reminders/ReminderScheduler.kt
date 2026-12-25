package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.model.TodoTask
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StoredReminder(
    val taskId: String,
    val title: String,
    val triggerAtMillis: Long
)

object ReminderScheduler {

    private const val STORE_FILE = "scheduled_reminders.json"
    private val lock = Any()

    fun schedule(
        context: Context,
        taskId: String,
        title: String,
        triggerAtMillis: Long
    ) {
        if (taskId.isBlank() || triggerAtMillis <= System.currentTimeMillis()) {
            cancel(context, taskId)
            return
        }
        val appContext = context.applicationContext
        NotificationHelper.ensureChannel(appContext)
        saveEntry(appContext, StoredReminder(taskId, title, triggerAtMillis))
        scheduleSystemAlarm(appContext, taskId, title, triggerAtMillis)
    }

    fun cancel(context: Context, taskId: String) {
        if (taskId.isBlank()) return
        val appContext = context.applicationContext
        removeEntry(appContext, taskId)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val intent = buildTriggerIntent(appContext, taskId, "", 0L)
        val pending = PendingIntent.getBroadcast(
            appContext,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager?.cancel(pending)
        NotificationHelper.cancelNotification(appContext, taskId)
    }

    fun reconcile(context: Context, tasks: List<TodoTask>) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val desired = tasks
            .filter { !it.completed && it.id.isNotBlank() && (it.dueDateMillis ?: 0L) > now }
            .associate {
                it.id to StoredReminder(
                    taskId = it.id,
                    title = it.title,
                    triggerAtMillis = it.dueDateMillis!!
                )
            }

        val previous = readAll(appContext)
        previous.forEach { entry ->
            if (!desired.containsKey(entry.taskId)) {
                cancel(appContext, entry.taskId)
            }
        }
        desired.values.forEach { entry ->
            val old = previous.firstOrNull { it.taskId == entry.taskId }
            if (old == null || old.triggerAtMillis != entry.triggerAtMillis || old.title != entry.title) {
                schedule(appContext, entry.taskId, entry.title, entry.triggerAtMillis)
            }
        }
    }

    fun rescheduleAllFromDisk(context: Context) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val entries = readAll(appContext)
        val valid = entries.filter { it.triggerAtMillis > now }
        writeAll(appContext, valid)
        valid.forEach { entry ->
            scheduleSystemAlarm(appContext, entry.taskId, entry.title, entry.triggerAtMillis)
        }
    }

    fun removeFiredEntry(context: Context, taskId: String) {
        removeEntry(context.applicationContext, taskId)
    }

    private fun scheduleSystemAlarm(
        context: Context,
        taskId: String,
        title: String,
        triggerAtMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            buildTriggerIntent(context, taskId, title, triggerAtMillis),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canUseExact) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    taskId.hashCode() xor 0x303,
                    Intent(context, MainActivity::class.java).apply {
                        putExtra(NotificationHelper.EXTRA_TASK_ID, taskId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                    pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pending
            )
        }
    }

    private fun buildTriggerIntent(
        context: Context,
        taskId: String,
        title: String,
        triggerAtMillis: Long
    ): Intent = Intent(context, ReminderReceiver::class.java).apply {
        action = NotificationHelper.ACTION_TRIGGER_REMINDER
        putExtra(NotificationHelper.EXTRA_TASK_ID, taskId)
        putExtra(NotificationHelper.EXTRA_TASK_TITLE, title)
        putExtra(NotificationHelper.EXTRA_TRIGGER_AT, triggerAtMillis)
    }

    private fun storeFile(context: Context): File = File(context.filesDir, STORE_FILE)

    private fun saveEntry(context: Context, entry: StoredReminder) {
        synchronized(lock) {
            val updated = readAllUnsafe(context)
                .filterNot { it.taskId == entry.taskId } + entry
            writeAllUnsafe(context, updated)
        }
    }

    private fun removeEntry(context: Context, taskId: String) {
        synchronized(lock) {
            val updated = readAllUnsafe(context).filterNot { it.taskId == taskId }
            writeAllUnsafe(context, updated)
        }
    }

    private fun readAll(context: Context): List<StoredReminder> = synchronized(lock) {
        readAllUnsafe(context)
    }

    private fun writeAll(context: Context, entries: List<StoredReminder>) = synchronized(lock) {
        writeAllUnsafe(context, entries)
    }

    private fun readAllUnsafe(context: Context): List<StoredReminder> {
        val file = storeFile(context)
        if (!file.exists()) return emptyList()
        return try {
            val raw = file.readText()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("taskId")
                    val title = obj.optString("title")
                    val trigger = obj.optLong("triggerAtMillis", 0L)
                    if (id.isNotBlank() && trigger > 0L) {
                        add(StoredReminder(id, title, trigger))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeAllUnsafe(context: Context, entries: List<StoredReminder>) {
        try {
            val arr = JSONArray()
            entries.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("taskId", entry.taskId)
                        put("title", entry.title)
                        put("triggerAtMillis", entry.triggerAtMillis)
                    }
                )
            }
            storeFile(context).writeText(arr.toString())
        } catch (_: Exception) {
            // Keep running cleanly if disk write fails
        }
    }
}

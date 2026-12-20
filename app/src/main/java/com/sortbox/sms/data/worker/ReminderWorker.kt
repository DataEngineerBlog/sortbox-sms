package com.sortbox.sms.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.data.notification.NotificationHelper
import java.util.concurrent.TimeUnit

/**
 * Checks upcoming bill due dates, travel alerts, and custom reminders every 3 hours
 * using WorkManager — zero USE_EXACT_ALARM permission required!
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SortBoxApplication ?: return Result.failure()
        val now = System.currentTimeMillis()
        val windowEnd = now + 24L * 3600_000L
        val pending = app.database.reminderDao().getPendingToNotify(now - 3600_000L, windowEnd)

        pending.forEach { reminder ->
            NotificationHelper.showReminderNotification(applicationContext, reminder)
            app.database.reminderDao().markNotified(reminder.id, now)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "sortbox_reminder_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

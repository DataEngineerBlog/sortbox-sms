package com.sortbox.sms.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.core.compliance.DefaultSmsManager
import com.sortbox.sms.data.notification.NotificationHelper
import java.util.concurrent.TimeUnit

class ScheduledSmsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val scheduledId = inputData.getLong(KEY_SCHEDULED_ID, -1L)
        if (scheduledId <= 0L) return Result.failure()

        val app = applicationContext as? SortBoxApplication ?: return Result.failure()
        val scheduled = app.database.scheduledMessageDao().getById(scheduledId)
            ?: return Result.success()
        if (scheduled.status != "PENDING") return Result.success()

        if (!DefaultSmsManager.isDefaultSmsApp(applicationContext)) {
            app.database.scheduledMessageDao().updateStatus(scheduledId, "FAILED")
            NotificationHelper.showScheduledStatusNotification(applicationContext, scheduled.recipientName, false)
            return Result.failure()
        }

        return try {
            val (_, sentOk) = app.repository.sendNewMessageWithStatus(
                recipientAddress = scheduled.recipientAddress,
                body = scheduled.body,
                existingThreadId = scheduled.threadId.takeIf { it > 0 },
                subscriptionId = scheduled.subscriptionId
            )
            if (sentOk) {
                app.database.scheduledMessageDao().updateStatus(scheduledId, "SENT")
                NotificationHelper.showScheduledStatusNotification(applicationContext, scheduled.recipientName, true)
                Result.success()
            } else {
                app.database.scheduledMessageDao().updateStatus(scheduledId, "FAILED")
                NotificationHelper.showScheduledStatusNotification(applicationContext, scheduled.recipientName, false)
                Result.failure()
            }
        } catch (_: Exception) {
            app.database.scheduledMessageDao().updateStatus(scheduledId, "FAILED")
            NotificationHelper.showScheduledStatusNotification(applicationContext, scheduled.recipientName, false)
            Result.failure()
        }
    }

    companion object {
        private const val KEY_SCHEDULED_ID = "scheduled_id"

        fun enqueue(context: Context, scheduledId: Long, sendAtMillis: Long): String {
            val delay = (sendAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val request = OneTimeWorkRequestBuilder<ScheduledSmsWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(Data.Builder().putLong(KEY_SCHEDULED_ID, scheduledId).build())
                .build()
            WorkManager.getInstance(context).enqueue(request)
            return request.id.toString()
        }

        fun cancel(context: Context, workRequestId: String?) {
            if (workRequestId.isNullOrBlank()) return
            runCatching {
                WorkManager.getInstance(context).cancelWorkById(java.util.UUID.fromString(workRequestId))
            }
        }
    }
}

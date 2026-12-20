package com.sortbox.sms.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.core.compliance.DefaultSmsManager
import com.sortbox.sms.core.model.AutoDeleteWindow
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Automatically deletes old OTPs and Promotions according to user-selected rules,
 * matching Microsoft SMS Organizer's signature inbox hygiene feature.
 * Uses WorkManager (battery-friendly & Play Store policy compliant).
 */
class AutoDeleteWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SortBoxApplication ?: return Result.failure()
        if (!DefaultSmsManager.isDefaultSmsApp(applicationContext)) return Result.success()

        val settings = app.userPreferences.settingsFlow.first()
        val now = System.currentTimeMillis()
        val idsToDelete = mutableSetOf<Long>()

        if (settings.autoDeleteOtp != AutoDeleteWindow.NEVER) {
            val cutoff = now - settings.autoDeleteOtp.days * 24L * 3600_000L
            val expiredOtps = app.database.messageDao().getExpiredOtps(
                cutoffMillis = cutoff,
                protectStarred = settings.protectStarredFromAutoDelete
            )
            idsToDelete.addAll(expiredOtps.map { it.localId })
        }

        if (settings.autoDeletePromo != AutoDeleteWindow.NEVER) {
            val cutoff = now - settings.autoDeletePromo.days * 24L * 3600_000L
            val expiredPromos = app.database.messageDao().getExpiredPromotions(
                cutoffMillis = cutoff,
                protectStarred = settings.protectStarredFromAutoDelete
            )
            idsToDelete.addAll(expiredPromos.map { it.localId })
        }

        idsToDelete.forEach { localId ->
            app.repository.deleteMessage(localId)
        }
        app.userPreferences.setLastAutoDeleteTimestamp(now)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "sortbox_auto_delete_daily"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AutoDeleteWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

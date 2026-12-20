package com.sortbox.sms.data.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.sortbox.sms.MainActivity
import com.sortbox.sms.R
import com.sortbox.sms.core.compliance.PermissionManager
import com.sortbox.sms.core.database.MessageEntity
import com.sortbox.sms.core.database.ReminderEntity
import com.sortbox.sms.core.database.ThreadEntity
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.preferences.UserSettings
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.data.receiver.NotificationActionReceiver

object NotificationHelper {
    const val CHANNEL_PERSONAL = "channel_personal"
    const val CHANNEL_TRANSACTIONS = "channel_transactions"
    const val CHANNEL_OTP = "channel_otp"
    const val CHANNEL_PROMOTIONS = "channel_promotions"
    const val CHANNEL_REMINDERS = "channel_reminders"
    const val CHANNEL_SCHEDULED = "channel_scheduled"

    const val KEY_DIRECT_REPLY = "key_direct_reply"
    const val EXTRA_OPEN_THREAD_ID = "extra_open_thread_id"
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_PERSONAL,
                context.getString(R.string.channel_personal),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_personal_desc)
            },
            NotificationChannel(
                CHANNEL_OTP,
                context.getString(R.string.channel_otp),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_otp_desc)
            },
            NotificationChannel(
                CHANNEL_TRANSACTIONS,
                context.getString(R.string.channel_transactions),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_transactions_desc)
            },
            NotificationChannel(
                CHANNEL_PROMOTIONS,
                context.getString(R.string.channel_promotions),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_promotions_desc)
                setSound(null, null)
                enableVibration(false)
            },
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_reminders_desc)
            },
            NotificationChannel(
                CHANNEL_SCHEDULED,
                context.getString(R.string.channel_scheduled),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_scheduled_desc)
            }
        )
        nm.createNotificationChannels(channels)
    }

    fun showIncomingSmsNotification(
        context: Context,
        message: MessageEntity,
        thread: ThreadEntity,
        settings: UserSettings
    ) {
        if (!PermissionManager.hasNotificationPermission(context)) return
        if (thread.isBlocked || thread.isMuted) return
        if (thread.category == SmsCategory.PROMOTIONS && settings.mutePromotionsNotifications) return

        val channelId = when {
            message.isOtp -> CHANNEL_OTP
            thread.category == SmsCategory.PERSONAL -> CHANNEL_PERSONAL
            thread.category == SmsCategory.TRANSACTIONS -> CHANNEL_TRANSACTIONS
            else -> CHANNEL_PROMOTIONS
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_THREAD_ID, thread.threadId)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentPi = PendingIntent.getActivity(context, thread.threadId.toInt(), openIntent, piFlags)

        val title = if (message.isOtp && !message.otpCode.isNullOrBlank()) {
            "${thread.displayName} · OTP ${message.otpCode}"
        } else {
            thread.displayName
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(
                if (settings.hideContentOnLockScreen) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setPublicVersion(
                NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_stat_sms)
                    .setContentTitle(thread.displayName)
                    .setContentText("New message")
                    .build()
            )

        // 1-tap Copy OTP action
        if (message.isOtp && !message.otpCode.isNullOrBlank()) {
            val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COPY_OTP
                data = android.net.Uri.parse("sortbox://notif/copy/${thread.threadId}")
                putExtra(NotificationActionReceiver.EXTRA_OTP, message.otpCode)
                putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, thread.threadId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationIdForThread(thread.threadId))
            }
            val copyPi = PendingIntent.getBroadcast(
                context,
                (thread.threadId and 0x3FFFFFFF).toInt(),
                copyIntent,
                piFlags
            )
            builder.addAction(0, "Copy OTP", copyPi)
        }

        // Mark as Read action
        val readIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_READ
            data = android.net.Uri.parse("sortbox://notif/read/${thread.threadId}")
            putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, thread.threadId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationIdForThread(thread.threadId))
        }
        builder.addAction(
            0,
            "Mark read",
            PendingIntent.getBroadcast(context, (thread.threadId and 0x3FFFFFFF).toInt(), readIntent, piFlags)
        )

        // Inline Direct Reply for Personal messages
        if (thread.category == SmsCategory.PERSONAL) {
            val remoteInput = RemoteInput.Builder(KEY_DIRECT_REPLY)
                .setLabel("Reply")
                .build()
            val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DIRECT_REPLY
                data = android.net.Uri.parse("sortbox://notif/reply/${thread.threadId}")
                putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, thread.threadId)
                putExtra(NotificationActionReceiver.EXTRA_ADDRESS, thread.address)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationIdForThread(thread.threadId))
            }
            val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val replyPi = PendingIntent.getBroadcast(
                context,
                (thread.threadId and 0x3FFFFFFF).toInt(),
                replyIntent,
                replyFlags
            )
            val replyAction = NotificationCompat.Action.Builder(0, "Reply", replyPi)
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .build()
            builder.addAction(replyAction)
        } else if (message.isOtp) {
            val deleteIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DELETE_MESSAGE
                data = android.net.Uri.parse("sortbox://notif/del/${message.localId}")
                putExtra(NotificationActionReceiver.EXTRA_MESSAGE_LOCAL_ID, message.localId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationIdForThread(thread.threadId))
            }
            builder.addAction(
                0,
                "Delete",
                PendingIntent.getBroadcast(context, (message.localId and 0x3FFFFFFF).toInt(), deleteIntent, piFlags)
            )
        }

        try {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForThread(thread.threadId), builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun showReminderNotification(context: Context, reminder: ReminderEntity) {
        if (!PermissionManager.hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (reminder.threadId != null && reminder.threadId > 0L) {
                putExtra(EXTRA_OPEN_THREAD_ID, reminder.threadId)
            } else {
                putExtra(EXTRA_OPEN_TAB, 1) // Reminders top tab
            }
        }
        val pi = PendingIntent.getActivity(
            context,
            (50_000 + reminder.id).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val content = buildString {
            append(reminder.subtitle)
            reminder.amount?.let { append(" · ${Formatters.formatCurrency(it, reminder.currency)}") }
            append(" · Due ${Formatters.formatShortDate(reminder.dueAtMillis)}")
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle("${reminder.type.label}: ${reminder.title}")
            .setContentText(content)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((50_000 + reminder.id).toInt(), notif)
        } catch (_: SecurityException) {
        }
    }

    fun showScheduledStatusNotification(context: Context, recipientName: String, success: Boolean) {
        if (!PermissionManager.hasNotificationPermission(context)) return
        val notif = NotificationCompat.Builder(context, CHANNEL_SCHEDULED)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(if (success) "Scheduled SMS sent" else "Scheduled SMS failed")
            .setContentText(if (success) "Message sent to $recipientName" else "Tap to review message for $recipientName")
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() and 0x7FFF).toInt(), notif)
        } catch (_: SecurityException) {
        }
    }

    fun cancelThreadNotification(context: Context, threadId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdForThread(threadId))
    }

    private fun notificationIdForThread(threadId: Long): Int =
        (10_000 + (threadId % 30_000)).toInt()
}

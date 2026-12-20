package com.sortbox.sms.data.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.data.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val app = context.applicationContext as? SortBoxApplication ?: return

        when (intent.action) {
            ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(EXTRA_OTP) ?: return
                val cb = context.getSystemService(ClipboardManager::class.java)
                cb?.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                Toast.makeText(context, "OTP $otp copied", Toast.LENGTH_SHORT).show()
                if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId)
            }

            ACTION_MARK_READ -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (threadId > 0) app.repository.markThreadsRead(listOf(threadId))
                        if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId)
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_DELETE_MESSAGE -> {
                val localId = intent.getLongExtra(EXTRA_MESSAGE_LOCAL_ID, -1L)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (localId > 0) app.repository.deleteMessage(localId)
                        if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId)
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_DIRECT_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(NotificationHelper.KEY_DIRECT_REPLY)
                    ?.toString()
                    ?.trim()
                val address = intent.getStringExtra(EXTRA_ADDRESS)
                if (replyText.isNullOrEmpty() || address.isNullOrEmpty()) return

                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.repository.sendNewMessage(
                            recipientAddress = address,
                            body = replyText,
                            existingThreadId = threadId.takeIf { it > 0 }
                        )
                        if (threadId > 0) app.repository.markThreadsRead(listOf(threadId))
                        if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "com.sortbox.sms.ACTION_COPY_OTP"
        const val ACTION_MARK_READ = "com.sortbox.sms.ACTION_MARK_READ"
        const val ACTION_DELETE_MESSAGE = "com.sortbox.sms.ACTION_DELETE_MESSAGE"
        const val ACTION_DIRECT_REPLY = "com.sortbox.sms.ACTION_DIRECT_REPLY"

        const val EXTRA_OTP = "extra_otp"
        const val EXTRA_THREAD_ID = "extra_thread_id"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_MESSAGE_LOCAL_ID = "extra_message_local_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}

package com.sortbox.sms.data.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.core.model.DeliveryStatus
import com.sortbox.sms.core.model.MessageType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsSentStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val localId = intent.getLongExtra(EXTRA_LOCAL_ID, -1L)
        val isLastPart = intent.getBooleanExtra(EXTRA_IS_LAST_PART, true)
        if (localId <= 0L || !isLastPart) return

        val app = context.applicationContext as? SortBoxApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_SMS_SENT -> {
                        if (resultCode == Activity.RESULT_OK) {
                            app.database.messageDao().updateDeliveryStatus(
                                localId,
                                DeliveryStatus.SENT,
                                MessageType.SENT
                            )
                        } else {
                            app.database.messageDao().updateDeliveryStatus(
                                localId,
                                DeliveryStatus.FAILED,
                                MessageType.FAILED
                            )
                            app.database.messageDao().getByLocalId(localId)?.let { msg ->
                                app.repository.telephony.updateSmsType(
                                    msg.systemSmsId,
                                    android.provider.Telephony.Sms.MESSAGE_TYPE_FAILED
                                )
                            }
                        }
                    }

                    ACTION_SMS_DELIVERED -> {
                        if (resultCode == Activity.RESULT_OK) {
                            app.database.messageDao().updateDeliveryStatus(
                                localId,
                                DeliveryStatus.DELIVERED,
                                MessageType.SENT
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.sortbox.sms.ACTION_SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.sortbox.sms.ACTION_SMS_DELIVERED"
        const val EXTRA_LOCAL_ID = "extra_local_id"
        const val EXTRA_IS_LAST_PART = "extra_is_last_part"
    }
}

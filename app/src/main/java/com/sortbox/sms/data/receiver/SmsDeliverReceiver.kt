package com.sortbox.sms.data.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.sortbox.sms.SortBoxApplication
import com.sortbox.sms.data.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Required Default SMS Handler BroadcastReceiver for incoming SMS messages.
 * Processes messages 100% on-device.
 */
class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val address = messages.firstOrNull()?.displayOriginatingAddress
            ?: messages.firstOrNull()?.originatingAddress
            ?: "Unknown"
        val body = messages.joinToString(separator = "") { it.displayMessageBody ?: "" }
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
        val subId = intent.getIntExtra("subscription", -1)

        val pendingResult = goAsync()
        val app = context.applicationContext as? SortBoxApplication ?: run {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (savedMessage, thread) = app.repository.ingestIncomingSms(
                    address = address,
                    body = body,
                    timestampMillis = timestamp,
                    subscriptionId = subId
                )
                val settings = app.userPreferences.settingsFlow.first()
                NotificationHelper.showIncomingSmsNotification(context, savedMessage, thread, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

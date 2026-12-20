package com.sortbox.sms.data.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.sortbox.sms.SortBoxApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Required Default SMS Handler BroadcastReceiver for incoming MMS/WAP Push intents.
 * Logs a lightweight local placeholder entry so incoming MMS alerts are never silently dropped.
 */
class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? SortBoxApplication ?: run {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.ingestIncomingSms(
                    address = "MMS Message",
                    body = "Multimedia message received (MMS preview is limited in this release).",
                    timestampMillis = System.currentTimeMillis()
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

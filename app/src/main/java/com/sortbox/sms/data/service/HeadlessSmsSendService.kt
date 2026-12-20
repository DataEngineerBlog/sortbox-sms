package com.sortbox.sms.data.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.telephony.TelephonyManager
import com.sortbox.sms.SortBoxApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Required Default SMS Handler Service for quick "Respond via SMS" from incoming call UI.
 */
class HeadlessSmsSendService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != TelephonyManager.ACTION_RESPOND_VIA_MESSAGE) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val recipient = intent.data?.schemeSpecificPart?.trim()
        val message = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()

        if (!recipient.isNullOrEmpty() && !message.isNullOrEmpty()) {
            val app = applicationContext as? SortBoxApplication
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app?.repository?.sendNewMessage(recipient, message)
                } finally {
                    stopSelf(startId)
                }
            }
        } else {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
}

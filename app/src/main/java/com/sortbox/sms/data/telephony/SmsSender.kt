package com.sortbox.sms.data.telephony

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import com.sortbox.sms.core.compliance.PermissionManager
import com.sortbox.sms.core.model.SimInfo
import com.sortbox.sms.data.receiver.SmsSentStatusReceiver

class SmsSender(private val context: Context) {

    @SuppressLint("MissingPermission")
    fun getActiveSims(): List<SimInfo> {
        if (!PermissionManager.hasReadPhoneState(context)) return emptyList()
        return try {
            val sm = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
            val list = sm.activeSubscriptionInfoList ?: return emptyList()
            list.map { info ->
                SimInfo(
                    subscriptionId = info.subscriptionId,
                    slotIndex = info.simSlotIndex,
                    displayName = info.displayName?.toString()?.takeIf { it.isNotBlank() }
                        ?: "SIM ${info.simSlotIndex + 1}",
                    carrierName = info.carrierName?.toString() ?: "",
                    phoneNumber = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching { sm.getPhoneNumber(info.subscriptionId) }.getOrNull()
                    } else {
                        @Suppress("DEPRECATION")
                        info.number
                    }
                )
            }.sortedBy { it.slotIndex }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun sendSms(
        recipient: String,
        body: String,
        localMessageId: Long,
        subscriptionId: Int = -1
    ): Boolean {
        if (!PermissionManager.hasSendSms(context)) return false
        return try {
            val smsManager = resolveSmsManager(subscriptionId)
            val parts = smsManager.divideMessage(body)

            val sentFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val sentIntents = ArrayList<PendingIntent>()
            val deliveryIntents = ArrayList<PendingIntent>()

            for (i in parts.indices) {
                val requestCode = ((localMessageId * 10 + i) and 0x3FFFFFFF).toInt()
                val sentIntent = Intent(context, SmsSentStatusReceiver::class.java).apply {
                    action = SmsSentStatusReceiver.ACTION_SMS_SENT
                    data = android.net.Uri.parse("sortbox://sent/$localMessageId/$i")
                    putExtra(SmsSentStatusReceiver.EXTRA_LOCAL_ID, localMessageId)
                    putExtra(SmsSentStatusReceiver.EXTRA_IS_LAST_PART, i == parts.lastIndex)
                }
                val deliveredIntent = Intent(context, SmsSentStatusReceiver::class.java).apply {
                    action = SmsSentStatusReceiver.ACTION_SMS_DELIVERED
                    data = android.net.Uri.parse("sortbox://delivered/$localMessageId/$i")
                    putExtra(SmsSentStatusReceiver.EXTRA_LOCAL_ID, localMessageId)
                    putExtra(SmsSentStatusReceiver.EXTRA_IS_LAST_PART, i == parts.lastIndex)
                }
                sentIntents.add(PendingIntent.getBroadcast(context, requestCode, sentIntent, sentFlags))
                deliveryIntents.add(PendingIntent.getBroadcast(context, requestCode, deliveredIntent, sentFlags))
            }

            if (parts.size == 1) {
                smsManager.sendTextMessage(recipient, null, parts[0], sentIntents[0], deliveryIntents[0])
            } else {
                smsManager.sendMultipartTextMessage(recipient, null, parts, sentIntents, deliveryIntents)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveSmsManager(subscriptionId: Int): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (subscriptionId >= 0) {
                context.getSystemService(SmsManager::class.java).createForSubscriptionId(subscriptionId)
            } else {
                context.getSystemService(SmsManager::class.java)
            }
        } else {
            if (subscriptionId >= 0) {
                SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            } else {
                SmsManager.getDefault()
            }
        }
    }
}

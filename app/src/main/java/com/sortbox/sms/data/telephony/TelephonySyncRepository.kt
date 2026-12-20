package com.sortbox.sms.data.telephony

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import com.sortbox.sms.core.compliance.DefaultSmsManager
import com.sortbox.sms.core.compliance.PermissionManager
import com.sortbox.sms.core.model.MessageType

data class RawTelephonySms(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val dateMillis: Long,
    val type: MessageType,
    val isRead: Boolean,
    val subscriptionId: Int
)

/**
 * Wraps all reads and writes to the Android Telephony SMS ContentProvider.
 * Every operation enforces Default SMS Handler policy compliance before querying.
 */
class TelephonySyncRepository(private val context: Context) {

    fun readAllSms(limit: Int = 4000): List<RawTelephonySms> {
        if (!PermissionManager.canAccessSmsProvider(context)) return emptyList()

        val result = mutableListOf<RawTelephonySms>()
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ,
            Telephony.Sms.SUBSCRIPTION_ID
        )
        try {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                val threadIdx = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
                val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)
                val subIdx = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                while (cursor.moveToNext() && result.size < limit) {
                    val address = if (addrIdx >= 0) cursor.getString(addrIdx) ?: "" else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx) ?: "" else ""
                    if (address.isBlank() && body.isBlank()) continue
                    result.add(
                        RawTelephonySms(
                            id = if (idIdx >= 0) cursor.getLong(idIdx) else -1L,
                            threadId = if (threadIdx >= 0) cursor.getLong(threadIdx) else -1L,
                            address = address,
                            body = body,
                            dateMillis = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                            type = MessageType.fromTelephonyType(if (typeIdx >= 0) cursor.getInt(typeIdx) else 1),
                            isRead = if (readIdx >= 0) cursor.getInt(readIdx) == 1 else true,
                            subscriptionId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Safely ignore SecurityException if role revoked mid-query
        }
        return result
    }

    fun getOrCreateThreadId(address: String): Long {
        if (!PermissionManager.canAccessSmsProvider(context)) return -1L
        return try {
            Telephony.Threads.getOrCreateThreadId(context, address)
        } catch (_: Exception) {
            -1L
        }
    }

    fun insertReceivedSms(
        address: String,
        body: String,
        timestampMillis: Long,
        subscriptionId: Int = -1
    ): Pair<Long, Long> {
        if (!DefaultSmsManager.isDefaultSmsApp(context)) return -1L to -1L
        return try {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestampMillis)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                if (subscriptionId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
            }
            val uri = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
            val smsId = uri?.lastPathSegment?.toLongOrNull() ?: -1L
            val threadId = readThreadIdFromUri(uri) ?: getOrCreateThreadId(address)
            smsId to threadId
        } catch (_: Exception) {
            -1L to -1L
        }
    }

    fun insertSentSms(
        address: String,
        body: String,
        timestampMillis: Long,
        subscriptionId: Int = -1
    ): Pair<Long, Long> {
        if (!DefaultSmsManager.isDefaultSmsApp(context)) return -1L to -1L
        return try {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestampMillis)
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                if (subscriptionId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
            }
            val uri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            val smsId = uri?.lastPathSegment?.toLongOrNull() ?: -1L
            val threadId = readThreadIdFromUri(uri) ?: getOrCreateThreadId(address)
            smsId to threadId
        } catch (_: Exception) {
            -1L to -1L
        }
    }

    fun updateSmsType(systemSmsId: Long, telephonyType: Int) {
        if (systemSmsId <= 0L || !DefaultSmsManager.isDefaultSmsApp(context)) return
        try {
            val values = ContentValues().apply { put(Telephony.Sms.TYPE, telephonyType) }
            context.contentResolver.update(
                Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, systemSmsId.toString()),
                values,
                null,
                null
            )
        } catch (_: Exception) {
        }
    }

    private fun readThreadIdFromUri(uri: Uri?): Long? {
        if (uri == null) return null
        return try {
            context.contentResolver.query(uri, arrayOf(Telephony.Sms.THREAD_ID), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0).takeIf { it > 0L } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun markThreadRead(threadId: Long) {
        if (!DefaultSmsManager.isDefaultSmsApp(context)) return
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
        } catch (_: Exception) {
        }
    }

    fun deleteSmsById(systemSmsId: Long) {
        if (systemSmsId <= 0L || !DefaultSmsManager.isDefaultSmsApp(context)) return
        try {
            context.contentResolver.delete(
                Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, systemSmsId.toString()),
                null,
                null
            )
        } catch (_: Exception) {
        }
    }

    fun deleteThread(threadId: Long) {
        if (threadId <= 0L || !DefaultSmsManager.isDefaultSmsApp(context)) return
        try {
            context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            )
        } catch (_: Exception) {
        }
    }
}

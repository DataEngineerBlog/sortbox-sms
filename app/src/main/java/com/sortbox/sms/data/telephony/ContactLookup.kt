package com.sortbox.sms.data.telephony

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import com.sortbox.sms.core.compliance.PermissionManager
import com.sortbox.sms.core.model.ContactEntry
import com.sortbox.sms.core.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class ContactLookup(private val context: Context) {

    private val nameCache = ConcurrentHashMap<String, CachedContact>()
    private val notFound = CachedContact(null, null)

    data class CachedContact(val name: String?, val photoUri: String?)

    fun invalidate() = nameCache.clear()

    fun lookup(rawAddress: String): CachedContact {
        if (!PermissionManager.hasReadContacts(context)) return notFound
        val key = Formatters.normalizePhoneKey(rawAddress)
        if (key.isEmpty() || rawAddress.any { it.isLetter() }) return notFound

        nameCache[key]?.let { return it }

        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(rawAddress)
            )
            val projection = arrayOf(
                ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
            )
            val result = context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    CachedContact(
                        name = cursor.getString(0),
                        photoUri = cursor.getString(1)
                    )
                } else null
            } ?: notFound
            nameCache[key] = result
            result
        } catch (_: Exception) {
            notFound
        }
    }

    suspend fun searchContacts(query: String): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (!PermissionManager.hasReadContacts(context)) return@withContext emptyList()
        val results = mutableListOf<ContactEntry>()
        val seenKeys = mutableSetOf<String>()
        val selection = if (query.isNotBlank()) {
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        } else null
        val selectionArgs = if (query.isNotBlank()) arrayOf("%$query%", "%$query%") else null

        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < 80) {
                    val lookupKey = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val phone = cursor.getString(2) ?: continue
                    val photo = cursor.getString(3)
                    val dedup = "${lookupKey}_${Formatters.normalizePhoneKey(phone)}"
                    if (seenKeys.add(dedup)) {
                        results.add(ContactEntry(lookupKey, name, phone, photo))
                    }
                }
            }
        } catch (_: Exception) {
            // Permission revoked or OEM cursor issue
        }
        results
    }
}

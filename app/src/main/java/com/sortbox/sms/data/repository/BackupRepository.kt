package com.sortbox.sms.data.repository

import android.content.Context
import android.net.Uri
import com.sortbox.sms.core.database.BlockedSenderEntity
import com.sortbox.sms.core.database.ReminderEntity
import com.sortbox.sms.core.database.SenderRuleEntity
import com.sortbox.sms.core.database.SortBoxDatabase
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.SmsCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long,
    val senderRules: List<BackupRule> = emptyList(),
    val blockedSenders: List<BackupBlocked> = emptyList(),
    val reminders: List<BackupReminder> = emptyList(),
    val starredMessageSystemIds: List<Long> = emptyList(),
    val archivedThreadIds: List<Long> = emptyList(),
    val pinnedThreadIds: List<Long> = emptyList()
)

@Serializable
data class BackupRule(
    val normalizedAddress: String,
    val displayLabel: String,
    val category: String
)

@Serializable
data class BackupBlocked(
    val normalizedAddress: String,
    val originalAddress: String,
    val reason: String
)

@Serializable
data class BackupReminder(
    val type: String,
    val title: String,
    val subtitle: String,
    val amount: Double? = null,
    val currency: String = "INR",
    val dueAtMillis: Long,
    val referenceCode: String? = null,
    val isCompleted: Boolean = false
)

/**
 * Policy-compliant Backup & Restore via Android Storage Access Framework (SAF).
 * Requires ZERO broad storage permissions. Also exposes a clean contract for optional
 * Google Drive appDataFolder integration when publishing with an OAuth client ID.
 */
class BackupRepository(
    private val context: Context,
    private val db: SortBoxDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildPayload()
            val serialized = json.encodeToString(payload)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(serialized.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file")
            payload.senderRules.size + payload.blockedSenders.size + payload.reminders.size + payload.starredMessageSystemIds.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file")
            val payload = json.decodeFromString<BackupPayload>(raw)
            applyPayload(payload)
        }
    }

    fun encodePayload(payload: BackupPayload): String = json.encodeToString(payload)
    fun decodePayload(raw: String): BackupPayload = json.decodeFromString(raw)

    private suspend fun buildPayload(): BackupPayload {
        val rules = db.senderRuleDao().getAll().map {
            BackupRule(it.normalizedAddress, it.displayLabel, it.category.name)
        }
        val blocked = db.blockedSenderDao().getAll().map {
            BackupBlocked(it.normalizedAddress, it.originalAddress, it.reason)
        }
        val reminders = db.reminderDao().getAll().filter { !it.isAutoExtracted }.map {
            BackupReminder(
                type = it.type.name,
                title = it.title,
                subtitle = it.subtitle,
                amount = it.amount,
                currency = it.currency,
                dueAtMillis = it.dueAtMillis,
                referenceCode = it.referenceCode,
                isCompleted = it.isCompleted
            )
        }
        val starredSysIds = db.messageDao().getAllMessages()
            .filter { it.isStarred && it.systemSmsId > 0 }
            .map { it.systemSmsId }
        val threads = db.threadDao().getAllThreads()
        return BackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            senderRules = rules,
            blockedSenders = blocked,
            reminders = reminders,
            starredMessageSystemIds = starredSysIds,
            archivedThreadIds = threads.filter { it.isArchived }.map { it.threadId },
            pinnedThreadIds = threads.filter { it.isPinned }.map { it.threadId }
        )
    }

    private suspend fun applyPayload(payload: BackupPayload): Int {
        var count = 0
        payload.senderRules.forEach { r ->
            db.senderRuleDao().upsert(
                SenderRuleEntity(
                    normalizedAddress = r.normalizedAddress,
                    displayLabel = r.displayLabel,
                    category = SmsCategory.fromName(r.category)
                )
            )
            count++
        }
        payload.blockedSenders.forEach { b ->
            db.blockedSenderDao().insert(
                BlockedSenderEntity(
                    normalizedAddress = b.normalizedAddress,
                    originalAddress = b.originalAddress,
                    reason = b.reason
                )
            )
            db.threadDao().setBlockedByAddress(b.normalizedAddress, true)
            count++
        }
        payload.reminders.forEach { rem ->
            db.reminderDao().insertReplace(
                ReminderEntity(
                    type = runCatching { ReminderType.valueOf(rem.type) }.getOrDefault(ReminderType.CUSTOM),
                    title = rem.title,
                    subtitle = rem.subtitle,
                    amount = rem.amount,
                    currency = rem.currency,
                    dueAtMillis = rem.dueAtMillis,
                    referenceCode = rem.referenceCode,
                    isCompleted = rem.isCompleted,
                    isAutoExtracted = false
                )
            )
            count++
        }
        if (payload.starredMessageSystemIds.isNotEmpty()) {
            db.messageDao().setStarredBySystemIds(payload.starredMessageSystemIds)
            count += payload.starredMessageSystemIds.size
        }
        if (payload.archivedThreadIds.isNotEmpty()) {
            db.threadDao().setArchived(payload.archivedThreadIds, true)
            count += payload.archivedThreadIds.size
        }
        if (payload.pinnedThreadIds.isNotEmpty()) {
            db.threadDao().setPinned(payload.pinnedThreadIds, true)
            count += payload.pinnedThreadIds.size
        }
        return count
    }
}

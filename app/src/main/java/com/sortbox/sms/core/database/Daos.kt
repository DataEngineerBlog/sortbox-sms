package com.sortbox.sms.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sortbox.sms.core.model.SmsCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface ThreadDao {
    @Query(
        """
        SELECT * FROM threads
        WHERE category = :category AND isArchived = 0 AND isBlocked = 0
        ORDER BY isPinned DESC, lastTimestamp DESC
        """
    )
    fun observeByCategory(category: SmsCategory): Flow<List<ThreadEntity>>

    @Query(
        """
        SELECT * FROM threads
        WHERE isArchived = 1 AND isBlocked = 0
        ORDER BY lastTimestamp DESC
        """
    )
    fun observeArchived(): Flow<List<ThreadEntity>>

    @Query(
        """
        SELECT * FROM threads
        WHERE isBlocked = 1
        ORDER BY lastTimestamp DESC
        """
    )
    fun observeBlocked(): Flow<List<ThreadEntity>>

    @Query(
        """
        SELECT * FROM threads
        WHERE isStarred = 1 AND isBlocked = 0
        ORDER BY lastTimestamp DESC
        """
    )
    fun observeStarred(): Flow<List<ThreadEntity>>

    @Query("SELECT * FROM threads WHERE isBlocked = 0 AND isArchived = 0 ORDER BY lastTimestamp DESC")
    fun observeAllActive(): Flow<List<ThreadEntity>>

    @Query("SELECT * FROM threads WHERE threadId = :threadId LIMIT 1")
    fun observeThread(threadId: Long): Flow<ThreadEntity?>

    @Query("SELECT * FROM threads WHERE threadId = :threadId LIMIT 1")
    suspend fun getThread(threadId: Long): ThreadEntity?

    @Query("SELECT * FROM threads WHERE normalizedAddress = :normalized LIMIT 1")
    suspend fun getThreadByNormalizedAddress(normalized: String): ThreadEntity?

    @Query("SELECT * FROM threads")
    suspend fun getAllThreads(): List<ThreadEntity>

    @Query("SELECT COUNT(*) FROM threads WHERE category = :category AND isArchived = 0 AND isBlocked = 0 AND unreadCount > 0")
    fun observeUnreadCount(category: SmsCategory): Flow<Int>

    @Query("SELECT COALESCE(MAX(threadId), 0) FROM threads")
    suspend fun getMaxThreadId(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(thread: ThreadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(threads: List<ThreadEntity>)

    @Query("UPDATE threads SET isArchived = :archived WHERE threadId IN (:ids)")
    suspend fun setArchived(ids: List<Long>, archived: Boolean)

    @Query("UPDATE threads SET isStarred = :starred WHERE threadId IN (:ids)")
    suspend fun setStarred(ids: List<Long>, starred: Boolean)

    @Query("UPDATE threads SET isPinned = :pinned WHERE threadId IN (:ids)")
    suspend fun setPinned(ids: List<Long>, pinned: Boolean)

    @Query("UPDATE threads SET isMuted = :muted WHERE threadId = :threadId")
    suspend fun setMuted(threadId: Long, muted: Boolean)

    @Query("UPDATE threads SET isBlocked = :blocked WHERE normalizedAddress = :normalized")
    suspend fun setBlockedByAddress(normalized: String, blocked: Boolean)

    @Query("UPDATE threads SET category = :category, isCategoryUserLocked = :locked WHERE normalizedAddress = :normalized")
    suspend fun updateCategoryByAddress(normalized: String, category: SmsCategory, locked: Boolean)

    @Query("UPDATE threads SET isCategoryUserLocked = 0 WHERE normalizedAddress = :normalized")
    suspend fun unlockCategoryByAddress(normalized: String)

    @Query("UPDATE threads SET category = :category, isCategoryUserLocked = 1 WHERE threadId IN (:ids)")
    suspend fun moveThreadsToCategory(ids: List<Long>, category: SmsCategory)

    @Query("UPDATE threads SET unreadCount = 0 WHERE threadId IN (:ids)")
    suspend fun markRead(ids: List<Long>)

    @Query("UPDATE threads SET unreadCount = 1 WHERE threadId IN (:ids) AND unreadCount = 0")
    suspend fun markUnread(ids: List<Long>)

    @Query("UPDATE threads SET draftText = :draft WHERE threadId = :threadId")
    suspend fun saveDraft(threadId: Long, draft: String)

    @Query("DELETE FROM threads WHERE threadId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM threads")
    suspend fun clearAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY timestamp ASC, localId ASC")
    fun observeByThread(threadId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY timestamp ASC, localId ASC")
    suspend fun getByThread(threadId: Long): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE systemSmsId = :systemSmsId LIMIT 1")
    suspend fun getBySystemId(systemSmsId: Long): MessageEntity?

    @Query("SELECT * FROM messages WHERE localId = :localId LIMIT 1")
    suspend fun getByLocalId(localId: Long): MessageEntity?

    @Query("SELECT * FROM messages WHERE isStarred = 1 ORDER BY timestamp DESC")
    fun observeStarredMessages(): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE category = 'PROMOTIONS' AND (couponCode IS NOT NULL OR discountHighlight IS NOT NULL)
        ORDER BY timestamp DESC
        LIMIT 120
        """
    )
    fun observeOffers(): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE body LIKE '%' || :query || '%'
           OR address LIKE '%' || :query || '%'
           OR COALESCE(otpCode, '') LIKE '%' || :query || '%'
           OR COALESCE(couponCode, '') LIKE '%' || :query || '%'
        ORDER BY timestamp DESC
        LIMIT 200
        """
    )
    fun search(query: String): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE isOtp = 1 AND timestamp < :cutoffMillis
        AND (:protectStarred = 0 OR isStarred = 0)
        """
    )
    suspend fun getExpiredOtps(cutoffMillis: Long, protectStarred: Boolean): List<MessageEntity>

    @Query(
        """
        SELECT * FROM messages
        WHERE category = 'PROMOTIONS' AND timestamp < :cutoffMillis
        AND (:protectStarred = 0 OR isStarred = 0)
        """
    )
    suspend fun getExpiredPromotions(cutoffMillis: Long, protectStarred: Boolean): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY timestamp DESC")
    suspend fun getAllMessages(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<MessageEntity>): List<Long>

    @Update
    suspend fun update(message: MessageEntity)

    @Query("UPDATE messages SET isRead = 1 WHERE threadId IN (:threadIds)")
    suspend fun markThreadMessagesRead(threadIds: List<Long>)

    @Query("UPDATE messages SET isStarred = :starred WHERE localId = :localId")
    suspend fun setStarred(localId: Long, starred: Boolean)

    @Query("UPDATE messages SET isStarred = 1 WHERE systemSmsId IN (:systemSmsIds)")
    suspend fun setStarredBySystemIds(systemSmsIds: List<Long>)

    @Query("UPDATE messages SET category = :category WHERE threadId IN (:threadIds)")
    suspend fun updateCategoryForThreads(threadIds: List<Long>, category: SmsCategory)

    @Query("UPDATE messages SET deliveryStatus = :status, type = :typeCode WHERE localId = :localId")
    suspend fun updateDeliveryStatus(localId: Long, status: com.sortbox.sms.core.model.DeliveryStatus, typeCode: com.sortbox.sms.core.model.MessageType)

    @Query("DELETE FROM messages WHERE localId IN (:ids)")
    suspend fun deleteByLocalIds(ids: List<Long>)

    @Query("DELETE FROM messages WHERE threadId IN (:threadIds)")
    suspend fun deleteByThreadIds(threadIds: List<Long>)

    @Query("DELETE FROM messages")
    suspend fun clearAll()
}

@Dao
interface SenderRuleDao {
    @Query("SELECT * FROM sender_rules ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SenderRuleEntity>>

    @Query("SELECT * FROM sender_rules")
    suspend fun getAll(): List<SenderRuleEntity>

    @Query("SELECT * FROM sender_rules WHERE normalizedAddress = :normalized LIMIT 1")
    suspend fun getRule(normalized: String): SenderRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: SenderRuleEntity)

    @Query("DELETE FROM sender_rules WHERE normalizedAddress = :normalized")
    suspend fun delete(normalized: String)

    @Query("DELETE FROM sender_rules")
    suspend fun clearAll()
}

@Dao
interface BlockedSenderDao {
    @Query("SELECT * FROM blocked_senders ORDER BY blockedAt DESC")
    fun observeAll(): Flow<List<BlockedSenderEntity>>

    @Query("SELECT normalizedAddress FROM blocked_senders")
    suspend fun getAllAddresses(): List<String>

    @Query("SELECT * FROM blocked_senders")
    suspend fun getAll(): List<BlockedSenderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(blocked: BlockedSenderEntity)

    @Query("DELETE FROM blocked_senders WHERE normalizedAddress = :normalized")
    suspend fun delete(normalized: String)

    @Query("DELETE FROM blocked_senders")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, dueAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT COUNT(*) FROM reminders WHERE isCompleted = 0 AND dueAtMillis >= :fromMillis")
    fun observeUpcomingCount(fromMillis: Long): Flow<Int>

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 AND notifiedAtMillis = 0 AND dueAtMillis BETWEEN :nowMillis AND :windowEndMillis")
    suspend fun getPendingToNotify(nowMillis: Long, windowEndMillis: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("UPDATE reminders SET dueAtMillis = :newDueMillis, notifiedAtMillis = 0 WHERE id = :id")
    suspend fun snooze(id: Long, newDueMillis: Long)

    @Query("UPDATE reminders SET notifiedAtMillis = :notifiedAt WHERE id = :id")
    suspend fun markNotified(id: Long, notifiedAt: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reminders WHERE isAutoExtracted = 1 AND messageLocalId IN (:messageIds)")
    suspend fun deleteAutoByMessageIds(messageIds: List<Long>)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE yearMonth = :yearMonth ORDER BY timestamp DESC")
    fun observeByMonth(yearMonth: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<TransactionEntity>>

    @Query("SELECT DISTINCT yearMonth FROM transactions ORDER BY yearMonth DESC")
    fun observeMonths(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(txn: TransactionEntity): Long

    @Query("DELETE FROM transactions WHERE messageLocalId IN (:messageIds)")
    suspend fun deleteByMessageIds(messageIds: List<Long>)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface ScheduledMessageDao {
    @Query("SELECT * FROM scheduled_messages WHERE status = 'PENDING' ORDER BY scheduledAtMillis ASC")
    fun observePending(): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE threadId = :threadId AND status = 'PENDING' ORDER BY scheduledAtMillis ASC")
    fun observePendingForThread(threadId: Long): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduledMessageEntity?

    @Query("SELECT * FROM scheduled_messages")
    suspend fun getAll(): List<ScheduledMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(scheduled: ScheduledMessageEntity): Long

    @Query("UPDATE scheduled_messages SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("SELECT * FROM scheduled_messages WHERE threadId IN (:threadIds) AND status = 'PENDING'")
    suspend fun getPendingForThreadIds(threadIds: List<Long>): List<ScheduledMessageEntity>

    @Query("DELETE FROM scheduled_messages WHERE threadId IN (:threadIds)")
    suspend fun deleteByThreadIds(threadIds: List<Long>)

    @Query("DELETE FROM scheduled_messages WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM scheduled_messages")
    suspend fun clearAll()
}

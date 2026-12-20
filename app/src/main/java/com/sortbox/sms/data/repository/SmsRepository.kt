package com.sortbox.sms.data.repository

import android.content.Context
import com.sortbox.sms.core.compliance.PermissionManager
import com.sortbox.sms.core.database.BlockedSenderEntity
import com.sortbox.sms.core.database.MessageEntity
import com.sortbox.sms.core.database.ReminderEntity
import com.sortbox.sms.core.database.ScheduledMessageEntity
import com.sortbox.sms.core.database.SenderRuleEntity
import com.sortbox.sms.core.database.SortBoxDatabase
import com.sortbox.sms.core.database.ThreadEntity
import com.sortbox.sms.core.database.TransactionEntity
import com.sortbox.sms.core.model.DeliveryStatus
import com.sortbox.sms.core.model.MessageType
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.model.TransactionKind
import com.sortbox.sms.core.preferences.UserPreferences
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.data.telephony.ContactLookup
import com.sortbox.sms.data.telephony.SmsSender
import com.sortbox.sms.data.telephony.TelephonySyncRepository
import com.sortbox.sms.domain.classifier.SmartExtractor
import com.sortbox.sms.domain.classifier.SmsClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SmsRepository(
    private val context: Context,
    val db: SortBoxDatabase,
    val preferences: UserPreferences,
    val telephony: TelephonySyncRepository,
    val contactLookup: ContactLookup,
    val smsSender: SmsSender
) {
    private val syncMutex = Mutex()

    fun observeThreads(category: SmsCategory): Flow<List<ThreadEntity>> =
        db.threadDao().observeByCategory(category)

    fun observeStarredThreads(): Flow<List<ThreadEntity>> = db.threadDao().observeStarred()
    fun observeStarredMessages(): Flow<List<MessageEntity>> = db.messageDao().observeStarredMessages()
    fun observeArchivedThreads(): Flow<List<ThreadEntity>> = db.threadDao().observeArchived()
    fun observeBlockedThreads(): Flow<List<ThreadEntity>> = db.threadDao().observeBlocked()
    fun observeOffers(): Flow<List<MessageEntity>> = db.messageDao().observeOffers()
    fun observeUnreadCount(category: SmsCategory): Flow<Int> = db.threadDao().observeUnreadCount(category)
    fun observeThread(threadId: Long): Flow<ThreadEntity?> = db.threadDao().observeThread(threadId)
    fun observeMessages(threadId: Long): Flow<List<MessageEntity>> = db.messageDao().observeByThread(threadId)
    fun observeReminders(): Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    fun observeUpcomingRemindersCount(): Flow<Int> =
        db.reminderDao().observeUpcomingCount(Formatters.startOfTodayMillis())
    fun observeTransactionsByMonth(month: String): Flow<List<TransactionEntity>> =
        db.transactionDao().observeByMonth(month)
    fun observeTransactionMonths(): Flow<List<String>> = db.transactionDao().observeMonths()
    fun observeRecentTransactions(): Flow<List<TransactionEntity>> = db.transactionDao().observeRecent()
    fun observeScheduledForThread(threadId: Long): Flow<List<ScheduledMessageEntity>> =
        db.scheduledMessageDao().observePendingForThread(threadId)
    fun observeAllScheduled(): Flow<List<ScheduledMessageEntity>> =
        db.scheduledMessageDao().observePending()
    fun searchMessages(query: String): Flow<List<MessageEntity>> = db.messageDao().search(query)
    fun observeBlockedSenders(): Flow<List<BlockedSenderEntity>> = db.blockedSenderDao().observeAll()
    fun observeSenderRules(): Flow<List<SenderRuleEntity>> = db.senderRuleDao().observeAll()

    /**
     * Full incremental sync from the Android Telephony SMS ContentProvider into Room.
     * Strictly gated by Default SMS Handler compliance check.
     */
    suspend fun syncInbox(onProgress: ((Float) -> Unit)? = null): Int = withContext(Dispatchers.IO) {
        if (!PermissionManager.canAccessSmsProvider(context)) return@withContext 0

        syncMutex.withLock {
            contactLookup.invalidate()
            val rawList = telephony.readAllSms(limit = 5000)
            if (rawList.isEmpty()) {
                onProgress?.invoke(1f)
                preferences.setLastSyncTimestamp(System.currentTimeMillis())
                return@withLock 0
            }

            val existingThreads = db.threadDao().getAllThreads().associateBy { it.threadId }
            val existingMessages = db.messageDao().getAllMessages()
            val existingBySysId = existingMessages.filter { it.systemSmsId > 0 }.associateBy { it.systemSmsId }
            val senderRules = db.senderRuleDao().getAll().associateBy { it.normalizedAddress }
            val blockedSet = db.blockedSenderDao().getAllAddresses().toSet()

            val grouped = rawList.groupBy { it.threadId }
            val newMessagesToInsert = mutableListOf<MessageEntity>()
            val threadsToUpsert = mutableListOf<ThreadEntity>()
            val totalGroups = grouped.size.coerceAtLeast(1)
            var processed = 0

            for ((threadId, items) in grouped) {
                processed++
                onProgress?.invoke(processed.toFloat() / totalGroups.toFloat())
                // Skip rows with invalid/missing thread_id from grouping into a single phantom "-1" thread
                val safeThreadId = if (threadId > 0L) threadId else {
                    val firstAddr = items.firstOrNull { it.address.isNotBlank() }?.address ?: "Unknown"
                    telephony.getOrCreateThreadId(firstAddr).takeIf { it > 0L } ?: continue
                }
                val sorted = items.sortedBy { it.dateMillis }
                val latestRaw = sorted.last()
                val rawAddress = latestRaw.address.ifBlank { sorted.firstOrNull { it.address.isNotBlank() }?.address ?: "Unknown" }
                val normalized = Formatters.normalizePhoneKey(rawAddress)
                val cachedContact = contactLookup.lookup(rawAddress)
                val isSavedContact = cachedContact.name != null
                val displayName = Formatters.displaySenderName(rawAddress, cachedContact.name)
                val existingThread = existingThreads[safeThreadId]
                val ruleCategory = senderRules[normalized]?.category
                    ?: if (existingThread?.isCategoryUserLocked == true) existingThread.category else null

                var threadCategory = ruleCategory ?: SmsCategory.PERSONAL
                var latestOtpCode: String? = existingThread?.latestOtpCode
                var latestOtpTs: Long = existingThread?.latestOtpTimestamp ?: 0L
                var latestBadgeText: String? = existingThread?.latestBadgeText
                var latestBadgeType: String? = existingThread?.latestBadgeType

                val classifiedCategories = mutableListOf<SmsCategory>()

                for (raw in sorted) {
                    val already = existingBySysId[raw.id]
                    val extracted = SmartExtractor.extract(raw.address, raw.body, raw.dateMillis)
                    val category = SmsClassifier.classify(
                        address = raw.address,
                        body = raw.body,
                        isSavedContact = isSavedContact,
                        userRuleCategory = ruleCategory
                    )
                    classifiedCategories.add(category)

                    if (extracted.otp != null && raw.dateMillis >= latestOtpTs) {
                        latestOtpCode = extracted.otp.code
                        latestOtpTs = raw.dateMillis
                    }

                    val (summaryText, summaryType) = buildBadge(extracted)
                    if (raw == latestRaw || (summaryText != null && latestBadgeText == null)) {
                        if (summaryText != null) {
                            latestBadgeText = summaryText
                            latestBadgeType = summaryType
                        }
                    }

                    if (already == null) {
                        newMessagesToInsert.add(
                            MessageEntity(
                                systemSmsId = raw.id,
                                threadId = safeThreadId,
                                address = raw.address,
                                normalizedAddress = normalized,
                                body = raw.body,
                                timestamp = raw.dateMillis,
                                type = raw.type,
                                isRead = raw.isRead,
                                isStarred = false,
                                category = category,
                                subscriptionId = raw.subscriptionId,
                                deliveryStatus = if (raw.type == MessageType.SENT) DeliveryStatus.SENT else DeliveryStatus.NONE,
                                isOtp = extracted.otp != null,
                                otpCode = extracted.otp?.code,
                                otpService = extracted.otp?.serviceName,
                                otpExpiryHint = extracted.otp?.expiryHint,
                                couponCode = extracted.offer?.couponCode,
                                discountHighlight = extracted.offer?.discountHighlight,
                                smartSummary = summaryText,
                                smartSummaryType = summaryType
                            )
                        )
                    } else if (already.isRead != raw.isRead) {
                        db.messageDao().update(already.copy(isRead = raw.isRead))
                    }
                }

                if (ruleCategory == null) {
                    threadCategory = when {
                        classifiedCategories.any { it == SmsCategory.TRANSACTIONS } -> SmsCategory.TRANSACTIONS
                        classifiedCategories.all { it == SmsCategory.PROMOTIONS } -> SmsCategory.PROMOTIONS
                        else -> classifiedCategories.last()
                    }
                }

                val unreadCount = sorted.count { !it.isRead && it.type == MessageType.RECEIVED }
                val latestExtracted = SmartExtractor.extract(latestRaw.address, latestRaw.body, latestRaw.dateMillis)
                val (freshBadge, freshBadgeType) = buildBadge(latestExtracted)

                threadsToUpsert.add(
                    ThreadEntity(
                        threadId = safeThreadId,
                        address = rawAddress,
                        normalizedAddress = normalized,
                        displayName = displayName,
                        contactPhotoUri = cachedContact.photoUri,
                        snippet = latestRaw.body.replace('\n', ' ').trim(),
                        lastTimestamp = latestRaw.dateMillis,
                        unreadCount = unreadCount,
                        messageCount = sorted.size,
                        category = threadCategory,
                        isCategoryUserLocked = existingThread?.isCategoryUserLocked == true || senderRules.containsKey(normalized),
                        isStarred = existingThread?.isStarred ?: false,
                        isPinned = existingThread?.isPinned ?: false,
                        isArchived = existingThread?.isArchived ?: false,
                        isMuted = existingThread?.isMuted ?: false,
                        isBlocked = blockedSet.contains(normalized) || existingThread?.isBlocked == true,
                        draftText = existingThread?.draftText ?: "",
                        latestOtpCode = latestOtpCode,
                        latestOtpTimestamp = latestOtpTs,
                        latestBadgeText = freshBadge ?: latestBadgeText,
                        latestBadgeType = freshBadgeType ?: latestBadgeType
                    )
                )
            }

            if (newMessagesToInsert.isNotEmpty()) {
                val insertedIds = db.messageDao().insertAll(newMessagesToInsert)
                newMessagesToInsert.forEachIndexed { idx, msg ->
                    val localId = insertedIds.getOrNull(idx) ?: return@forEachIndexed
                    persistSmartArtifacts(msg.copy(localId = localId), threadsToUpsert.find { it.threadId == msg.threadId }?.displayName ?: msg.address)
                }
            }
            if (threadsToUpsert.isNotEmpty()) {
                db.threadDao().upsertAll(threadsToUpsert)
            }

            preferences.setLastSyncTimestamp(System.currentTimeMillis())
            onProgress?.invoke(1f)
            newMessagesToInsert.size
        }
    }

    /**
     * Re-run classification & extraction rules across every locally cached message.
     */
    suspend fun reclassifyAll() = withContext(Dispatchers.IO) {
        val allMessages = db.messageDao().getAllMessages()
        val rules = db.senderRuleDao().getAll().associateBy { it.normalizedAddress }
        val threadsById = db.threadDao().getAllThreads().associateBy { it.threadId }
        val blocked = db.blockedSenderDao().getAllAddresses().toSet()

        val updatedThreads = mutableListOf<ThreadEntity>()
        val grouped = allMessages.groupBy { it.threadId }

        for ((threadId, msgs) in grouped) {
            val sorted = msgs.sortedBy { it.timestamp }
            val latest = sorted.last()
            val contact = contactLookup.lookup(latest.address)
            val rule = rules[latest.normalizedAddress]?.category
            val cats = mutableListOf<SmsCategory>()
            var lastOtpCode: String? = null
            var lastOtpTs = 0L

            for (m in sorted) {
                val cat = SmsClassifier.classify(
                    address = m.address,
                    body = m.body,
                    isSavedContact = contact.name != null,
                    userRuleCategory = rule
                )
                cats.add(cat)
                val extracted = SmartExtractor.extract(m.address, m.body, m.timestamp)
                val (badge, badgeType) = buildBadge(extracted)
                if (extracted.otp != null) {
                    lastOtpCode = extracted.otp.code
                    lastOtpTs = m.timestamp
                }
                val updated = m.copy(
                    category = cat,
                    isOtp = extracted.otp != null,
                    otpCode = extracted.otp?.code,
                    otpService = extracted.otp?.serviceName,
                    otpExpiryHint = extracted.otp?.expiryHint,
                    couponCode = extracted.offer?.couponCode,
                    discountHighlight = extracted.offer?.discountHighlight,
                    smartSummary = badge,
                    smartSummaryType = badgeType
                )
                db.messageDao().update(updated)
                persistSmartArtifacts(updated, Formatters.displaySenderName(m.address, contact.name))
            }

            val existing = threadsById[threadId]
            val finalCat = rule ?: when {
                cats.any { it == SmsCategory.TRANSACTIONS } -> SmsCategory.TRANSACTIONS
                cats.all { it == SmsCategory.PROMOTIONS } -> SmsCategory.PROMOTIONS
                else -> cats.last()
            }
            val latestExt = SmartExtractor.extract(latest.address, latest.body, latest.timestamp)
            val (badge, badgeType) = buildBadge(latestExt)
            updatedThreads.add(
                ThreadEntity(
                    threadId = threadId,
                    address = latest.address,
                    normalizedAddress = latest.normalizedAddress,
                    displayName = Formatters.displaySenderName(latest.address, contact.name),
                    contactPhotoUri = contact.photoUri,
                    snippet = latest.body.replace('\n', ' ').trim(),
                    lastTimestamp = latest.timestamp,
                    unreadCount = sorted.count { !it.isRead && it.type == MessageType.RECEIVED },
                    messageCount = sorted.size,
                    category = finalCat,
                    isCategoryUserLocked = rule != null,
                    isStarred = existing?.isStarred ?: false,
                    isPinned = existing?.isPinned ?: false,
                    isArchived = existing?.isArchived ?: false,
                    isMuted = existing?.isMuted ?: false,
                    isBlocked = blocked.contains(latest.normalizedAddress) || existing?.isBlocked == true,
                    draftText = existing?.draftText ?: "",
                    latestOtpCode = lastOtpCode,
                    latestOtpTimestamp = lastOtpTs,
                    latestBadgeText = badge,
                    latestBadgeType = badgeType
                )
            )
        }
        if (updatedThreads.isNotEmpty()) db.threadDao().upsertAll(updatedThreads)
    }

    /**
     * Ingests a freshly arrived incoming SMS from SmsDeliverReceiver.
     * Returns the inserted MessageEntity & ThreadEntity for notification dispatch.
     */
    suspend fun ingestIncomingSms(
        address: String,
        body: String,
        timestampMillis: Long,
        subscriptionId: Int = -1
    ): Pair<MessageEntity, ThreadEntity> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
        val (sysSmsId, sysThreadId) = telephony.insertReceivedSms(address, body, timestampMillis, subscriptionId)
        val normalized = Formatters.normalizePhoneKey(address)
        val resolvedThreadId = if (sysThreadId > 0) {
            sysThreadId
        } else {
            db.threadDao().getThreadByNormalizedAddress(normalized)?.threadId
                ?: (db.threadDao().getMaxThreadId() + 1L)
        }

        val contact = contactLookup.lookup(address)
        val rule = db.senderRuleDao().getRule(normalized)?.category
        val blocked = db.blockedSenderDao().getAllAddresses().contains(normalized)
        val category = SmsClassifier.classify(address, body, contact.name != null, rule)
        val extracted = SmartExtractor.extract(address, body, timestampMillis)
        val (badge, badgeType) = buildBadge(extracted)

        val msg = MessageEntity(
            systemSmsId = sysSmsId,
            threadId = resolvedThreadId,
            address = address,
            normalizedAddress = normalized,
            body = body,
            timestamp = timestampMillis,
            type = MessageType.RECEIVED,
            isRead = false,
            category = category,
            subscriptionId = subscriptionId,
            isOtp = extracted.otp != null,
            otpCode = extracted.otp?.code,
            otpService = extracted.otp?.serviceName,
            otpExpiryHint = extracted.otp?.expiryHint,
            couponCode = extracted.offer?.couponCode,
            discountHighlight = extracted.offer?.discountHighlight,
            smartSummary = badge,
            smartSummaryType = badgeType
        )
        val localId = db.messageDao().insert(msg)
        val savedMsg = msg.copy(localId = localId)
        val displayName = Formatters.displaySenderName(address, contact.name)
        persistSmartArtifacts(savedMsg, displayName)

        val existing = db.threadDao().getThread(resolvedThreadId)
        val thread = ThreadEntity(
            threadId = resolvedThreadId,
            address = address,
            normalizedAddress = normalized,
            displayName = displayName,
            contactPhotoUri = contact.photoUri,
            snippet = body.replace('\n', ' ').trim(),
            lastTimestamp = timestampMillis,
            unreadCount = (existing?.unreadCount ?: 0) + 1,
            messageCount = (existing?.messageCount ?: 0) + 1,
            category = rule ?: if (existing?.isCategoryUserLocked == true) existing.category else category,
            isCategoryUserLocked = rule != null || existing?.isCategoryUserLocked == true,
            isStarred = existing?.isStarred ?: false,
            isPinned = existing?.isPinned ?: false,
            isArchived = false,
            isMuted = existing?.isMuted ?: false,
            isBlocked = blocked || existing?.isBlocked == true,
            draftText = existing?.draftText ?: "",
            latestOtpCode = extracted.otp?.code ?: existing?.latestOtpCode,
            latestOtpTimestamp = if (extracted.otp != null) timestampMillis else (existing?.latestOtpTimestamp ?: 0L),
            latestBadgeText = badge ?: existing?.latestBadgeText,
            latestBadgeType = badgeType ?: existing?.latestBadgeType
        )
        db.threadDao().upsert(thread)
        savedMsg to thread
        }
    }

    suspend fun sendNewMessage(
        recipientAddress: String,
        body: String,
        existingThreadId: Long? = null,
        subscriptionId: Int = -1
    ): Long = sendNewMessageWithStatus(recipientAddress, body, existingThreadId, subscriptionId).first

    suspend fun sendNewMessageWithStatus(
        recipientAddress: String,
        body: String,
        existingThreadId: Long? = null,
        subscriptionId: Int = -1
    ): Pair<Long, Boolean> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val normalized = Formatters.normalizePhoneKey(recipientAddress)
        val (sysSmsId, sysThreadId) = telephony.insertSentSms(recipientAddress, body, now, subscriptionId)
        val threadId = existingThreadId
            ?: if (sysThreadId > 0) sysThreadId
            else db.threadDao().getThreadByNormalizedAddress(normalized)?.threadId
                ?: (db.threadDao().getMaxThreadId() + 1L)

        val contact = contactLookup.lookup(recipientAddress)
        val existingThread = db.threadDao().getThread(threadId)
        val displayName = Formatters.displaySenderName(recipientAddress, contact.name)

        val msg = MessageEntity(
            systemSmsId = sysSmsId,
            threadId = threadId,
            address = recipientAddress,
            normalizedAddress = normalized,
            body = body,
            timestamp = now,
            type = MessageType.SENT,
            isRead = true,
            category = existingThread?.category ?: SmsCategory.PERSONAL,
            subscriptionId = subscriptionId,
            deliveryStatus = DeliveryStatus.SENDING
        )
        val localId = db.messageDao().insert(msg)
        val sentOk = smsSender.sendSms(recipientAddress, body, localId, subscriptionId)
        if (!sentOk) {
            db.messageDao().updateDeliveryStatus(localId, DeliveryStatus.FAILED, MessageType.FAILED)
            telephony.updateSmsType(sysSmsId, android.provider.Telephony.Sms.MESSAGE_TYPE_FAILED)
        }

        val updatedThread = (existingThread ?: ThreadEntity(
            threadId = threadId,
            address = recipientAddress,
            normalizedAddress = normalized,
            displayName = displayName,
            contactPhotoUri = contact.photoUri,
            snippet = body.replace('\n', ' ').trim(),
            lastTimestamp = now,
            category = SmsCategory.PERSONAL
        )).copy(
            snippet = body.replace('\n', ' ').trim(),
            lastTimestamp = now,
            isArchived = false,
            messageCount = (existingThread?.messageCount ?: 0) + 1,
            draftText = ""
        )
        db.threadDao().upsert(updatedThread)
        threadId to sentOk
    }

    suspend fun retrySend(localMessageId: Long) = withContext(Dispatchers.IO) {
        val msg = db.messageDao().getByLocalId(localMessageId) ?: return@withContext
        db.messageDao().updateDeliveryStatus(localMessageId, DeliveryStatus.SENDING, MessageType.OUTBOX)
        val ok = smsSender.sendSms(msg.address, msg.body, localMessageId, msg.subscriptionId)
        if (!ok) {
            db.messageDao().updateDeliveryStatus(localMessageId, DeliveryStatus.FAILED, MessageType.FAILED)
        }
    }

    suspend fun markThreadsRead(threadIds: List<Long>) = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext
        db.threadDao().markRead(threadIds)
        db.messageDao().markThreadMessagesRead(threadIds)
        threadIds.forEach { telephony.markThreadRead(it) }
    }

    suspend fun markThreadsUnread(threadIds: List<Long>) = withContext(Dispatchers.IO) {
        db.threadDao().markUnread(threadIds)
    }

    suspend fun setArchived(threadIds: List<Long>, archived: Boolean) = withContext(Dispatchers.IO) {
        db.threadDao().setArchived(threadIds, archived)
    }

    suspend fun setStarredThreads(threadIds: List<Long>, starred: Boolean) = withContext(Dispatchers.IO) {
        db.threadDao().setStarred(threadIds, starred)
    }

    suspend fun toggleStarredMessage(localId: Long, starred: Boolean) = withContext(Dispatchers.IO) {
        db.messageDao().setStarred(localId, starred)
    }

    suspend fun setPinnedThreads(threadIds: List<Long>, pinned: Boolean) = withContext(Dispatchers.IO) {
        db.threadDao().setPinned(threadIds, pinned)
    }

    suspend fun setMuted(threadId: Long, muted: Boolean) = withContext(Dispatchers.IO) {
        db.threadDao().setMuted(threadId, muted)
    }

    suspend fun moveThreadsToCategory(
        threadIds: List<Long>,
        targetCategory: SmsCategory,
        saveSenderRule: Boolean = true
    ) = withContext(Dispatchers.IO) {
        db.threadDao().moveThreadsToCategory(threadIds, targetCategory)
        db.messageDao().updateCategoryForThreads(threadIds, targetCategory)
        if (saveSenderRule) {
            threadIds.forEach { id ->
                val thread = db.threadDao().getThread(id) ?: return@forEach
                db.senderRuleDao().upsert(
                    SenderRuleEntity(
                        normalizedAddress = thread.normalizedAddress,
                        displayLabel = thread.displayName,
                        category = targetCategory
                    )
                )
            }
        }
    }

    suspend fun blockSender(address: String, reason: String = "Blocked by user") = withContext(Dispatchers.IO) {
        val normalized = Formatters.normalizePhoneKey(address)
        db.blockedSenderDao().insert(
            BlockedSenderEntity(
                normalizedAddress = normalized,
                originalAddress = address,
                reason = reason
            )
        )
        db.threadDao().setBlockedByAddress(normalized, true)
    }

    suspend fun unblockSender(normalizedAddress: String) = withContext(Dispatchers.IO) {
        db.blockedSenderDao().delete(normalizedAddress)
        db.threadDao().setBlockedByAddress(normalizedAddress, false)
    }

    suspend fun deleteSenderRule(normalizedAddress: String) = withContext(Dispatchers.IO) {
        db.senderRuleDao().delete(normalizedAddress)
        db.threadDao().unlockCategoryByAddress(normalizedAddress)
    }

    suspend fun deleteThreads(threadIds: List<Long>) = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext
        val pendingScheduled = db.scheduledMessageDao().getPendingForThreadIds(threadIds)
        pendingScheduled.forEach { com.sortbox.sms.data.worker.ScheduledSmsWorker.cancel(context, it.workRequestId) }
        db.scheduledMessageDao().deleteByThreadIds(threadIds)
        threadIds.forEach { id ->
            val msgs = db.messageDao().getByThread(id).map { it.localId }
            if (msgs.isNotEmpty()) {
                db.transactionDao().deleteByMessageIds(msgs)
                db.reminderDao().deleteAutoByMessageIds(msgs)
            }
            telephony.deleteThread(id)
        }
        db.messageDao().deleteByThreadIds(threadIds)
        db.threadDao().deleteByIds(threadIds)
    }

    suspend fun deleteMessage(localId: Long) = withContext(Dispatchers.IO) {
        val msg = db.messageDao().getByLocalId(localId) ?: return@withContext
        db.transactionDao().deleteByMessageIds(listOf(localId))
        db.reminderDao().deleteAutoByMessageIds(listOf(localId))
        telephony.deleteSmsById(msg.systemSmsId)
        db.messageDao().deleteByLocalIds(listOf(localId))
        val remaining = db.messageDao().getByThread(msg.threadId)
        if (remaining.isEmpty()) {
            db.threadDao().deleteByIds(listOf(msg.threadId))
        } else {
            val latest = remaining.last()
            val latestOtp = remaining.lastOrNull { it.isOtp && !it.otpCode.isNullOrBlank() }
            val unreadCount = remaining.count { !it.isRead && it.type == MessageType.RECEIVED }
            db.threadDao().getThread(msg.threadId)?.let { thread ->
                db.threadDao().upsert(
                    thread.copy(
                        snippet = latest.body.replace('\n', ' ').trim(),
                        lastTimestamp = latest.timestamp,
                        messageCount = remaining.size,
                        unreadCount = unreadCount,
                        latestOtpCode = latestOtp?.otpCode,
                        latestOtpTimestamp = latestOtp?.timestamp ?: 0L,
                        latestBadgeText = latest.smartSummary,
                        latestBadgeType = latest.smartSummaryType
                    )
                )
            }
        }
    }

    suspend fun saveDraft(threadId: Long, draft: String) = withContext(Dispatchers.IO) {
        db.threadDao().saveDraft(threadId, draft)
    }

    suspend fun addCustomReminder(
        type: ReminderType,
        title: String,
        subtitle: String,
        dueAtMillis: Long,
        amount: Double? = null,
        threadId: Long? = null,
        messageLocalId: Long? = null
    ) = withContext(Dispatchers.IO) {
        db.reminderDao().insertReplace(
            ReminderEntity(
                type = type,
                title = title,
                subtitle = subtitle,
                amount = amount,
                dueAtMillis = dueAtMillis,
                isAutoExtracted = false,
                threadId = threadId,
                messageLocalId = messageLocalId
            )
        )
    }

    suspend fun setReminderCompleted(id: Long, completed: Boolean) = withContext(Dispatchers.IO) {
        db.reminderDao().setCompleted(id, completed)
    }

    suspend fun snoozeReminder(id: Long, extraMillis: Long) = withContext(Dispatchers.IO) {
        val all = db.reminderDao().getAll()
        val current = all.find { it.id == id } ?: return@withContext
        val base = maxOf(current.dueAtMillis, System.currentTimeMillis())
        db.reminderDao().snooze(id, base + extraMillis)
    }

    suspend fun deleteReminder(id: Long) = withContext(Dispatchers.IO) {
        db.reminderDao().delete(id)
    }

    suspend fun clearLocalCache() = withContext(Dispatchers.IO) {
        db.transactionDao().clearAll()
        db.reminderDao().clearAll()
        db.messageDao().clearAll()
        db.threadDao().clearAll()
        db.senderRuleDao().clearAll()
        db.blockedSenderDao().clearAll()
        db.scheduledMessageDao().clearAll()
    }

    private suspend fun persistSmartArtifacts(msg: MessageEntity, senderDisplayName: String) {
        val extracted = SmartExtractor.extract(msg.address, msg.body, msg.timestamp)
        val sourceKey = if (msg.systemSmsId > 0) "sys_${msg.systemSmsId}" else "loc_${msg.localId}"

        extracted.transaction?.let { txn ->
            if (txn.kind != TransactionKind.BALANCE) {
                db.transactionDao().insertIgnore(
                    TransactionEntity(
                        threadId = msg.threadId,
                        messageLocalId = msg.localId,
                        sourceMessageKey = sourceKey,
                        senderName = senderDisplayName,
                        amount = txn.amount,
                        currency = txn.currency,
                        kind = txn.kind,
                        instrument = txn.instrument,
                        accountLast4 = txn.accountLast4,
                        merchant = txn.merchant,
                        balanceAfter = txn.balanceAfter,
                        spendCategory = txn.spendCategory,
                        timestamp = msg.timestamp,
                        yearMonth = Formatters.yearMonthKey(msg.timestamp)
                    )
                )
            }
        }

        extracted.reminder?.let { rem ->
            db.reminderDao().insertIgnore(
                ReminderEntity(
                    type = rem.type,
                    title = rem.title,
                    subtitle = rem.subtitle,
                    amount = rem.amount,
                    currency = rem.currency,
                    dueAtMillis = rem.dueAtMillis,
                    referenceCode = rem.referenceCode,
                    isAutoExtracted = true,
                    threadId = msg.threadId,
                    messageLocalId = msg.localId,
                    sourceMessageKey = sourceKey
                )
            )
        }
    }

    private fun buildBadge(extracted: com.sortbox.sms.core.model.SmartExtractionResult): Pair<String?, String?> {
        return when {
            extracted.otp != null -> "OTP ${extracted.otp.code}" to "OTP"
            extracted.reminder?.type == ReminderType.BILL -> {
                val amt = extracted.reminder.amount?.let { " · ${Formatters.formatCurrency(it, extracted.reminder.currency)}" } ?: ""
                "Bill due ${Formatters.formatShortDate(extracted.reminder.dueAtMillis)}$amt" to "BILL"
            }
            extracted.reminder?.type == ReminderType.TRAVEL -> {
                val pnr = extracted.reminder.referenceCode?.let { " $it" } ?: ""
                "Travel$pnr · ${Formatters.formatShortDate(extracted.reminder.dueAtMillis)}" to "TRAVEL"
            }
            extracted.transaction != null -> {
                val t = extracted.transaction
                val prefix = when (t.kind) {
                    TransactionKind.DEBIT -> "Spent"
                    TransactionKind.CREDIT -> "Received"
                    TransactionKind.REFUND -> "Refund"
                    TransactionKind.BALANCE -> "Bal"
                }
                val typeTag = if (t.kind == TransactionKind.CREDIT || t.kind == TransactionKind.REFUND) "TXN_CREDIT" else "TXN_DEBIT"
                "$prefix ${Formatters.formatCurrency(t.amount, t.currency)}" to typeTag
            }
            extracted.offer?.couponCode != null -> "Code: ${extracted.offer.couponCode}" to "OFFER"
            extracted.offer?.discountHighlight != null -> extracted.offer.discountHighlight to "OFFER"
            else -> null to null
        }
    }
}

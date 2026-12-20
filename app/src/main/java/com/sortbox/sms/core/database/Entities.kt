package com.sortbox.sms.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sortbox.sms.core.model.DeliveryStatus
import com.sortbox.sms.core.model.MessageType
import com.sortbox.sms.core.model.PaymentInstrument
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.model.TransactionKind

@Entity(
    tableName = "threads",
    indices = [
        Index(value = ["normalizedAddress"]),
        Index(value = ["category", "isArchived", "isBlocked", "lastTimestamp"])
    ]
)
data class ThreadEntity(
    @PrimaryKey val threadId: Long,
    val address: String,
    val normalizedAddress: String,
    val displayName: String,
    val contactPhotoUri: String? = null,
    val snippet: String,
    val lastTimestamp: Long,
    val unreadCount: Int = 0,
    val messageCount: Int = 0,
    val category: SmsCategory = SmsCategory.PERSONAL,
    val isCategoryUserLocked: Boolean = false,
    val isStarred: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val isBlocked: Boolean = false,
    val draftText: String = "",
    val latestOtpCode: String? = null,
    val latestOtpTimestamp: Long = 0L,
    val latestBadgeText: String? = null,
    val latestBadgeType: String? = null // OTP, TXN_DEBIT, TXN_CREDIT, BILL, TRAVEL, OFFER
)

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["threadId", "timestamp"]),
        Index(value = ["systemSmsId"]),
        Index(value = ["isStarred"]),
        Index(value = ["isOtp", "timestamp"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val systemSmsId: Long = -1L,
    val threadId: Long,
    val address: String,
    val normalizedAddress: String,
    val body: String,
    val timestamp: Long,
    val type: MessageType = MessageType.RECEIVED,
    val isRead: Boolean = true,
    val isStarred: Boolean = false,
    val category: SmsCategory = SmsCategory.PERSONAL,
    val subscriptionId: Int = -1,
    val deliveryStatus: DeliveryStatus = DeliveryStatus.NONE,
    val isOtp: Boolean = false,
    val otpCode: String? = null,
    val otpService: String? = null,
    val otpExpiryHint: String? = null,
    val couponCode: String? = null,
    val discountHighlight: String? = null,
    val smartSummary: String? = null,
    val smartSummaryType: String? = null,
    val isMmsPlaceholder: Boolean = false,
    val attachmentUri: String? = null
)

@Entity(
    tableName = "sender_rules",
    indices = [Index(value = ["normalizedAddress"], unique = true)]
)
data class SenderRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val normalizedAddress: String,
    val displayLabel: String,
    val category: SmsCategory,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "blocked_senders",
    indices = [Index(value = ["normalizedAddress"], unique = true)]
)
data class BlockedSenderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val normalizedAddress: String,
    val originalAddress: String,
    val reason: String = "Blocked by user",
    val blockedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["dueAtMillis"]),
        Index(value = ["sourceMessageKey"], unique = true)
    ]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: ReminderType,
    val title: String,
    val subtitle: String,
    val amount: Double? = null,
    val currency: String = "INR",
    val dueAtMillis: Long,
    val referenceCode: String? = null,
    val isCompleted: Boolean = false,
    val isAutoExtracted: Boolean = false,
    val threadId: Long? = null,
    val messageLocalId: Long? = null,
    val sourceMessageKey: String? = null,
    val notifiedAtMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["yearMonth", "kind"]),
        Index(value = ["sourceMessageKey"], unique = true),
        Index(value = ["timestamp"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val threadId: Long,
    val messageLocalId: Long,
    val sourceMessageKey: String,
    val senderName: String,
    val amount: Double,
    val currency: String,
    val kind: TransactionKind,
    val instrument: PaymentInstrument,
    val accountLast4: String?,
    val merchant: String?,
    val balanceAfter: Double?,
    val spendCategory: String,
    val timestamp: Long,
    val yearMonth: String
)

@Entity(
    tableName = "scheduled_messages",
    indices = [Index(value = ["status", "scheduledAtMillis"])]
)
data class ScheduledMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val threadId: Long,
    val recipientAddress: String,
    val recipientName: String,
    val body: String,
    val scheduledAtMillis: Long,
    val subscriptionId: Int = -1,
    val status: String = "PENDING", // PENDING, SENT, FAILED, CANCELLED
    val workRequestId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

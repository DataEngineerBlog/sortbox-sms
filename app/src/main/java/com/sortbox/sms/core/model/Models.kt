package com.sortbox.sms.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SmsCategory(val displayName: String) {
    PERSONAL("Personal"),
    TRANSACTIONS("Transactions"),
    PROMOTIONS("Promotions");

    companion object {
        fun fromName(name: String?): SmsCategory =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PERSONAL
    }
}

@Serializable
enum class MessageType(val code: Int) {
    RECEIVED(1),
    SENT(2),
    DRAFT(3),
    OUTBOX(4),
    FAILED(5),
    QUEUED(6);

    companion object {
        fun fromTelephonyType(type: Int): MessageType =
            entries.firstOrNull { it.code == type } ?: RECEIVED
    }
}

@Serializable
enum class DeliveryStatus(val label: String) {
    NONE(""),
    SENDING("Sending…"),
    SENT("Sent"),
    DELIVERED("Delivered"),
    FAILED("Failed")
}

@Serializable
enum class TransactionKind {
    DEBIT,
    CREDIT,
    BALANCE,
    REFUND
}

@Serializable
enum class PaymentInstrument(val label: String) {
    UPI("UPI"),
    CARD("Card"),
    BANK("Bank Transfer"),
    ATM("ATM"),
    WALLET("Wallet"),
    OTHER("Payment")
}

@Serializable
enum class ReminderType(val label: String) {
    BILL("Bill Due"),
    TRAVEL("Travel"),
    EVENT("Event"),
    APPOINTMENT("Appointment"),
    CUSTOM("Reminder")
}

@Serializable
enum class AppThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("Pure black (AMOLED)")
}

@Serializable
enum class AutoDeleteWindow(val label: String, val days: Int) {
    NEVER("Never", -1),
    ONE_DAY("After 24 hours", 1),
    THREE_DAYS("After 3 days", 3),
    SEVEN_DAYS("After 7 days", 7),
    FOURTEEN_DAYS("After 14 days", 14),
    THIRTY_DAYS("After 30 days", 30),
    SIXTY_DAYS("After 60 days", 60),
    NINETY_DAYS("After 90 days", 90)
}

@Serializable
enum class FontScaleOption(val label: String, val scale: Float) {
    COMPACT("Compact", 0.92f),
    STANDARD("Standard", 1.0f),
    LARGE("Large", 1.12f)
}

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val phoneNumber: String?
)

data class ContactEntry(
    val lookupKey: String,
    val displayName: String,
    val phoneNumber: String,
    val photoUri: String?
)

data class ParsedOtp(
    val code: String,
    val serviceName: String,
    val expiryHint: String? = null
)

data class ParsedTransaction(
    val amount: Double,
    val currency: String,
    val kind: TransactionKind,
    val instrument: PaymentInstrument,
    val accountLast4: String?,
    val merchant: String?,
    val balanceAfter: Double?,
    val spendCategory: String
)

data class ParsedReminder(
    val type: ReminderType,
    val title: String,
    val subtitle: String,
    val amount: Double? = null,
    val currency: String = "INR",
    val dueAtMillis: Long,
    val referenceCode: String? = null
)

data class ParsedOffer(
    val couponCode: String?,
    val discountHighlight: String?
)

data class SmartExtractionResult(
    val otp: ParsedOtp? = null,
    val transaction: ParsedTransaction? = null,
    val reminder: ParsedReminder? = null,
    val offer: ParsedOffer? = null
)

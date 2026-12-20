package com.sortbox.sms.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.sortbox.sms.core.model.DeliveryStatus
import com.sortbox.sms.core.model.MessageType
import com.sortbox.sms.core.model.PaymentInstrument
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.model.TransactionKind

class SortBoxTypeConverters {
    @TypeConverter fun fromCategory(v: SmsCategory): String = v.name
    @TypeConverter fun toCategory(v: String): SmsCategory = SmsCategory.fromName(v)

    @TypeConverter fun fromMessageType(v: MessageType): Int = v.code
    @TypeConverter fun toMessageType(v: Int): MessageType = MessageType.fromTelephonyType(v)

    @TypeConverter fun fromDeliveryStatus(v: DeliveryStatus): String = v.name
    @TypeConverter fun toDeliveryStatus(v: String): DeliveryStatus =
        runCatching { DeliveryStatus.valueOf(v) }.getOrDefault(DeliveryStatus.NONE)

    @TypeConverter fun fromTxnKind(v: TransactionKind): String = v.name
    @TypeConverter fun toTxnKind(v: String): TransactionKind =
        runCatching { TransactionKind.valueOf(v) }.getOrDefault(TransactionKind.DEBIT)

    @TypeConverter fun fromInstrument(v: PaymentInstrument): String = v.name
    @TypeConverter fun toInstrument(v: String): PaymentInstrument =
        runCatching { PaymentInstrument.valueOf(v) }.getOrDefault(PaymentInstrument.OTHER)

    @TypeConverter fun fromReminderType(v: ReminderType): String = v.name
    @TypeConverter fun toReminderType(v: String): ReminderType =
        runCatching { ReminderType.valueOf(v) }.getOrDefault(ReminderType.CUSTOM)
}

@Database(
    entities = [
        ThreadEntity::class,
        MessageEntity::class,
        SenderRuleEntity::class,
        BlockedSenderEntity::class,
        ReminderEntity::class,
        TransactionEntity::class,
        ScheduledMessageEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(SortBoxTypeConverters::class)
abstract class SortBoxDatabase : RoomDatabase() {
    abstract fun threadDao(): ThreadDao
    abstract fun messageDao(): MessageDao
    abstract fun senderRuleDao(): SenderRuleDao
    abstract fun blockedSenderDao(): BlockedSenderDao
    abstract fun reminderDao(): ReminderDao
    abstract fun transactionDao(): TransactionDao
    abstract fun scheduledMessageDao(): ScheduledMessageDao

    companion object {
        @Volatile
        private var INSTANCE: SortBoxDatabase? = null

        fun getInstance(context: Context): SortBoxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SortBoxDatabase::class.java,
                    "sortbox_sms.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

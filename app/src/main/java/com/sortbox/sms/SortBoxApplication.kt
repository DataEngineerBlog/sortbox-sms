package com.sortbox.sms

import android.app.Application
import com.sortbox.sms.core.database.SortBoxDatabase
import com.sortbox.sms.core.preferences.UserPreferences
import com.sortbox.sms.data.notification.NotificationHelper
import com.sortbox.sms.data.repository.BackupRepository
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.data.telephony.ContactLookup
import com.sortbox.sms.data.telephony.SmsSender
import com.sortbox.sms.data.telephony.TelephonySyncRepository
import com.sortbox.sms.data.worker.AutoDeleteWorker
import com.sortbox.sms.data.worker.ReminderWorker

class SortBoxApplication : Application() {

    lateinit var database: SortBoxDatabase
        private set
    lateinit var userPreferences: UserPreferences
        private set
    lateinit var repository: SmsRepository
        private set
    lateinit var backupRepository: BackupRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = SortBoxDatabase.getInstance(this)
        userPreferences = UserPreferences(this)
        val telephony = TelephonySyncRepository(this)
        val contactLookup = ContactLookup(this)
        val smsSender = SmsSender(this)
        repository = SmsRepository(
            context = this,
            db = database,
            preferences = userPreferences,
            telephony = telephony,
            contactLookup = contactLookup,
            smsSender = smsSender
        )
        backupRepository = BackupRepository(this, database)

        NotificationHelper.createChannels(this)
        AutoDeleteWorker.schedule(this)
        ReminderWorker.schedule(this)
    }
}

package com.sortbox.sms

import com.google.common.truth.Truth.assertThat
import com.sortbox.sms.data.repository.BackupBlocked
import com.sortbox.sms.data.repository.BackupPayload
import com.sortbox.sms.data.repository.BackupReminder
import com.sortbox.sms.data.repository.BackupRule
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test

class BackupSerializationTest {

    @Test
    fun roundTripBackupPayload_preservesAllFields() {
        val original = BackupPayload(
            version = 1,
            exportedAtMillis = 1766200000000L,
            senderRules = listOf(BackupRule("HDFCBK", "HDFC Bank", "TRANSACTIONS")),
            blockedSenders = listOf(BackupBlocked("SPAMCO", "AD-SPAMCO-P", "Blocked by user")),
            reminders = listOf(
                BackupReminder(
                    type = "BILL",
                    title = "Internet Bill",
                    subtitle = "ACT Fibernet",
                    amount = 999.0,
                    currency = "INR",
                    dueAtMillis = 1766800000000L,
                    isCompleted = false
                )
            ),
            starredMessageSystemIds = listOf(101L, 202L),
            archivedThreadIds = listOf(7L),
            pinnedThreadIds = listOf(3L)
        )

        val json = Json { prettyPrint = false; ignoreUnknownKeys = true }
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertThat(decoded).isEqualTo(original)
    }
}

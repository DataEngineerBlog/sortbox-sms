package com.sortbox.sms.ui.thread

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sortbox.sms.core.database.MessageEntity
import com.sortbox.sms.core.database.ScheduledMessageEntity
import com.sortbox.sms.core.database.ThreadEntity
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.SimInfo
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.data.notification.NotificationHelper
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.data.worker.ScheduledSmsWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThreadViewModel(
    private val context: Context,
    private val threadId: Long,
    private val repository: SmsRepository
) : ViewModel() {

    val thread: StateFlow<ThreadEntity?> = repository.observeThread(threadId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val messages: StateFlow<List<MessageEntity>> = repository.observeMessages(threadId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledMessages: StateFlow<List<ScheduledMessageEntity>> =
        repository.observeScheduledForThread(threadId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSims: List<SimInfo> = repository.smsSender.getActiveSims()

    val enableSmartReplies: StateFlow<Boolean> = repository.preferences.settingsFlow
        .let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { emit(it.enableSmartReplies) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _selectedSimId = MutableStateFlow(activeSims.firstOrNull()?.subscriptionId ?: -1)
    val selectedSimId: StateFlow<Int> = _selectedSimId.asStateFlow()

    init {
        viewModelScope.launch {
            repository.markThreadsRead(listOf(threadId))
            NotificationHelper.cancelThreadNotification(context, threadId)
        }
    }

    fun selectSim(subscriptionId: Int) {
        _selectedSimId.value = subscriptionId
    }

    fun send(rawText: String) {
        val currentThread = thread.value ?: return
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val settings = repository.preferences.settingsFlow.first()
            val finalBody = if (settings.enableSignature && settings.signatureText.isNotBlank()) {
                "$trimmed\n${settings.signatureText.trim()}"
            } else trimmed
            repository.sendNewMessage(
                recipientAddress = currentThread.address,
                body = finalBody,
                existingThreadId = threadId,
                subscriptionId = _selectedSimId.value
            )
        }
    }

    fun scheduleMessage(rawText: String, sendAtMillis: Long) {
        val currentThread = thread.value ?: return
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = repository.db.scheduledMessageDao().insert(
                ScheduledMessageEntity(
                    threadId = threadId,
                    recipientAddress = currentThread.address,
                    recipientName = currentThread.displayName,
                    body = trimmed,
                    scheduledAtMillis = sendAtMillis,
                    subscriptionId = _selectedSimId.value
                )
            )
            val workId = ScheduledSmsWorker.enqueue(context, id, sendAtMillis)
            repository.db.scheduledMessageDao().getById(id)?.let { existing ->
                repository.db.scheduledMessageDao().insert(existing.copy(workRequestId = workId))
            }
        }
    }

    fun cancelScheduled(item: ScheduledMessageEntity) {
        viewModelScope.launch {
            ScheduledSmsWorker.cancel(context, item.workRequestId)
            repository.db.scheduledMessageDao().updateStatus(item.id, "CANCELLED")
        }
    }

    fun saveDraft(draft: String) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            repository.saveDraft(threadId, draft)
        }
    }

    fun retry(localId: Long) {
        viewModelScope.launch { repository.retrySend(localId) }
    }

    fun toggleStarMessage(msg: MessageEntity) {
        viewModelScope.launch { repository.toggleStarredMessage(msg.localId, !msg.isStarred) }
    }

    fun deleteMessage(localId: Long) {
        viewModelScope.launch { repository.deleteMessage(localId) }
    }

    fun createReminderFromMessage(msg: MessageEntity, title: String) {
        viewModelScope.launch {
            repository.addCustomReminder(
                type = ReminderType.CUSTOM,
                title = title,
                subtitle = msg.body.take(80),
                dueAtMillis = System.currentTimeMillis() + 24L * 3600_000L,
                threadId = msg.threadId,
                messageLocalId = msg.localId
            )
        }
    }

    fun toggleThreadMute() {
        val current = thread.value ?: return
        viewModelScope.launch { repository.setMuted(threadId, !current.isMuted) }
    }

    fun toggleThreadStar() {
        val current = thread.value ?: return
        viewModelScope.launch { repository.setStarredThreads(listOf(threadId), !current.isStarred) }
    }

    fun moveThreadCategory(category: SmsCategory) {
        viewModelScope.launch { repository.moveThreadsToCategory(listOf(threadId), category, saveSenderRule = true) }
    }

    fun blockThread(onDone: () -> Unit = {}) {
        val current = thread.value ?: return
        viewModelScope.launch {
            repository.blockSender(current.address)
            onDone()
        }
    }

    fun deleteThread(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteThreads(listOf(threadId))
            onDone()
        }
    }

    class Factory(
        private val context: Context,
        private val threadId: Long,
        private val repository: SmsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ThreadViewModel(context.applicationContext, threadId, repository) as T
    }
}

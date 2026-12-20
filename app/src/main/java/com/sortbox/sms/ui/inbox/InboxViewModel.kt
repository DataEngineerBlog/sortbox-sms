package com.sortbox.sms.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sortbox.sms.core.database.ThreadEntity
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.data.repository.SmsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InboxViewModel(private val repository: SmsRepository) : ViewModel() {

    val personalThreads: StateFlow<List<ThreadEntity>> =
        repository.observeThreads(SmsCategory.PERSONAL)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactionThreads: StateFlow<List<ThreadEntity>> =
        repository.observeThreads(SmsCategory.TRANSACTIONS)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val promotionThreads: StateFlow<List<ThreadEntity>> =
        repository.observeThreads(SmsCategory.PROMOTIONS)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalUnread: StateFlow<Int> =
        repository.observeUnreadCount(SmsCategory.PERSONAL)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val txnUnread: StateFlow<Int> =
        repository.observeUnreadCount(SmsCategory.TRANSACTIONS)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val promoUnread: StateFlow<Int> =
        repository.observeUnreadCount(SmsCategory.PROMOTIONS)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val upcomingRemindersCount: StateFlow<Int> =
        repository.observeUpcomingRemindersCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    private val _unreadOnly = MutableStateFlow(false)
    val unreadOnly: StateFlow<Boolean> = _unreadOnly.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun toggleSelect(threadId: Long) {
        _selectedIds.value = _selectedIds.value.let { current ->
            if (threadId in current) current - threadId else current + threadId
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun toggleUnreadOnly() {
        _unreadOnly.value = !_unreadOnly.value
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                repository.syncInbox()
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun archiveThreads(ids: List<Long>) {
        viewModelScope.launch {
            repository.setArchived(ids, true)
            clearSelection()
        }
    }

    fun unarchiveThreads(ids: List<Long>) {
        viewModelScope.launch { repository.setArchived(ids, false) }
    }

    fun toggleReadStatus(thread: ThreadEntity) {
        viewModelScope.launch {
            if (thread.unreadCount > 0) {
                repository.markThreadsRead(listOf(thread.threadId))
            } else {
                repository.markThreadsUnread(listOf(thread.threadId))
            }
        }
    }

    fun markSelectedRead() {
        val ids = _selectedIds.value.toList()
        viewModelScope.launch {
            repository.markThreadsRead(ids)
            clearSelection()
        }
    }

    fun markAllInCategoryRead(category: SmsCategory) {
        val list = when (category) {
            SmsCategory.PERSONAL -> personalThreads.value
            SmsCategory.TRANSACTIONS -> transactionThreads.value
            SmsCategory.PROMOTIONS -> promotionThreads.value
        }
        val unreadIds = list.filter { it.unreadCount > 0 }.map { it.threadId }
        viewModelScope.launch { repository.markThreadsRead(unreadIds) }
    }

    fun toggleStarSelected() {
        val ids = _selectedIds.value
        val all = personalThreads.value + transactionThreads.value + promotionThreads.value
        val shouldStar = all.filter { it.threadId in ids }.any { !it.isStarred }
        viewModelScope.launch {
            repository.setStarredThreads(ids.toList(), shouldStar)
            clearSelection()
        }
    }

    fun togglePinSelected() {
        val ids = _selectedIds.value
        val all = personalThreads.value + transactionThreads.value + promotionThreads.value
        val shouldPin = all.filter { it.threadId in ids }.any { !it.isPinned }
        viewModelScope.launch {
            repository.setPinnedThreads(ids.toList(), shouldPin)
            clearSelection()
        }
    }

    fun moveSelectedToCategory(category: SmsCategory, alwaysApplyRule: Boolean = true) {
        val ids = _selectedIds.value.toList()
        viewModelScope.launch {
            repository.moveThreadsToCategory(ids, category, alwaysApplyRule)
            clearSelection()
        }
    }

    fun blockSelected() {
        val all = personalThreads.value + transactionThreads.value + promotionThreads.value
        val addresses = all.filter { it.threadId in _selectedIds.value }.map { it.address }.distinct()
        viewModelScope.launch {
            addresses.forEach { repository.blockSender(it) }
            clearSelection()
        }
    }

    fun deleteSelected() {
        val ids = _selectedIds.value.toList()
        viewModelScope.launch {
            repository.deleteThreads(ids)
            clearSelection()
        }
    }

    class Factory(private val repository: SmsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = InboxViewModel(repository) as T
    }
}

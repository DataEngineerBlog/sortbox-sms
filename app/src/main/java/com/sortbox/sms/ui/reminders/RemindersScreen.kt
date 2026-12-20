package com.sortbox.sms.ui.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sortbox.sms.core.database.ReminderEntity
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.ui.components.EmptyStateView
import com.sortbox.sms.ui.theme.SemanticBillBg
import com.sortbox.sms.ui.theme.SemanticBillFg
import com.sortbox.sms.ui.theme.SemanticCreditBg
import com.sortbox.sms.ui.theme.SemanticCreditFg
import com.sortbox.sms.ui.theme.SemanticOtpBg
import com.sortbox.sms.ui.theme.SemanticOtpFg
import com.sortbox.sms.ui.theme.SemanticTravelBg
import com.sortbox.sms.ui.theme.SemanticTravelFg
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemindersViewModel(private val repository: SmsRepository) : ViewModel() {

    val reminders: StateFlow<List<ReminderEntity>> =
        repository.observeReminders()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleComplete(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.setReminderCompleted(reminder.id, !reminder.isCompleted)
        }
    }

    fun snoozeOneDay(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.snoozeReminder(reminder.id, 24L * 3600_000L)
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteReminder(id)
        }
    }

    fun addCustomReminder(title: String, note: String, type: ReminderType, daysAhead: Int, amountText: String) {
        val dueAt = System.currentTimeMillis() + daysAhead * 24L * 3600_000L
        val amount = amountText.replace(",", "").toDoubleOrNull()
        viewModelScope.launch {
            repository.addCustomReminder(
                type = type,
                title = title.trim(),
                subtitle = note.trim().ifEmpty { "Custom reminder" },
                dueAtMillis = dueAt,
                amount = amount
            )
        }
    }

    class Factory(private val repository: SmsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = RemindersViewModel(repository) as T
    }
}

@Composable
fun RemindersContent(
    viewModel: RemindersViewModel,
    onOpenThread: (Long) -> Unit
) {
    val reminders by viewModel.reminders.collectAsState()
    var filter by remember { mutableStateOf("Upcoming") }
    var showAddDialog by remember { mutableStateOf(false) }

    val startOfToday = remember { Formatters.startOfTodayMillis() }

    val filtered = remember(reminders, filter, startOfToday) {
        when (filter) {
            "Bills" -> reminders.filter {
                it.type == ReminderType.BILL && !it.isCompleted && it.dueAtMillis >= startOfToday
            }
            "Travel" -> reminders.filter {
                it.type == ReminderType.TRAVEL && !it.isCompleted && it.dueAtMillis >= startOfToday
            }
            "Past" -> reminders
                .filter { !it.isCompleted && it.dueAtMillis < startOfToday }
                .sortedByDescending { it.dueAtMillis }
            "Done" -> reminders
                .filter { it.isCompleted }
                .sortedByDescending { it.dueAtMillis }
            else -> reminders.filter { !it.isCompleted && it.dueAtMillis >= startOfToday }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("Upcoming", "Bills", "Travel", "Past", "Done")) { label ->
                    FilterChip(
                        selected = filter == label,
                        onClick = { filter = label },
                        label = { Text(label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.EventAvailable,
                    title = "No ${filter.lowercase()} reminders",
                    subtitle = "Bills, EMIs, flight/train PNRs, and appointments are auto-detected from SMS — or tap + to add your own."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            isPast = !reminder.isCompleted && reminder.dueAtMillis < startOfToday,
                            onClick = { reminder.threadId?.let(onOpenThread) },
                            onComplete = { viewModel.toggleComplete(reminder) },
                            onSnooze = { viewModel.snoozeOneDay(reminder) },
                            onDelete = { viewModel.deleteReminder(reminder.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add reminder")
        }
    }

    if (showAddDialog) {
        AddReminderDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, note, type, daysAhead, amt ->
                viewModel.addCustomReminder(title, note, type, daysAhead, amt)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    isPast: Boolean,
    onClick: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onDelete: () -> Unit
) {
    val (bg, fg, icon) = when (reminder.type) {
        ReminderType.BILL -> Triple(SemanticBillBg, SemanticBillFg, Icons.AutoMirrored.Outlined.ReceiptLong)
        ReminderType.TRAVEL -> Triple(SemanticTravelBg, SemanticTravelFg, Icons.Outlined.Flight)
        ReminderType.APPOINTMENT -> Triple(SemanticCreditBg, SemanticCreditFg, Icons.Outlined.MedicalServices)
        ReminderType.EVENT -> Triple(SemanticOtpBg, SemanticOtpFg, Icons.Outlined.Event)
        ReminderType.CUSTOM -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Icons.Outlined.EventAvailable)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(21.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        text = reminder.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (reminder.amount != null) {
                    Text(
                        text = Formatters.formatCurrency(reminder.amount, reminder.currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                } else if (!reminder.isCompleted) {
                    val countdown = Formatters.formatDueCountdown(reminder.dueAtMillis)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isPast) SemanticBillBg else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = countdown,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPast) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildString {
                    if (isPast) append("Past · ")
                    append("Due ${Formatters.formatShortDate(reminder.dueAtMillis)}")
                    if (reminder.isAutoExtracted) append(" · Auto-detected")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isPast) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 54.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 54.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (reminder.threadId != null) {
                    OutlinedButton(
                        onClick = onClick,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            "View SMS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onComplete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "Mark done",
                            tint = if (reminder.isCompleted) SemanticCreditFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (!reminder.isCompleted) {
                        IconButton(onClick = onSnooze, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.Snooze,
                                contentDescription = "Snooze 1 day",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete reminder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, note: String, type: ReminderType, daysAhead: Int, amountText: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ReminderType.BILL) }
    var daysAhead by remember { mutableStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Rent, WiFi bill)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ReminderType.BILL, ReminderType.TRAVEL, ReminderType.CUSTOM).forEach { rt ->
                        FilterChip(
                            selected = type == rt,
                            onClick = { type = rt },
                            label = { Text(rt.label.split(" ").first()) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Today", 1 to "Tomorrow", 7 to "In 7d").forEach { (d, lbl) ->
                        FilterChip(
                            selected = daysAhead == d,
                            onClick = { daysAhead = d },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onSave(title, note, type, daysAhead, amount) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

package com.sortbox.sms.ui.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sortbox.sms.core.model.ContactEntry
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.ui.components.SenderAvatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeScreen(
    repository: SmsRepository,
    initialAddress: String,
    initialBody: String,
    onBack: () -> Unit,
    onThreadCreated: (Long) -> Unit
) {
    var recipient by remember { mutableStateOf(initialAddress) }
    var messageBody by remember { mutableStateOf(initialBody) }
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var isSending by remember { mutableStateOf(false) }
    val activeSims = remember { repository.smsSender.getActiveSims() }
    var selectedSimId by remember { mutableIntStateOf(activeSims.firstOrNull()?.subscriptionId ?: -1) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(recipient) {
        contacts = repository.contactLookup.searchContacts(recipient)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("New Message") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                label = { Text("To (phone number or contact)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (activeSims.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeSims.forEach { sim ->
                        FilterChip(
                            selected = selectedSimId == sim.subscriptionId,
                            onClick = { selectedSimId = sim.subscriptionId },
                            leadingIcon = { Icon(Icons.Outlined.SimCard, null, Modifier.size(16.dp)) },
                            label = { Text("SIM ${sim.slotIndex + 1} · ${sim.displayName}") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (contacts.isNotEmpty() && recipient.none { it.isDigit() && recipient.length >= 10 }) {
                Text("Contacts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(contacts, key = { "${it.lookupKey}_${it.phoneNumber}" }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { recipient = c.phoneNumber }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SenderAvatar(displayName = c.displayName, size = 40.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(c.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(c.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = messageBody,
                onValueChange = { messageBody = it },
                label = { Text("Write your message") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                enabled = recipient.isNotBlank() && messageBody.isNotBlank() && !isSending,
                onClick = {
                    isSending = true
                    scope.launch {
                        val settings = repository.preferences.settingsFlow.first()
                        val raw = messageBody.trim()
                        val finalBody = if (settings.enableSignature && settings.signatureText.isNotBlank()) {
                            "$raw\n${settings.signatureText.trim()}"
                        } else raw
                        val threadId = repository.sendNewMessage(
                            recipientAddress = recipient.trim(),
                            body = finalBody,
                            subscriptionId = selectedSimId
                        )
                        isSending = false
                        onThreadCreated(threadId)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSending) "Sending…" else "Send SMS")
            }
        }
    }
}

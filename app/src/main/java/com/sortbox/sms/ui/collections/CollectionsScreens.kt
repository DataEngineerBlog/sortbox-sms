package com.sortbox.sms.ui.collections

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.ui.components.EmptyStateView
import com.sortbox.sms.ui.components.SmartBadgeChip
import com.sortbox.sms.ui.components.SwipeableThreadRow
import com.sortbox.sms.ui.components.copyTextWithToast
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredScreen(
    repository: SmsRepository,
    onBack: () -> Unit,
    onOpenThread: (Long) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Starred Messages", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            StarredContent(repository = repository, onOpenThread = onOpenThread)
        }
    }
}

@Composable
fun StarredContent(
    repository: SmsRepository,
    onOpenThread: (Long) -> Unit
) {
    val starredMessages by repository.observeStarredMessages().collectAsState(initial = emptyList())
    val starredThreads by repository.observeStarredThreads().collectAsState(initial = emptyList())

    if (starredMessages.isEmpty() && starredThreads.isEmpty()) {
        EmptyStateView(
            Icons.Outlined.StarOutline,
            "No starred messages",
            "Long-press any important message or conversation to star it. Starred items are protected from auto-delete."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(starredMessages, key = { "m_${it.localId}" }) { msg ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenThread(msg.threadId) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Formatters.displaySenderName(msg.address, null), style = MaterialTheme.typography.titleSmall)
                            Text(Formatters.formatListTimestamp(msg.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(msg.body, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            items(starredThreads, key = { "t_${it.threadId}" }) { thread ->
                SwipeableThreadRow(
                    thread = thread,
                    isSelected = false,
                    enableSwipe = false,
                    onClick = { onOpenThread(thread.threadId) },
                    onLongClick = {},
                    onSwipeArchive = {},
                    onSwipeToggleRead = {}
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedScreen(
    repository: SmsRepository,
    onBack: () -> Unit,
    onOpenThread: (Long) -> Unit
) {
    val archived by repository.observeArchivedThreads().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Archived", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        if (archived.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyStateView(
                    Icons.Outlined.Archive,
                    "No archived chats",
                    "Swipe left on any conversation to archive it without deleting."
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(archived, key = { it.threadId }) { thread ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            SwipeableThreadRow(
                                thread = thread,
                                isSelected = false,
                                enableSwipe = false,
                                onClick = { onOpenThread(thread.threadId) },
                                onLongClick = {},
                                onSwipeArchive = {},
                                onSwipeToggleRead = {}
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                repository.setArchived(listOf(thread.threadId), false)
                                Toast.makeText(context, "Restored to inbox", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Outlined.Unarchive, contentDescription = "Unarchive")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedSendersScreen(
    repository: SmsRepository,
    onBack: () -> Unit
) {
    val blocked by repository.observeBlockedSenders().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Blocked Senders", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        if (blocked.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyStateView(
                    Icons.Outlined.Block,
                    "No blocked senders",
                    "Block spam senders from any conversation menu to silence and hide them."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(blocked, key = { it.normalizedAddress }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.originalAddress, style = MaterialTheme.typography.titleSmall)
                                Text(item.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    repository.unblockSender(item.normalizedAddress)
                                    Toast.makeText(context, "Unblocked", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("Unblock") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffersScreen(
    repository: SmsRepository,
    onBack: () -> Unit,
    onOpenThread: (Long) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Offers & Coupons", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            OffersContent(repository = repository, onOpenThread = onOpenThread)
        }
    }
}

@Composable
fun OffersContent(
    repository: SmsRepository,
    onOpenThread: (Long) -> Unit
) {
    val offers by repository.observeOffers().collectAsState(initial = emptyList())
    val context = LocalContext.current

    if (offers.isEmpty()) {
        EmptyStateView(
            Icons.Outlined.LocalOffer,
            "No active coupon offers",
            "Promotional messages containing discounts, cashback, or coupon codes are gathered here."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(offers, key = { it.localId }) { msg ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenThread(msg.threadId) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Formatters.displaySenderName(msg.address, null), style = MaterialTheme.typography.titleSmall)
                            Text(Formatters.formatShortDate(msg.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(msg.body, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            msg.discountHighlight?.let {
                                SmartBadgeChip(it, "OFFER")
                            }
                            msg.couponCode?.let { code ->
                                SmartBadgeChip(
                                    text = "Copy $code",
                                    badgeType = "OTP",
                                    showCopyIcon = true,
                                    onClick = { copyTextWithToast(context, "Coupon", code) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SenderRulesScreen(
    repository: SmsRepository,
    onBack: () -> Unit
) {
    val rules by repository.observeSenderRules().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Sender Rules", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        if (rules.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyStateView(
                    Icons.AutoMirrored.Outlined.Rule,
                    "No custom rules yet",
                    "Whenever you move a sender to Personal, Transactions, or Promotions, a rule is saved here automatically."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rules, key = { it.normalizedAddress }) { rule ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(rule.displayLabel, style = MaterialTheme.typography.titleSmall)
                                Text("Always move to ${rule.category.displayName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                scope.launch { repository.deleteSenderRule(rule.normalizedAddress) }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete rule")
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.sortbox.sms.ui.thread

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sortbox.sms.core.database.MessageEntity
import com.sortbox.sms.core.model.DeliveryStatus
import com.sortbox.sms.core.model.MessageType
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.domain.classifier.QuickReplyGenerator
import com.sortbox.sms.ui.components.SenderAvatar
import com.sortbox.sms.ui.components.SmartBadgeChip
import com.sortbox.sms.ui.components.copyTextWithToast
import com.sortbox.sms.ui.theme.SemanticBillFg
import com.sortbox.sms.ui.theme.SemanticOtpBg
import com.sortbox.sms.ui.theme.SemanticOtpFg
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ThreadScreen(
    viewModel: ThreadViewModel,
    onBack: () -> Unit,
    onForward: (String) -> Unit
) {
    val context = LocalContext.current
    val thread by viewModel.thread.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val scheduled by viewModel.scheduledMessages.collectAsState()
    val selectedSimId by viewModel.selectedSimId.collectAsState()
    val enableSmartReplies by viewModel.enableSmartReplies.collectAsState()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    val latestInputText by androidx.compose.runtime.rememberUpdatedState(inputText)
    var draftInitialized by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var detailsMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var showDeleteThreadDialog by remember { mutableStateOf(false) }

    LaunchedEffect(thread?.draftText) {
        if (!draftInitialized && thread != null) {
            inputText = thread?.draftText ?: ""
            draftInitialized = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.saveDraft(latestInputText)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            // Account for date divider header items inside the LazyColumn
            val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            listState.animateScrollToItem(lastIndex)
        }
    }

    val lastIncoming = messages.lastOrNull { it.type == MessageType.RECEIVED }
    val freshOtpMsg = messages.lastOrNull {
        it.isOtp && !it.otpCode.isNullOrBlank() &&
            (System.currentTimeMillis() - it.timestamp) < 24L * 3600_000L
    }
    val quickReplies = remember(lastIncoming?.body, thread?.category, enableSmartReplies) {
        if (enableSmartReplies && thread?.category == SmsCategory.PERSONAL) QuickReplyGenerator.suggest(lastIncoming?.body)
        else emptyList()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SenderAvatar(
                            displayName = thread?.displayName ?: "",
                            category = thread?.category ?: SmsCategory.PERSONAL,
                            isAlphanumeric = thread?.address?.any { it.isLetter() } ?: false,
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = thread?.displayName ?: "Conversation",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    thread?.address?.takeIf { it.isNotBlank() },
                                    thread?.category?.displayName
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    if (thread != null && !thread!!.address.any { it.isLetter() }) {
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${thread!!.address}")))
                            }
                        }) {
                            Icon(Icons.Outlined.Call, contentDescription = "Call sender")
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Move category") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null) },
                                onClick = { showMenu = false; showMoveDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (thread?.isStarred == true) "Unstar chat" else "Star chat") },
                                leadingIcon = { Icon(if (thread?.isStarred == true) Icons.Outlined.Star else Icons.Outlined.StarOutline, null) },
                                onClick = { showMenu = false; viewModel.toggleThreadStar() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (thread?.isMuted == true) "Unmute notifications" else "Mute notifications") },
                                leadingIcon = { Icon(if (thread?.isMuted == true) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff, null) },
                                onClick = { showMenu = false; viewModel.toggleThreadMute() }
                            )
                            DropdownMenuItem(
                                text = { Text("Block sender") },
                                leadingIcon = { Icon(Icons.Outlined.Block, null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.blockThread {
                                        Toast.makeText(context, "Sender blocked", Toast.LENGTH_SHORT).show()
                                        onBack()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete conversation", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { showMenu = false; showDeleteThreadDialog = true }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                if (scheduled.isNotEmpty()) {
                    scheduled.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Scheduled ${Formatters.formatFullDateTime(item.scheduledAtMillis)}: ${item.body}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.cancelScheduled(item) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Cancel scheduled", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (quickReplies.isNotEmpty() && inputText.isEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(quickReplies) { reply ->
                            AssistChip(
                                onClick = { viewModel.send(reply) },
                                label = { Text(reply, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }

                if (viewModel.activeSims.size > 1) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        viewModel.activeSims.forEach { sim ->
                            FilterChip(
                                selected = selectedSimId == sim.subscriptionId,
                                onClick = { viewModel.selectSim(sim.subscriptionId) },
                                leadingIcon = { Icon(Icons.Outlined.SimCard, null, Modifier.size(14.dp)) },
                                label = { Text("SIM ${sim.slotIndex + 1} · ${sim.displayName}", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(
                        onClick = { if (inputText.isNotBlank()) showScheduleDialog = true else Toast.makeText(context, "Type a message to schedule", Toast.LENGTH_SHORT).show() }
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = "Schedule SMS", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Text message") },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                viewModel.send(inputText)
                                inputText = ""
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Send",
                            tint = if (inputText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            // Sticky Smart OTP Quick-Copy Card
            if (freshOtpMsg != null) {
                val otp = freshOtpMsg.otpCode!!
                Card(
                    colors = CardDefaults.cardColors(containerColor = SemanticOtpBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Latest OTP from ${freshOtpMsg.otpService ?: thread?.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticOtpFg
                            )
                            Text(
                                otp,
                                style = MaterialTheme.typography.headlineMedium,
                                color = SemanticOtpFg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = { copyTextWithToast(context, "OTP", otp) }) {
                            Icon(Icons.Outlined.ContentCopy, null, tint = SemanticOtpFg, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("COPY", color = SemanticOtpFg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                messages.forEachIndexed { index, msg ->
                    val prev = messages.getOrNull(index - 1)
                    val showDayHeader = prev == null ||
                        Formatters.formatDayHeader(prev.timestamp) != Formatters.formatDayHeader(msg.timestamp)

                    if (showDayHeader) {
                        item(key = "hdr_${msg.localId}") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = Formatters.formatDayHeader(msg.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = msg.localId) {
                        val isOutgoing = msg.type != MessageType.RECEIVED
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isOutgoing) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (isOutgoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (isOutgoing) 18.dp else 4.dp,
                                    bottomEnd = if (isOutgoing) 4.dp else 18.dp
                                ),
                                tonalElevation = if (isOutgoing) 0.dp else 1.dp,
                                modifier = Modifier
                                    .widthIn(max = 310.dp)
                                    .combinedClickable(
                                        onClick = {
                                            if (msg.deliveryStatus == DeliveryStatus.FAILED) {
                                                viewModel.retry(msg.localId)
                                            }
                                        },
                                        onLongClick = { selectedMessage = msg }
                                    )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(
                                        text = msg.body,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!msg.otpCode.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        SmartBadgeChip(
                                            text = "Copy OTP ${msg.otpCode}",
                                            badgeType = "OTP",
                                            showCopyIcon = true,
                                            onClick = { copyTextWithToast(context, "OTP", msg.otpCode) }
                                        )
                                    } else if (!msg.couponCode.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        SmartBadgeChip(
                                            text = "Code: ${msg.couponCode}",
                                            badgeType = "OFFER",
                                            showCopyIcon = true,
                                            onClick = { copyTextWithToast(context, "Coupon", msg.couponCode) }
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        if (msg.isStarred) {
                                            Icon(Icons.Outlined.Star, null, tint = if (isOutgoing) Color.White else SemanticBillFg, modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = Formatters.formatTimeOnly(msg.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOutgoing) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isOutgoing) {
                                            when (msg.deliveryStatus) {
                                                DeliveryStatus.FAILED -> Icon(Icons.Outlined.ErrorOutline, "Failed, tap to retry", tint = Color(0xFFFFCDD2), modifier = Modifier.size(14.dp))
                                                DeliveryStatus.DELIVERED -> Icon(Icons.Outlined.DoneAll, "Delivered", tint = Color.White, modifier = Modifier.size(14.dp))
                                                else -> Text(msg.deliveryStatus.label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Long-Press Actions
    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            title = { Text("Message options") },
            text = {
                Column {
                    TextButton(onClick = { copyTextWithToast(context, "Message", msg.body); selectedMessage = null }, modifier = Modifier.fillMaxWidth()) {
                        Text("Copy text", modifier = Modifier.fillMaxWidth())
                    }
                    if (!msg.otpCode.isNullOrBlank()) {
                        TextButton(onClick = { copyTextWithToast(context, "OTP", msg.otpCode); selectedMessage = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("Copy OTP (${msg.otpCode})", modifier = Modifier.fillMaxWidth())
                        }
                    }
                    TextButton(onClick = { viewModel.toggleStarMessage(msg); selectedMessage = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (msg.isStarred) "Unstar message" else "Star message", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { onForward(msg.body); selectedMessage = null }, modifier = Modifier.fillMaxWidth()) {
                        Text("Forward", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = {
                        viewModel.createReminderFromMessage(msg, "Follow up: ${thread?.displayName ?: msg.address}")
                        Toast.makeText(context, "Reminder added for tomorrow", Toast.LENGTH_SHORT).show()
                        selectedMessage = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Create reminder", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { detailsMessage = msg; selectedMessage = null }, modifier = Modifier.fillMaxWidth()) {
                        Text("View details", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(onClick = { viewModel.deleteMessage(msg.localId); selectedMessage = null }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete message", color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedMessage = null }) { Text("Close") } }
        )
    }

    detailsMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { detailsMessage = null },
            title = { Text("Message Details") },
            text = {
                Text(
                    "From: ${msg.address}\n" +
                        "Category: ${msg.category.displayName}\n" +
                        "Time: ${Formatters.formatFullDateTime(msg.timestamp)}\n" +
                        "Type: ${msg.type.name}\n" +
                        if (msg.subscriptionId >= 0) "SIM Sub ID: ${msg.subscriptionId}" else ""
                )
            },
            confirmButton = { TextButton(onClick = { detailsMessage = null }) { Text("OK") } }
        )
    }

    if (showMoveDialog) {
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move sender to category") },
            text = {
                Column {
                    SmsCategory.entries.forEach { cat ->
                        TextButton(onClick = {
                            viewModel.moveThreadCategory(cat)
                            showMoveDialog = false
                            Toast.makeText(context, "Moved to ${cat.displayName}", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(cat.displayName, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") } }
        )
    }

    if (showScheduleDialog) {
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val now = System.currentTimeMillis()
                    val presets = listOf(
                        "In 1 hour" to (now + 3600_000L),
                        "In 3 hours" to (now + 3L * 3600_000L),
                        "Tomorrow morning (9:00 AM)" to Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, 1)
                            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis,
                        "Tomorrow evening (6:00 PM)" to Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, 1)
                            set(Calendar.HOUR_OF_DAY, 18); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                    )
                    presets.forEach { (lbl, ts) ->
                        TextButton(onClick = {
                            viewModel.scheduleMessage(inputText, ts)
                            inputText = ""
                            showScheduleDialog = false
                            Toast.makeText(context, "Message scheduled", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(lbl, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteThreadDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteThreadDialog = false },
            title = { Text("Delete conversation?") },
            text = { Text("All messages in this thread will be deleted from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteThreadDialog = false
                    viewModel.deleteThread(onBack)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteThreadDialog = false }) { Text("Cancel") } }
        )
    }
}

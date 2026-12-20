package com.sortbox.sms.ui.inbox

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sortbox.sms.core.brand.AppBrandConfig
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.ui.collections.OffersContent
import com.sortbox.sms.ui.collections.StarredContent
import com.sortbox.sms.ui.components.EmptyStateView
import com.sortbox.sms.ui.components.SwipeableThreadRow
import com.sortbox.sms.ui.finance.FinanceContent
import com.sortbox.sms.ui.finance.FinanceViewModel
import com.sortbox.sms.ui.reminders.RemindersContent
import com.sortbox.sms.ui.reminders.RemindersViewModel
import com.sortbox.sms.ui.theme.SemanticBillBg
import com.sortbox.sms.ui.theme.SemanticBillFg
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeInboxScreen(
    repository: SmsRepository,
    inboxViewModel: InboxViewModel,
    remindersViewModel: RemindersViewModel,
    financeViewModel: FinanceViewModel,
    isDefaultSms: Boolean,
    requestedTab: Int? = null,
    onTabRequestHandled: () -> Unit = {},
    onRequestDefaultSms: () -> Unit,
    onOpenThread: (Long) -> Unit,
    onOpenCompose: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenOffers: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenAutoDelete: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    // Top Tabs: 0 = Messages, 1 = Reminders, 2 = Finance, 3 = Offers
    var topTab by rememberSaveable { mutableIntStateOf(0) }
    // Bottom Bar (inside Messages only): 0 = Personal, 1 = Transactions, 2 = Promotions, 3 = Starred
    var messageSubTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null && requestedTab in 0..3) {
            topTab = requestedTab
            onTabRequestHandled()
        }
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val personal by inboxViewModel.personalThreads.collectAsState()
    val transactions by inboxViewModel.transactionThreads.collectAsState()
    val promotions by inboxViewModel.promotionThreads.collectAsState()
    val personalUnread by inboxViewModel.personalUnread.collectAsState()
    val txnUnread by inboxViewModel.txnUnread.collectAsState()
    val promoUnread by inboxViewModel.promoUnread.collectAsState()
    val reminderCount by inboxViewModel.upcomingRemindersCount.collectAsState()
    val selectedIds by inboxViewModel.selectedIds.collectAsState()
    val unreadOnly by inboxViewModel.unreadOnly.collectAsState()
    val isSyncing by inboxViewModel.isSyncing.collectAsState()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeCategory = if (topTab == 0) {
        when (messageSubTab) {
            0 -> SmsCategory.PERSONAL
            1 -> SmsCategory.TRANSACTIONS
            2 -> SmsCategory.PROMOTIONS
            else -> null
        }
    } else null

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                    Text(
                        text = AppBrandConfig.APP_NAME,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "100% On-Device Smart SMS",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                DrawerItem(Icons.Outlined.PeopleOutline, "Messages", topTab == 0) {
                    topTab = 0; scope.launch { drawerState.close() }
                }
                DrawerItem(Icons.Outlined.EventAvailable, "Reminders", topTab == 1) {
                    topTab = 1; scope.launch { drawerState.close() }
                }
                DrawerItem(Icons.Outlined.AccountBalanceWallet, "Finance", topTab == 2) {
                    topTab = 2; scope.launch { drawerState.close() }
                }
                DrawerItem(Icons.Outlined.LocalOffer, "Offers & Coupons", topTab == 3) {
                    topTab = 3; scope.launch { drawerState.close() }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                DrawerItem(Icons.Outlined.StarOutline, "Starred Messages", topTab == 0 && messageSubTab == 3) {
                    topTab = 0; messageSubTab = 3; scope.launch { drawerState.close() }
                }
                DrawerItem(Icons.Outlined.Archive, "Archived", false) {
                    scope.launch { drawerState.close() }; onOpenArchived()
                }
                DrawerItem(Icons.Outlined.Block, "Blocked Senders", false) {
                    scope.launch { drawerState.close() }; onOpenBlocked()
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                DrawerItem(Icons.AutoMirrored.Outlined.Rule, "Sender Rules", false) {
                    scope.launch { drawerState.close() }; onOpenRules()
                }
                DrawerItem(Icons.Outlined.AutoDelete, "Auto-Delete Rules", false) {
                    scope.launch { drawerState.close() }; onOpenAutoDelete()
                }
                DrawerItem(Icons.Outlined.Backup, "Backup & Restore", false) {
                    scope.launch { drawerState.close() }; onOpenBackup()
                }
                DrawerItem(Icons.Outlined.Settings, "Settings", false) {
                    scope.launch { drawerState.close() }; onOpenSettings()
                }
                DrawerItem(Icons.Outlined.PrivacyTip, "Privacy & Data Safety", false) {
                    scope.launch { drawerState.close() }; onOpenPrivacy()
                }
            }
        }
    ) {
        Scaffold(
            containerColor = if (topTab == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                    if (selectedIds.isNotEmpty() && topTab == 0) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            navigationIcon = {
                                IconButton(onClick = { inboxViewModel.clearSelection() }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Cancel selection")
                                }
                            },
                            title = { Text("${selectedIds.size} selected") },
                            actions = {
                                IconButton(onClick = { inboxViewModel.markSelectedRead() }) {
                                    Icon(Icons.Outlined.MarkEmailRead, contentDescription = "Mark read")
                                }
                                IconButton(onClick = { inboxViewModel.togglePinSelected() }) {
                                    Icon(Icons.Outlined.PushPin, contentDescription = "Pin or unpin")
                                }
                                IconButton(onClick = { inboxViewModel.toggleStarSelected() }) {
                                    Icon(Icons.Outlined.StarOutline, contentDescription = "Star or unstar")
                                }
                                IconButton(onClick = { showMoveDialog = true }) {
                                    Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = "Move category")
                                }
                                IconButton(onClick = { inboxViewModel.archiveThreads(selectedIds.toList()) }) {
                                    Icon(Icons.Outlined.Archive, contentDescription = "Archive")
                                }
                                IconButton(onClick = { inboxViewModel.blockSelected() }) {
                                    Icon(Icons.Outlined.Block, contentDescription = "Block sender")
                                }
                                IconButton(onClick = { showDeleteConfirm = true }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                                }
                            }
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Menu")
                                }
                            },
                            title = {
                                Text(
                                    text = AppBrandConfig.APP_NAME,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            actions = {
                                IconButton(onClick = onOpenSearch) {
                                    Icon(Icons.Outlined.Search, contentDescription = "Search")
                                }
                                Box {
                                    IconButton(onClick = { showOverflowMenu = true }) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        if (activeCategory != null) {
                                            DropdownMenuItem(
                                                text = { Text("Mark all read") },
                                                leadingIcon = { Icon(Icons.Outlined.MarkEmailRead, null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    inboxViewModel.markAllInCategoryRead(activeCategory)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (unreadOnly) "Show all messages" else "Show unread only") },
                                                leadingIcon = { Icon(Icons.Outlined.FilterList, null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    inboxViewModel.toggleUnreadOnly()
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Re-sync SMS inbox") },
                                            leadingIcon = { Icon(Icons.Outlined.Sync, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                inboxViewModel.syncNow()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Settings") },
                                            leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    }

                    // Primary SMS Organizer–style Top Tabs: Messages | Reminders | Finance | Offers
                    PrimaryTabRow(
                        selectedTabIndex = topTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        val labels = listOf("Messages", "Reminders", "Finance", "Offers")
                        labels.forEachIndexed { idx, label ->
                            Tab(
                                selected = topTab == idx,
                                onClick = {
                                    topTab = idx
                                    inboxViewModel.clearSelection()
                                }
                            ) {
                                Box(
                                    modifier = Modifier.height(48.dp).padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (idx == 1 && reminderCount > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                label,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (topTab == idx) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (topTab == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .background(
                                                        color = MaterialTheme.colorScheme.error,
                                                        shape = androidx.compose.foundation.shape.CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (reminderCount > 9) "9+" else "$reminderCount",
                                                    color = androidx.compose.ui.graphics.Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            label,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (topTab == idx) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (topTab == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                // Bottom sub-category bar visible inside Messages tab only (maximum space on Reminders/Finance/Offers)
                if (topTab == 0) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(
                                selected = messageSubTab == 0,
                                onClick = { messageSubTab = 0; inboxViewModel.clearSelection() },
                                colors = navItemColors,
                                icon = {
                                    BadgedBox(badge = {
                                        if (personalUnread > 0) Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(if (personalUnread > 99) "99+" else "$personalUnread")
                                        }
                                    }) {
                                        Icon(Icons.Outlined.PeopleOutline, contentDescription = "Personal")
                                    }
                                },
                                label = { Text("Personal", maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = messageSubTab == 1,
                                onClick = { messageSubTab = 1; inboxViewModel.clearSelection() },
                                colors = navItemColors,
                                icon = {
                                    BadgedBox(badge = {
                                        if (txnUnread > 0) Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(if (txnUnread > 99) "99+" else "$txnUnread")
                                        }
                                    }) {
                                        Icon(Icons.Outlined.AccountBalance, contentDescription = "Transactions")
                                    }
                                },
                                label = { Text("Transactions", maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = messageSubTab == 2,
                                onClick = { messageSubTab = 2; inboxViewModel.clearSelection() },
                                colors = navItemColors,
                                icon = {
                                    BadgedBox(badge = {
                                        if (promoUnread > 0) Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(if (promoUnread > 99) "99+" else "$promoUnread")
                                        }
                                    }) {
                                        Icon(Icons.Outlined.LocalOffer, contentDescription = "Promotions")
                                    }
                                },
                                label = { Text("Promotions", maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = messageSubTab == 3,
                                onClick = { messageSubTab = 3; inboxViewModel.clearSelection() },
                                colors = navItemColors,
                                icon = {
                                    Icon(Icons.Outlined.StarOutline, contentDescription = "Starred")
                                },
                                label = { Text("Starred", maxLines = 1) }
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (topTab == 0) {
                    ExtendedFloatingActionButton(
                        onClick = onOpenCompose,
                        icon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        text = { Text("New SMS") },
                        shape = RoundedCornerShape(999.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (isSyncing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Non-default SMS Policy Banner (stops reading SMS immediately per Google Play policy!)
                if (!isDefaultSms) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SemanticBillBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SemanticBillFg)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Not set as Default SMS app",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SemanticBillFg
                                )
                                Text(
                                    "SMS sync is paused to comply with Android privacy policy.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SemanticBillFg.copy(alpha = 0.85f)
                                )
                            }
                            TextButton(onClick = onRequestDefaultSms) {
                                Text("Set Default", color = SemanticBillFg, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                when (topTab) {
                    1 -> RemindersContent(viewModel = remindersViewModel, onOpenThread = onOpenThread)
                    2 -> FinanceContent(viewModel = financeViewModel, onOpenThread = onOpenThread)
                    3 -> OffersContent(repository = repository, onOpenThread = onOpenThread)
                    else -> {
                        if (messageSubTab == 3) {
                            StarredContent(repository = repository, onOpenThread = onOpenThread)
                        } else {
                            if (unreadOnly) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = true,
                                        onClick = { inboxViewModel.toggleUnreadOnly() },
                                        label = { Text("Unread only") }
                                    )
                                }
                            }

                            val rawThreads = when (messageSubTab) {
                                0 -> personal
                                1 -> transactions
                                else -> promotions
                            }
                            val displayThreads = if (unreadOnly) rawThreads.filter { it.unreadCount > 0 } else rawThreads

                            if (displayThreads.isEmpty()) {
                                val (icon, title, sub) = when (messageSubTab) {
                                    0 -> Triple(Icons.Outlined.PeopleOutline, "No personal messages", "Chats from friends, family, and saved contacts appear here.")
                                    1 -> Triple(Icons.Outlined.AccountBalance, "No transaction alerts", "Bank alerts, UPI payments, OTPs, and bills are organized here automatically.")
                                    else -> Triple(Icons.Outlined.LocalOffer, "Clean & clutter-free!", "Promotional offers and marketing SMS are silently filed here.")
                                }
                                EmptyStateView(icon = icon, title = title, subtitle = sub)
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 88.dp)
                                ) {
                                    items(displayThreads, key = { it.threadId }) { thread ->
                                        SwipeableThreadRow(
                                            thread = thread,
                                            isSelected = thread.threadId in selectedIds,
                                            enableSwipe = selectedIds.isEmpty(),
                                            onClick = {
                                                if (selectedIds.isNotEmpty()) {
                                                    inboxViewModel.toggleSelect(thread.threadId)
                                                } else {
                                                    onOpenThread(thread.threadId)
                                                }
                                            },
                                            onLongClick = { inboxViewModel.toggleSelect(thread.threadId) },
                                            onSwipeArchive = {
                                                inboxViewModel.archiveThreads(listOf(thread.threadId))
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Archived ${thread.displayName}",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        inboxViewModel.unarchiveThreads(listOf(thread.threadId))
                                                    }
                                                }
                                            },
                                            onSwipeToggleRead = {
                                                inboxViewModel.toggleReadStatus(thread)
                                            }
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 74.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMoveDialog) {
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move to category") },
            text = {
                Column {
                    Text(
                        "Future messages from these senders will also be sorted into the chosen tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SmsCategory.entries.forEach { cat ->
                        TextButton(
                            onClick = {
                                inboxViewModel.moveSelectedToCategory(cat, alwaysApplyRule = true)
                                showMoveDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(cat.displayName, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${selectedIds.size} conversation(s)?") },
            text = { Text("This removes the selected conversations from your device SMS inbox.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    inboxViewModel.deleteSelected()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DrawerItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
    )
}

package com.sortbox.sms.ui.finance

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sortbox.sms.core.database.TransactionEntity
import com.sortbox.sms.core.model.TransactionKind
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.data.repository.SmsRepository
import com.sortbox.sms.ui.components.EmptyStateView
import com.sortbox.sms.ui.theme.AvatarPalette
import com.sortbox.sms.ui.theme.SemanticCreditBg
import com.sortbox.sms.ui.theme.SemanticCreditFg
import com.sortbox.sms.ui.theme.SemanticDebitBg
import com.sortbox.sms.ui.theme.SemanticDebitFg
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

class FinanceViewModel(private val repository: SmsRepository) : ViewModel() {

    private val currentMonthKey = Formatters.yearMonthKey(System.currentTimeMillis())

    val months: StateFlow<List<String>> = repository.observeTransactionMonths()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf(currentMonthKey))

    private val _selectedMonth = MutableStateFlow(currentMonthKey)
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<TransactionEntity>> =
        _selectedMonth.flatMapLatest { repository.observeTransactionsByMonth(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectMonth(month: String) {
        _selectedMonth.value = month
    }

    class Factory(private val repository: SmsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FinanceViewModel(repository) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    onOpenThread: (Long) -> Unit
) {
    val months by viewModel.months.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    var kindFilter by remember { mutableStateOf("All") }

    // If the default current month has no transactions yet, jump to the latest month that does
    androidx.compose.runtime.LaunchedEffect(months) {
        if (months.isNotEmpty() && selectedMonth !in months) {
            viewModel.selectMonth(months.first())
        }
    }

    val primaryCurrency = remember(transactions) {
        transactions.groupingBy { it.currency }.eachCount().maxByOrNull { it.value }?.key ?: "INR"
    }
    val currencyTxns = remember(transactions, primaryCurrency) {
        transactions.filter { it.currency == primaryCurrency }
    }
    val totalDebit = currencyTxns.filter { it.kind == TransactionKind.DEBIT }.sumOf { it.amount }
    val totalCredit = currencyTxns.filter { it.kind == TransactionKind.CREDIT || it.kind == TransactionKind.REFUND }.sumOf { it.amount }

    val categoryBreakdown = remember(currencyTxns) {
        currencyTxns.filter { it.kind == TransactionKind.DEBIT }
            .groupBy { it.spendCategory }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }
    }

    val accountSummaries = remember(transactions) {
        transactions.filter { !it.accountLast4.isNullOrBlank() }
            .groupBy { "${it.senderName} •• ${it.accountLast4}" }
            .mapValues { (_, list) -> list.maxByOrNull { it.timestamp } }
    }

    val visibleTxns = remember(transactions, kindFilter) {
        when (kindFilter) {
            "Debits" -> transactions.filter { it.kind == TransactionKind.DEBIT }
            "Credits" -> transactions.filter { it.kind == TransactionKind.CREDIT || it.kind == TransactionKind.REFUND }
            else -> transactions
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Finance Insights", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        if (transactions.isEmpty() && months.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyStateView(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = "No financial SMS found yet",
                    subtitle = "Once bank debits, UPI payments, or salary credits arrive, your spend summary and accounts appear here automatically."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (months.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(months) { m ->
                                FilterChip(
                                    selected = m == selectedMonth,
                                    onClick = { viewModel.selectMonth(m) },
                                    label = { Text(m) }
                                )
                            }
                        }
                    }
                }

                // Summary Spend vs Income card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                "Month Summary · $selectedMonth",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Total Spent", style = MaterialTheme.typography.bodySmall, color = SemanticDebitFg)
                                    Text(
                                        Formatters.formatCurrency(totalDebit, primaryCurrency),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Total Received", style = MaterialTheme.typography.bodySmall, color = SemanticCreditFg)
                                    Text(
                                        Formatters.formatCurrency(totalCredit, primaryCurrency),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = SemanticCreditFg
                                    )
                                }
                            }
                        }
                    }
                }

                // Spend Breakdown Donut + Bars
                if (categoryBreakdown.isNotEmpty() && totalDebit > 0) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Spending Breakdown", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                                        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                                            var startAngle = -90f
                                            categoryBreakdown.forEachIndexed { idx, entry ->
                                                val sweep = ((entry.value / totalDebit) * 360.0).toFloat()
                                                drawArc(
                                                    color = AvatarPalette[idx % AvatarPalette.size],
                                                    startAngle = startAngle,
                                                    sweepAngle = sweep.coerceAtLeast(2f),
                                                    useCenter = false,
                                                    style = Stroke(width = 22f, cap = StrokeCap.Butt)
                                                )
                                                startAngle += sweep
                                            }
                                        }
                                        Text(
                                            "${categoryBreakdown.size}\ncats",
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        categoryBreakdown.take(5).forEachIndexed { idx, (cat, amt) ->
                                            val pct = (amt / totalDebit).toFloat()
                                            Column {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(cat, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                                    Text(Formatters.formatCurrency(amt, primaryCurrency), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                LinearProgressIndicator(
                                                    progress = { pct.coerceIn(0f, 1f) },
                                                    color = AvatarPalette[idx % AvatarPalette.size],
                                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Accounts detected
                if (accountSummaries.isNotEmpty()) {
                    item {
                        Text("Accounts & Cards", style = MaterialTheme.typography.titleMedium)
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(accountSummaries.entries.toList()) { (label, latestTxn) ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp).width(168.dp)) {
                                        Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        latestTxn?.balanceAfter?.let { bal ->
                                            Text(
                                                "Bal: ${Formatters.formatCurrency(bal, latestTxn.currency)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SemanticCreditFg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Transaction Ledger
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Transactions (${visibleTxns.size})", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("All", "Debits", "Credits").forEach { lbl ->
                                FilterChip(
                                    selected = kindFilter == lbl,
                                    onClick = { kindFilter = lbl },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                }

                items(visibleTxns, key = { it.id }) { txn ->
                    val isCredit = txn.kind == TransactionKind.CREDIT || txn.kind == TransactionKind.REFUND
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenThread(txn.threadId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isCredit) SemanticCreditBg else SemanticDebitBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (isCredit) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (isCredit) SemanticCreditFg else SemanticDebitFg,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    txn.merchant ?: txn.senderName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1
                                )
                                Text(
                                    "${txn.instrument.label} · ${txn.spendCategory} · ${Formatters.formatShortDate(txn.timestamp)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${if (isCredit) "+" else "-"}${Formatters.formatCurrency(txn.amount, txn.currency)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isCredit) SemanticCreditFg else SemanticDebitFg
                            )
                        }
                    }
                }
            }
        }
    }
}

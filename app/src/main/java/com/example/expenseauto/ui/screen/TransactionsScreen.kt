package com.example.expenseauto.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatIconTile
import com.example.expenseauto.ui.component.FlatSegmentedControl
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.TransactionRowItem
import com.example.expenseauto.ui.component.flatButtonElevation
import com.example.expenseauto.ui.viewmodel.AccountScopeFilter
import com.example.expenseauto.ui.viewmodel.TransactionsUiState

private enum class TransactionHistoryFilter {
    ALL,
    EXPENSES,
    INCOME
}

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onFilterTypeChanged: (TransactionType?) -> Unit,
    onAccountScopeChanged: (AccountScopeFilter) -> Unit = {},
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var transactionToDelete by remember { mutableStateOf<Transaction?>(null) }
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }

    val totalExpensePaise = remember(uiState.transactions) {
        uiState.transactions
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amountPaise }
    }

    val totalIncomePaise = remember(uiState.transactions) {
        uiState.transactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amountPaise }
    }

    val currentFilter = when (uiState.selectedTypeFilter) {
        TransactionType.EXPENSE -> TransactionHistoryFilter.EXPENSES
        TransactionType.INCOME -> TransactionHistoryFilter.INCOME
        else -> TransactionHistoryFilter.ALL
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = FlatTokens.ScreenHorizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(FlatTokens.SectionGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Transaction history",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${uiState.transactions.size} records",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FlatSegmentedControl(
            options = AccountScopeFilter.entries,
            selectedOption = uiState.selectedAccountScope,
            onOptionSelected = onAccountScopeChanged,
            labelProvider = { scope ->
                when (scope) {
                    AccountScopeFilter.ALL -> "All accounts"
                    AccountScopeFilter.BANK_DEBIT -> "Bank / Debit"
                    AccountScopeFilter.CREDIT_CARD -> "Credit Card"
                }
            }
        )

        FlatSegmentedControl(
            options = TransactionHistoryFilter.entries,
            selectedOption = currentFilter,
            onOptionSelected = { selected ->
                onFilterTypeChanged(
                    when (selected) {
                        TransactionHistoryFilter.ALL -> null
                        TransactionHistoryFilter.EXPENSES -> TransactionType.EXPENSE
                        TransactionHistoryFilter.INCOME -> TransactionType.INCOME
                    }
                )
            },
            labelProvider = { filter ->
                when (filter) {
                    TransactionHistoryFilter.ALL -> "All"
                    TransactionHistoryFilter.EXPENSES -> "Expenses"
                    TransactionHistoryFilter.INCOME -> "Income"
                }
            },
            activeColorProvider = { filter ->
                when (filter) {
                    TransactionHistoryFilter.ALL -> MaterialTheme.colorScheme.primary
                    TransactionHistoryFilter.EXPENSES -> MaterialTheme.colorScheme.error
                    TransactionHistoryFilter.INCOME -> MaterialTheme.colorScheme.secondary
                }
            },
            activeTextColorProvider = { filter ->
                when (filter) {
                    TransactionHistoryFilter.ALL -> MaterialTheme.colorScheme.onPrimary
                    TransactionHistoryFilter.EXPENSES -> MaterialTheme.colorScheme.onError
                    TransactionHistoryFilter.INCOME -> MaterialTheme.colorScheme.onSecondary
                }
            }
        )

        FlatCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FlatTokens.CardPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = when (uiState.selectedTypeFilter) {
                            TransactionType.EXPENSE -> "Total expenses filtered"
                            TransactionType.INCOME -> "Total income filtered"
                            else -> "Net movement"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val amountStr = when (uiState.selectedTypeFilter) {
                        TransactionType.EXPENSE -> "- ${Money.formatPaise(totalExpensePaise)}"
                        TransactionType.INCOME -> "+ ${Money.formatPaise(totalIncomePaise)}"
                        else -> Money.formatPaise(totalIncomePaise - totalExpensePaise)
                    }
                    val textColor = when (uiState.selectedTypeFilter) {
                        TransactionType.EXPENSE -> MaterialTheme.colorScheme.error
                        TransactionType.INCOME -> MaterialTheme.colorScheme.secondary
                        else -> if (totalIncomePaise >= totalExpensePaise) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    }
                    Text(
                        text = amountStr,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(FlatTokens.ControlRadius)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Verified",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (uiState.transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                FlatCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FlatIconTile(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = "No transactions",
                            size = FlatTokens.TileSize,
                            iconSize = 22.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No transactions found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(FlatTokens.ListGap)
            ) {
                items(uiState.transactions, key = { it.id }) { tx ->
                    TransactionRowItem(
                        transaction = tx,
                        category = uiState.categoriesMap[tx.categoryId],
                        onClick = { selectedTransaction = tx },
                        onDeleteClick = { transactionToDelete = tx }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        if (selectedTransaction != null) {
            val detailTx = selectedTransaction!!
            TransactionDetailsDialog(
                transaction = detailTx,
                category = uiState.categoriesMap[detailTx.categoryId],
                onDeleteClick = {
                    selectedTransaction = null
                    transactionToDelete = detailTx
                },
                onDismiss = { selectedTransaction = null }
            )
        }

        if (transactionToDelete != null) {
            val tx = transactionToDelete!!
            AlertDialog(
                onDismissRequest = { transactionToDelete = null },
                shape = RoundedCornerShape(FlatTokens.CardRadius),
                tonalElevation = 0.dp,
                title = { Text("Delete transaction", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Text(
                        "Delete '${tx.title}' (${Money.formatPaise(tx.amountPaise)}) permanently? This removes it from your records and updates your balance.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onDeleteTransaction(tx.id)
                            transactionToDelete = null
                        },
                        shape = RoundedCornerShape(FlatTokens.ControlRadius),
                        elevation = flatButtonElevation(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { transactionToDelete = null },
                        shape = RoundedCornerShape(FlatTokens.ControlRadius)
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun TransactionDetailsDialog(
    transaction: Transaction,
    category: Category?,
    onDeleteClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val isCreditCard = transaction.accountId == AccountIds.CREDIT_CARD
    val isIncome = transaction.type == TransactionType.INCOME
    val amountColor = if (isIncome) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    val amountPrefix = if (isIncome) "+ " else "- "
    val formattedDateTime = remember(transaction.occurredAt) {
        SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault()).format(Date(transaction.occurredAt))
    }

    val accountLabel = if (isCreditCard) "Credit Card" else "Bank / Debit"
    val directionLabel = when {
        isCreditCard && transaction.source == TransactionSource.CC_REPAYMENT -> "Card Repayment"
        isCreditCard -> "Credit Card Spend"
        transaction.source == TransactionSource.CC_REPAYMENT -> "Credit Card Bill (Bank Debit)"
        transaction.type == TransactionType.TRANSFER -> "Transfer"
        transaction.type == TransactionType.ADJUSTMENT -> "Adjustment"
        isIncome -> "Credit"
        else -> "Debit"
    }
    val sourceLabel = when (transaction.source) {
        TransactionSource.NOTIFICATION -> "Auto-detected notification"
        TransactionSource.MANUAL -> "Manual entry"
        TransactionSource.CC_REPAYMENT -> "Credit card repayment"
        TransactionSource.REFUND -> "Refund"
        TransactionSource.REVERSAL -> "Reversal"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaction details",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isCreditCard) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                        .border(
                            1.dp,
                            if (isCreditCard) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = accountLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCreditCard) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = "$amountPrefix${Money.formatPaise(transaction.amountPaise)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = amountColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = transaction.title.ifBlank { transaction.merchant ?: "Transaction" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(FlatTokens.ControlRadius)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailRow("Account", accountLabel)
                    DetailRow("Type", directionLabel)
                    DetailRow("Payment mode", transaction.paymentMode.label)
                    DetailRow("Category", category?.name ?: "General")
                    if (!transaction.merchant.isNullOrBlank() && transaction.merchant != transaction.title) {
                        DetailRow("Merchant", transaction.merchant!!)
                    }
                    if (transaction.reportedBalancePaise != null) {
                        DetailRow(
                            if (isCreditCard) "Avl credit limit" else "Reported balance",
                            Money.formatPaise(transaction.reportedBalancePaise!!)
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow("Source", sourceLabel)
                    DetailRow("Date & time", formattedDateTime)
                    DetailRow("Time zone", transaction.zoneId)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                elevation = flatButtonElevation(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Close")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDeleteClick,
                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Delete")
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

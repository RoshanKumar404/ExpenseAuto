package com.example.expenseauto.ui.screen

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatIconTile
import com.example.expenseauto.ui.component.FlatSegmentedControl
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.flatButtonElevation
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
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var transactionToDelete by remember { mutableStateOf<Transaction?>(null) }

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
                        onDeleteClick = { transactionToDelete = tx }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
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

package com.example.expenseauto.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.viewmodel.TransactionsUiState

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onFilterTypeChanged: (TransactionType?) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.selectedTypeFilter == null,
                onClick = { onFilterTypeChanged(null) },
                label = { Text("All") }
            )
            FilterChip(
                selected = uiState.selectedTypeFilter == TransactionType.EXPENSE,
                onClick = { onFilterTypeChanged(TransactionType.EXPENSE) },
                label = { Text("Expenses") }
            )
            FilterChip(
                selected = uiState.selectedTypeFilter == TransactionType.INCOME,
                onClick = { onFilterTypeChanged(TransactionType.INCOME) },
                label = { Text("Income") }
            )
        }

        if (uiState.transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No transactions found.",
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.transactions, key = { it.id }) { tx ->
                    TransactionRowItem(
                        transaction = tx,
                        category = uiState.categoriesMap[tx.categoryId]
                    )
                }
            }
        }
    }
}

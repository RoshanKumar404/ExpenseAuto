package com.example.expenseauto.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.viewmodel.PendingQueueUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PendingQueueScreen(
    uiState: PendingQueueUiState,
    onApprove: (pendingId: String, categoryId: String) -> Unit,
    onEditAndApprove: (pendingId: String, categoryId: String, title: String, amountPaise: Long, type: TransactionType) -> Unit,
    onReject: (pendingId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editDialogItem by remember { mutableStateOf<PendingTransaction?>(null) }

    if (uiState.pendingList.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Queue Cleared!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No pending transactions to review.",
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "${uiState.pendingList.size} Items Awaiting Review",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(uiState.pendingList, key = { it.id }) { pending ->
                PendingTransactionCard(
                    pending = pending,
                    categories = uiState.categories,
                    onApprove = { catId -> onApprove(pending.id, catId) },
                    onEditClick = { editDialogItem = pending },
                    onReject = { onReject(pending.id) }
                )
            }
        }
    }

    editDialogItem?.let { pending ->
        EditAndApproveDialog(
            pending = pending,
            categories = uiState.categories,
            onDismiss = { editDialogItem = null },
            onConfirm = { catId, title, amountPaise, type ->
                onEditAndApprove(pending.id, catId, title, amountPaise, type)
                editDialogItem = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingTransactionCard(
    pending: PendingTransaction,
    categories: List<Category>,
    onApprove: (categoryId: String) -> Unit,
    onEditClick: () -> Unit,
    onReject: () -> Unit
) {
    var selectedCategory by remember(categories) {
        mutableStateOf(categories.firstOrNull { it.id == "cat_food" } ?: categories.firstOrNull())
    }
    var expandedDropdown by remember { mutableStateOf(false) }

    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val dateStr = formatter.format(Date(pending.occurredAt))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = pending.merchant ?: pending.eventType.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Text(
                    text = Money.formatPaise(pending.amountPaise),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (pending.direction == TransactionType.INCOME) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Safe notification excerpt
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"${pending.evidenceJson}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }

            if (pending.needsReview) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "⚠️ Uncertain amount or category. Please verify.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE65100)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Category Picker
            ExposedDropdownMenuBox(
                expanded = expandedDropdown,
                onExpandedChange = { expandedDropdown = !expandedDropdown }
            ) {
                OutlinedTextField(
                    value = selectedCategory?.name ?: "Select Category",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expandedDropdown,
                    onDismissRequest = { expandedDropdown = false }
                ) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.name) },
                            onClick = {
                                selectedCategory = cat
                                expandedDropdown = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onReject) {
                    Text("Reject", color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(onClick = onEditClick) {
                    Text("Edit")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        selectedCategory?.let { onApprove(it.id) }
                    }
                ) {
                    Text("Approve")
                }
            }
        }
    }
}

@Composable
fun EditAndApproveDialog(
    pending: PendingTransaction,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: String, title: String, amountPaise: Long, type: TransactionType) -> Unit
) {
    var title by remember { mutableStateOf(pending.merchant ?: pending.eventType.name) }
    var amountText by remember { mutableStateOf((pending.amountPaise / 100.0).toString()) }
    var selectedCatId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit & Approve") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title / Merchant") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amountDouble = amountText.toDoubleOrNull() ?: 0.0
                    val amountPaise = (amountDouble * 100.0).toLong()
                    onConfirm(selectedCatId, title, amountPaise, pending.direction)
                }
            ) {
                Text("Approve Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

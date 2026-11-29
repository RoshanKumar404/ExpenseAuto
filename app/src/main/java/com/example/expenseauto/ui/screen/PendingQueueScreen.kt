package com.example.expenseauto.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatIconTile
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.flatButtonElevation
import com.example.expenseauto.ui.theme.WarningBorderLight
import com.example.expenseauto.ui.theme.WarningContainerLight
import com.example.expenseauto.ui.theme.WarningTextLight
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
    onBulkApprove: (items: List<Pair<String, String>>) -> Unit = {},
    onBulkReject: (pendingIds: List<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editDialogItem by remember { mutableStateOf<PendingTransaction?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val currentIds = remember(uiState.pendingList) { uiState.pendingList.map { it.id }.toSet() }
    val validSelectedIds = selectedIds.intersect(currentIds)

    if (uiState.pendingList.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(32.dp),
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
                        icon = Icons.Default.CheckCircle,
                        contentDescription = "Queue Cleared",
                        iconTint = MaterialTheme.colorScheme.primary,
                        size = FlatTokens.TileSize,
                        iconSize = 24.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Queue cleared",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No pending bank notifications to review.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        val uniquePendingList = remember(uiState.pendingList) {
            uiState.pendingList.distinctBy { it.id }
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = FlatTokens.ScreenHorizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(FlatTokens.ListGap)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Pending review",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${uiState.pendingList.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val allSelected = validSelectedIds.size == uiState.pendingList.size
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    uiState.pendingList.map { it.id }.toSet()
                                }
                            },
                            shape = RoundedCornerShape(FlatTokens.ControlRadius)
                        ) {
                            Text(
                                text = when {
                                    allSelected -> "Deselect all"
                                    validSelectedIds.isEmpty() -> "Select all"
                                    else -> "Select all (${validSelectedIds.size})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                items(uniquePendingList, key = { it.id }) { pending ->
                    val isSelected = validSelectedIds.contains(pending.id)
                    PendingTransactionCard(
                        pending = pending,
                        categories = uiState.categories,
                        isSelected = isSelected,
                        onToggleSelect = {
                            selectedIds = if (isSelected) {
                                validSelectedIds - pending.id
                            } else {
                                validSelectedIds + pending.id
                            }
                        },
                        onApprove = { catId -> onApprove(pending.id, catId) },
                        onEditClick = { editDialogItem = pending },
                        onReject = { onReject(pending.id) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(if (validSelectedIds.isNotEmpty()) 88.dp else 24.dp))
                }
            }

            if (validSelectedIds.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(FlatTokens.ScreenHorizontalPadding)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(FlatTokens.CardRadius),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                onBulkReject(validSelectedIds.toList())
                                selectedIds = emptySet()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(FlatTokens.ButtonHeight),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(FlatTokens.ControlRadius)
                        ) {
                            Text("Reject (${validSelectedIds.size})", style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = {
                                val items = validSelectedIds.map { id ->
                                    val p = uiState.pendingList.first { it.id == id }
                                    val catId = p.categoryId
                                        ?: if (p.direction == TransactionType.INCOME) "cat_salary" else "cat_food"
                                    Pair(id, catId)
                                }
                                onBulkApprove(items)
                                selectedIds = emptySet()
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(FlatTokens.ButtonHeight),
                            elevation = flatButtonElevation(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(FlatTokens.ControlRadius)
                        ) {
                            Text(
                                text = "Approve (${validSelectedIds.size})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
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
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onApprove: (categoryId: String) -> Unit,
    onEditClick: () -> Unit,
    onReject: () -> Unit
) {
    val isIncome = pending.direction == TransactionType.INCOME
    var selectedCategory by remember(categories, pending.categoryId) {
        mutableStateOf(
            categories.firstOrNull { it.id == pending.categoryId }
                ?: categories.firstOrNull { it.id == if (isIncome) "cat_salary" else "cat_food" }
                ?: categories.firstOrNull()
        )
    }
    var expandedDropdown by remember { mutableStateOf(false) }

    val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val dateStr = formatter.format(Date(pending.occurredAt))

    FlatCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    ) {
        Column(modifier = Modifier.padding(FlatTokens.CardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() }
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    FlatIconTile(
                        icon = if (isIncome) Icons.Default.AccountBalanceWallet else Icons.Default.Receipt,
                        contentDescription = if (isIncome) "Pending Income" else "Pending Expense",
                        size = FlatTokens.CompactTileSize,
                        iconSize = 20.dp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        val isCreditCardItem = pending.accountId == AccountIds.CREDIT_CARD
                        val accountBadge = if (isCreditCardItem) "Credit Card" else "Bank"
                        val directionLabel = when (pending.eventType) {
                            EventType.CC_REPAYMENT -> "CC Repayment"
                            EventType.CREDIT -> "Credit"
                            EventType.REFUND -> "Refund"
                            EventType.REVERSAL -> "Reversal"
                            EventType.OWN_TRANSFER -> "Transfer"
                            else -> if (isCreditCardItem) "CC Spend" else "Debit"
                        }
                        val modeLabel = pending.paymentMode.label
                        val balSnippet = pending.reportedBalancePaise?.let { bal ->
                            if (isCreditCardItem) {
                                "Avl ${Money.formatPaise(bal)}"
                            } else {
                                "Bal ${Money.formatPaise(bal)}"
                            }
                        }
                        val subMeta = listOfNotNull(
                            directionLabel,
                            modeLabel,
                            balSnippet,
                            dateStr
                        ).joinToString(" · ")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = pending.merchant ?: pending.eventType.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isCreditCardItem) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (isCreditCardItem) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = accountBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCreditCardItem) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        Text(
                            text = subMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = Money.formatPaise(pending.amountPaise),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isIncome) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"${pending.evidenceJson}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (pending.categoryId != null && !pending.needsReview) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Auto-categorized as ${selectedCategory?.name ?: ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (pending.needsReview) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                        .background(WarningContainerLight)
                        .border(1.dp, WarningBorderLight, RoundedCornerShape(FlatTokens.ControlRadius))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Warning",
                        tint = WarningTextLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Uncertain amount or category. Please verify.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningTextLight
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ExposedDropdownMenuBox(
                expanded = expandedDropdown,
                onExpandedChange = { expandedDropdown = !expandedDropdown }
            ) {
                OutlinedTextField(
                    value = selectedCategory?.name ?: "Select category",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Assign category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.height(FlatTokens.ButtonHeight),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Text("Reject", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onEditClick,
                    modifier = Modifier.height(FlatTokens.ButtonHeight),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    elevation = flatButtonElevation(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Text("Edit", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = { selectedCategory?.let { onApprove(it.id) } },
                    modifier = Modifier.height(FlatTokens.ButtonHeight),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    elevation = flatButtonElevation(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text("Approve", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAndApproveDialog(
    pending: PendingTransaction,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: String, title: String, amountPaise: Long, type: TransactionType) -> Unit
) {
    var title by remember { mutableStateOf(pending.merchant ?: pending.eventType.name) }
    var amountText by remember { mutableStateOf((pending.amountPaise / 100.0).toString()) }
    var selectedType by remember { mutableStateOf(pending.direction) }
    var selectedCategory by remember(categories, pending.categoryId) {
        mutableStateOf(
            categories.firstOrNull { it.id == pending.categoryId }
                ?: categories.firstOrNull { it.id == if (pending.direction == TransactionType.INCOME) "cat_salary" else "cat_food" }
                ?: categories.firstOrNull()
        )
    }
    var expandedDropdown by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Text(
                text = "Edit & approve",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title / Merchant") },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = input
                        }
                    },
                    label = { Text("Amount (₹)") },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = expandedDropdown,
                    onExpandedChange = { expandedDropdown = !expandedDropdown }
                ) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Select category",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                        shape = RoundedCornerShape(FlatTokens.ControlRadius),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amountDouble = amountText.toDoubleOrNull() ?: 0.0
                    val amountPaise = kotlin.math.round(amountDouble * 100.0).toLong()
                    selectedCategory?.let {
                        onConfirm(it.id, title, amountPaise, selectedType)
                    }
                },
                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                elevation = flatButtonElevation(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Confirm & approve")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(FlatTokens.ControlRadius)
            ) {
                Text("Cancel")
            }
        }
    )
}

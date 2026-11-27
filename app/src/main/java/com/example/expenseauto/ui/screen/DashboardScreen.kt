package com.example.expenseauto.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatIconTile
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.SmoothMonthlyAnalyticsChart
import com.example.expenseauto.ui.component.categoryIcon
import com.example.expenseauto.ui.component.flatButtonElevation
import com.example.expenseauto.ui.theme.ThemeMode
import com.example.expenseauto.ui.viewmodel.DashboardUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onToggleHelpSheet: (Boolean) -> Unit,
    onToggleBankDialog: (Boolean) -> Unit = {},
    onToggleBankEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onAddCustomBank: (String, String?) -> Unit = { _, _ -> },
    onDeleteTransaction: (String) -> Unit = {},
    onNavigateToPending: () -> Unit,
    onNavigateToNotificationSettings: () -> Unit,
    isNotificationPermissionGranted: Boolean,
    themeMode: ThemeMode = ThemeMode.LIGHT,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    userName: String = "Roshan",
    onUserNameChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editNameInput by remember { mutableStateOf(userName) }
    var recentTxToDelete by remember { mutableStateOf<Transaction?>(null) }

    val formattedDate = remember {
        SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(FlatTokens.SectionGap)
    ) {
        // 1. Quiet Warm Paper Header (no colored block)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlatTokens.ScreenHorizontalPadding, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ExpenseAuto",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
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
                                    text = "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeaderIconAction(
                                icon = Icons.Default.AccountBalance,
                                contentDescription = "Select Active Banks",
                                onClick = { onToggleBankDialog(true) }
                            )
                            HeaderIconAction(
                                icon = Icons.Default.Info,
                                contentDescription = "Balance Info",
                                onClick = { onToggleHelpSheet(true) }
                            )
                            HeaderIconAction(
                                icon = Icons.Default.Palette,
                                contentDescription = "Switch Color Theme",
                                onClick = {
                                    val nextMode = when (themeMode) {
                                        ThemeMode.LIGHT -> ThemeMode.DARK
                                        ThemeMode.DARK -> ThemeMode.SYSTEM
                                        ThemeMode.SYSTEM, ThemeMode.DYNAMIC -> ThemeMode.LIGHT
                                    }
                                    onThemeModeChange(nextMode)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .clickable(role = Role.Button) {
                                    editNameInput = userName
                                    showEditNameDialog = true
                                }
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Name",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 2. Quiet Paper Balance Card (numbers & semantic amounts carry the emphasis)
        item {
            Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                FlatCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FlatTokens.HeroPadding)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total balance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { onToggleHelpSheet(true) },
                                modifier = Modifier.size(FlatTokens.TouchTargetMin)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreHoriz,
                                    contentDescription = "Balance Help",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = Money.formatPaise(uiState.recordedBalancePaise),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FlatIconTile(
                                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = "Income",
                                    size = 36.dp,
                                    iconSize = 18.dp
                                )
                                Column {
                                    Text(
                                        text = "Income",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Money.formatPaise(uiState.incomePaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FlatIconTile(
                                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = "Expenses",
                                    size = 36.dp,
                                    iconSize = 18.dp
                                )
                                Column {
                                    Text(
                                        text = "Expenses",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Money.formatPaise(uiState.expensePaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Notification Permission Banner
        if (!isNotificationPermissionGranted) {
            item {
                Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                    FlatCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FlatTokens.CardPadding),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlatIconTile(
                                icon = Icons.Default.NotificationsOff,
                                contentDescription = "Auto-capture disabled",
                                iconTint = MaterialTheme.colorScheme.error,
                                size = FlatTokens.CompactTileSize,
                                iconSize = 20.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-capture disabled",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Grant notification access to detect bank alerts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = onNavigateToNotificationSettings,
                                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                                elevation = flatButtonElevation(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text("Enable", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // 4. Pending Review Banner
        if (uiState.pendingCount > 0) {
            item {
                Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                    FlatCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        onClick = onNavigateToPending
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(FlatTokens.CardPadding),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlatIconTile(
                                icon = Icons.Default.Inbox,
                                contentDescription = "Pending Notifications",
                                backgroundColor = MaterialTheme.colorScheme.primary,
                                iconTint = MaterialTheme.colorScheme.onPrimary,
                                size = FlatTokens.CompactTileSize,
                                iconSize = 20.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${uiState.pendingCount} pending approval",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Review detected bank notifications",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onNavigateToPending,
                                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Text("Review", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // 5. Active Bank Filter Card
        item {
            Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                FlatCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onToggleBankDialog(true) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FlatTokens.CardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            FlatIconTile(
                                icon = Icons.Default.AccountBalance,
                                contentDescription = "Active Banks",
                                size = FlatTokens.CompactTileSize,
                                iconSize = 20.dp
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                val enabledCount = uiState.enabledBankIds.size
                                val activeNames = com.example.expenseauto.parser.KnownBankRules.ALL_RULES
                                    .filter { uiState.enabledBankIds.contains(it.id) }
                                    .joinToString(", ") { it.name }
                                    .ifBlank { "All Supported Banks" }

                                Text(
                                    text = "Active bank filter ($enabledCount)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = activeNames,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        TextButton(
                            onClick = { onToggleBankDialog(true) },
                            shape = RoundedCornerShape(FlatTokens.ControlRadius)
                        ) {
                            Text(
                                text = "Select",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 6. Monthly Analytics Chart
        item {
            Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                SmoothMonthlyAnalyticsChart(transactions = uiState.allTransactions)
            }
        }

        // 7. Recent Transactions Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlatTokens.ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent transactions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${uiState.recentTransactions.size} items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 8. Recent Transaction Items
        if (uiState.recentTransactions.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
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
                                text = "No transactions yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(uiState.recentTransactions, key = { it.id }) { tx ->
                Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                    TransactionRowItem(
                        transaction = tx,
                        category = uiState.categoriesMap[tx.categoryId],
                        onDeleteClick = { recentTxToDelete = tx }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            shape = RoundedCornerShape(FlatTokens.CardRadius),
            tonalElevation = 0.dp,
            title = { Text("Edit display name", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = editNameInput,
                    onValueChange = { editNameInput = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editNameInput.isNotBlank()) {
                            onUserNameChange(editNameInput.trim())
                        }
                        showEditNameDialog = false
                    },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    elevation = flatButtonElevation(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditNameDialog = false },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (uiState.showBalanceHelpSheet) {
        AlertDialog(
            onDismissRequest = { onToggleHelpSheet(false) },
            shape = RoundedCornerShape(FlatTokens.CardRadius),
            tonalElevation = 0.dp,
            title = { Text("Recorded balance", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Recorded balance is calculated strictly from approved transactions in ExpenseAuto:\n\n" +
                        "• Recorded Balance = Opening Balance + Approved Income - Approved Expenses\n\n" +
                        "• It is not a live bank balance sync.\n" +
                        "• Pending notifications are excluded until you approve them.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { onToggleHelpSheet(false) },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    elevation = flatButtonElevation(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Got it")
                }
            }
        )
    }

    if (uiState.showBankSelectorDialog) {
        BankSelectionDialog(
            enabledBankIds = uiState.enabledBankIds,
            customBankRules = uiState.customBankRules,
            onToggleBankEnabled = onToggleBankEnabled,
            onAddCustomBank = onAddCustomBank,
            onDismiss = { onToggleBankDialog(false) }
        )
    }

    if (recentTxToDelete != null) {
        val tx = recentTxToDelete!!
        AlertDialog(
            onDismissRequest = { recentTxToDelete = null },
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
                        recentTxToDelete = null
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
                    onClick = { recentTxToDelete = null },
                    shape = RoundedCornerShape(FlatTokens.ControlRadius)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HeaderIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(FlatTokens.TouchTargetMin)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(FlatTokens.ControlRadius)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun BankSelectionDialog(
    enabledBankIds: Set<String>,
    customBankRules: List<com.example.expenseauto.parser.BankRule>,
    onToggleBankEnabled: (String, Boolean) -> Unit,
    onAddCustomBank: (String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var showAddCustomInput by remember { mutableStateOf(false) }
    var customBankName by remember { mutableStateOf("") }
    var customSenderPattern by remember { mutableStateOf("") }

    val allRules = remember(customBankRules) {
        com.example.expenseauto.parser.KnownBankRules.getAllRules(customBankRules)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlatIconTile(
                    icon = Icons.Default.AccountBalance,
                    contentDescription = null,
                    size = 36.dp,
                    iconSize = 18.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text("Select your banks", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "Choose the banks where you hold accounts. Notifications from unselected banks are filtered out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                items(allRules, key = { it.id }) { rule ->
                    val isChecked = enabledBankIds.contains(rule.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                            .background(
                                if (isChecked) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .border(
                                1.dp,
                                if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(FlatTokens.ControlRadius)
                            )
                            .clickable(role = Role.Checkbox) { onToggleBankEnabled(rule.id, !isChecked) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Patterns: ${rule.senderPatterns.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { onToggleBankEnabled(rule.id, it) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    if (!showAddCustomInput) {
                        OutlinedButton(
                            onClick = { showAddCustomInput = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(FlatTokens.ControlRadius),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text("Add other bank", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        FlatCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Add custom bank",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedTextField(
                                    value = customBankName,
                                    onValueChange = { customBankName = it },
                                    label = { Text("Bank name (e.g. Saraswat Bank)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(FlatTokens.ControlRadius)
                                )
                                OutlinedTextField(
                                    value = customSenderPattern,
                                    onValueChange = { customSenderPattern = it },
                                    label = { Text("SMS sender ID (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(FlatTokens.ControlRadius)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { showAddCustomInput = false },
                                        shape = RoundedCornerShape(FlatTokens.ControlRadius)
                                    ) {
                                        Text("Cancel")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            if (customBankName.isNotBlank()) {
                                                onAddCustomBank(
                                                    customBankName.trim(),
                                                    customSenderPattern.trim().ifEmpty { null }
                                                )
                                                customBankName = ""
                                                customSenderPattern = ""
                                                showAddCustomInput = false
                                            }
                                        },
                                        shape = RoundedCornerShape(FlatTokens.ControlRadius),
                                        elevation = flatButtonElevation(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Text("Add")
                                    }
                                }
                            }
                        }
                    }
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
                Text("Save")
            }
        }
    )
}

@Composable
fun TransactionRowItem(
    transaction: Transaction,
    category: Category?,
    onDeleteClick: (() -> Unit)? = null
) {
    val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val formattedDate = formatter.format(Date(transaction.occurredAt))

    val isIncome = transaction.type == TransactionType.INCOME
    val amountColor = if (isIncome) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    val amountPrefix = if (isIncome) "+ " else "- "
    val glyph = categoryIcon(category, isIncome)

    FlatCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FlatTokens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlatIconTile(
                icon = glyph,
                contentDescription = category?.name ?: if (isIncome) "Income" else "Expense",
                size = FlatTokens.TileSize,
                iconSize = 20.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.title.ifBlank { transaction.merchant ?: "Transaction" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${category?.name ?: "General"} · $formattedDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "$amountPrefix${Money.formatPaise(transaction.amountPaise)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = amountColor
            )

            if (onDeleteClick != null) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(FlatTokens.TouchTargetMin)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete transaction",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

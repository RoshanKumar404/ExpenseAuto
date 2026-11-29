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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.ui.component.ChartMode
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatIconTile
import com.example.expenseauto.ui.component.FlatSegmentedControl
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.SmoothMonthlyAnalyticsChart
import com.example.expenseauto.ui.component.flatButtonElevation
import com.example.expenseauto.ui.component.rememberIsOnline
import com.example.expenseauto.ui.theme.AppAccentColor
import com.example.expenseauto.ui.theme.ThemeMode
import com.example.expenseauto.ui.viewmodel.DashboardUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onToggleHelpSheet: (Boolean) -> Unit,
    onToggleBankDialog: (Boolean) -> Unit = {},
    onToggleBankEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onAddCustomBank: (String, String?) -> Unit = { _, _ -> },
    onSetCreditCardTotalLimit: (String) -> Unit = {},
    onSetCreditCardRepaymentDueDay: (Int?) -> Unit = {},
    onRecordCreditCardRepayment: (
        title: String,
        amountText: String,
        repaymentDateMillis: Long,
        deductFromBank: Boolean
    ) -> Unit = { _, _, _, _ -> },
    onAddBankTransactionClick: () -> Unit = {},
    onNavigateToPending: () -> Unit,
    onNavigateToNotificationSettings: () -> Unit,
    isNotificationPermissionGranted: Boolean,
    themeMode: ThemeMode = ThemeMode.LIGHT,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    accentColor: AppAccentColor = AppAccentColor.MOSS,
    onAccentColorChange: (AppAccentColor) -> Unit = {},
    userName: String = "Roshan",
    onUserNameChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editNameInput by remember { mutableStateOf(userName) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showCreditLimitDialog by remember { mutableStateOf(false) }
    var showCreditDueDateDialog by remember { mutableStateOf(false) }
    var showCreditRepaymentDialog by remember { mutableStateOf(false) }

    val isOnline = rememberIsOnline()

    val formattedDate = remember {
        SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(FlatTokens.SectionGap)
    ) {
        // 1. Quiet Header with Live Online/Offline Connection Status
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
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isOnline) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isOnline) "Online" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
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
                                contentDescription = "Theme and Color Palette",
                                onClick = { showThemeDialog = true }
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

        // 2. Bank & Debit Card (tuned to match Credit Card layout & live SMS sync)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Bank & debit card",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val bankHint = uiState.latestBankBalance?.accountHint
                                if (!bankHint.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "A/c $bankHint",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            TextButton(
                                onClick = { onToggleHelpSheet(true) },
                                shape = RoundedCornerShape(FlatTokens.ControlRadius)
                            ) {
                                Text(
                                    text = "Details",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val latestBankTxTime = uiState.bankTransactions.maxOfOrNull { it.occurredAt } ?: 0L
                        val bankSmsSnapshot = uiState.latestBankBalance
                        val smsIsLatestBankBalance = bankSmsSnapshot != null &&
                            (uiState.recordedBalancePaise == 0L || bankSmsSnapshot.updatedAtMillis >= latestBankTxTime)

                        val displayBalancePaise = if (smsIsLatestBankBalance && bankSmsSnapshot != null) {
                            bankSmsSnapshot.balancePaise
                        } else {
                            uiState.recordedBalancePaise
                        }

                        Text(
                            text = if (bankSmsSnapshot != null) {
                                "Available balance (SMS)"
                            } else {
                                "Recorded balance"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = Money.formatPaise(displayBalancePaise),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (bankSmsSnapshot != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val acctLabel = bankSmsSnapshot.accountHint?.let { " · A/c $it" }.orEmpty()
                            val ledgerNote = if (uiState.recordedBalancePaise != displayBalancePaise) {
                                " · Ledger ${Money.formatPaise(uiState.recordedBalancePaise)}"
                            } else {
                                ""
                            }
                            Text(
                                text = "Avl bal: ${Money.formatPaise(bankSmsSnapshot.balancePaise)}$acctLabel$ledgerNote",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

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

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(FlatTokens.ControlRadius)
                                )
                                .clickable(role = Role.Button) { onToggleBankDialog(true) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = "Tracked banks",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tracked banks: ${uiState.enabledBankIds.size} active",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Select",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = onAddBankTransactionClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(FlatTokens.ControlRadius),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text(
                                text = "Add bank / debit entry",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 2b. Dedicated Credit Card Balance & Repayment Card
        item {
            val cc = uiState.creditCardSummary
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Credit card",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val ccHint = cc.accountHint
                                if (!ccHint.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = ccHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            TextButton(
                                onClick = { showCreditLimitDialog = true },
                                shape = RoundedCornerShape(FlatTokens.ControlRadius)
                            ) {
                                Text(
                                    text = if (cc.totalLimitPaise != null) "Edit limit" else "Set limit",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val showAvailableAsHero = cc.totalLimitPaise == null &&
                            cc.availableLimitPaise != null &&
                            cc.outstandingPaise == 0L

                        val heroPaise = when {
                            showAvailableAsHero -> cc.availableLimitPaise ?: 0L
                            cc.totalLimitPaise != null &&
                                cc.availableLimitPaise != null &&
                                cc.outstandingPaise == 0L &&
                                uiState.creditCardTransactions.isEmpty() ->
                                maxOf(0L, cc.totalLimitPaise - cc.availableLimitPaise)
                            else -> cc.outstandingPaise
                        }

                        Text(
                            text = if (showAvailableAsHero) {
                                "Available credit limit"
                            } else {
                                "Outstanding due"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = Money.formatPaise(heroPaise),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (cc.availableLimitPaise != null || cc.totalLimitPaise != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val limitSummary = buildString {
                                if (cc.availableLimitPaise != null) {
                                    append("Avl limit: ${Money.formatPaise(cc.availableLimitPaise)}")
                                }
                                if (cc.totalLimitPaise != null) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Total ${Money.formatPaise(cc.totalLimitPaise)}")
                                }
                            }
                            Text(
                                text = limitSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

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
                                    icon = Icons.Default.CreditCard,
                                    contentDescription = "Card Expenses",
                                    size = 36.dp,
                                    iconSize = 18.dp
                                )
                                Column {
                                    Text(
                                        text = "Card spend",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Money.formatPaise(cc.spentPaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FlatIconTile(
                                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = "Repayments",
                                    size = 36.dp,
                                    iconSize = 18.dp
                                )
                                Column {
                                    Text(
                                        text = "Repaid",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Money.formatPaise(cc.repaidPaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(FlatTokens.ControlRadius)
                                )
                                .clickable(role = Role.Button) { showCreditDueDateDialog = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Repayment date",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = computeRepaymentDueLabel(cc.repaymentDueDay),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (cc.repaymentDueDay != null) "Change" else "Set date",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = { showCreditRepaymentDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(FlatTokens.ControlRadius),
                            elevation = flatButtonElevation(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = "Record card repayment",
                                style = MaterialTheme.typography.labelLarge
                            )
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

        // 5. Bank & Debit Monthly Analytics Chart (dedicated History tab holds transaction rows)
        item {
            Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                SmoothMonthlyAnalyticsChart(
                    transactions = uiState.bankTransactions,
                    mode = ChartMode.BANK_DEBIT
                )
            }
        }

        // 7. Credit Card Expenses & Repayment Chart
        item {
            Box(modifier = Modifier.padding(horizontal = FlatTokens.ScreenHorizontalPadding)) {
                SmoothMonthlyAnalyticsChart(
                    transactions = uiState.creditCardTransactions,
                    mode = ChartMode.CREDIT_CARD
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showCreditLimitDialog) {
        CreditCardLimitDialog(
            currentTotalLimitPaise = uiState.creditCardSummary.totalLimitPaise,
            onSave = { limitText ->
                onSetCreditCardTotalLimit(limitText)
                showCreditLimitDialog = false
            },
            onDismiss = { showCreditLimitDialog = false }
        )
    }

    if (showCreditDueDateDialog) {
        CreditCardRepaymentDateDialog(
            currentDueDay = uiState.creditCardSummary.repaymentDueDay,
            onSave = { day ->
                onSetCreditCardRepaymentDueDay(day)
                showCreditDueDateDialog = false
            },
            onDismiss = { showCreditDueDateDialog = false }
        )
    }

    if (showCreditRepaymentDialog) {
        CreditCardRepaymentDialog(
            suggestedAmountPaise = uiState.creditCardSummary.outstandingPaise,
            onSave = { title, amountText, repaymentDateMillis, deductFromBank ->
                onRecordCreditCardRepayment(title, amountText, repaymentDateMillis, deductFromBank)
                showCreditRepaymentDialog = false
            },
            onDismiss = { showCreditRepaymentDialog = false }
        )
    }

    if (showThemeDialog) {
        ThemePaletteDialog(
            themeMode = themeMode,
            accentColor = accentColor,
            onThemeModeChange = onThemeModeChange,
            onAccentColorChange = onAccentColorChange,
            onDismiss = { showThemeDialog = false }
        )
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
            title = { Text("Balance tracking", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Recorded balance equals Opening Balance + Approved Income - Approved Expenses.\n\n" +
                        "When bank notifications report an Available Balance (Avl Bal), ExpenseAuto captures it and calibrates your balance as alerts are approved.",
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
}

@Composable
private fun ThemePaletteDialog(
    themeMode: ThemeMode,
    accentColor: AppAccentColor,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentColorChange: (AppAccentColor) -> Unit,
    onDismiss: () -> Unit
) {
    val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Text("Appearance & accent", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlatSegmentedControl(
                        options = ThemeMode.entries,
                        selectedOption = themeMode,
                        onOptionSelected = onThemeModeChange,
                        labelProvider = { mode ->
                            when (mode) {
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.SYSTEM -> "System"
                            }
                        }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Color palette (8 accents)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val rows = AppAccentColor.entries.chunked(4)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { rowColors ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowColors.forEach { option ->
                                    val isSelected = option == accentColor
                                    val swatchColor = if (isDarkSurface) option.darkPrimary else option.lightPrimary
                                    val checkTint = if (isDarkSurface) MaterialTheme.colorScheme.background else Color.White
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                            .background(
                                                if (isSelected) {
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) {
                                                    swatchColor
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                                shape = RoundedCornerShape(FlatTokens.ControlRadius)
                                            )
                                            .clickable(role = Role.RadioButton) {
                                                onAccentColorChange(option)
                                            }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = checkTint,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                Text("Done")
            }
        }
    )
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
private fun CreditCardLimitDialog(
    currentTotalLimitPaise: Long?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialText = remember(currentTotalLimitPaise) {
        if (currentTotalLimitPaise != null && currentTotalLimitPaise > 0L) {
            val whole = currentTotalLimitPaise / 100
            val frac = currentTotalLimitPaise % 100
            if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
        } else {
            ""
        }
    }
    var limitInput by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Text("Credit card limit", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set your card's total limit so incoming 'Avl limit' alerts automatically compute your outstanding due.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            limitInput = input
                        }
                    },
                    label = { Text("Total credit limit (₹)") },
                    placeholder = { Text("100000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(limitInput) },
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
                onClick = onDismiss,
                shape = RoundedCornerShape(FlatTokens.ControlRadius)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreditCardRepaymentDialog(
    suggestedAmountPaise: Long,
    onSave: (title: String, amountText: String, repaymentDateMillis: Long, deductFromBank: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val initialAmount = remember(suggestedAmountPaise) {
        if (suggestedAmountPaise > 0L) {
            val whole = suggestedAmountPaise / 100
            val frac = suggestedAmountPaise % 100
            if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
        } else {
            ""
        }
    }
    var amountInput by remember(initialAmount) { mutableStateOf(initialAmount) }
    var titleInput by remember { mutableStateOf("Credit Card Repayment") }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var deductFromBank by remember { mutableStateOf(true) }

    val formattedRepayDate = remember(selectedDateMillis) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(selectedDateMillis))
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Text("Record card repayment", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountInput = input
                        }
                    },
                    label = { Text("Repayment amount (₹)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(FlatTokens.ControlRadius)
                        )
                        .clickable(role = Role.Button) { showDatePicker = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "Select repayment date",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = "Repayment date",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formattedRepayDate,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Note / Reference") },
                    singleLine = true,
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                        .clickable(role = Role.Checkbox) { deductFromBank = !deductFromBank }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = deductFromBank,
                        onCheckedChange = { deductFromBank = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Also deduct from Bank / Debit balance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(titleInput, amountInput, selectedDateMillis, deductFromBank) },
                enabled = amountInput.toDoubleOrNull()?.let { it > 0.0 } == true,
                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                elevation = flatButtonElevation(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Record repayment")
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

@Composable
private fun CreditCardRepaymentDateDialog(
    currentDueDay: Int?,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var dayInput by remember(currentDueDay) {
        mutableStateOf(currentDueDay?.toString().orEmpty())
    }
    val presetDays = listOf(1, 5, 10, 15, 20, 25)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Text("Card repayment due date", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose your monthly billing due day (1–31) to track upcoming credit card repayments.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetDays.forEach { preset ->
                        val isSelected = dayInput.toIntOrNull() == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(FlatTokens.ControlRadius)
                                )
                                .clickable(role = Role.Button) { dayInput = preset.toString() }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = dayInput,
                    onValueChange = { input ->
                        if (input.isEmpty() || (input.all { it.isDigit() } && input.length <= 2)) {
                            dayInput = input
                        }
                    },
                    label = { Text("Day of month (1–31)") },
                    placeholder = { Text("e.g. 5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = dayInput.toIntOrNull()?.takeIf { it in 1..31 }
                    onSave(parsed)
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
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (currentDueDay != null) {
                    TextButton(
                        onClick = { onSave(null) },
                        shape = RoundedCornerShape(FlatTokens.ControlRadius)
                    ) {
                        Text("Clear")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(FlatTokens.ControlRadius)
                ) {
                    Text("Cancel")
                }
            }
        }
    )
}

private fun computeRepaymentDueLabel(dueDay: Int?): String {
    if (dueDay == null || dueDay !in 1..31) {
        return "Repayment due date: Not set"
    }
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val nextDue = (today.clone() as Calendar).apply {
        val maxDayThisMonth = getActualMaximum(Calendar.DAY_OF_MONTH)
        set(Calendar.DAY_OF_MONTH, minOf(dueDay, maxDayThisMonth))
        if (timeInMillis < today.timeInMillis) {
            add(Calendar.MONTH, 1)
            val maxDayNextMonth = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, minOf(dueDay, maxDayNextMonth))
        }
    }
    val daysUntil = ((nextDue.timeInMillis - today.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
    val dateStr = SimpleDateFormat("dd MMM", Locale.getDefault()).format(nextDue.time)
    val whenText = when (daysUntil) {
        0 -> "Due today"
        1 -> "Tomorrow"
        else -> "in $daysUntil days"
    }
    return "Repayment date: $dateStr ($whenText)"
}

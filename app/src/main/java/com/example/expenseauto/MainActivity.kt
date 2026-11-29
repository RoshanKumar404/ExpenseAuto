package com.example.expenseauto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.expenseauto.service.ExpenseNotificationListener
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.rememberReducedMotion
import com.example.expenseauto.ui.screen.AddEditTransactionDialog
import com.example.expenseauto.ui.screen.CategoriesScreen
import com.example.expenseauto.ui.screen.DashboardScreen
import com.example.expenseauto.ui.screen.PendingQueueScreen
import com.example.expenseauto.ui.screen.SplashScreen
import com.example.expenseauto.ui.screen.TransactionsScreen
import com.example.expenseauto.ui.theme.AppAccentColor
import com.example.expenseauto.ui.theme.ExpenseAutoTheme
import com.example.expenseauto.ui.theme.ThemeMode
import com.example.expenseauto.ui.viewmodel.AddEditTransactionViewModel
import com.example.expenseauto.ui.viewmodel.CategoriesViewModel
import com.example.expenseauto.ui.viewmodel.DashboardViewModel
import com.example.expenseauto.ui.viewmodel.PendingQueueViewModel
import com.example.expenseauto.ui.viewmodel.TransactionsViewModel

enum class NavTab {
    DASHBOARD,
    PENDING_QUEUE,
    TRANSACTIONS,
    CATEGORIES
}

class MainActivity : ComponentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels {
        val app = application as ExpenseApplication
        DashboardViewModel.Factory(
            app.container.transactionRepository,
            app.container.pendingTransactionRepository,
            app.container.categoryRepository,
            app.container.accountRepository,
            app.container.creditCardRepository
        )
    }

    private val pendingQueueViewModel: PendingQueueViewModel by viewModels {
        val app = application as ExpenseApplication
        PendingQueueViewModel.Factory(
            app.container.pendingTransactionRepository,
            app.container.categoryRepository,
            app.container.creditCardRepository
        )
    }

    private val transactionsViewModel: TransactionsViewModel by viewModels {
        val app = application as ExpenseApplication
        TransactionsViewModel.Factory(
            app.container.transactionRepository,
            app.container.categoryRepository,
            app.container.creditCardRepository
        )
    }

    private val categoriesViewModel: CategoriesViewModel by viewModels {
        val app = application as ExpenseApplication
        CategoriesViewModel.Factory(app.container.categoryRepository)
    }

    private val addTxViewModel: AddEditTransactionViewModel by viewModels {
        val app = application as ExpenseApplication
        AddEditTransactionViewModel.Factory(
            app.container.transactionRepository,
            app.container.categoryRepository,
            app.container.creditCardRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themePrefs = remember { getSharedPreferences("ui_theme_prefs", MODE_PRIVATE) }
            var currentThemeMode by remember {
                val saved = themePrefs.getString("theme_mode", ThemeMode.LIGHT.name)
                mutableStateOf(runCatching { ThemeMode.valueOf(saved!!) }.getOrDefault(ThemeMode.LIGHT))
            }
            var currentAccentColor by remember {
                val saved = themePrefs.getString("accent_color", AppAccentColor.MOSS.name)
                mutableStateOf(runCatching { AppAccentColor.valueOf(saved!!) }.getOrDefault(AppAccentColor.MOSS))
            }
            var currentUserName by remember { mutableStateOf("Roshan") }
            var showSplash by rememberSaveable { mutableStateOf(true) }

            ExpenseAutoTheme(themeMode = currentThemeMode, accentColor = currentAccentColor) {
                val reducedMotion = rememberReducedMotion()
                Crossfade(
                    targetState = showSplash,
                    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 220),
                    label = "splashTransition"
                ) { isSplash ->
                    if (isSplash) {
                        SplashScreen(onFinished = { showSplash = false })
                    } else {
                        val initialTab = remember {
                            intent.getStringExtra(com.example.expenseauto.notification.ReminderNotificationManager.EXTRA_NAV_TAB)
                                ?.let { runCatching { NavTab.valueOf(it) }.getOrNull() } ?: NavTab.DASHBOARD
                        }
                        var selectedTab by remember { mutableStateOf(initialTab) }
                        var showAddDialog by remember { mutableStateOf(false) }

                        val dashboardState by dashboardViewModel.uiState.collectAsState()
                        val pendingState by pendingQueueViewModel.uiState.collectAsState()
                        val transactionsState by transactionsViewModel.uiState.collectAsState()
                        val categoriesState by categoriesViewModel.uiState.collectAsState()
                        val addTxState by addTxViewModel.uiState.collectAsState()

                        val isPermissionGranted = remember(selectedTab) {
                            ExpenseNotificationListener.isPermissionGranted(this)
                        }

                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = MaterialTheme.colorScheme.background,
                            bottomBar = {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .navigationBarsPadding()
                                                .padding(vertical = 6.dp, horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceAround,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            NavItem(
                                                label = "Home",
                                                icon = Icons.Default.Home,
                                                selected = selectedTab == NavTab.DASHBOARD,
                                                onClick = { selectedTab = NavTab.DASHBOARD }
                                            )

                                            NavItem(
                                                label = "Pending",
                                                icon = Icons.Default.Inbox,
                                                badgeCount = dashboardState.pendingCount,
                                                selected = selectedTab == NavTab.PENDING_QUEUE,
                                                onClick = { selectedTab = NavTab.PENDING_QUEUE }
                                            )

                                            // Single primary accent Add button
                                            Box(
                                                modifier = Modifier
                                                    .size(FlatTokens.TileSize)
                                                    .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                                    .background(MaterialTheme.colorScheme.primary)
                                                    .clickable(role = Role.Button) { showAddDialog = true }
                                                    .semantics { contentDescription = "Add Transaction" },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = "Add Transaction",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }

                                            NavItem(
                                                label = "History",
                                                icon = Icons.Default.BarChart,
                                                selected = selectedTab == NavTab.TRANSACTIONS,
                                                onClick = { selectedTab = NavTab.TRANSACTIONS }
                                            )

                                            NavItem(
                                                label = "Budgets",
                                                icon = Icons.Default.Category,
                                                selected = selectedTab == NavTab.CATEGORIES,
                                                onClick = { selectedTab = NavTab.CATEGORIES }
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(modifier = Modifier.padding(innerPadding)) {
                                when (selectedTab) {
                                    NavTab.DASHBOARD -> DashboardScreen(
                                        uiState = dashboardState,
                                        onToggleHelpSheet = { dashboardViewModel.toggleBalanceHelpSheet(it) },
                                        onToggleBankDialog = { dashboardViewModel.toggleBankSelectorDialog(it) },
                                        onToggleBankEnabled = { bankId, isEnabled -> dashboardViewModel.toggleBankEnabled(bankId, isEnabled) },
                                        onAddCustomBank = { name, pattern -> dashboardViewModel.addCustomBank(name, pattern) },
                                        onSetCreditCardTotalLimit = { limitText -> dashboardViewModel.setCreditCardTotalLimit(limitText) },
                                        onSetCreditCardRepaymentDueDay = { dueDay -> dashboardViewModel.setCreditCardRepaymentDueDay(dueDay) },
                                        onRecordCreditCardRepayment = { title, amountText, repaymentDateMillis, deductFromBank ->
                                            dashboardViewModel.recordCreditCardRepayment(title, amountText, repaymentDateMillis, deductFromBank)
                                        },
                                        onAddBankTransactionClick = { showAddDialog = true },
                                        onNavigateToPending = { selectedTab = NavTab.PENDING_QUEUE },
                                        onNavigateToNotificationSettings = {
                                            startActivity(ExpenseNotificationListener.openSettingsIntent(this@MainActivity))
                                        },
                                        isNotificationPermissionGranted = isPermissionGranted,
                                        themeMode = currentThemeMode,
                                        onThemeModeChange = { mode ->
                                            currentThemeMode = mode
                                            themePrefs.edit().putString("theme_mode", mode.name).apply()
                                        },
                                        accentColor = currentAccentColor,
                                        onAccentColorChange = { accent ->
                                            currentAccentColor = accent
                                            themePrefs.edit().putString("accent_color", accent.name).apply()
                                        },
                                        userName = currentUserName,
                                        onUserNameChange = { currentUserName = it }
                                    )
                                    NavTab.PENDING_QUEUE -> PendingQueueScreen(
                                        uiState = pendingState,
                                        onApprove = { pendingId, catId ->
                                            pendingQueueViewModel.approve(pendingId, catId)
                                        },
                                        onEditAndApprove = { pendingId, catId, title, amountPaise, type ->
                                            pendingQueueViewModel.editAndApprove(pendingId, catId, title, amountPaise, type)
                                        },
                                        onReject = { pendingId ->
                                            pendingQueueViewModel.reject(pendingId)
                                        },
                                        onBulkApprove = { items ->
                                            pendingQueueViewModel.bulkApprove(items)
                                        },
                                        onBulkReject = { ids ->
                                            pendingQueueViewModel.bulkReject(ids)
                                        }
                                    )
                                    NavTab.TRANSACTIONS -> TransactionsScreen(
                                        uiState = transactionsState,
                                        onFilterTypeChanged = { transactionsViewModel.setTypeFilter(it) },
                                        onAccountScopeChanged = { transactionsViewModel.setAccountScopeFilter(it) },
                                        onDeleteTransaction = { transactionsViewModel.deleteTransaction(it) }
                                    )
                                    NavTab.CATEGORIES -> CategoriesScreen(
                                        uiState = categoriesState
                                    )
                                }
                            }

                            if (showAddDialog) {
                                AddEditTransactionDialog(
                                    categories = addTxState.categories,
                                    onDismiss = { showAddDialog = false },
                                    onConfirm = { title, amountText, type, catId, accountId, source ->
                                        addTxViewModel.addManualTransaction(
                                            title = title,
                                            amountText = amountText,
                                            type = type,
                                            categoryId = catId,
                                            accountId = accountId,
                                            source = source
                                        )
                                        showAddDialog = false
                                    },
                                    onCreateCategory = { name, kind ->
                                        addTxViewModel.createCategory(name, kind)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    badgeCount: Int = 0
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tint = if (selected) activeColor else inactiveColor

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .heightIn(min = FlatTokens.TouchTargetMin)
            .clip(RoundedCornerShape(FlatTokens.ControlRadius))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text("$badgeCount", style = MaterialTheme.typography.labelSmall)
                    }
                }
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint
        )

        Spacer(modifier = Modifier.height(3.dp))

        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .background(if (selected) activeColor else Color.Transparent)
        )
    }
}

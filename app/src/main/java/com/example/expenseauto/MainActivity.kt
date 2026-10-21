package com.example.expenseauto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.expenseauto.service.ExpenseNotificationListener
import com.example.expenseauto.ui.screen.AddEditTransactionDialog
import com.example.expenseauto.ui.screen.CategoriesScreen
import com.example.expenseauto.ui.screen.DashboardScreen
import com.example.expenseauto.ui.screen.PendingQueueScreen
import com.example.expenseauto.ui.screen.TransactionsScreen
import com.example.expenseauto.ui.theme.ExpenseAutoTheme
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
            app.container.accountRepository
        )
    }

    private val pendingQueueViewModel: PendingQueueViewModel by viewModels {
        val app = application as ExpenseApplication
        PendingQueueViewModel.Factory(
            app.container.pendingTransactionRepository,
            app.container.categoryRepository
        )
    }

    private val transactionsViewModel: TransactionsViewModel by viewModels {
        val app = application as ExpenseApplication
        TransactionsViewModel.Factory(
            app.container.transactionRepository,
            app.container.categoryRepository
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
            app.container.categoryRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            var currentThemeMode by remember { mutableStateOf(com.example.expenseauto.ui.theme.ThemeMode.DYNAMIC) }
            var currentUserName by remember { mutableStateOf("Roshan") }

            ExpenseAutoTheme(themeMode = currentThemeMode) {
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
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == NavTab.DASHBOARD,
                                onClick = { selectedTab = NavTab.DASHBOARD },
                                label = { Text("Dashboard") },
                                icon = { Text("📊") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == NavTab.PENDING_QUEUE,
                                onClick = { selectedTab = NavTab.PENDING_QUEUE },
                                label = { Text("Pending") },
                                icon = {
                                    if (dashboardState.pendingCount > 0) {
                                        BadgedBox(badge = { Badge { Text("${dashboardState.pendingCount}") } }) {
                                            Text("📥")
                                        }
                                    } else {
                                        Text("📥")
                                    }
                                }
                            )
                            NavigationBarItem(
                                selected = selectedTab == NavTab.TRANSACTIONS,
                                onClick = { selectedTab = NavTab.TRANSACTIONS },
                                label = { Text("Transactions") },
                                icon = { Text("💳") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == NavTab.CATEGORIES,
                                onClick = { selectedTab = NavTab.CATEGORIES },
                                label = { Text("Categories") },
                                icon = { Text("🏷️") }
                            )
                        }
                    },
                    floatingActionButton = {
                        FloatingActionButton(onClick = { showAddDialog = true }) {
                            Text("+")
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            NavTab.DASHBOARD -> DashboardScreen(
                                uiState = dashboardState,
                                onToggleHelpSheet = { dashboardViewModel.toggleBalanceHelpSheet(it) },
                                onNavigateToPending = { selectedTab = NavTab.PENDING_QUEUE },
                                onNavigateToNotificationSettings = {
                                    startActivity(ExpenseNotificationListener.openSettingsIntent(this@MainActivity))
                                },
                                isNotificationPermissionGranted = isPermissionGranted,
                                themeMode = currentThemeMode,
                                onThemeModeChange = { currentThemeMode = it },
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
                                }
                            )
                            NavTab.TRANSACTIONS -> TransactionsScreen(
                                uiState = transactionsState,
                                onFilterTypeChanged = { transactionsViewModel.setTypeFilter(it) },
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
                            onConfirm = { title, amountText, type, catId ->
                                addTxViewModel.addManualTransaction(
                                    title = title,
                                    amountText = amountText,
                                    type = type,
                                    categoryId = catId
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

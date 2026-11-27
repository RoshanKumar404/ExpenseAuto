package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.data.repository.AccountRepository
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.PendingTransactionRepository
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Transaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

import com.example.expenseauto.parser.BankRule
import kotlinx.coroutines.launch

data class DashboardUiState(
    val recordedBalancePaise: Long = 0L,
    val incomePaise: Long = 0L,
    val expensePaise: Long = 0L,
    val pendingCount: Int = 0,
    val recentTransactions: List<Transaction> = emptyList(),
    val allTransactions: List<Transaction> = emptyList(),
    val categoriesMap: Map<String, Category> = emptyMap(),
    val showBalanceHelpSheet: Boolean = false,
    val enabledBankIds: Set<String> = emptySet(),
    val customBankRules: List<BankRule> = emptyList(),
    val showBankSelectorDialog: Boolean = false
)

class DashboardViewModel(
    private val transactionRepository: TransactionRepository,
    private val pendingRepository: PendingTransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val _showBalanceHelpSheet = MutableStateFlow(false)
    private val _showBankSelectorDialog = MutableStateFlow(false)

    private val totalsFlow = combine(
        transactionRepository.observeRecordedBalance(0L, Long.MAX_VALUE),
        transactionRepository.observeIncomeTotal(0L, Long.MAX_VALUE),
        transactionRepository.observeExpenseTotal(0L, Long.MAX_VALUE),
        pendingRepository.countPending()
    ) { balance, income, expense, pending ->
        Totals(balance, income, expense, pending)
    }

    private val bankPrefsFlow = combine(
        accountRepository.observeEnabledBankIds(),
        accountRepository.observeCustomBankRules(),
        _showBankSelectorDialog
    ) { enabled, custom, dialog ->
        BankPrefs(enabled, custom, dialog)
    }

    private val txsAndCategoriesFlow = combine(
        transactionRepository.observeAllTransactions(),
        categoryRepository.observeAllCategories(),
        _showBalanceHelpSheet,
        bankPrefsFlow
    ) { allTxs, categories, helpSheet, prefs ->
        TxsAndCategories(allTxs, categories, helpSheet, prefs)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        totalsFlow,
        txsAndCategoriesFlow
    ) { totals, txsCat ->
        DashboardUiState(
            recordedBalancePaise = totals.balance,
            incomePaise = totals.income,
            expensePaise = totals.expense,
            pendingCount = totals.pending,
            recentTransactions = txsCat.txs.take(10),
            allTransactions = txsCat.txs,
            categoriesMap = txsCat.categories.associateBy { it.id },
            showBalanceHelpSheet = txsCat.helpSheet,
            enabledBankIds = txsCat.bankPrefs.enabledBanks,
            customBankRules = txsCat.bankPrefs.customRules,
            showBankSelectorDialog = txsCat.bankPrefs.bankDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    fun toggleBalanceHelpSheet(show: Boolean) {
        _showBalanceHelpSheet.value = show
    }

    fun toggleBankSelectorDialog(show: Boolean) {
        _showBankSelectorDialog.value = show
    }

    fun toggleBankEnabled(bankId: String, isEnabled: Boolean) {
        viewModelScope.launch {
            accountRepository.toggleBankEnabled(bankId, isEnabled)
        }
    }

    fun addCustomBank(name: String, senderPattern: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            accountRepository.addCustomBank(name, senderPattern)
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            transactionRepository.deleteTransactionCompletely(id)
        }
    }

    private data class Totals(val balance: Long, val income: Long, val expense: Long, val pending: Int)
    private data class BankPrefs(val enabledBanks: Set<String>, val customRules: List<BankRule>, val bankDialog: Boolean)
    private data class TxsAndCategories(
        val txs: List<Transaction>,
        val categories: List<Category>,
        val helpSheet: Boolean,
        val bankPrefs: BankPrefs
    )

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val pendingRepository: PendingTransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val accountRepository: AccountRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                transactionRepository,
                pendingRepository,
                categoryRepository,
                accountRepository
            ) as T
        }
    }
}

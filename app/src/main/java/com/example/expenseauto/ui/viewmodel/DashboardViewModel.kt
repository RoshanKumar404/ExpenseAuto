package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.data.repository.AccountRepository
import com.example.expenseauto.core.data.repository.BankBalanceSnapshot
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.CreditCardRepository
import com.example.expenseauto.core.data.repository.CreditCardSnapshot
import com.example.expenseauto.core.data.repository.PendingTransactionRepository
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.model.Account
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.BankRule
import com.example.expenseauto.parser.SmartCategorizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.UUID
import kotlin.math.roundToLong

data class CreditCardSummary(
    val outstandingPaise: Long = 0L,
    val spentPaise: Long = 0L,
    val repaidPaise: Long = 0L,
    val availableLimitPaise: Long? = null,
    val totalLimitPaise: Long? = null,
    val accountHint: String? = null,
    val repaymentDueDay: Int? = null
)

data class DashboardUiState(
    val recordedBalancePaise: Long = 0L,
    val incomePaise: Long = 0L,
    val expensePaise: Long = 0L,
    val pendingCount: Int = 0,
    val recentTransactions: List<Transaction> = emptyList(),
    val allTransactions: List<Transaction> = emptyList(),
    val bankTransactions: List<Transaction> = emptyList(),
    val creditCardTransactions: List<Transaction> = emptyList(),
    val creditCardSummary: CreditCardSummary = CreditCardSummary(),
    val categoriesMap: Map<String, Category> = emptyMap(),
    val showBalanceHelpSheet: Boolean = false,
    val enabledBankIds: Set<String> = emptySet(),
    val customBankRules: List<BankRule> = emptyList(),
    val showBankSelectorDialog: Boolean = false,
    val latestBankBalance: BankBalanceSnapshot? = null
)

class DashboardViewModel(
    private val transactionRepository: TransactionRepository,
    private val pendingRepository: PendingTransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository,
    private val creditCardRepository: CreditCardRepository? = null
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
        _showBankSelectorDialog,
        accountRepository.observeLatestBankBalance(),
        accountRepository.observeCreditCardSnapshot()
    ) { enabled, custom, dialog, bankBalance, ccSnapshot ->
        BankPrefs(enabled, custom, dialog, bankBalance, ccSnapshot)
    }

    private val transactionsSourceFlow = if (creditCardRepository != null) {
        combine(
            transactionRepository.observeAllTransactions(),
            creditCardRepository.observeAllTransactions()
        ) { bankList, ccList ->
            Pair(bankList, ccList)
        }
    } else {
        kotlinx.coroutines.flow.flowOf(Unit).combine(transactionRepository.observeAllTransactions()) { _, allTxs ->
            Pair(
                allTxs.filter { it.accountId != AccountIds.CREDIT_CARD },
                allTxs.filter { it.accountId == AccountIds.CREDIT_CARD }
            )
        }
    }

    private val txsAndCategoriesFlow = combine(
        transactionsSourceFlow,
        categoryRepository.observeAllCategories(),
        accountRepository.observeAccounts(),
        _showBalanceHelpSheet,
        bankPrefsFlow
    ) { txPair, categories, accounts, helpSheet, prefs ->
        TxsAndCategories(txPair.first, txPair.second, categories, accounts, helpSheet, prefs)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        totalsFlow,
        txsAndCategoriesFlow
    ) { totals, txsCat ->
        val bankTxs = txsCat.bankTxs.filter { it.accountId != AccountIds.CREDIT_CARD }
        val ccTxs = txsCat.ccTxs
        val combinedTxs = (bankTxs + ccTxs).distinctBy { it.id }.sortedByDescending { it.occurredAt }
        val ccAccount = txsCat.accounts.firstOrNull { it.id == AccountIds.CREDIT_CARD }
        val ccOpeningDue = ccAccount?.openingBalancePaise ?: 0L
        val ccSpent = ccTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val ccRepaid = ccTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val ccSnapshot = txsCat.bankPrefs.ccSnapshot
        val derivedOutstanding = maxOf(0L, ccOpeningDue + ccSpent - ccRepaid)

        DashboardUiState(
            recordedBalancePaise = totals.balance,
            incomePaise = totals.income,
            expensePaise = totals.expense,
            pendingCount = totals.pending,
            recentTransactions = combinedTxs.take(10),
            allTransactions = combinedTxs,
            bankTransactions = bankTxs,
            creditCardTransactions = ccTxs,
            creditCardSummary = CreditCardSummary(
                outstandingPaise = derivedOutstanding,
                spentPaise = ccSpent,
                repaidPaise = ccRepaid,
                availableLimitPaise = ccSnapshot?.availableLimitPaise,
                totalLimitPaise = ccSnapshot?.totalLimitPaise,
                accountHint = ccSnapshot?.accountHint ?: ccAccount?.hint,
                repaymentDueDay = ccSnapshot?.repaymentDueDay
            ),
            categoriesMap = txsCat.categories.associateBy { it.id },
            showBalanceHelpSheet = txsCat.helpSheet,
            enabledBankIds = txsCat.bankPrefs.enabledBanks,
            customBankRules = txsCat.bankPrefs.customRules,
            showBankSelectorDialog = txsCat.bankPrefs.bankDialog,
            latestBankBalance = txsCat.bankPrefs.bankBalance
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

    fun setCreditCardTotalLimit(limitText: String) {
        val cleaned = limitText.replace(",", "").trim()
        val parsedRupees = cleaned.toDoubleOrNull()
        val totalLimitPaise = if (cleaned.isEmpty() || parsedRupees == null || parsedRupees <= 0.0) {
            null
        } else {
            (parsedRupees * 100.0).roundToLong()
        }
        viewModelScope.launch {
            accountRepository.setCreditCardTotalLimit(totalLimitPaise)
            val snapshot = accountRepository.getCreditCardSnapshotSync()
            val availableLimit = snapshot?.availableLimitPaise
            if (totalLimitPaise != null && availableLimit != null) {
                val targetOutstanding = maxOf(0L, totalLimitPaise - availableLimit)
                val ccState = uiState.value.creditCardSummary
                val currentNetDue = ccState.spentPaise - ccState.repaidPaise
                accountRepository.calibrateCreditCardDue(targetOutstanding, currentNetDue)
            }
        }
    }

    fun setCreditCardRepaymentDueDay(dayOfMonth: Int?) {
        viewModelScope.launch {
            accountRepository.setCreditCardRepaymentDueDay(dayOfMonth)
        }
    }

    fun recordCreditCardRepayment(
        title: String,
        amountText: String,
        repaymentDateMillis: Long,
        deductFromBank: Boolean
    ) {
        val cleaned = amountText.replace(",", "").trim()
        val amountDouble = cleaned.toDoubleOrNull() ?: return
        if (amountDouble <= 0.0) return
        val amountPaise = (amountDouble * 100.0).roundToLong()
        val zone = ZoneId.systemDefault().id

        viewModelScope.launch {
            accountRepository.seedDefaultAccountIfNeeded()
            val resolvedTitle = title.trim().ifBlank { "Credit Card Repayment" }
            val ccRepayTx = Transaction(
                id = UUID.randomUUID().toString(),
                amountPaise = amountPaise,
                type = TransactionType.INCOME,
                categoryId = SmartCategorizer.CAT_BILLS,
                title = resolvedTitle,
                merchant = "Credit Card Payment",
                occurredAt = repaymentDateMillis,
                zoneId = zone,
                accountId = AccountIds.CREDIT_CARD,
                source = TransactionSource.CC_REPAYMENT,
                fromPendingId = null,
                paymentMode = PaymentMode.CREDIT_CARD
            )
            if (creditCardRepository != null) {
                creditCardRepository.addTransaction(ccRepayTx)
            } else {
                transactionRepository.addTransaction(ccRepayTx)
            }
            if (deductFromBank) {
                transactionRepository.addTransaction(
                    Transaction(
                        id = UUID.randomUUID().toString(),
                        amountPaise = amountPaise,
                        type = TransactionType.EXPENSE,
                        categoryId = SmartCategorizer.CAT_BILLS,
                        title = resolvedTitle,
                        merchant = "Credit Card Bill",
                        occurredAt = repaymentDateMillis,
                        zoneId = zone,
                        accountId = AccountIds.PRIMARY_BANK,
                        source = TransactionSource.CC_REPAYMENT,
                        fromPendingId = null,
                        paymentMode = PaymentMode.OTHER
                    )
                )
            }
        }
    }

    private data class Totals(val balance: Long, val income: Long, val expense: Long, val pending: Int)
    private data class BankPrefs(
        val enabledBanks: Set<String>,
        val customRules: List<BankRule>,
        val bankDialog: Boolean,
        val bankBalance: BankBalanceSnapshot?,
        val ccSnapshot: CreditCardSnapshot?
    )
    private data class TxsAndCategories(
        val bankTxs: List<Transaction>,
        val ccTxs: List<Transaction>,
        val categories: List<Category>,
        val accounts: List<Account>,
        val helpSheet: Boolean,
        val bankPrefs: BankPrefs
    )

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val pendingRepository: PendingTransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val accountRepository: AccountRepository,
        private val creditCardRepository: CreditCardRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                transactionRepository,
                pendingRepository,
                categoryRepository,
                accountRepository,
                creditCardRepository
            ) as T
        }
    }
}

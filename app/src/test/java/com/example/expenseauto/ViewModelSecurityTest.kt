package com.example.expenseauto

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.data.repository.AccountRepository
import com.example.expenseauto.core.data.repository.BankBalanceSnapshot
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.CreditCardRepository
import com.example.expenseauto.core.data.repository.CreditCardSnapshot
import com.example.expenseauto.core.data.repository.PendingTransactionRepository
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.model.Account
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.AccountType
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.CategoryKind
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.ParsedEvent
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.PeriodSummary
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionLink
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.BankRule
import com.example.expenseauto.ui.viewmodel.AccountScopeFilter
import com.example.expenseauto.ui.viewmodel.DashboardViewModel
import com.example.expenseauto.ui.viewmodel.PendingQueueViewModel
import com.example.expenseauto.ui.viewmodel.TransactionsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * ViewModel-level security & crash-prevention tests ensuring:
 * - PendingQueueViewModel never emits duplicate IDs (guards LazyColumn key crash)
 * - DashboardViewModel & TransactionsViewModel keep Bank/Debit isolated from Credit Card
 * - Invalid/malicious numeric inputs cannot corrupt card limits, due days, or repayments
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelSecurityTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var txRepo: InMemoryTransactionRepo
    private lateinit var ccRepo: InMemoryCreditCardRepo
    private lateinit var pendingRepo: InMemoryPendingRepo
    private lateinit var categoryRepo: InMemoryCategoryRepo
    private lateinit var accountRepo: InMemoryAccountRepo

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        txRepo = InMemoryTransactionRepo()
        ccRepo = InMemoryCreditCardRepo()
        pendingRepo = InMemoryPendingRepo(ccRepo)
        categoryRepo = InMemoryCategoryRepo()
        accountRepo = InMemoryAccountRepo()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `pendingQueueViewModel never emits duplicate IDs when Credit Card pending items exist`() = runTest {
        pendingRepo.bankPending.value = listOf(
            PendingTransaction(
                id = "bank-1",
                fingerprint = "fp-1",
                refId = "123",
                amountPaise = 2000L,
                direction = TransactionType.EXPENSE,
                eventType = EventType.DEBIT,
                merchant = "Sohan",
                accountHint = "746",
                occurredAt = 1000L,
                categoryId = "cat_food",
                confidence = 0.9f,
                needsReview = false,
                evidenceJson = "UPI debit",
                accountId = AccountIds.PRIMARY_BANK,
                paymentMode = PaymentMode.UPI,
                reportedBalancePaise = 143333L
            )
        )
        ccRepo.pending.value = listOf(
            PendingTransaction(
                id = "cc-1",
                fingerprint = "fp-2",
                refId = "456",
                amountPaise = 5000L,
                direction = TransactionType.EXPENSE,
                eventType = EventType.DEBIT,
                merchant = "Amazon",
                accountHint = "6009",
                occurredAt = 2000L,
                categoryId = "cat_shopping",
                confidence = 0.9f,
                needsReview = false,
                evidenceJson = "CreditCard spend",
                accountId = AccountIds.CREDIT_CARD,
                paymentMode = PaymentMode.CREDIT_CARD,
                reportedBalancePaise = 9813100L
            )
        )

        val vm = PendingQueueViewModel(pendingRepo, categoryRepo, ccRepo)
        val state = vm.uiState.first { it.pendingList.isNotEmpty() }

        assertEquals(2, state.pendingList.size)
        assertEquals(2, state.pendingList.map { it.id }.toSet().size)
        assertTrue(state.pendingList.any { it.id == "cc-1" && it.accountId == AccountIds.CREDIT_CARD })
    }

    @Test
    fun `dashboardViewModel neutralizes invalid limit or negative repayment input and isolates accounts`() = runTest {
        txRepo.txs.value = listOf(
            Transaction(
                id = "b1",
                amountPaise = 50000L,
                type = TransactionType.INCOME,
                categoryId = "cat_salary",
                title = "Salary",
                merchant = "Employer",
                occurredAt = 1000L,
                zoneId = "UTC",
                accountId = AccountIds.PRIMARY_BANK,
                source = TransactionSource.NOTIFICATION,
                fromPendingId = null,
                paymentMode = PaymentMode.NEFT
            )
        )
        ccRepo.txs.value = listOf(
            Transaction(
                id = "c1",
                amountPaise = 20000L,
                type = TransactionType.EXPENSE,
                categoryId = "cat_shopping",
                title = "Card Purchase",
                merchant = "Store",
                occurredAt = 2000L,
                zoneId = "UTC",
                accountId = AccountIds.CREDIT_CARD,
                source = TransactionSource.NOTIFICATION,
                fromPendingId = null,
                paymentMode = PaymentMode.CREDIT_CARD
            )
        )

        val vm = DashboardViewModel(txRepo, pendingRepo, categoryRepo, accountRepo, ccRepo)
        advanceUntilIdle()

        // Invalid limit and negative/NaN repayments must be ignored cleanly
        vm.setCreditCardTotalLimit("-500")
        vm.recordCreditCardRepayment("Bad", "-100.00", 3000L, deductFromBank = true)
        vm.recordCreditCardRepayment("Bad2", "not-a-number", 3000L, deductFromBank = true)
        advanceUntilIdle()

        val state = vm.uiState.first { it.bankTransactions.isNotEmpty() }
        assertEquals(1, state.bankTransactions.size)
        assertEquals(1, state.creditCardTransactions.size)
        assertEquals(20000L, state.creditCardSummary.outstandingPaise)
        assertEquals(50000L, state.recordedBalancePaise)
        assertEquals(null, state.creditCardSummary.totalLimitPaise)
    }

    @Test
    fun `transactionsViewModel filters cleanly between All, Bank Debit, and Credit Card without duplicates`() = runTest {
        txRepo.txs.value = listOf(
            Transaction(
                id = "tx-bank",
                amountPaise = 2000L,
                type = TransactionType.EXPENSE,
                categoryId = "cat_food",
                title = "Sohan",
                merchant = "Sohan",
                occurredAt = 1000L,
                zoneId = "UTC",
                accountId = AccountIds.PRIMARY_BANK,
                source = TransactionSource.NOTIFICATION,
                fromPendingId = null,
                paymentMode = PaymentMode.UPI
            )
        )
        ccRepo.txs.value = listOf(
            Transaction(
                id = "tx-cc",
                amountPaise = 4000L,
                type = TransactionType.EXPENSE,
                categoryId = "cat_shopping",
                title = "Flipkart",
                merchant = "Flipkart",
                occurredAt = 2000L,
                zoneId = "UTC",
                accountId = AccountIds.CREDIT_CARD,
                source = TransactionSource.NOTIFICATION,
                fromPendingId = null,
                paymentMode = PaymentMode.CREDIT_CARD
            )
        )

        val vm = TransactionsViewModel(txRepo, categoryRepo, ccRepo)
        val allState = vm.uiState.first { it.transactions.size == 2 }
        assertEquals(2, allState.transactions.map { it.id }.toSet().size)

        vm.setAccountScopeFilter(AccountScopeFilter.CREDIT_CARD)
        val ccOnly = vm.uiState.first { it.selectedAccountScope == AccountScopeFilter.CREDIT_CARD && it.transactions.size == 1 }
        assertEquals("tx-cc", ccOnly.transactions.single().id)

        vm.setAccountScopeFilter(AccountScopeFilter.BANK_DEBIT)
        val bankOnly = vm.uiState.first { it.selectedAccountScope == AccountScopeFilter.BANK_DEBIT && it.transactions.size == 1 }
        assertEquals("tx-bank", bankOnly.transactions.single().id)
    }

    // ---------------- Minimal In-Memory Fakes ----------------

    private class InMemoryTransactionRepo : TransactionRepository {
        val txs = MutableStateFlow<List<Transaction>>(emptyList())
        override fun observeAllTransactions(): Flow<List<Transaction>> = txs
        override fun observeTransactionsByPeriod(startMillis: Long, endMillis: Long): Flow<List<Transaction>> = txs
        override suspend fun getTransactionById(id: String): Transaction? = txs.value.firstOrNull { it.id == id }
        override suspend fun addTransaction(transaction: Transaction): String {
            txs.value = txs.value + transaction
            return transaction.id
        }
        override suspend fun updateTransaction(transaction: Transaction) {}
        override suspend fun softDeleteTransaction(id: String) {}
        override suspend fun deleteTransactionCompletely(id: String) {
            txs.value = txs.value.filterNot { it.id == id }
        }
        override fun observeRecordedBalance(startMillis: Long, endMillis: Long): Flow<Long> =
            txs.map { list ->
                val bank = list.filter { it.accountId != AccountIds.CREDIT_CARD }
                bank.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise } -
                    bank.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
            }
        override fun observeIncomeTotal(startMillis: Long, endMillis: Long): Flow<Long> =
            txs.map { list -> list.filter { it.accountId != AccountIds.CREDIT_CARD && it.type == TransactionType.INCOME }.sumOf { it.amountPaise } }
        override fun observeExpenseTotal(startMillis: Long, endMillis: Long): Flow<Long> =
            txs.map { list -> list.filter { it.accountId != AccountIds.CREDIT_CARD && it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise } }
        override fun observePeriodSummary(startMillis: Long, endMillis: Long): Flow<PeriodSummary> = flowOf()
        override suspend fun getPeriodSummarySync(startMillis: Long, endMillis: Long): PeriodSummary =
            PeriodSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L)
        override suspend fun getNetExpenseForTransaction(transactionId: String): Long = 0L
        override fun observeLinksForOriginal(originalId: String): Flow<List<TransactionLink>> = flowOf(emptyList())
        override suspend fun linkTransactions(originalId: String, relatedId: String, kind: LinkKind, amountPaise: Long) = AppResult.Success("")
        override suspend fun unlinkTransactions(linkId: String) = AppResult.Success(Unit)
    }

    private class InMemoryCreditCardRepo : CreditCardRepository {
        val pending = MutableStateFlow<List<PendingTransaction>>(emptyList())
        val txs = MutableStateFlow<List<Transaction>>(emptyList())
        override fun observePendingTransactions(): Flow<List<PendingTransaction>> = pending
        override fun countPending(): Flow<Int> = pending.map { it.size }
        override suspend fun getPendingById(id: String): PendingTransaction? = pending.value.firstOrNull { it.id == id }
        override fun observeAllTransactions(): Flow<List<Transaction>> = txs
        override suspend fun getAllTransactionsSync(): List<Transaction> = txs.value
        override suspend fun addTransaction(transaction: Transaction): String {
            txs.value = txs.value + transaction
            return transaction.id
        }
        override suspend fun deleteTransaction(id: String) {
            txs.value = txs.value.filterNot { it.id == id }
        }
        override suspend fun enqueueParsedEvent(parsed: ParsedEvent, fingerprint: String, evidence: String, suggestedCategoryId: String?) = null
        override suspend fun rejectMatchingFailedEvent(parsed: ParsedEvent) = false
        override suspend fun approvePendingTransaction(pendingId: String, categoryId: String, customTitle: String?) = AppResult.Success("")
        override suspend fun editAndApprovePendingTransaction(pendingId: String, categoryId: String, title: String, amountPaise: Long, type: TransactionType) = AppResult.Success("")
        override suspend fun rejectPendingTransaction(pendingId: String) = AppResult.Success(Unit)
    }

    private class InMemoryPendingRepo(private val ccRepo: InMemoryCreditCardRepo) : PendingTransactionRepository {
        val bankPending = MutableStateFlow<List<PendingTransaction>>(emptyList())
        override fun observePendingTransactions(): Flow<List<PendingTransaction>> =
            combine(bankPending, ccRepo.observePendingTransactions()) { b, c -> (b + c).sortedByDescending { it.occurredAt } }
        override fun countPending(): Flow<Int> =
            combine(bankPending.map { it.size }, ccRepo.countPending()) { b, c -> b + c }
        override suspend fun getPendingById(id: String): PendingTransaction? = null
        override suspend fun approvePendingTransaction(pendingId: String, categoryId: String, customTitle: String?, linkedOriginalId: String?) = AppResult.Success("")
        override suspend fun editAndApprovePendingTransaction(pendingId: String, categoryId: String, title: String, amountPaise: Long, type: TransactionType, linkedOriginalId: String?) = AppResult.Success("")
        override suspend fun rejectPendingTransaction(pendingId: String) = AppResult.Success(Unit)
        override suspend fun purgeZeroAmountPendingItems(): Int = 0
        override suspend fun getLinkCandidates(pendingId: String): List<Transaction> = emptyList()
        override suspend fun saveRawNotification(packageName: String, title: String?, text: String, timestampMillis: Long): String? = null
        override suspend fun processRawEvent(rawEventId: String) = AppResult.Success<String?>(null)
        override suspend fun getUnprocessedRawEventIds(): List<String> = emptyList()
        override suspend fun processRawNotification(packageName: String, title: String?, text: String, timestampMillis: Long) = AppResult.Success<String?>(null)
    }

    private class InMemoryCategoryRepo : CategoryRepository {
        private val cats = MutableStateFlow(
            listOf(
                Category("cat_food", "Food", CategoryKind.EXPENSE, "food", "#E53935", true, false),
                Category("cat_salary", "Salary", CategoryKind.INCOME, "coins", "#2E7D32", true, false),
                Category("cat_shopping", "Shopping", CategoryKind.EXPENSE, "tag", "#1E88E5", true, false)
            )
        )
        override fun observeActiveCategories(): Flow<List<Category>> = cats
        override fun observeAllCategories(): Flow<List<Category>> = cats
        override suspend fun getCategoryById(id: String): Category? = cats.value.firstOrNull { it.id == id }
        override suspend fun addCategory(category: Category): String = category.id
        override suspend fun updateCategory(category: Category) {}
        override suspend fun archiveCategory(id: String, isArchived: Boolean) {}
        override suspend fun seedDefaultCategoriesIfNeeded() {}
    }

    private class InMemoryAccountRepo : AccountRepository {
        private val accounts = MutableStateFlow(
            listOf(
                Account(AccountIds.PRIMARY_BANK, "Bank", AccountType.BANK, 0L, null),
                Account(AccountIds.CREDIT_CARD, "Credit Card", AccountType.CREDIT_CARD, 0L, null)
            )
        )
        private val ccSnapshot = MutableStateFlow<CreditCardSnapshot?>(null)
        override fun observeAccounts(): Flow<List<Account>> = accounts
        override suspend fun seedDefaultAccountIfNeeded() {}
        override suspend fun getPrimaryAccount(): Account? = accounts.value.firstOrNull()
        override suspend fun getCreditCardAccount(): Account? = accounts.value.lastOrNull()
        override suspend fun updateAccount(account: Account) {}
        override fun observeTotalOpeningBalance(): Flow<Long> = flowOf(0L)
        override fun observeEnabledBankIds(): Flow<Set<String>> = flowOf(emptySet())
        override fun getEnabledBankIdsSync(): Set<String> = emptySet()
        override suspend fun toggleBankEnabled(bankId: String, isEnabled: Boolean) {}
        override suspend fun setEnabledBankIds(bankIds: Set<String>) {}
        override fun observeCustomBankRules(): Flow<List<BankRule>> = flowOf(emptyList())
        override fun getCustomBankRulesSync(): List<BankRule> = emptyList()
        override suspend fun addCustomBank(name: String, senderPattern: String?) = BankRule("x", name, emptyList(), emptyList())
        override fun observeLatestBankBalance(): Flow<BankBalanceSnapshot?> = flowOf(null)
        override fun getLatestBankBalanceSync(): BankBalanceSnapshot? = null
        override suspend fun updateReportedBankBalance(balancePaise: Long, accountHint: String?, updatedAtMillis: Long) {}
        override suspend fun calibrateOpeningBalance(targetBalancePaise: Long, currentApprovedCashflowPaise: Long) {}
        override fun observeCreditCardSnapshot(): Flow<CreditCardSnapshot?> = ccSnapshot
        override fun getCreditCardSnapshotSync(): CreditCardSnapshot? = ccSnapshot.value
        override suspend fun updateReportedCreditLimit(availableLimitPaise: Long, accountHint: String?, updatedAtMillis: Long) {}
        override suspend fun setCreditCardTotalLimit(totalLimitPaise: Long?) {
            val valid = totalLimitPaise?.takeIf { it > 0L }
            ccSnapshot.value = valid?.let { CreditCardSnapshot(null, it, null, 0L, null) }
        }
        override suspend fun setCreditCardRepaymentDueDay(dayOfMonth: Int?) {}
        override suspend fun calibrateCreditCardDue(targetOutstandingPaise: Long, currentApprovedNetDuePaise: Long) {}
    }
}

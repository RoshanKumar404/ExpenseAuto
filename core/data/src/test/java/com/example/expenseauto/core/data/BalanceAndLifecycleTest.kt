package com.example.expenseauto.core.data

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.data.repository.AccountRepositoryImpl
import com.example.expenseauto.core.data.repository.CreditCardRepositoryImpl
import com.example.expenseauto.core.data.repository.PendingTransactionRepositoryImpl
import com.example.expenseauto.core.data.repository.ReminderStateRepository
import com.example.expenseauto.core.data.repository.TransactionRepositoryImpl
import com.example.expenseauto.core.database.dao.AccountDao
import com.example.expenseauto.core.database.dao.CreditCardDao
import com.example.expenseauto.core.database.dao.PendingTransactionDao
import com.example.expenseauto.core.database.dao.RawEventDao
import com.example.expenseauto.core.database.dao.TransactionDao
import com.example.expenseauto.core.database.dao.TransactionLinkDao
import com.example.expenseauto.core.database.entity.AccountEntity
import com.example.expenseauto.core.database.entity.CreditCardPendingEntity
import com.example.expenseauto.core.database.entity.CreditCardTransactionEntity
import com.example.expenseauto.core.database.entity.PendingTransactionEntity
import com.example.expenseauto.core.database.entity.RawEventEntity
import com.example.expenseauto.core.database.entity.TransactionEntity
import com.example.expenseauto.core.database.entity.TransactionLinkEntity
import com.example.expenseauto.core.database.model.TransactionPeriodAggregate
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.AccountType
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.RawEventStatus
import com.example.expenseauto.core.model.ReminderState
import com.example.expenseauto.core.model.ReminderStateRecord
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.EventClassifier
import com.example.expenseauto.parser.ParserEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Random
import java.util.UUID

class BalanceAndLifecycleTest {

    private lateinit var rawEventDao: TestRawEventDao
    private lateinit var pendingDao: TestPendingTransactionDao
    private lateinit var transactionDao: TestTransactionDao
    private lateinit var linkDao: TestTransactionLinkDao
    private lateinit var accountDao: TestAccountDao
    private lateinit var reminderStateRepo: TestReminderStateRepo

    private lateinit var pendingRepo: PendingTransactionRepositoryImpl
    private lateinit var transactionRepo: TransactionRepositoryImpl

    @Before
    fun setup() {
        rawEventDao = TestRawEventDao()
        pendingDao = TestPendingTransactionDao()
        linkDao = TestTransactionLinkDao()
        transactionDao = TestTransactionDao(linkDao)
        accountDao = TestAccountDao()
        reminderStateRepo = TestReminderStateRepo()

        pendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo
        )

        transactionRepo = TransactionRepositoryImpl(
            transactionDao = transactionDao,
            accountDao = accountDao,
            transactionLinkDao = linkDao
        )
    }

    @Test
    fun `FT-603 Debit followed by failure notice drops pending debit`() = runTest {
        val now = 1715000000000L
        val debitText = "Rs. 1,000.00 debited from A/c **4321 to Swiggy on 15-May-24. UPI/998877661100"

        // 1. Ingest debit notification
        val debitResult = pendingRepo.processRawNotification("com.hdfc.bank", "HDFC", debitText, now)
        assertTrue(debitResult is AppResult.Success)
        val pendingId = (debitResult as AppResult.Success).data
        assertNotNull(pendingId)

        // Verify debit is pending
        val pendingItem = pendingDao.getById(pendingId!!)
        assertNotNull(pendingItem)
        assertEquals(PendingStatus.PENDING, pendingItem!!.status)
        assertEquals(100000L, pendingItem.amountPaise)
        assertEquals("998877661100", pendingItem.refId)

        // 2. Failure notification arrives with matching refId
        val failText = "Payment of Rs 1,000 to Swiggy failed. UPI/998877661100. Any debited amount will be refunded."
        val failResult = pendingRepo.processRawNotification("com.hdfc.bank", "HDFC", failText, now + 1000)
        assertTrue(failResult is AppResult.Success)

        // 3. Verify pending debit is auto-dropped (marked REJECTED)
        val updatedPending = pendingDao.getById(pendingId)
        assertEquals(PendingStatus.REJECTED, updatedPending!!.status)
        assertTrue(updatedPending.evidenceJson.contains("Failed Payment"))

        // Confirmed transactions and expense remain 0
        val confirmed = transactionDao.observeAll().first()
        assertEquals(0, confirmed.size)
        val expenseTotal = transactionRepo.observeExpenseTotal(0L, now + 100000L).first()
        assertEquals(0L, expenseTotal)
    }

    @Test
    fun `FT-603 Debit approved then full reversal nets to zero expense and correct balance`() = runTest {
        val now = 1715000000000L
        accountDao.setOpeningBalance(500000L) // ₹5,000 opening

        // 1. Debit ₹1,000
        val debitText = "Rs. 1,000.00 debited from A/c **4321 at Flipkart on 15-May-24. UPI/499887766110"
        val debitPendingId = (pendingRepo.processRawNotification("com.hdfc.bank", "HDFC", debitText, now) as AppResult.Success).data!!

        // Approve debit
        val debitTxResult = pendingRepo.approvePendingTransaction(debitPendingId, "cat_shopping", "Flipkart")
        assertTrue(debitTxResult is AppResult.Success)
        val debitTxId = (debitTxResult as AppResult.Success).data

        // Balance before reversal: ₹5,000 - ₹1,000 = ₹4,000
        val summaryBefore = transactionRepo.observePeriodSummary(0L, now + 50000L).first()
        assertEquals(100000L, summaryBefore.grossExpensePaise)
        assertEquals(100000L, summaryBefore.netExpensePaise)
        assertEquals(0L, summaryBefore.linkedRefundsPaise)
        assertEquals(400000L, summaryBefore.recordedBalancePaise)

        // 2. Reversal arrives with same refId
        val reversalText = "Rs. 1,000.00 reversed back to A/c **4321 from Flipkart on 15-May-24. UPI/499887766110"
        val reversalPendingId = (pendingRepo.processRawNotification("com.hdfc.bank", "HDFC", reversalText, now + 10000) as AppResult.Success).data!!

        // Approve reversal (candidate matcher auto-links via refId)
        val reversalTxResult = pendingRepo.approvePendingTransaction(reversalPendingId, "cat_shopping")
        assertTrue(reversalTxResult is AppResult.Success)

        // 3. Verify link was created
        val links = linkDao.getLinksForOriginal(debitTxId)
        assertEquals(1, links.size)
        assertEquals(LinkKind.REVERSAL, links[0].kind)
        assertEquals(100000L, links[0].amountPaise)

        // 4. Verify Net Expense is 0 and Recorded Balance is back to ₹5,000
        val netExpenseForTx = transactionRepo.getNetExpenseForTransaction(debitTxId)
        assertEquals(0L, netExpenseForTx)

        val summaryAfter = transactionRepo.observePeriodSummary(0L, now + 50000L).first()
        assertEquals(100000L, summaryAfter.grossExpensePaise)
        assertEquals(100000L, summaryAfter.linkedRefundsPaise)
        assertEquals(0L, summaryAfter.netExpensePaise) // Netted to 0!
        assertEquals(0L, summaryAfter.ordinaryIncomePaise) // Not counted as ordinary income!
        assertEquals(500000L, summaryAfter.recordedBalancePaise) // Balance restored!
    }

    @Test
    fun `FT-603 Partial refund reduces expense from 1000 to 700`() = runTest {
        val now = 1715000000000L
        accountDao.setOpeningBalance(1000000L) // ₹10,000

        // 1. Debit ₹1,000
        val debitTx = Transaction(
            id = "tx_original_debit",
            amountPaise = 100000L,
            type = TransactionType.EXPENSE,
            categoryId = "cat_shopping",
            title = "Amazon",
            merchant = "Amazon",
            occurredAt = now,
            zoneId = "UTC",
            accountId = "primary_account",
            source = TransactionSource.NOTIFICATION,
            fromPendingId = null
        )
        transactionRepo.addTransaction(debitTx)

        // 2. Partial refund of ₹300 arrives
        val refundText = "Rs. 300.00 refund credited to A/c **4321 from Amazon. Avl bal"
        val refundPendingId = (pendingRepo.processRawNotification("com.hdfc.bank", "HDFC", refundText, now + 50000) as AppResult.Success).data!!

        // Approve refund (auto-links by merchant & candidate match)
        val refundTxResult = pendingRepo.approvePendingTransaction(refundPendingId, "cat_shopping")
        assertTrue(refundTxResult is AppResult.Success)

        // 3. Verify net expense is 70,000 paise (₹700)
        val netExpenseForTx = transactionRepo.getNetExpenseForTransaction("tx_original_debit")
        assertEquals(70000L, netExpenseForTx)

        val summary = transactionRepo.observePeriodSummary(0L, now + 100000L).first()
        assertEquals(100000L, summary.grossExpensePaise)
        assertEquals(30000L, summary.linkedRefundsPaise)
        assertEquals(70000L, summary.netExpensePaise) // ₹700 net expense
        assertEquals(0L, summary.ordinaryIncomePaise) // Ordinary income not inflated
        assertEquals(930000L, summary.recordedBalancePaise) // ₹10,000 - ₹700 = ₹9,300
    }

    @Test
    fun `FT-604 ATM cash withdrawal classifies as OWN_TRANSFER and is excluded from income and expenses`() = runTest {
        val now = 1715000000000L
        val text = "Rs 2,000.00 withdrawn from ATM using Debit Card **9988 on 15-May-24"
        val parsed = ParserEngine.parse("com.hdfc.bank", "HDFC", text, now)

        assertEquals(EventType.OWN_TRANSFER, parsed.type)

        // Process notification
        val pendingId = (pendingRepo.processRawNotification("com.hdfc.bank", "HDFC", text, now) as AppResult.Success).data!!
        val pendingItem = pendingDao.getById(pendingId)
        assertNotNull(pendingItem)
        assertEquals(TransactionType.TRANSFER, pendingItem!!.direction)
        assertTrue(pendingItem.needsReview) // Proposes Transfer with user confirmation

        // Approve
        val txId = (pendingRepo.approvePendingTransaction(pendingId, "cat_transfer") as AppResult.Success).data
        val tx = transactionDao.getById(txId)
        assertNotNull(tx)
        assertEquals(TransactionType.TRANSFER, tx!!.type)

        // Excluded from Income, Expense, and Net Cashflow
        val summary = transactionRepo.observePeriodSummary(0L, now + 100000L).first()
        assertEquals(0L, summary.grossExpensePaise)
        assertEquals(0L, summary.netExpensePaise)
        assertEquals(0L, summary.grossIncomePaise)
        assertEquals(0L, summary.ordinaryIncomePaise)
    }

    @Test
    fun `FT-301 Property-based test matches reference financial implementation over random transactions`() = runTest {
        val random = Random(42) // Fixed seed for deterministic property testing

        for (iteration in 1..50) {
            // Clear test DAOs
            transactionDao.clear()
            linkDao.clear()
            accountDao.clear()

            val openingBalance = (random.nextInt(100_000) + 10_000).toLong() * 100
            accountDao.setOpeningBalance(openingBalance)

            val baseTime = 1715000000000L
            val createdExpenses = mutableListOf<Transaction>()
            val createdIncomes = mutableListOf<Transaction>()
            val createdAdjustments = mutableListOf<Transaction>()
            val createdTransfers = mutableListOf<Transaction>()
            val createdLinks = mutableListOf<TransactionLinkEntity>()

            var refGrossIncome = 0L
            var refGrossExpense = 0L
            var refLinkedRefunds = 0L
            var refAdjustments = 0L

            // 1. Generate random expenses
            val numExpenses = random.nextInt(15) + 5
            for (i in 0 until numExpenses) {
                val amount = (random.nextInt(5000) + 100).toLong() * 100
                val tx = Transaction(
                    id = "exp_$i",
                    amountPaise = amount,
                    type = TransactionType.EXPENSE,
                    categoryId = "cat_exp",
                    title = "Merchant $i",
                    merchant = "Merchant $i",
                    occurredAt = baseTime + i * 1000L,
                    zoneId = "UTC",
                    accountId = "primary_account",
                    source = TransactionSource.MANUAL,
                    fromPendingId = null
                )
                transactionRepo.addTransaction(tx)
                createdExpenses.add(tx)
                refGrossExpense += amount
            }

            // 2. Generate random refunds linked to some expenses
            for (expense in createdExpenses) {
                if (random.nextBoolean() && expense.amountPaise > 2000) {
                    val refundAmount = (random.nextInt((expense.amountPaise / 100).toInt() - 10) + 10).toLong() * 100
                    val refundTx = Transaction(
                        id = "ref_${expense.id}",
                        amountPaise = refundAmount,
                        type = TransactionType.INCOME,
                        categoryId = expense.categoryId,
                        title = "Refund for ${expense.merchant}",
                        merchant = expense.merchant,
                        occurredAt = expense.occurredAt + 500L,
                        zoneId = "UTC",
                        accountId = "primary_account",
                        source = TransactionSource.REFUND,
                        fromPendingId = null
                    )
                    transactionRepo.addTransaction(refundTx)
                    createdIncomes.add(refundTx)
                    refGrossIncome += refundAmount
                    refLinkedRefunds += refundAmount

                    val link = TransactionLinkEntity(
                        id = UUID.randomUUID().toString(),
                        originalId = expense.id,
                        relatedId = refundTx.id,
                        kind = LinkKind.REFUND,
                        amountPaise = refundAmount
                    )
                    linkDao.insert(link)
                    createdLinks.add(link)
                }
            }

            // 3. Generate random ordinary incomes (salary, interest)
            val numIncomes = random.nextInt(5) + 1
            for (i in 0 until numIncomes) {
                val amount = (random.nextInt(10000) + 500).toLong() * 100
                val tx = Transaction(
                    id = "inc_$i",
                    amountPaise = amount,
                    type = TransactionType.INCOME,
                    categoryId = "cat_inc",
                    title = "Salary $i",
                    merchant = "Employer",
                    occurredAt = baseTime + (100 + i) * 1000L,
                    zoneId = "UTC",
                    accountId = "primary_account",
                    source = TransactionSource.MANUAL,
                    fromPendingId = null
                )
                transactionRepo.addTransaction(tx)
                createdIncomes.add(tx)
                refGrossIncome += amount
            }

            // 4. Generate random adjustments
            val numAdjustments = random.nextInt(3)
            for (i in 0 until numAdjustments) {
                val amount = (random.nextInt(1000) + 50).toLong() * 100
                val tx = Transaction(
                    id = "adj_$i",
                    amountPaise = amount,
                    type = TransactionType.ADJUSTMENT,
                    categoryId = "cat_adj",
                    title = "Adjustment $i",
                    merchant = null,
                    occurredAt = baseTime + (200 + i) * 1000L,
                    zoneId = "UTC",
                    accountId = "primary_account",
                    source = TransactionSource.MANUAL,
                    fromPendingId = null
                )
                transactionRepo.addTransaction(tx)
                createdAdjustments.add(tx)
                refAdjustments += amount
            }

            // 5. Generate random transfers
            val numTransfers = random.nextInt(4)
            for (i in 0 until numTransfers) {
                val amount = (random.nextInt(5000) + 100).toLong() * 100
                val tx = Transaction(
                    id = "trf_$i",
                    amountPaise = amount,
                    type = TransactionType.TRANSFER,
                    categoryId = "cat_trf",
                    title = "Transfer $i",
                    merchant = null,
                    occurredAt = baseTime + (300 + i) * 1000L,
                    zoneId = "UTC",
                    accountId = "primary_account",
                    source = TransactionSource.MANUAL,
                    fromPendingId = null
                )
                transactionRepo.addTransaction(tx)
                createdTransfers.add(tx)
            }

            // Reference calculation
            val refOrdinaryIncome = refGrossIncome - refLinkedRefunds
            val refNetExpense = maxOf(0L, refGrossExpense - refLinkedRefunds)
            val refRecordedBalance = openingBalance + refOrdinaryIncome - refNetExpense + refAdjustments

            // Repository period summary calculation
            val summary = transactionRepo.getPeriodSummarySync(0L, baseTime + 1_000_000L)

            assertEquals("Iteration $iteration: Gross Expense match", refGrossExpense, summary.grossExpensePaise)
            assertEquals("Iteration $iteration: Gross Income match", refGrossIncome, summary.grossIncomePaise)
            assertEquals("Iteration $iteration: Linked Refunds match", refLinkedRefunds, summary.linkedRefundsPaise)
            assertEquals("Iteration $iteration: Ordinary Income match", refOrdinaryIncome, summary.ordinaryIncomePaise)
            assertEquals("Iteration $iteration: Net Expense match", refNetExpense, summary.netExpensePaise)
            assertEquals("Iteration $iteration: Recorded Balance match", refRecordedBalance, summary.recordedBalancePaise)
        }
    }

    @Test
    fun `available bank balance alert calibrates recorded balance and ignores older alerts`() = runTest {
        val accountRepo = AccountRepositoryImpl(accountDao = accountDao)
        val syncedPendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo,
            accountRepository = accountRepo
        )
        val now = 1715000000000L

        // 1. Standalone balance alert reports ₹18,500.50
        val balAlert = "Avl Bal for A/c XX4321 is Rs. 18,500.50"
        syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "HDFCBK", balAlert, now)

        val snapshot = accountRepo.getLatestBankBalanceSync()
        assertNotNull(snapshot)
        assertEquals(1850050L, snapshot!!.balancePaise)
        assertEquals("4321", snapshot.accountHint)

        val summary = transactionRepo.observePeriodSummary(0L, now + 100_000L).first()
        assertEquals(1850050L, summary.recordedBalancePaise)

        // 2. Older stale balance alert arriving out of order must NOT overwrite newer balance
        val staleAlert = "Avl Bal for A/c XX4321 is Rs. 9,000.00"
        syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "HDFCBK", staleAlert, now - 60_000L)

        assertEquals(1850050L, accountRepo.getLatestBankBalanceSync()!!.balancePaise)
    }

    @Test
    fun `debit notification with available balance calibrates ledger without double counting on approval`() = runTest {
        val accountRepo = AccountRepositoryImpl(accountDao = accountDao)
        val syncedPendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo,
            accountRepository = accountRepo
        )
        val now = 1715000000000L

        // SMS arrives with Rs 500 debit AND post-transaction Avl Bal Rs 15,000
        val sms = "Rs. 500.00 debited from A/c **4321 to Swiggy on 15-May-24. UPI/499900112233. Avl Bal: Rs. 15,000.00"
        val pendingId = (syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "HDFCBK", sms, now) as AppResult.Success).data!!

        assertEquals(1500000L, accountRepo.getLatestBankBalanceSync()?.balancePaise)

        // Approve the Rs 500 debit: recordedBalance must equal ₹15,000.00 (not ₹14,500.00)
        val approveRes = syncedPendingRepo.approvePendingTransaction(pendingId, "cat_food")
        assertTrue(approveRes is AppResult.Success)

        val summary = transactionRepo.observePeriodSummary(0L, now + 100_000L).first()
        assertEquals(50000L, summary.netExpensePaise)
        assertEquals(1500000L, summary.recordedBalancePaise)
    }

    @Test
    fun `saveRawNotification hash avoids pipe delimiter collisions and retains sender title`() = runTest {
        val now = 1715000000000L
        val id1 = pendingRepo.saveRawNotification("com.google.android.apps.messaging", "a|b", "c", now)
        val id2 = pendingRepo.saveRawNotification("com.google.android.apps.messaging", "a", "b|c", now + 1000L)

        assertNotNull(id1)
        assertNotNull(id2)
        assertTrue(id1 != id2)

        val raw1 = rawEventDao.getById(id1!!)!!
        assertTrue(raw1.textEncrypted.startsWith("a|b\n"))
    }

    @Test
    fun `credit card spend and repayment SMS update credit card snapshot and isolate bank summary`() = runTest {
        val accountRepo = AccountRepositoryImpl(accountDao = accountDao)
        accountRepo.seedDefaultAccountIfNeeded()
        val syncedPendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo,
            accountRepository = accountRepo
        )
        val now = 1715000000000L

        // 1. Bank debit SMS sets bank balance to ₹10,000.00
        val debitSms = "Dear Customer, Acct XXX746 Dr. INR 500.00 on 28/11/26 to Blinkit; UPI: 091931260302; Bal INR 10,000.00"
        val bankPendingId = (syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", debitSms, now) as AppResult.Success).data!!
        syncedPendingRepo.approvePendingTransaction(bankPendingId, "cat_groceries")

        // 2. Credit card spend SMS sets Avl limit to ₹98,131.00 and targets credit_card_account
        val ccSpendSms = "INR 20.00 spent on CanaraBank CreditCard XX6009: BINAMUNDA on 26-NOV-26 15:31:09.Ref.153108860894. Avl limit INR 98,131.00."
        val ccPendingId = (syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", ccSpendSms, now + 10_000L) as AppResult.Success).data!!
        val ccPending = syncedPendingRepo.getPendingById(ccPendingId)!!
        assertEquals(AccountIds.CREDIT_CARD, ccPending.accountId)
        assertEquals(9813100L, accountRepo.getCreditCardSnapshotSync()?.availableLimitPaise)
        assertEquals(1000000L, accountRepo.getLatestBankBalanceSync()?.balancePaise)

        syncedPendingRepo.approvePendingTransaction(ccPendingId, "cat_shopping")

        // 3. Bank summary must remain untouched by the ₹20 CC spend
        val bankSummary = transactionRepo.observePeriodSummary(0L, now + 100_000L).first()
        assertEquals(1000000L, bankSummary.recordedBalancePaise)
        assertEquals(50000L, bankSummary.netExpensePaise)
        assertEquals(0L, bankSummary.ordinaryIncomePaise)

        // 4. Credit card repayment SMS updates Avl limit & routes to CC_REPAYMENT without inflating bank income
        val ccRepaySms = "Payment of INR 20.00 received towards CanaraBank CreditCard XX6009. Avl limit INR 1,00,000.00."
        val repayPendingId = (syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", ccRepaySms, now + 20_000L) as AppResult.Success).data!!
        val repayPending = syncedPendingRepo.getPendingById(repayPendingId)!!
        assertEquals(EventType.CC_REPAYMENT, repayPending.eventType)
        assertEquals(AccountIds.CREDIT_CARD, repayPending.accountId)
        assertEquals(10000000L, accountRepo.getCreditCardSnapshotSync()?.availableLimitPaise)

        syncedPendingRepo.approvePendingTransaction(repayPendingId, "cat_bills")

        val postRepayBankSummary = transactionRepo.observePeriodSummary(0L, now + 100_000L).first()
        assertEquals(0L, postRepayBankSummary.ordinaryIncomePaise)
        assertEquals(1000000L, postRepayBankSummary.recordedBalancePaise)
    }

    @Test
    fun `credit card total limit calibrates outstanding due from available limit SMS`() = runTest {
        val accountRepo = AccountRepositoryImpl(accountDao = accountDao)
        accountRepo.seedDefaultAccountIfNeeded()
        accountRepo.setCreditCardTotalLimit(10000000L) // ₹1,00,000.00 limit

        val syncedPendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo,
            accountRepository = accountRepo
        )
        val now = 1715000000000L

        val ccSpendSms = "INR 20.00 spent on CanaraBank CreditCard XX6009: BINAMUNDA on 26-NOV-26 15:31:09.Ref.153108860894. Avl limit INR 98,131.00."
        val pendingId = (syncedPendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", ccSpendSms, now) as AppResult.Success).data!!
        syncedPendingRepo.approvePendingTransaction(pendingId, "cat_shopping")

        val ccAccount = accountRepo.getCreditCardAccount()!!
        val ccTxs = transactionDao.getByPeriodSync(0L, now + 10_000L).filter { it.accountId == AccountIds.CREDIT_CARD }
        val spent = ccTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val repaid = ccTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val outstanding = ccAccount.openingBalancePaise + spent - repaid
        assertEquals(186900L, outstanding) // ₹1,00,000 - ₹98,131 = ₹1,869.00
    }

    @Test
    fun `load balancer routes credit card SMS strictly to CreditCardDao and bank UPI SMS to ExpenseDatabase`() = runTest {
        val accountRepo = AccountRepositoryImpl(accountDao = accountDao)
        accountRepo.seedDefaultAccountIfNeeded()
        val ccDao = TestCreditCardDao()
        val ccRepo = CreditCardRepositoryImpl(creditCardDao = ccDao, accountRepository = accountRepo)

        val routerPendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo,
            accountRepository = accountRepo,
            creditCardRepository = ccRepo
        )
        val now = 1715000000000L

        // 1. Bank UPI SMS goes ONLY to Bank pending DAO with UPI mode & ₹1,433.33 balance
        val bankSms = "Dear customer, Acct XXX746 Dr. INR 20.00 on 16/11/26 to SOHAN: UPI :048359349430; BAL INR 1,433,33"
        val bankId = (routerPendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", bankSms, now) as AppResult.Success).data!!
        assertEquals(1, pendingDao.getPendingSync().size)
        assertEquals(0, ccDao.getPendingSync().size)
        val bankPending = pendingDao.getById(bankId)!!
        assertEquals(PaymentMode.UPI, bankPending.paymentMode)
        assertEquals(143333L, bankPending.reportedBalancePaise)
        assertEquals(143333L, accountRepo.getLatestBankBalanceSync()?.balancePaise)

        // 2. Credit card SMS goes ONLY to CreditCardDao and updates available credit limit
        val ccSms = "INR 20.00 spent on CanaraBank CreditCard XX6009: BINAMUNDA on 26-NOV-26.Ref.153108860894. Avl limit INR 98,131.00."
        val ccId = (routerPendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", ccSms, now + 5_000L) as AppResult.Success).data!!
        assertEquals(1, pendingDao.getPendingSync().size) // still only bank item
        assertEquals(1, ccDao.getPendingSync().size) // routed to dedicated CC database!
        val ccPending = ccDao.getPendingById(ccId)!!
        assertEquals(PaymentMode.CREDIT_CARD, ccPending.paymentMode)
        assertEquals(9813100L, ccPending.reportedLimitPaise)
        assertEquals(9813100L, accountRepo.getCreditCardSnapshotSync()?.availableLimitPaise)

        // Combined pending stream must expose unique IDs (1 Bank + 1 CC = 2, no duplicates)
        val combinedPending = routerPendingRepo.observePendingTransactions().first()
        assertEquals(2, combinedPending.size)
        assertEquals(2, combinedPending.map { it.id }.toSet().size)

        // 3. Approving CC pending item stores transaction inside cc_transactions, leaving bank transactions untouched
        val approveRes = routerPendingRepo.approvePendingTransaction(ccId, "cat_shopping")
        assertTrue(approveRes is AppResult.Success)
        assertEquals(1, ccDao.getAllTransactionsSync().size)
        assertEquals(0, transactionDao.transactions.size)
        assertEquals(0, ccDao.getPendingSync().size)
    }
}

class TestCreditCardDao : CreditCardDao {
    private val pending = mutableMapOf<String, CreditCardPendingEntity>()
    private val txs = mutableMapOf<String, CreditCardTransactionEntity>()

    override suspend fun insertPendingOrIgnore(entity: CreditCardPendingEntity): Long {
        if (pending.values.any { it.fingerprint == entity.fingerprint }) return -1L
        pending[entity.id] = entity
        return 1L
    }
    override suspend fun updatePending(entity: CreditCardPendingEntity): Int {
        pending[entity.id] = entity
        return 1
    }
    override suspend fun getPendingById(id: String): CreditCardPendingEntity? = pending[id]
    override suspend fun findPendingByFingerprint(fingerprint: String): CreditCardPendingEntity? =
        pending.values.firstOrNull { it.fingerprint == fingerprint }
    override suspend fun findPendingByRefId(refId: String): List<CreditCardPendingEntity> =
        pending.values.filter { it.refId == refId }
    override fun observePending(): Flow<List<CreditCardPendingEntity>> =
        flowOf(pending.values.filter { it.status == PendingStatus.PENDING })
    override suspend fun getPendingSync(): List<CreditCardPendingEntity> =
        pending.values.filter { it.status == PendingStatus.PENDING }
    override fun countPending(): Flow<Int> = flowOf(pending.values.count { it.status == PendingStatus.PENDING })
    override suspend fun updatePendingStatusAtomic(id: String, fromStatus: PendingStatus, toStatus: PendingStatus): Int {
        val existing = pending[id] ?: return 0
        if (existing.status != fromStatus) return 0
        pending[id] = existing.copy(status = toStatus)
        return 1
    }
    override suspend fun insertTransaction(entity: CreditCardTransactionEntity): Long {
        txs[entity.id] = entity
        return 1L
    }
    override suspend fun updateTransaction(entity: CreditCardTransactionEntity): Int {
        txs[entity.id] = entity
        return 1
    }
    override suspend fun getTransactionById(id: String): CreditCardTransactionEntity? = txs[id]?.takeIf { it.deletedAt == null }
    override fun observeAllTransactions(): Flow<List<CreditCardTransactionEntity>> =
        flowOf(txs.values.filter { it.deletedAt == null })
    override suspend fun getAllTransactionsSync(): List<CreditCardTransactionEntity> =
        txs.values.filter { it.deletedAt == null }
    override suspend fun deleteTransactionHard(id: String): Int {
        return if (txs.remove(id) != null) 1 else 0
    }
}

// ---------------- Fake / Test DAO Implementations ----------------

class TestRawEventDao : RawEventDao {
    val events = mutableMapOf<String, RawEventEntity>()

    override suspend fun insertIgnore(entity: RawEventEntity): Long {
        if (events.values.any { it.contentHash == entity.contentHash }) return -1L
        events[entity.id] = entity
        return 1L
    }

    override suspend fun update(entity: RawEventEntity): Int {
        events[entity.id] = entity
        return 1
    }

    override suspend fun getById(id: String): RawEventEntity? = events[id]
    override suspend fun getByStatus(status: RawEventStatus): List<RawEventEntity> = events.values.filter { it.status == status }
    override suspend fun getByContentHash(contentHash: String): RawEventEntity? = events.values.firstOrNull { it.contentHash == contentHash }
    override suspend fun getUnprocessed(): List<RawEventEntity> = events.values.filter { it.status == RawEventStatus.NEW || it.status == RawEventStatus.PROCESSING }
    override suspend fun updateStatusAndIncrementAttempt(id: String, status: RawEventStatus): Int {
        val item = events[id] ?: return 0
        events[id] = item.copy(status = status, attempts = item.attempts + 1)
        return 1
    }
    override suspend fun purgeOlderThan(thresholdMillis: Long): Int = 0
    override fun observeCountByStatus(status: RawEventStatus): Flow<Int> = flowOf(0)
}

class TestPendingTransactionDao : PendingTransactionDao {
    val pendingList = mutableMapOf<String, PendingTransactionEntity>()

    override suspend fun insertOrIgnore(entity: PendingTransactionEntity): Long {
        if (pendingList.values.any { it.fingerprint == entity.fingerprint }) return -1L
        pendingList[entity.id] = entity
        return 1L
    }

    override suspend fun insertOrReplace(entity: PendingTransactionEntity): Long {
        pendingList[entity.id] = entity
        return 1L
    }

    override suspend fun update(entity: PendingTransactionEntity): Int {
        pendingList[entity.id] = entity
        return 1
    }

    override suspend fun getById(id: String): PendingTransactionEntity? = pendingList[id]
    override suspend fun findByFingerprint(fingerprint: String): PendingTransactionEntity? = pendingList.values.firstOrNull { it.fingerprint == fingerprint }
    override suspend fun findByRefId(refId: String): List<PendingTransactionEntity> = pendingList.values.filter { it.refId == refId }
    override fun observePending(): Flow<List<PendingTransactionEntity>> = flowOf(pendingList.values.filter { it.status == PendingStatus.PENDING })
    override suspend fun getPendingSync(): List<PendingTransactionEntity> = pendingList.values.filter { it.status == PendingStatus.PENDING }
    override fun countPending(): Flow<Int> = flowOf(pendingList.values.count { it.status == PendingStatus.PENDING })
    override suspend fun countPendingSync(): Int = pendingList.values.count { it.status == PendingStatus.PENDING }

    override suspend fun deleteZeroAmountPending(): Int {
        val count = pendingList.values.count { it.amountPaise <= 0 }
        pendingList.entries.removeIf { it.value.amountPaise <= 0 }
        return count
    }

    override suspend fun updateStatusAtomic(id: String, fromStatus: PendingStatus, toStatus: PendingStatus): Int {
        val item = pendingList[id] ?: return 0
        if (item.status != fromStatus) return 0
        pendingList[id] = item.copy(status = toStatus)
        return 1
    }
}

 class TestTransactionDao(private val linkDao: TestTransactionLinkDao) : TransactionDao {
    val transactions = mutableMapOf<String, TransactionEntity>()

    fun clear() {
        transactions.clear()
    }

    override suspend fun insert(transaction: TransactionEntity): Long {
        transactions[transaction.id] = transaction
        return 1L
    }

    override suspend fun update(transaction: TransactionEntity): Int {
        transactions[transaction.id] = transaction
        return 1
    }

    override suspend fun getById(id: String): TransactionEntity? =
        transactions[id]?.takeIf { it.deletedAt == null }

    override suspend fun getByFromPendingId(pendingId: String): TransactionEntity? =
        transactions.values.firstOrNull { it.fromPendingId == pendingId }

    override fun observeAll(): Flow<List<TransactionEntity>> =
        flowOf(transactions.values.filter { it.deletedAt == null })

    override fun observeByPeriod(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>> =
        flowOf(transactions.values.filter { it.occurredAt in startMillis..endMillis && it.deletedAt == null })

    override suspend fun getByPeriodSync(startMillis: Long, endMillis: Long): List<TransactionEntity> =
        transactions.values.filter { it.occurredAt in startMillis..endMillis && it.deletedAt == null }

    override suspend fun softDelete(id: String, deletedAt: Long): Int {
        val tx = transactions[id] ?: return 0
        transactions[id] = tx.copy(deletedAt = deletedAt)
        return 1
    }

    override suspend fun deleteHard(id: String): Int {
        val removed = transactions.remove(id)
        return if (removed != null) 1 else 0
    }

    override fun observeSumByType(type: TransactionType, startMillis: Long, endMillis: Long): Flow<Long> =
        flowOf(transactions.values.filter { it.type == type && it.occurredAt in startMillis..endMillis && it.deletedAt == null }.sumOf { it.amountPaise })

    override suspend fun getSumByTypeSync(type: TransactionType, startMillis: Long, endMillis: Long): Long =
        transactions.values.filter { it.type == type && it.occurredAt in startMillis..endMillis && it.deletedAt == null }.sumOf { it.amountPaise }

    override fun observePeriodAggregate(startMillis: Long, endMillis: Long): Flow<TransactionPeriodAggregate> =
        kotlinx.coroutines.flow.flow { emit(getPeriodAggregateSync(startMillis, endMillis)) }

    override suspend fun getPeriodAggregateSync(startMillis: Long, endMillis: Long): TransactionPeriodAggregate {
        val periodTxs = transactions.values.filter {
            it.occurredAt in startMillis..endMillis &&
                it.deletedAt == null &&
                it.accountId != AccountIds.CREDIT_CARD
        }
        val grossIncome = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val grossExpense = periodTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val adjustments = periodTxs.filter { it.type == TransactionType.ADJUSTMENT }.sumOf { it.amountPaise }

        // Sum linked refunds for income transactions in the period linked via transaction_links
        val linkedRefunds = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { tx ->
            linkDao.getLinksForRelated(tx.id).sumOf { it.amountPaise }
        }

        val ordinaryIncome = grossIncome - linkedRefunds

        return TransactionPeriodAggregate(
            grossIncome = grossIncome,
            ordinaryIncome = ordinaryIncome,
            grossExpense = grossExpense,
            linkedRefunds = linkedRefunds,
            adjustments = adjustments
        )
    }

    override fun observeCumulativeCashflowBefore(startMillis: Long): Flow<Long> =
        kotlinx.coroutines.flow.flow { emit(getCumulativeCashflowBeforeSync(startMillis)) }

    override suspend fun getCumulativeCashflowBeforeSync(startMillis: Long): Long {
        val priorTxs = transactions.values.filter {
            it.occurredAt < startMillis &&
                it.deletedAt == null &&
                it.accountId != AccountIds.CREDIT_CARD
        }
        val inc = priorTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val exp = priorTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val adj = priorTxs.filter { it.type == TransactionType.ADJUSTMENT }.sumOf { it.amountPaise }
        return inc - exp + adj
    }

    override suspend fun getCandidatesForLinking(minOccurredAt: Long, maxOccurredAt: Long): List<TransactionEntity> {
        return transactions.values.filter {
            it.type == TransactionType.EXPENSE && it.occurredAt in minOccurredAt..maxOccurredAt && it.deletedAt == null
        }.sortedByDescending { it.occurredAt }
    }

    override suspend fun getLearnedCategoryForMerchant(merchant: String): String? {
        val matches = transactions.values.filter {
            it.deletedAt == null && (
                it.merchant?.equals(merchant, ignoreCase = true) == true ||
                it.title.equals(merchant, ignoreCase = true)
            )
        }
        return matches.groupBy { it.categoryId }.maxByOrNull { it.value.size }?.key
    }
}

class TestTransactionLinkDao : TransactionLinkDao {
    val links = mutableListOf<TransactionLinkEntity>()

    fun clear() {
        links.clear()
    }

    override suspend fun insert(link: TransactionLinkEntity): Long {
        links.add(link)
        return 1L
    }

    override suspend fun getLinksForOriginal(originalId: String): List<TransactionLinkEntity> =
        links.filter { it.originalId == originalId }

    override fun observeLinksForOriginal(originalId: String): Flow<List<TransactionLinkEntity>> =
        flowOf(links.filter { it.originalId == originalId })

    override suspend fun getLinksForRelated(relatedId: String): List<TransactionLinkEntity> =
        links.filter { it.relatedId == relatedId }

    override suspend fun getSumLinkedPaiseForOriginal(originalId: String): Long =
        links.filter { it.originalId == originalId }.sumOf { it.amountPaise }

    override fun observeLinkedRefundsByPeriod(startMillis: Long, endMillis: Long): Flow<Long> =
        flowOf(0L)

    override suspend fun getLinkedRefundsByPeriodSync(startMillis: Long, endMillis: Long): Long =
        0L

    override suspend fun deleteById(id: String): Int {
        val removed = links.removeIf { it.id == id }
        return if (removed) 1 else 0
    }

    override suspend fun deleteByRelatedId(relatedId: String): Int {
        val removed = links.removeIf { it.relatedId == relatedId }
        return if (removed) 1 else 0
    }

    override suspend fun deleteLinksForTransaction(id: String): Int {
        val count = links.count { it.originalId == id || it.relatedId == id }
        links.removeAll { it.originalId == id || it.relatedId == id }
        return count
    }
}

class TestAccountDao : AccountDao {
    private val accounts = mutableMapOf(
        AccountIds.PRIMARY_BANK to AccountEntity(AccountIds.PRIMARY_BANK, "Primary", AccountType.BANK, 0L, "4321")
    )

    fun setOpeningBalance(balance: Long) {
        val primary = accounts[AccountIds.PRIMARY_BANK]
            ?: AccountEntity(AccountIds.PRIMARY_BANK, "Primary", AccountType.BANK, balance, "4321")
        accounts[AccountIds.PRIMARY_BANK] = primary.copy(openingBalancePaise = balance)
    }

    fun clear() {
        accounts.clear()
        accounts[AccountIds.PRIMARY_BANK] = AccountEntity(AccountIds.PRIMARY_BANK, "Primary", AccountType.BANK, 0L, "4321")
    }

    override suspend fun insert(account: AccountEntity): Long {
        accounts[account.id] = account
        return 1L
    }
    override suspend fun insertAll(accounts: List<AccountEntity>): List<Long> {
        accounts.forEach { this.accounts.putIfAbsent(it.id, it) }
        return emptyList()
    }
    override suspend fun update(account: AccountEntity): Int {
        accounts[account.id] = account
        return 1
    }
    override suspend fun getById(id: String): AccountEntity? = accounts[id]
    override fun observeAll(): Flow<List<AccountEntity>> = flowOf(accounts.values.toList())
    override suspend fun getAllSync(): List<AccountEntity> = accounts.values.toList()
    override fun observeTotalOpeningBalance(): Flow<Long> =
        flowOf(accounts.values.filter { it.id != AccountIds.CREDIT_CARD }.sumOf { it.openingBalancePaise })
    override suspend fun getTotalOpeningBalanceSync(): Long =
        accounts.values.filter { it.id != AccountIds.CREDIT_CARD }.sumOf { it.openingBalancePaise }
}

class TestReminderStateRepo : ReminderStateRepository {
    var state = ReminderStateRecord(1, ReminderState.ARMED, null, null)

    override fun observeReminderState(): Flow<ReminderStateRecord?> = flowOf(state)
    override suspend fun checkAndUpdateReminderState(): ReminderStateRecord = state
}

package com.example.expenseauto.core.data

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.data.repository.AccountRepositoryImpl
import com.example.expenseauto.core.data.repository.CreditCardRepositoryImpl
import com.example.expenseauto.core.data.repository.PendingTransactionRepositoryImpl
import com.example.expenseauto.core.data.repository.TransactionRepositoryImpl
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.PaymentMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Security, integrity, and crash-prevention regression tests for repository and DB routing layers.
 */
class SecurityRegressionTest {

    private lateinit var rawEventDao: TestRawEventDao
    private lateinit var pendingDao: TestPendingTransactionDao
    private lateinit var transactionDao: TestTransactionDao
    private lateinit var linkDao: TestTransactionLinkDao
    private lateinit var accountDao: TestAccountDao
    private lateinit var reminderStateRepo: TestReminderStateRepo
    private lateinit var ccDao: TestCreditCardDao

    private lateinit var accountRepo: AccountRepositoryImpl
    private lateinit var ccRepo: CreditCardRepositoryImpl
    private lateinit var txRepo: TransactionRepositoryImpl
    private lateinit var pendingRepo: PendingTransactionRepositoryImpl

    @Before
    fun setup() {
        rawEventDao = TestRawEventDao()
        pendingDao = TestPendingTransactionDao()
        linkDao = TestTransactionLinkDao()
        transactionDao = TestTransactionDao(linkDao)
        accountDao = TestAccountDao()
        reminderStateRepo = TestReminderStateRepo()
        ccDao = TestCreditCardDao()

        accountRepo = AccountRepositoryImpl(accountDao = accountDao)
        ccRepo = CreditCardRepositoryImpl(creditCardDao = ccDao, accountRepository = accountRepo)
        txRepo = TransactionRepositoryImpl(
            transactionDao = transactionDao,
            accountDao = accountDao,
            transactionLinkDao = linkDao
        )
        pendingRepo = PendingTransactionRepositoryImpl(
            pendingTransactionDao = pendingDao,
            transactionDao = transactionDao,
            transactionLinkDao = linkDao,
            rawEventDao = rawEventDao,
            reminderStateRepository = reminderStateRepo,
            accountRepository = accountRepo,
            creditCardRepository = ccRepo
        )
    }

    @Test
    fun `atomic double-approval replay fails safely for both Bank and Credit Card pending items`() = runTest {
        accountRepo.seedDefaultAccountIfNeeded()
        val now = 1715000000000L

        val bankSms = "Dear customer, Acct XXX746 Dr. INR 250.00 on 29/11/26 to Blinkit; UPI :111222333444; BAL INR 2,500.00"
        val bankPendingId = (pendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", bankSms, now) as AppResult.Success).data!!

        val firstBankApprove = pendingRepo.approvePendingTransaction(bankPendingId, "cat_groceries")
        val secondBankApprove = pendingRepo.approvePendingTransaction(bankPendingId, "cat_groceries")
        assertTrue(firstBankApprove is AppResult.Success)
        assertTrue(secondBankApprove is AppResult.Error)
        assertEquals(1, transactionDao.transactions.size)

        val ccSms = "INR 500.00 spent on CanaraBank CreditCard XX6009: Amazon on 29-NOV-26. Ref.555666777888. Avl limit INR 95,000.00."
        val ccPendingId = (pendingRepo.processRawNotification("com.google.android.apps.messaging", "JD-CANBNK-S", ccSms, now + 1000L) as AppResult.Success).data!!

        val firstCcApprove = pendingRepo.approvePendingTransaction(ccPendingId, "cat_shopping")
        val secondCcApprove = pendingRepo.approvePendingTransaction(ccPendingId, "cat_shopping")
        assertTrue(firstCcApprove is AppResult.Success)
        assertTrue(secondCcApprove is AppResult.Error)
        assertEquals(1, ccDao.getAllTransactionsSync().size)
    }

    @Test
    fun `combined pending stream guarantees zero duplicate IDs and matches countPending`() = runTest {
        accountRepo.seedDefaultAccountIfNeeded()
        val now = 1715000000000L

        pendingRepo.processRawNotification(
            "com.google.android.apps.messaging",
            "JD-CANBNK-S",
            "Acct XXX746 Dr. INR 100.00 to SOHAN: UPI :000000000001; BAL INR 900.00",
            now
        )
        pendingRepo.processRawNotification(
            "com.google.android.apps.messaging",
            "JD-CANBNK-S",
            "INR 200.00 spent on CanaraBank CreditCard XX6009: Uber. Ref.000000000002. Avl limit INR 98,000.00",
            now + 10_000L
        )
        pendingRepo.processRawNotification(
            "com.google.android.apps.messaging",
            "JD-CANBNK-S",
            "Payment of INR 200.00 received towards CanaraBank CreditCard XX6009. Avl limit INR 98,200.00",
            now + 20_000L
        )

        val list = pendingRepo.observePendingTransactions().first()
        val count = pendingRepo.countPending().first()
        assertEquals(3, list.size)
        assertEquals(3, count)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        assertEquals(1, list.count { it.paymentMode == PaymentMode.UPI })
        assertEquals(2, list.count { it.paymentMode == PaymentMode.CREDIT_CARD })
    }

    @Test
    fun `negative or stale bank balance, credit limit, and out-of-range due days are rejected`() = runTest {
        val now = 1715000000000L
        accountRepo.updateReportedBankBalance(150000L, "746", now)
        accountRepo.updateReportedBankBalance(-5000L, "746", now + 5000L) // negative rejected
        accountRepo.updateReportedBankBalance(999999L, "746", now - 5000L) // stale rejected
        assertEquals(150000L, accountRepo.getLatestBankBalanceSync()?.balancePaise)

        accountRepo.updateReportedCreditLimit(9000000L, "6009", now)
        accountRepo.updateReportedCreditLimit(-100L, "6009", now + 5000L) // negative rejected
        accountRepo.updateReportedCreditLimit(100L, "6009", now - 5000L) // stale rejected
        accountRepo.setCreditCardRepaymentDueDay(0) // out of bounds -> ignored/null
        assertEquals(9000000L, accountRepo.getCreditCardSnapshotSync()?.availableLimitPaise)
        assertNull(accountRepo.getCreditCardSnapshotSync()?.repaymentDueDay)

        accountRepo.setCreditCardRepaymentDueDay(5)
        assertEquals(5, accountRepo.getCreditCardSnapshotSync()?.repaymentDueDay)
        accountRepo.setCreditCardRepaymentDueDay(32) // out of bounds clears rather than storing invalid day
        assertNull(accountRepo.getCreditCardSnapshotSync()?.repaymentDueDay)
    }

    @Test
    fun `linked refund cannot exceed original expense amount`() = runTest {
        val now = 1715000000000L
        val expId = (pendingRepo.processRawNotification(
            "com.google.android.apps.messaging",
            "HDFCBK",
            "Rs. 100.00 debited from A/c **4321 to MerchantA. UPI/111122223333",
            now
        ) as AppResult.Success).data!!
        val expTxId = (pendingRepo.approvePendingTransaction(expId, "cat_shopping") as AppResult.Success).data

        val refId = (pendingRepo.processRawNotification(
            "com.google.android.apps.messaging",
            "HDFCBK",
            "Refund of Rs. 500.00 credited to A/c **4321 from MerchantA. Ref 444455556666",
            now + 5000L
        ) as AppResult.Success).data!!
        val refTxId = (pendingRepo.approvePendingTransaction(refId, "cat_other_income") as AppResult.Success).data

        val overflowLink = txRepo.linkTransactions(expTxId, refTxId, LinkKind.REFUND, 50000L)
        assertTrue(overflowLink is AppResult.Error)
    }
}

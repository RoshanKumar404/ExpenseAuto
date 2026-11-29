package com.example.expenseauto.core.data

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.data.repository.PendingTransactionRepositoryImpl
import com.example.expenseauto.core.data.repository.ReminderStateRepository
import com.example.expenseauto.core.database.dao.PendingTransactionDao
import com.example.expenseauto.core.database.dao.RawEventDao
import com.example.expenseauto.core.database.dao.TransactionDao
import com.example.expenseauto.core.database.dao.TransactionLinkDao
import com.example.expenseauto.core.database.entity.PendingTransactionEntity
import com.example.expenseauto.core.database.entity.RawEventEntity
import com.example.expenseauto.core.database.entity.ReminderStateEntity
import com.example.expenseauto.core.database.entity.TransactionEntity
import com.example.expenseauto.core.database.entity.TransactionLinkEntity
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.RawEventStatus
import com.example.expenseauto.core.model.ReminderState
import com.example.expenseauto.core.model.ReminderStateRecord
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DurableInboxTest {

    private lateinit var fakeRawEventDao: FakeRawEventDao
    private lateinit var fakePendingTransactionDao: FakePendingTransactionDao
    private lateinit var fakeTransactionDao: FakeTransactionDao
    private lateinit var fakeTransactionLinkDao: FakeTransactionLinkDao
    private lateinit var fakeReminderStateRepo: FakeReminderStateRepository
    private lateinit var repository: PendingTransactionRepositoryImpl

    @Before
    fun setup() {
        fakeRawEventDao = FakeRawEventDao()
        fakePendingTransactionDao = FakePendingTransactionDao()
        fakeTransactionDao = FakeTransactionDao()
        fakeTransactionLinkDao = FakeTransactionLinkDao()
        fakeReminderStateRepo = FakeReminderStateRepository()

        repository = PendingTransactionRepositoryImpl(
            pendingTransactionDao = fakePendingTransactionDao,
            transactionDao = fakeTransactionDao,
            transactionLinkDao = fakeTransactionLinkDao,
            rawEventDao = fakeRawEventDao,
            reminderStateRepository = fakeReminderStateRepo
        )
    }

    @Test
    fun `saveRawNotification persists event in NEW status and deduplicates rapid redelivery`() = runTest {
        val now = 1715000000000L
        val text = "Rs. 450.00 debited from a/c **1122 on 15-May-24 to Zomato. UPI/499112233445"

        val rawId1 = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", text, now)
        assertNotNull(rawId1)

        val saved = fakeRawEventDao.getById(rawId1!!)
        assertNotNull(saved)
        assertEquals(RawEventStatus.NEW, saved!!.status)
        assertEquals("com.snapwork.hdfc", saved.packageName)

        // Exact same notification delivered 2 seconds later (same 10-second rounding block)
        val rawId2 = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", text, now + 2000L)
        // Deduplication: rawId2 should not insert a duplicate event
        assertEquals(1, fakeRawEventDao.events.size)
    }

    @Test
    fun `processRawEvent successfully creates pending transaction and marks raw event DONE`() = runTest {
        val now = 1715000000000L
        val text = "Rs. 750.00 debited from a/c **4321 on 15-May-24 to Swiggy. UPI/499988776655. Avl Bal Rs 5000"

        val rawId = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", text, now)!!
        val result = repository.processRawEvent(rawId)

        assertTrue(result is AppResult.Success)
        val pendingId = (result as AppResult.Success).data
        assertNotNull(pendingId)

        // Verify raw event status updated to DONE
        val rawEvent = fakeRawEventDao.getById(rawId)
        assertEquals(RawEventStatus.DONE, rawEvent?.status)

        // Verify pending transaction created with correct paise amount (₹750.00 = 75000 paise)
        val pending = fakePendingTransactionDao.getById(pendingId!!)
        assertNotNull(pending)
        assertEquals(75000L, pending?.amountPaise)
        assertEquals("499988776655", pending?.refId)
        assertEquals(EventType.DEBIT, pending?.eventType)
        assertEquals(PendingStatus.PENDING, pending?.status)
    }

    @Test
    fun `failed notification is marked DONE and never creates a financial pending record`() = runTest {
        val now = 1715000000000L
        val text = "Transaction of Rs. 1,000.00 failed for a/c **4321 at Merchant. Insufficient balance."

        val rawId = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", text, now)!!
        val result = repository.processRawEvent(rawId)

        assertTrue(result is AppResult.Success)
        assertNull((result as AppResult.Success).data)

        // Marked DONE
        val rawEvent = fakeRawEventDao.getById(rawId)
        assertEquals(RawEventStatus.DONE, rawEvent?.status)

        // 0 pending transactions
        assertEquals(0, fakePendingTransactionDao.pendingList.size)
    }

    @Test
    fun `reconcile returns unprocessed events after simulated process crash`() = runTest {
        val now = 1715000000000L
        val rawId1 = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", "Text 1 Rs 100 debited", now)!!
        val rawId2 = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", "Text 2 Rs 200 debited", now + 20000L)!!

        // Process only first one
        repository.processRawEvent(rawId1)

        // Unprocessed IDs should contain rawId2
        val unprocessed = repository.getUnprocessedRawEventIds()
        assertEquals(1, unprocessed.size)
        assertEquals(rawId2, unprocessed.first())
    }

    @Test
    fun `processRawEvent auto-categorizes known merchant using smart categorizer`() = runTest {
        val now = 1715000000000L
        val text = "Rs. 450.00 debited from a/c **4321 on 15-May-24 to Swiggy. UPI/499988776655. Avl Bal Rs 5000"

        val rawId = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", text, now)!!
        val result = repository.processRawEvent(rawId)

        assertTrue(result is AppResult.Success)
        val pendingId = (result as AppResult.Success).data
        assertNotNull(pendingId)

        val pending = fakePendingTransactionDao.getById(pendingId!!)
        assertEquals("cat_food", pending?.categoryId)
    }

    @Test
    fun `processRawEvent prioritizes user learned category over default keyword matching`() = runTest {
        val now = 1715000000000L
        // User previously categorized "Swiggy" as "cat_custom_parties"
        fakeTransactionDao.insert(
            TransactionEntity(
                id = "tx-prev-1",
                amountPaise = 120000L,
                type = TransactionType.EXPENSE,
                categoryId = "cat_custom_parties",
                title = "Swiggy Office Party",
                merchant = "Swiggy",
                occurredAt = now - 100000L,
                zoneId = "UTC",
                accountId = "primary_account",
                source = TransactionSource.MANUAL,
                fromPendingId = null
            )
        )

        val text = "Rs. 450.00 debited from a/c **4321 on 15-May-24 to Swiggy. UPI/499988776655. Avl Bal Rs 5000"
        val rawId = repository.saveRawNotification("com.snapwork.hdfc", "HDFC", text, now)!!
        val result = repository.processRawEvent(rawId)

        assertTrue(result is AppResult.Success)
        val pendingId = (result as AppResult.Success).data
        assertNotNull(pendingId)

        val pending = fakePendingTransactionDao.getById(pendingId!!)
        assertEquals("cat_custom_parties", pending?.categoryId)
    }
}

// In-Memory Fake DAOs for fast deterministic unit testing
class FakeRawEventDao : RawEventDao {
    val events = mutableMapOf<String, RawEventEntity>()

    override suspend fun insertIgnore(entity: RawEventEntity): Long {
        if (events.values.any { it.contentHash == entity.contentHash }) {
            return -1L
        }
        events[entity.id] = entity
        return 1L
    }

    override suspend fun update(entity: RawEventEntity): Int {
        events[entity.id] = entity
        return 1
    }

    override suspend fun getById(id: String): RawEventEntity? = events[id]

    override suspend fun getByStatus(status: RawEventStatus): List<RawEventEntity> =
        events.values.filter { it.status == status }

    override suspend fun getUnprocessed(): List<RawEventEntity> =
        events.values.filter { it.status == RawEventStatus.NEW || it.status == RawEventStatus.PROCESSING }

    override suspend fun getByContentHash(contentHash: String): RawEventEntity? =
        events.values.firstOrNull { it.contentHash == contentHash }

    override suspend fun updateStatusAndIncrementAttempt(id: String, status: RawEventStatus): Int {
        val existing = events[id] ?: return 0
        events[id] = existing.copy(status = status, attempts = existing.attempts + 1)
        return 1
    }

    override suspend fun purgeOlderThan(thresholdMillis: Long): Int {
        val count = events.values.count { it.postTime < thresholdMillis && it.status == RawEventStatus.DONE }
        events.entries.removeIf { it.value.postTime < thresholdMillis && it.value.status == RawEventStatus.DONE }
        return count
    }

    override fun observeCountByStatus(status: RawEventStatus): Flow<Int> =
        flowOf(events.values.count { it.status == status })
}

class FakePendingTransactionDao : PendingTransactionDao {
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

    override suspend fun findByFingerprint(fingerprint: String): PendingTransactionEntity? =
        pendingList.values.firstOrNull { it.fingerprint == fingerprint }

    override suspend fun findByRefId(refId: String): List<PendingTransactionEntity> =
        pendingList.values.filter { it.refId == refId }

    override fun observePending(): Flow<List<PendingTransactionEntity>> =
        flowOf(pendingList.values.filter { it.status == PendingStatus.PENDING })

    override suspend fun getPendingSync(): List<PendingTransactionEntity> =
        pendingList.values.filter { it.status == PendingStatus.PENDING }

    override suspend fun deleteZeroAmountPending(): Int {
        val count = pendingList.values.count { it.amountPaise <= 0 }
        pendingList.entries.removeIf { it.value.amountPaise <= 0 }
        return count
    }

    override fun countPending(): Flow<Int> =
        flowOf(pendingList.values.count { it.status == PendingStatus.PENDING })

    override suspend fun countPendingSync(): Int =
        pendingList.values.count { it.status == PendingStatus.PENDING }

    override suspend fun updateStatusAtomic(id: String, fromStatus: PendingStatus, toStatus: PendingStatus): Int {
        val item = pendingList[id] ?: return 0
        if (item.status != fromStatus) return 0
        pendingList[id] = item.copy(status = toStatus)
        return 1
    }
}

class FakeTransactionDao : TransactionDao {
    val transactions = mutableMapOf<String, TransactionEntity>()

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

    override fun observePeriodAggregate(startMillis: Long, endMillis: Long): Flow<com.example.expenseauto.core.database.model.TransactionPeriodAggregate> =
        kotlinx.coroutines.flow.flow { emit(getPeriodAggregateSync(startMillis, endMillis)) }

    override suspend fun getPeriodAggregateSync(startMillis: Long, endMillis: Long): com.example.expenseauto.core.database.model.TransactionPeriodAggregate {
        val periodTxs = transactions.values.filter {
            it.occurredAt in startMillis..endMillis &&
                it.deletedAt == null &&
                it.accountId != com.example.expenseauto.core.model.AccountIds.CREDIT_CARD
        }
        val grossIncome = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val grossExpense = periodTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val adjustments = periodTxs.filter { it.type == TransactionType.ADJUSTMENT }.sumOf { it.amountPaise }
        return com.example.expenseauto.core.database.model.TransactionPeriodAggregate(
            grossIncome = grossIncome,
            ordinaryIncome = grossIncome,
            grossExpense = grossExpense,
            linkedRefunds = 0L,
            adjustments = adjustments
        )
    }

    override fun observeCumulativeCashflowBefore(startMillis: Long): Flow<Long> =
        kotlinx.coroutines.flow.flow { emit(getCumulativeCashflowBeforeSync(startMillis)) }

    override suspend fun getCumulativeCashflowBeforeSync(startMillis: Long): Long {
        val priorTxs = transactions.values.filter {
            it.occurredAt < startMillis &&
                it.deletedAt == null &&
                it.accountId != com.example.expenseauto.core.model.AccountIds.CREDIT_CARD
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

class FakeTransactionLinkDao : TransactionLinkDao {
    val links = mutableListOf<TransactionLinkEntity>()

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

class FakeReminderStateRepository : ReminderStateRepository {
    var state = ReminderStateRecord(1, ReminderState.ARMED, null, null)

    override fun observeReminderState(): Flow<ReminderStateRecord?> = flowOf(state)

    override suspend fun checkAndUpdateReminderState(): ReminderStateRecord {
        return state
    }
}

package com.example.expenseauto.core.data

import com.example.expenseauto.core.common.TimeProvider
import com.example.expenseauto.core.data.repository.ReminderNotifier
import com.example.expenseauto.core.data.repository.ReminderStateRepositoryImpl
import com.example.expenseauto.core.database.dao.PendingTransactionDao
import com.example.expenseauto.core.database.dao.ReminderStateDao
import com.example.expenseauto.core.database.entity.PendingTransactionEntity
import com.example.expenseauto.core.database.entity.ReminderStateEntity
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.ReminderState
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReminderStateRepositoryTest {

    private lateinit var fakeDao: FakeReminderStateDao
    private lateinit var fakePendingDao: FakePendingTransactionDao
    private lateinit var fakeNotifier: TestReminderNotifier
    private lateinit var fakeTimeProvider: TestTimeProvider
    private lateinit var repository: ReminderStateRepositoryImpl

    @Before
    fun setup() {
        fakeDao = FakeReminderStateDao()
        fakePendingDao = FakePendingTransactionDao()
        fakeNotifier = TestReminderNotifier()
        fakeTimeProvider = TestTimeProvider(1000000000L)

        repository = ReminderStateRepositoryImpl(
            reminderStateDao = fakeDao,
            pendingTransactionDao = fakePendingDao,
            reminderNotifier = fakeNotifier,
            timeProvider = fakeTimeProvider
        )
    }

    @Test
    fun `less than 4 items remains ARMED and triggers no notification`() = runTest {
        repeat(3) { i ->
            fakePendingDao.insertOrIgnore(createPending("item_$i"))
        }

        val state = repository.checkAndUpdateReminderState()
        assertEquals(ReminderState.ARMED, state.state)
        assertEquals(0, fakeNotifier.notifyCount)
        assertFalse(fakeNotifier.isNotified)
    }

    @Test
    fun `reaching 4 items while ARMED transitions to NOTIFIED and dispatches notification`() = runTest {
        repeat(4) { i ->
            fakePendingDao.insertOrIgnore(createPending("item_$i"))
        }

        val state = repository.checkAndUpdateReminderState()
        assertEquals(ReminderState.NOTIFIED, state.state)
        assertEquals(1, fakeNotifier.notifyCount)
        assertEquals(4, fakeNotifier.lastNotifiedCount)
        assertTrue(fakeNotifier.isNotified)
    }

    @Test
    fun `adding more items while NOTIFIED respects 24 hour cooldown and does not repeat notification`() = runTest {
        repeat(4) { i ->
            fakePendingDao.insertOrIgnore(createPending("item_$i"))
        }
        repository.checkAndUpdateReminderState()
        assertEquals(1, fakeNotifier.notifyCount)

        // Advance time by 2 hours (less than 24h cooldown)
        fakeTimeProvider.advanceTimeMillis(2 * 60 * 60 * 1000L)
        // Add 3 more items (total 7)
        repeat(3) { i ->
            fakePendingDao.insertOrIgnore(createPending("item_${i + 4}"))
        }

        val state = repository.checkAndUpdateReminderState()
        assertEquals(ReminderState.NOTIFIED, state.state)
        // Cooldown prevented repeat alert
        assertEquals(1, fakeNotifier.notifyCount)
    }

    @Test
    fun `clearing queue below 4 items cancels notification and returns to ARMED`() = runTest {
        repeat(4) { i ->
            fakePendingDao.insertOrIgnore(createPending("item_$i"))
        }
        repository.checkAndUpdateReminderState()
        assertTrue(fakeNotifier.isNotified)

        // Clear 2 items (leaving 2 pending)
        fakePendingDao.pendingList.remove("item_0")
        fakePendingDao.pendingList.remove("item_1")

        val state = repository.checkAndUpdateReminderState()
        assertEquals(ReminderState.ARMED, state.state)
        assertTrue(fakeNotifier.isCancelled)
    }

    private fun createPending(id: String) = PendingTransactionEntity(
        id = id,
        fingerprint = "fp_$id",
        refId = null,
        amountPaise = 50000L,
        direction = TransactionType.EXPENSE,
        eventType = EventType.DEBIT,
        merchant = "Merchant",
        accountHint = "1234",
        occurredAt = 1000000000L,
        categoryId = null,
        confidence = 0.9f,
        needsReview = false,
        status = PendingStatus.PENDING,
        evidenceJson = "Evidence"
    )
}

class FakeReminderStateDao : ReminderStateDao {
    private var state: ReminderStateEntity? = null

    override suspend fun setReminderState(entity: ReminderStateEntity): Long {
        state = entity
        return 1L
    }

    override suspend fun get(): ReminderStateEntity? = state

    override fun observe(): Flow<ReminderStateEntity?> = flowOf(state)
}

class TestReminderNotifier : ReminderNotifier {
    var notifyCount = 0
    var lastNotifiedCount = 0
    var isNotified = false
    var isCancelled = false

    override fun notifyReviewNeeded(pendingCount: Int) {
        notifyCount++
        lastNotifiedCount = pendingCount
        isNotified = true
        isCancelled = false
    }

    override fun cancelReviewReminder() {
        isNotified = false
        isCancelled = true
    }
}

class TestTimeProvider(private var currentMillis: Long) : TimeProvider {
    fun advanceTimeMillis(delta: Long) {
        currentMillis += delta
    }

    override fun nowMillis(): Long = currentMillis
    override fun nowInstant(): Instant = Instant.ofEpochMilli(currentMillis)
    override fun currentZoneId(): ZoneId = ZoneId.of("UTC")
}

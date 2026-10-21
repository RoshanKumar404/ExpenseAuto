package com.example.expenseauto.core.data.repository

import com.example.expenseauto.core.common.SystemTimeProvider
import com.example.expenseauto.core.common.TimeProvider
import com.example.expenseauto.core.database.dao.PendingTransactionDao
import com.example.expenseauto.core.database.dao.ReminderStateDao
import com.example.expenseauto.core.database.entity.ReminderStateEntity
import com.example.expenseauto.core.model.ReminderState
import com.example.expenseauto.core.model.ReminderStateRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ReminderStateRepository {
    fun observeReminderState(): Flow<ReminderStateRecord?>
    suspend fun checkAndUpdateReminderState(): ReminderStateRecord
}

class ReminderStateRepositoryImpl(
    private val reminderStateDao: ReminderStateDao,
    private val pendingTransactionDao: PendingTransactionDao,
    private val reminderNotifier: ReminderNotifier = NoOpReminderNotifier(),
    private val timeProvider: TimeProvider = SystemTimeProvider()
) : ReminderStateRepository {

    private val COOLDOWN_MILLIS = 24 * 60 * 60 * 1000L // 24 hours cooldown

    override fun observeReminderState(): Flow<ReminderStateRecord?> {
        return reminderStateDao.observe().map { entity -> entity?.toDomain() }
    }

    override suspend fun checkAndUpdateReminderState(): ReminderStateRecord {
        val currentState = reminderStateDao.get()?.toDomain() ?: ReminderStateRecord(
            id = 1,
            state = ReminderState.ARMED,
            lastNotifiedAt = null,
            cooldownUntil = null
        )

        val pendingCount = pendingTransactionDao.countPendingSync()
        val now = timeProvider.nowMillis()

        val cooldown = currentState.cooldownUntil
        val isCooldownExpired = cooldown != null && now >= cooldown

        val (newState, shouldNotify, shouldCancel) = when {
            // Crossed 4 while ARMED or cooldown expired while NOTIFIED
            pendingCount >= 4 && (currentState.state == ReminderState.ARMED || isCooldownExpired) -> {
                Triple(
                    ReminderStateRecord(
                        id = 1,
                        state = ReminderState.NOTIFIED,
                        lastNotifiedAt = now,
                        cooldownUntil = now + COOLDOWN_MILLIS
                    ),
                    true,
                    false
                )
            }
            // Cleared below 4
            pendingCount < 4 -> {
                Triple(
                    ReminderStateRecord(
                        id = 1,
                        state = ReminderState.ARMED,
                        lastNotifiedAt = currentState.lastNotifiedAt,
                        cooldownUntil = null
                    ),
                    false,
                    currentState.state == ReminderState.NOTIFIED
                )
            }
            else -> Triple(currentState, false, false)
        }

        reminderStateDao.setReminderState(newState.toEntity())

        if (shouldNotify) {
            reminderNotifier.notifyReviewNeeded(pendingCount)
        } else if (shouldCancel) {
            reminderNotifier.cancelReviewReminder()
        }

        return newState
    }

    private fun ReminderStateEntity.toDomain() = ReminderStateRecord(
        id = id,
        state = state,
        lastNotifiedAt = lastNotifiedAt,
        cooldownUntil = cooldownUntil
    )

    private fun ReminderStateRecord.toEntity() = ReminderStateEntity(
        id = id,
        state = state,
        lastNotifiedAt = lastNotifiedAt,
        cooldownUntil = cooldownUntil
    )
}

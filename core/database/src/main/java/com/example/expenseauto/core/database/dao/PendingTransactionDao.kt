package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.expenseauto.core.database.entity.PendingTransactionEntity
import com.example.expenseauto.core.model.PendingStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingTransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(entity: PendingTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: PendingTransactionEntity): Long

    @Update
    suspend fun update(entity: PendingTransactionEntity): Int

    @Query("SELECT * FROM pending_transactions WHERE id = :id")
    suspend fun getById(id: String): PendingTransactionEntity?

    @Query("SELECT * FROM pending_transactions WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): PendingTransactionEntity?

    @Query("SELECT * FROM pending_transactions WHERE ref_id = :refId")
    suspend fun findByRefId(refId: String): List<PendingTransactionEntity>

    @Query("SELECT * FROM pending_transactions WHERE status = 'PENDING' ORDER BY occurred_at DESC")
    fun observePending(): Flow<List<PendingTransactionEntity>>

    @Query("SELECT * FROM pending_transactions WHERE status = 'PENDING' ORDER BY occurred_at DESC")
    suspend fun getPendingSync(): List<PendingTransactionEntity>

    @Query("SELECT COUNT(*) FROM pending_transactions WHERE status = 'PENDING'")
    fun countPending(): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_transactions WHERE status = 'PENDING'")
    suspend fun countPendingSync(): Int

    @Query("DELETE FROM pending_transactions WHERE amount_paise <= 0")
    suspend fun deleteZeroAmountPending(): Int

    /**
     * Atomically transitions state from [fromStatus] to [toStatus].
     * Returns 1 if updated, 0 if already transitioned (concurrency guard).
     */
    @Query("UPDATE pending_transactions SET status = :toStatus WHERE id = :id AND status = :fromStatus")
    suspend fun updateStatusAtomic(id: String, fromStatus: PendingStatus, toStatus: PendingStatus): Int
}

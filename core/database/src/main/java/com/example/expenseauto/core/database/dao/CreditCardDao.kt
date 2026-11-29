package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.expenseauto.core.database.entity.CreditCardPendingEntity
import com.example.expenseauto.core.database.entity.CreditCardTransactionEntity
import com.example.expenseauto.core.model.PendingStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditCardDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingOrIgnore(entity: CreditCardPendingEntity): Long

    @Update
    suspend fun updatePending(entity: CreditCardPendingEntity): Int

    @Query("SELECT * FROM cc_pending_transactions WHERE id = :id")
    suspend fun getPendingById(id: String): CreditCardPendingEntity?

    @Query("SELECT * FROM cc_pending_transactions WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun findPendingByFingerprint(fingerprint: String): CreditCardPendingEntity?

    @Query("SELECT * FROM cc_pending_transactions WHERE ref_id = :refId")
    suspend fun findPendingByRefId(refId: String): List<CreditCardPendingEntity>

    @Query("SELECT * FROM cc_pending_transactions WHERE status = 'PENDING' ORDER BY occurred_at DESC")
    fun observePending(): Flow<List<CreditCardPendingEntity>>

    @Query("SELECT * FROM cc_pending_transactions WHERE status = 'PENDING' ORDER BY occurred_at DESC")
    suspend fun getPendingSync(): List<CreditCardPendingEntity>

    @Query("SELECT COUNT(*) FROM cc_pending_transactions WHERE status = 'PENDING'")
    fun countPending(): Flow<Int>

    @Query("UPDATE cc_pending_transactions SET status = :toStatus WHERE id = :id AND status = :fromStatus")
    suspend fun updatePendingStatusAtomic(id: String, fromStatus: PendingStatus, toStatus: PendingStatus): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(entity: CreditCardTransactionEntity): Long

    @Update
    suspend fun updateTransaction(entity: CreditCardTransactionEntity): Int

    @Query("SELECT * FROM cc_transactions WHERE id = :id AND deleted_at IS NULL")
    suspend fun getTransactionById(id: String): CreditCardTransactionEntity?

    @Query("SELECT * FROM cc_transactions WHERE deleted_at IS NULL ORDER BY occurred_at DESC")
    fun observeAllTransactions(): Flow<List<CreditCardTransactionEntity>>

    @Query("SELECT * FROM cc_transactions WHERE deleted_at IS NULL ORDER BY occurred_at DESC")
    suspend fun getAllTransactionsSync(): List<CreditCardTransactionEntity>

    @Query("DELETE FROM cc_transactions WHERE id = :id")
    suspend fun deleteTransactionHard(id: String): Int
}

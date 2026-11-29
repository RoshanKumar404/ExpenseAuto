package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.expenseauto.core.database.entity.TransactionEntity
import com.example.expenseauto.core.database.model.TransactionPeriodAggregate
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity): Int

    @Query("SELECT * FROM transactions WHERE id = :id AND deleted_at IS NULL")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE from_pending_id = :pendingId LIMIT 1")
    suspend fun getByFromPendingId(pendingId: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE deleted_at IS NULL ORDER BY occurred_at DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE occurred_at >= :startMillis AND occurred_at <= :endMillis AND deleted_at IS NULL ORDER BY occurred_at DESC")
    fun observeByPeriod(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE occurred_at >= :startMillis AND occurred_at <= :endMillis AND deleted_at IS NULL ORDER BY occurred_at DESC")
    suspend fun getByPeriodSync(startMillis: Long, endMillis: Long): List<TransactionEntity>

    @Query("UPDATE transactions SET deleted_at = :deletedAt WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDelete(id: String, deletedAt: Long): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteHard(id: String): Int

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM transactions WHERE type = :type AND occurred_at >= :startMillis AND occurred_at <= :endMillis AND deleted_at IS NULL")
    fun observeSumByType(type: TransactionType, startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM transactions WHERE type = :type AND occurred_at >= :startMillis AND occurred_at <= :endMillis AND deleted_at IS NULL")
    suspend fun getSumByTypeSync(type: TransactionType, startMillis: Long, endMillis: Long): Long

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount_paise ELSE 0 END), 0) AS gross_income,
            COALESCE(SUM(CASE WHEN t.type = 'INCOME' AND l.related_id IS NULL THEN t.amount_paise ELSE 0 END), 0) AS ordinary_income,
            COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount_paise ELSE 0 END), 0) AS gross_expense,
            COALESCE(SUM(CASE WHEN l.related_id IS NOT NULL THEN l.amount_paise ELSE 0 END), 0) AS linked_refunds,
            COALESCE(SUM(CASE WHEN t.type = 'ADJUSTMENT' THEN t.amount_paise ELSE 0 END), 0) AS adjustments
        FROM transactions t
        LEFT JOIN transaction_links l ON t.id = l.related_id
        WHERE t.occurred_at >= :startMillis AND t.occurred_at <= :endMillis AND t.deleted_at IS NULL AND t.account_id != 'credit_card_account'
    """)
    fun observePeriodAggregate(startMillis: Long, endMillis: Long): Flow<TransactionPeriodAggregate>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount_paise ELSE 0 END), 0) AS gross_income,
            COALESCE(SUM(CASE WHEN t.type = 'INCOME' AND l.related_id IS NULL THEN t.amount_paise ELSE 0 END), 0) AS ordinary_income,
            COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount_paise ELSE 0 END), 0) AS gross_expense,
            COALESCE(SUM(CASE WHEN l.related_id IS NOT NULL THEN l.amount_paise ELSE 0 END), 0) AS linked_refunds,
            COALESCE(SUM(CASE WHEN t.type = 'ADJUSTMENT' THEN t.amount_paise ELSE 0 END), 0) AS adjustments
        FROM transactions t
        LEFT JOIN transaction_links l ON t.id = l.related_id
        WHERE t.occurred_at >= :startMillis AND t.occurred_at <= :endMillis AND t.deleted_at IS NULL AND t.account_id != 'credit_card_account'
    """)
    suspend fun getPeriodAggregateSync(startMillis: Long, endMillis: Long): TransactionPeriodAggregate

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount_paise ELSE 0 END), 0) -
            COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount_paise ELSE 0 END), 0) +
            COALESCE(SUM(CASE WHEN t.type = 'ADJUSTMENT' THEN t.amount_paise ELSE 0 END), 0)
        FROM transactions t
        WHERE t.occurred_at < :startMillis AND t.deleted_at IS NULL AND t.account_id != 'credit_card_account'
    """)
    fun observeCumulativeCashflowBefore(startMillis: Long): Flow<Long>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount_paise ELSE 0 END), 0) -
            COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount_paise ELSE 0 END), 0) +
            COALESCE(SUM(CASE WHEN t.type = 'ADJUSTMENT' THEN t.amount_paise ELSE 0 END), 0)
        FROM transactions t
        WHERE t.occurred_at < :startMillis AND t.deleted_at IS NULL AND t.account_id != 'credit_card_account'
    """)
    suspend fun getCumulativeCashflowBeforeSync(startMillis: Long): Long

    @Query("""
        SELECT * FROM transactions
        WHERE type = 'EXPENSE'
          AND occurred_at >= :minOccurredAt
          AND occurred_at <= :maxOccurredAt
          AND deleted_at IS NULL
        ORDER BY occurred_at DESC
    """)
    suspend fun getCandidatesForLinking(minOccurredAt: Long, maxOccurredAt: Long): List<TransactionEntity>

    @Query("""
        SELECT category_id FROM transactions
        WHERE (merchant IS NOT NULL AND LOWER(merchant) = LOWER(:merchant))
           OR LOWER(title) = LOWER(:merchant)
          AND deleted_at IS NULL
        GROUP BY category_id
        ORDER BY COUNT(*) DESC
        LIMIT 1
    """)
    suspend fun getLearnedCategoryForMerchant(merchant: String): String?
}

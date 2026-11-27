package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.expenseauto.core.database.entity.TransactionLinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionLinkDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(link: TransactionLinkEntity): Long

    @Query("SELECT * FROM transaction_links WHERE original_id = :originalId")
    suspend fun getLinksForOriginal(originalId: String): List<TransactionLinkEntity>

    @Query("SELECT * FROM transaction_links WHERE original_id = :originalId")
    fun observeLinksForOriginal(originalId: String): Flow<List<TransactionLinkEntity>>

    @Query("SELECT * FROM transaction_links WHERE related_id = :relatedId")
    suspend fun getLinksForRelated(relatedId: String): List<TransactionLinkEntity>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM transaction_links WHERE original_id = :originalId")
    suspend fun getSumLinkedPaiseForOriginal(originalId: String): Long

    @Query("""
        SELECT COALESCE(SUM(l.amount_paise), 0)
        FROM transaction_links l
        JOIN transactions t ON l.related_id = t.id
        WHERE t.occurred_at >= :startMillis AND t.occurred_at <= :endMillis AND t.deleted_at IS NULL
    """)
    fun observeLinkedRefundsByPeriod(startMillis: Long, endMillis: Long): Flow<Long>

    @Query("""
        SELECT COALESCE(SUM(l.amount_paise), 0)
        FROM transaction_links l
        JOIN transactions t ON l.related_id = t.id
        WHERE t.occurred_at >= :startMillis AND t.occurred_at <= :endMillis AND t.deleted_at IS NULL
    """)
    suspend fun getLinkedRefundsByPeriodSync(startMillis: Long, endMillis: Long): Long

    @Query("DELETE FROM transaction_links WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM transaction_links WHERE related_id = :relatedId")
    suspend fun deleteByRelatedId(relatedId: String): Int

    @Query("DELETE FROM transaction_links WHERE original_id = :id OR related_id = :id")
    suspend fun deleteLinksForTransaction(id: String): Int
}

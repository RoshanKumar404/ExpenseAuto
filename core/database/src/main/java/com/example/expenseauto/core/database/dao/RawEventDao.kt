package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.expenseauto.core.database.entity.RawEventEntity
import com.example.expenseauto.core.model.RawEventStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface RawEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: RawEventEntity): Long

    @Update
    suspend fun update(entity: RawEventEntity): Int

    @Query("SELECT * FROM raw_events WHERE id = :id")
    suspend fun getById(id: String): RawEventEntity?

    @Query("SELECT * FROM raw_events WHERE status = :status ORDER BY post_time ASC")
    suspend fun getByStatus(status: RawEventStatus): List<RawEventEntity>

    @Query("SELECT * FROM raw_events WHERE status IN ('NEW', 'PROCESSING') ORDER BY post_time ASC")
    suspend fun getUnprocessed(): List<RawEventEntity>

    @Query("SELECT * FROM raw_events WHERE content_hash = :contentHash LIMIT 1")
    suspend fun getByContentHash(contentHash: String): RawEventEntity?

    @Query("UPDATE raw_events SET status = :status, attempts = attempts + 1 WHERE id = :id")
    suspend fun updateStatusAndIncrementAttempt(id: String, status: RawEventStatus): Int

    @Query("DELETE FROM raw_events WHERE post_time < :thresholdMillis AND status = 'DONE'")
    suspend fun purgeOlderThan(thresholdMillis: Long): Int

    @Query("SELECT COUNT(*) FROM raw_events WHERE status = :status")
    fun observeCountByStatus(status: RawEventStatus): Flow<Int>
}

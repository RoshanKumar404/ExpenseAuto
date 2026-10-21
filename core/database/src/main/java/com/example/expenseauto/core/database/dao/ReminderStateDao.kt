package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.expenseauto.core.database.entity.ReminderStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderStateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setReminderState(entity: ReminderStateEntity): Long

    @Query("SELECT * FROM reminder_state WHERE id = 1 LIMIT 1")
    suspend fun get(): ReminderStateEntity?

    @Query("SELECT * FROM reminder_state WHERE id = 1 LIMIT 1")
    fun observe(): Flow<ReminderStateEntity?>
}

package com.example.expenseauto.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.expenseauto.core.database.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(accounts: List<AccountEntity>): List<Long>

    @Update
    suspend fun update(account: AccountEntity): Int

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY name ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY name ASC")
    suspend fun getAllSync(): List<AccountEntity>

    @Query("SELECT COALESCE(SUM(opening_balance_paise), 0) FROM accounts WHERE id != 'credit_card_account'")
    fun observeTotalOpeningBalance(): Flow<Long>

    @Query("SELECT COALESCE(SUM(opening_balance_paise), 0) FROM accounts WHERE id != 'credit_card_account'")
    suspend fun getTotalOpeningBalanceSync(): Long
}

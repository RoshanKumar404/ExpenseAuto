package com.example.expenseauto.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.expenseauto.core.database.dao.CreditCardDao
import com.example.expenseauto.core.database.entity.CreditCardPendingEntity
import com.example.expenseauto.core.database.entity.CreditCardTransactionEntity

/**
 * Dedicated database for Credit Card notifications, expenses, available limit tracking,
 * and repayment history, isolated from the Bank/Debit ledger.
 */
@Database(
    entities = [
        CreditCardPendingEntity::class,
        CreditCardTransactionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class CreditCardDatabase : RoomDatabase() {
    abstract fun creditCardDao(): CreditCardDao
}

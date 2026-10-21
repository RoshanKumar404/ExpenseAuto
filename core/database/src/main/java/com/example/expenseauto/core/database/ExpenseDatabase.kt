package com.example.expenseauto.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.expenseauto.core.database.dao.AccountDao
import com.example.expenseauto.core.database.dao.CategoryDao
import com.example.expenseauto.core.database.dao.PendingTransactionDao
import com.example.expenseauto.core.database.dao.RawEventDao
import com.example.expenseauto.core.database.dao.ReminderStateDao
import com.example.expenseauto.core.database.dao.TransactionDao
import com.example.expenseauto.core.database.dao.TransactionLinkDao
import com.example.expenseauto.core.database.entity.AccountEntity
import com.example.expenseauto.core.database.entity.CategoryEntity
import com.example.expenseauto.core.database.entity.PendingTransactionEntity
import com.example.expenseauto.core.database.entity.RawEventEntity
import com.example.expenseauto.core.database.entity.ReminderStateEntity
import com.example.expenseauto.core.database.entity.TransactionEntity
import com.example.expenseauto.core.database.entity.TransactionLinkEntity

@Database(
    entities = [
        RawEventEntity::class,
        PendingTransactionEntity::class,
        TransactionEntity::class,
        TransactionLinkEntity::class,
        CategoryEntity::class,
        AccountEntity::class,
        ReminderStateEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun rawEventDao(): RawEventDao
    abstract fun pendingTransactionDao(): PendingTransactionDao
    abstract fun transactionDao(): TransactionDao
    abstract fun transactionLinkDao(): TransactionLinkDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao
    abstract fun reminderStateDao(): ReminderStateDao
}

package com.example.expenseauto.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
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

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pending_transactions ADD COLUMN account_id TEXT NOT NULL DEFAULT 'primary_account'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pending_transactions ADD COLUMN payment_mode TEXT NOT NULL DEFAULT 'OTHER'"
                )
                db.execSQL(
                    "ALTER TABLE pending_transactions ADD COLUMN reported_balance_paise INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN payment_mode TEXT NOT NULL DEFAULT 'OTHER'"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN reported_balance_paise INTEGER"
                )
            }
        }
    }
}

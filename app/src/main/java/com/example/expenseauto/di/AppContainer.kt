package com.example.expenseauto.di

import android.content.Context
import androidx.room.Room
import com.example.expenseauto.core.database.CreditCardDatabase
import com.example.expenseauto.core.database.ExpenseDatabase
import com.example.expenseauto.core.data.repository.AccountRepository
import com.example.expenseauto.core.data.repository.AccountRepositoryImpl
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.CategoryRepositoryImpl
import com.example.expenseauto.core.data.repository.CreditCardRepository
import com.example.expenseauto.core.data.repository.CreditCardRepositoryImpl
import com.example.expenseauto.core.data.repository.PendingTransactionRepository
import com.example.expenseauto.core.data.repository.PendingTransactionRepositoryImpl
import com.example.expenseauto.core.data.repository.ReminderStateRepository
import com.example.expenseauto.core.data.repository.ReminderStateRepositoryImpl
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.data.repository.TransactionRepositoryImpl

interface AppContainer {
    val database: ExpenseDatabase
    val creditCardDatabase: CreditCardDatabase
    val categoryRepository: CategoryRepository
    val accountRepository: AccountRepository
    val creditCardRepository: CreditCardRepository
    val transactionRepository: TransactionRepository
    val pendingTransactionRepository: PendingTransactionRepository
    val reminderStateRepository: ReminderStateRepository
}

class DefaultAppContainer(private val context: Context) : AppContainer {

    override val database: ExpenseDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            ExpenseDatabase::class.java,
            "expense_auto.db"
        )
            .addMigrations(
                ExpenseDatabase.MIGRATION_1_2,
                ExpenseDatabase.MIGRATION_2_3
            )
            .fallbackToDestructiveMigration()
            .build()
    }

    override val creditCardDatabase: CreditCardDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            CreditCardDatabase::class.java,
            "credit_card_auto.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    override val categoryRepository: CategoryRepository by lazy {
        CategoryRepositoryImpl(database.categoryDao())
    }

    override val accountRepository: AccountRepository by lazy {
        AccountRepositoryImpl(database.accountDao(), context)
    }

    override val creditCardRepository: CreditCardRepository by lazy {
        CreditCardRepositoryImpl(
            creditCardDao = creditCardDatabase.creditCardDao(),
            accountRepository = accountRepository
        )
    }

    override val transactionRepository: TransactionRepository by lazy {
        TransactionRepositoryImpl(
            transactionDao = database.transactionDao(),
            accountDao = database.accountDao(),
            transactionLinkDao = database.transactionLinkDao()
        )
    }

    override val reminderStateRepository: ReminderStateRepository by lazy {
        ReminderStateRepositoryImpl(
            reminderStateDao = database.reminderStateDao(),
            pendingTransactionDao = database.pendingTransactionDao(),
            reminderNotifier = com.example.expenseauto.notification.ReminderNotificationManager(context)
        )
    }

    override val pendingTransactionRepository: PendingTransactionRepository by lazy {
        PendingTransactionRepositoryImpl(
            pendingTransactionDao = database.pendingTransactionDao(),
            transactionDao = database.transactionDao(),
            transactionLinkDao = database.transactionLinkDao(),
            rawEventDao = database.rawEventDao(),
            reminderStateRepository = reminderStateRepository,
            accountRepository = accountRepository,
            creditCardRepository = creditCardRepository
        )
    }
}

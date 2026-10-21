package com.example.expenseauto.core.database.model

import androidx.room.ColumnInfo

/**
 * Result row returned by the single SQL aggregate period query.
 */
data class TransactionPeriodAggregate(
    @ColumnInfo(name = "gross_income") val grossIncome: Long = 0L,
    @ColumnInfo(name = "ordinary_income") val ordinaryIncome: Long = 0L,
    @ColumnInfo(name = "gross_expense") val grossExpense: Long = 0L,
    @ColumnInfo(name = "linked_refunds") val linkedRefunds: Long = 0L,
    @ColumnInfo(name = "adjustments") val adjustments: Long = 0L
)

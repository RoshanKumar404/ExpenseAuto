package com.example.expenseauto.core.model

/**
 * Encapsulates financial calculations for a specified period.
 * All monetary amounts are represented strictly in integer paise.
 */
data class PeriodSummary(
    val openingBalancePaise: Long,
    val grossIncomePaise: Long,
    val ordinaryIncomePaise: Long,
    val grossExpensePaise: Long,
    val netExpensePaise: Long,
    val linkedRefundsPaise: Long,
    val adjustmentsPaise: Long,
    val recordedBalancePaise: Long
)

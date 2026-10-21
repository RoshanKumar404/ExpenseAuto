package com.example.expenseauto.core.model

/**
 * Account domain model (Bank account or Cash ledger).
 */
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalancePaise: Long,
    val hint: String?
)

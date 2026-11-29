package com.example.expenseauto.core.model

object AccountIds {
    const val PRIMARY_BANK = "primary_account"
    const val CREDIT_CARD = "credit_card_account"
}

/**
 * Account domain model (Bank account, Credit Card, or Cash ledger).
 */
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalancePaise: Long,
    val hint: String?
)

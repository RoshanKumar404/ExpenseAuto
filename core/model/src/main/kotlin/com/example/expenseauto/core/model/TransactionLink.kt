package com.example.expenseauto.core.model

/**
 * Links a transaction to a related original transaction (e.g. refund, reversal).
 */
data class TransactionLink(
    val id: String,
    val originalId: String,
    val relatedId: String,
    val kind: LinkKind,
    val amountPaise: Long
)

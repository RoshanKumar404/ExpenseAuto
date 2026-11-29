package com.example.expenseauto.core.model

/**
 * An approved financial transaction in the user's permanent ledger.
 */
data class Transaction(
    val id: String,
    val amountPaise: Long,
    val type: TransactionType,
    val categoryId: String,
    val title: String,
    val merchant: String?,
    val occurredAt: Long,
    val zoneId: String,
    val accountId: String,
    val source: TransactionSource,
    val fromPendingId: String?,
    val deletedAt: Long? = null,
    val paymentMode: PaymentMode = PaymentMode.OTHER,
    val reportedBalancePaise: Long? = null
) {
    val isDeleted: Boolean get() = deletedAt != null
}

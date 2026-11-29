package com.example.expenseauto.core.model

/**
 * A detected transaction waiting in the user's review queue.
 * Room is the single source of truth; this is immutable in domain logic.
 */
data class PendingTransaction(
    val id: String,
    val fingerprint: String,
    val refId: String?,
    val amountPaise: Long,
    val direction: TransactionType,
    val eventType: EventType,
    val merchant: String?,
    val accountHint: String?,
    val occurredAt: Long,
    val categoryId: String?,
    val confidence: Float,
    val needsReview: Boolean,
    val status: PendingStatus = PendingStatus.PENDING,
    val evidenceJson: String,
    val accountId: String = AccountIds.PRIMARY_BANK,
    val paymentMode: PaymentMode = PaymentMode.OTHER,
    val reportedBalancePaise: Long? = null
)

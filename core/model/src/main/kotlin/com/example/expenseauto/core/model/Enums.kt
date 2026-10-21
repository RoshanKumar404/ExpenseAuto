package com.example.expenseauto.core.model

/**
 * Direction or nature of the financial transaction.
 */
enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
    ADJUSTMENT
}

/**
 * Origin of the recorded transaction.
 */
enum class TransactionSource {
    MANUAL,
    NOTIFICATION,
    REVERSAL,
    REFUND
}

/**
 * Status of a candidate transaction awaiting user action in the review queue.
 */
enum class PendingStatus {
    PENDING,
    APPROVED,
    REJECTED
}

/**
 * Classification of an incoming notification or financial SMS event.
 */
enum class EventType {
    DEBIT,
    CREDIT,
    REFUND,
    REVERSAL,
    FAILED,
    BALANCE_ALERT,
    OWN_TRANSFER,
    UNKNOWN
}

/**
 * Lifecycle status of a captured raw notification event.
 */
enum class RawEventStatus {
    NEW,
    PROCESSING,
    DONE,
    FAILED
}

/**
 * Relationship kind between an original transaction and a subsequent modification.
 */
enum class LinkKind {
    REFUND,
    REVERSAL
}

/**
 * Category type classification.
 */
enum class CategoryKind {
    EXPENSE,
    INCOME
}

/**
 * Supported account classification for v1.
 */
enum class AccountType {
    BANK,
    CASH
}

/**
 * States for the pending-review queue reminder notification state machine.
 */
enum class ReminderState {
    ARMED,
    NOTIFIED
}

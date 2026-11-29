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
    REFUND,
    CC_REPAYMENT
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
    CC_REPAYMENT,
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
 * Supported account classification.
 */
enum class AccountType {
    BANK,
    CREDIT_CARD,
    CASH
}

/**
 * States for the pending-review queue reminder notification state machine.
 */
enum class ReminderState {
    ARMED,
    NOTIFIED
}

/**
 * Payment instrument / rail extracted from a financial notification.
 */
enum class PaymentMode(val label: String) {
    UPI("UPI"),
    CREDIT_CARD("Credit Card"),
    DEBIT_CARD("Debit Card"),
    IMPS("IMPS"),
    NEFT("NEFT"),
    RTGS("RTGS"),
    ATM("ATM"),
    NETBANKING("NetBanking"),
    WALLET("Wallet"),
    OTHER("Bank")
}

/**
 * Load-balancer target database chosen by the notification router.
 */
enum class NotificationRoute {
    BANK_DEBIT_DB,
    CREDIT_CARD_DB,
    IGNORE
}

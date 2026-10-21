package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType

object EventClassifier {

    private val FAILED_KEYWORDS = listOf(
        "failed", "declined", "unsuccessful", "could not", "insufficient funds",
        "txn failed", "transaction failed", "payment failed", "reversed due to failure"
    )

    private val BALANCE_ALERT_KEYWORDS = listOf(
        "available balance", "avl bal", "avail bal", "balance is", "bal is", "current balance",
        "minimum balance", "daily limit"
    )

    private val REVERSAL_KEYWORDS = listOf(
        "reversed", "reversal", "autoreversal", "auto-reversal", "debited back", "credited back"
    )

    private val REFUND_KEYWORDS = listOf(
        "refund", "refunded", "cashback", "cash back"
    )

    private val OWN_TRANSFER_KEYWORDS = listOf(
        "self transfer", "own account", "transfer to self", "internal transfer", "a/c transfer",
        "atm withdrawal", "cash withdrawal", "atm wdl", "atm cash", "withdrawn at atm", "withdrawn from atm"
    )

    private val CREDIT_KEYWORDS = listOf(
        "credited", "credit", "received", "deposited", "added to"
    )

    private val DEBIT_KEYWORDS = listOf(
        "debited", "debit", "spent", "paid", "sent to", "withdrawn", "purchase", "charged"
    )

    fun classify(text: String): EventType {
        val lower = text.lowercase()

        // 1. Failed payments take precedence (must not create transaction)
        if (FAILED_KEYWORDS.any { lower.contains(it) }) {
            return EventType.FAILED
        }

        // 2. Reversal and Refund
        if (REVERSAL_KEYWORDS.any { lower.contains(it) }) {
            return EventType.REVERSAL
        }
        if (REFUND_KEYWORDS.any { lower.contains(it) }) {
            return EventType.REFUND
        }

        // 3. Own transfer
        if (OWN_TRANSFER_KEYWORDS.any { lower.contains(it) }) {
            return EventType.OWN_TRANSFER
        }

        // 4. Debit vs Credit
        val hasDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val hasCredit = CREDIT_KEYWORDS.any { lower.contains(it) }

        if (hasDebit && !hasCredit) {
            return EventType.DEBIT
        }
        if (hasCredit && !hasDebit) {
            return EventType.CREDIT
        }

        // 5. Balance alert only (no explicit debit/credit)
        if (BALANCE_ALERT_KEYWORDS.any { lower.contains(it) } && !hasDebit && !hasCredit) {
            return EventType.BALANCE_ALERT
        }

        if (hasDebit && hasCredit) {
            // Context heuristic: if "debited" appears before "credited back", it's reversal/debit
            val debitIdx = DEBIT_KEYWORDS.minOfOrNull { lower.indexOf(it).takeIf { idx -> idx >= 0 } ?: Int.MAX_VALUE } ?: Int.MAX_VALUE
            val creditIdx = CREDIT_KEYWORDS.minOfOrNull { lower.indexOf(it).takeIf { idx -> idx >= 0 } ?: Int.MAX_VALUE } ?: Int.MAX_VALUE
            return if (debitIdx < creditIdx) EventType.DEBIT else EventType.CREDIT
        }

        return EventType.UNKNOWN
    }
}

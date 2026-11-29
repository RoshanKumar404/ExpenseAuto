package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType

object EventClassifier {

    private val FAILED_KEYWORDS = listOf(
        "failed", "declined", "unsuccessful", "could not", "insufficient funds",
        "txn failed", "transaction failed", "payment failed", "reversed due to failure"
    )

    private val BALANCE_ALERT_KEYWORDS = listOf(
        "available balance", "avl bal", "avail bal", "clear bal", "closing bal",
        "current balance", "total balance", "tot bal", "a/c bal", "balance is", "bal is",
        "minimum balance", "daily limit", "updated balance",
        "avl limit", "avail limit", "available limit", "available credit limit", "avl cr limit"
    )

    private val BALANCE_PREFIX_ALERT_REGEX = Regex(
        "(?i)\\b(?:bal|balance|avl\\.?\\s*limit|avail(?:able)?\\s*limit)\\s+(?:rs\\.?|inr|₹)"
    )

    private val CREDIT_CARD_REGEX = Regex(
        "(?i)(?:credit\\s*card|creditcard|cr\\.?\\s*card|\\bcc\\s*[x*\\d]{2,6}|card\\s*ending\\s*\\d{3,4}|avl\\.?\\s*limit|avail(?:able)?\\s*(?:credit\\s*)?limit|avl\\.?\\s*cr\\.?\\s*limit)"
    )

    private val CC_REPAYMENT_KEYWORDS = listOf(
        "payment received", "thank you for paying", "towards your credit card",
        "towards creditcard", "towards canarabank creditcard", "towards card",
        "credit card payment", "creditcard payment", "cc payment", "card bill payment",
        "bill payment received", "repayment"
    )

    private val CC_REPAYMENT_REGEX = Regex(
        "(?i)(?:payment\\s+(?:of\\s+)?(?:rs\\.?|inr|₹)?\\s*[\\d,.]+\\s+(?:received|credited|made|towards)|credited\\s+to\\s+(?:your\\s+)?(?:credit\\s*card|creditcard)|towards\\s+(?:your\\s+)?[^.;\\n]{0,30}(?:credit\\s*card|creditcard))"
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

    private val DEBIT_ABBREV_REGEX = Regex(
        "(?i)(?:\\bdr\\.?\\s*(?:rs\\.?|inr|₹|amt|by|of|for|on|\\d)|\\b(?:a/c|acct|account)\\s*[x*\\d]+\\s+dr\\.?\\b)"
    )

    private val CREDIT_ABBREV_REGEX = Regex(
        "(?i)(?:\\bcr\\.?\\s*(?:rs\\.?|inr|₹|amt|by|of|for|on|\\d)|\\b(?:a/c|acct|account)\\s*[x*\\d]+\\s+cr\\.?\\b)"
    )

    private val BANK_ACCOUNT_DEBIT_REGEX = Regex(
        "(?i)(?:debited\\s+from\\s+(?:a/c|acct|account)|(?:a/c|acct|account)\\s*[x*\\d]+\\s+dr\\.?\\b)"
    )

    private val PROMOTIONAL_KEYWORDS = listOf(
        "% off", "get up to", "get flat", "extra cashback", "cashback offer",
        "use code", "promocode", "promo code", "discount on", "buy 1 get",
        "valid till", "delivered quick", "cashback*", "congratulations",
        "you won", "claim your prize", "pre-approved", "loan approved", "apply now"
    )

    private val OTP_KEYWORDS = listOf(
        "one time password", "verification code", "security code", "do not share"
    )
    private val OTP_WORD_REGEX = Regex("(?i)\\botp\\b")
    private val COMPLETED_TXN_VERB_REGEX = Regex(
        "(?i)\\b(?:debited|credited|spent|withdrawn|refunded|reversed)\\b"
    )

    private val EXPLICIT_TRANSACTION_VERBS = listOf(
        "debited from", "debited by", "credited to", "credited with", "refund of",
        "refunded", "reversal of", "reversed", "paid rs", "spent rs", "received rs",
        "withdrawn from", "dr. inr", "dr inr", "cr. inr", "cr inr", "payment received"
    )

    fun isCreditCardContext(text: String): Boolean {
        return CREDIT_CARD_REGEX.containsMatchIn(text) && !BANK_ACCOUNT_DEBIT_REGEX.containsMatchIn(text)
    }

    fun classify(text: String): EventType {
        val lower = text.lowercase()
        val lowerForDirection = lower
            .replace("credit card", " ")
            .replace("creditcard", " ")
            .replace("credit limit", " ")
            .replace("debit card", " ")
            .replace("debitcard", " ")

        // 0. OTP / verification codes & promotional offers skip queue unless an explicit completed txn verb is present
        val isOtpMessage = (OTP_WORD_REGEX.containsMatchIn(lower) || OTP_KEYWORDS.any { lower.contains(it) }) &&
            !COMPLETED_TXN_VERB_REGEX.containsMatchIn(lower)
        if (isOtpMessage) {
            return EventType.UNKNOWN
        }

        val isPromotional = PROMOTIONAL_KEYWORDS.any { lower.contains(it) }
        val hasExplicitTransactionVerb = EXPLICIT_TRANSACTION_VERBS.any { lower.contains(it) }
        if (isPromotional && !hasExplicitTransactionVerb) {
            return EventType.UNKNOWN
        }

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

        // 3. Credit Card Repayment (payment credited/received towards a credit card)
        val isCcContext = isCreditCardContext(text)
        if (isCcContext && (CC_REPAYMENT_KEYWORDS.any { lower.contains(it) } || CC_REPAYMENT_REGEX.containsMatchIn(lower))) {
            return EventType.CC_REPAYMENT
        }

        // 4. Own transfer
        if (OWN_TRANSFER_KEYWORDS.any { lower.contains(it) }) {
            return EventType.OWN_TRANSFER
        }

        // 5. Debit vs Credit (including Dr. / Cr. banking abbreviations)
        val hasDebit = DEBIT_KEYWORDS.any { lowerForDirection.contains(it) } ||
            DEBIT_ABBREV_REGEX.containsMatchIn(lowerForDirection)
        val hasCredit = CREDIT_KEYWORDS.any { lowerForDirection.contains(it) } ||
            CREDIT_ABBREV_REGEX.containsMatchIn(lowerForDirection)

        if (hasDebit && !hasCredit) {
            return EventType.DEBIT
        }
        if (hasCredit && !hasDebit) {
            return if (isCcContext) EventType.CC_REPAYMENT else EventType.CREDIT
        }

        // 6. Balance or Limit alert only (no explicit debit/credit)
        if (!hasDebit && !hasCredit &&
            (BALANCE_ALERT_KEYWORDS.any { lower.contains(it) } || BALANCE_PREFIX_ALERT_REGEX.containsMatchIn(lower))
        ) {
            return EventType.BALANCE_ALERT
        }

        if (hasDebit && hasCredit) {
            val keywordDebitIdx = DEBIT_KEYWORDS.minOfOrNull { lowerForDirection.indexOf(it).takeIf { idx -> idx >= 0 } ?: Int.MAX_VALUE } ?: Int.MAX_VALUE
            val abbrevDebitIdx = DEBIT_ABBREV_REGEX.find(lowerForDirection)?.range?.first ?: Int.MAX_VALUE
            val debitIdx = minOf(keywordDebitIdx, abbrevDebitIdx)

            val keywordCreditIdx = CREDIT_KEYWORDS.minOfOrNull { lowerForDirection.indexOf(it).takeIf { idx -> idx >= 0 } ?: Int.MAX_VALUE } ?: Int.MAX_VALUE
            val abbrevCreditIdx = CREDIT_ABBREV_REGEX.find(lowerForDirection)?.range?.first ?: Int.MAX_VALUE
            val creditIdx = minOf(keywordCreditIdx, abbrevCreditIdx)

            return if (debitIdx < creditIdx) EventType.DEBIT else EventType.CREDIT
        }

        return EventType.UNKNOWN
    }
}

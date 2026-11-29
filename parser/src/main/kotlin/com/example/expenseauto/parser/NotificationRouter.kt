package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.NotificationRoute
import com.example.expenseauto.core.model.PaymentMode

/**
 * Load-balancer / dispatcher for normalized bank and card notifications.
 *
 * Inspects message content and event classification to route credit-card events to the
 * dedicated credit card database (`CREDIT_CARD_DB`), standard bank/debit/UPI/transfer events
 * to the bank & debit database (`BANK_DEBIT_DB`), and non-financial noise to `IGNORE`.
 */
object NotificationRouter {

    private val UPI_MODE_REGEX = Regex("(?i)(?:\\bUPI\\b|upi\\s*[:/\\-]|@[a-z0-9]{2,})")
    private val ATM_MODE_REGEX = Regex("(?i)(?:\\bATM\\b|cash\\s*(?:wdl|withdrawal)|withdrawn\\s+(?:at|from)\\s+atm)")
    private val DEBIT_CARD_MODE_REGEX = Regex("(?i)(?:\\bdebit\\s*card\\b|\\bdebitcard\\b|\\bdc\\s*[x*\\d]{2,6}|\\bpos\\b|\\becom\\b)")
    private val IMPS_MODE_REGEX = Regex("(?i)\\bIMPS\\b")
    private val NEFT_MODE_REGEX = Regex("(?i)\\bNEFT\\b")
    private val RTGS_MODE_REGEX = Regex("(?i)\\bRTGS\\b")
    private val NETBANKING_MODE_REGEX = Regex("(?i)(?:\\bnet\\s*banking\\b|\\bnetbanking\\b|\\binb\\b)")
    private val WALLET_MODE_REGEX = Regex("(?i)(?:\\bwallet\\b|\\bfastag\\b|\\bpaytm\\b|\\bphonepe\\b|\\bgpay\\b)")

    fun decideRoute(normalizedText: String, eventType: EventType): NotificationRoute {
        if (eventType == EventType.UNKNOWN || eventType == EventType.FAILED) {
            return NotificationRoute.IGNORE
        }
        return if (EventClassifier.isCreditCardContext(normalizedText) || eventType == EventType.CC_REPAYMENT) {
            NotificationRoute.CREDIT_CARD_DB
        } else {
            NotificationRoute.BANK_DEBIT_DB
        }
    }

    fun detectPaymentMode(normalizedText: String, route: NotificationRoute): PaymentMode {
        if (route == NotificationRoute.CREDIT_CARD_DB) {
            return PaymentMode.CREDIT_CARD
        }
        return when {
            UPI_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.UPI
            ATM_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.ATM
            DEBIT_CARD_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.DEBIT_CARD
            IMPS_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.IMPS
            NEFT_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.NEFT
            RTGS_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.RTGS
            NETBANKING_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.NETBANKING
            WALLET_MODE_REGEX.containsMatchIn(normalizedText) -> PaymentMode.WALLET
            else -> PaymentMode.OTHER
        }
    }
}

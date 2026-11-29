package com.example.expenseauto.core.model

/**
 * Output of the pure Kotlin parser engine.
 */
data class ParsedEvent(
    val type: EventType,
    val amountPaise: Long,
    val refId: String?,
    val merchant: String?,
    val accountHint: String?,
    val occurredAt: Long,
    val confidence: Float,
    val rawTextSafeExcerpt: String,
    val availableBalancePaise: Long? = null,
    val availableCreditLimitPaise: Long? = null,
    val isCreditCard: Boolean = false,
    val paymentMode: PaymentMode = PaymentMode.OTHER,
    val route: NotificationRoute = NotificationRoute.IGNORE
)

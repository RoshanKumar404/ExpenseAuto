package com.example.expenseauto.core.model

/**
 * Domain representation of an incoming raw notification event before background parsing.
 */
data class RawEvent(
    val id: String,
    val packageName: String,
    val postTime: Long,
    val textEncrypted: String,
    val contentHash: String,
    val status: RawEventStatus = RawEventStatus.NEW,
    val attempts: Int = 0
)

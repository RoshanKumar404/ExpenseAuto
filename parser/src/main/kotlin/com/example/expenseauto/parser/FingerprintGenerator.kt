package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import java.security.MessageDigest

object FingerprintGenerator {

    private const val FIVE_MINUTES_MILLIS = 5 * 60 * 1000L

    /**
     * Computes a deterministic deduplication fingerprint string.
     * Strong match: refId present (e.g., UTR / UPI reference number).
     * Weak match fallback: accountHint + eventType + amountPaise + merchantToken + 5-minute time bucket.
     */
    fun computeFingerprint(
        refId: String?,
        accountHint: String?,
        eventType: EventType,
        amountPaise: Long,
        merchant: String?,
        timestampMillis: Long,
        timeBucketOffset: Long = 0 // 0 for exact bucket, -1 for previous bucket, +1 for next bucket
    ): String {
        val cleanRef = refId?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanRef != null) {
            return "REF:${eventType.name}:$cleanRef"
        }

        // Time bucket in 5-minute windows
        val bucketIndex = (timestampMillis / FIVE_MINUTES_MILLIS) + timeBucketOffset
        val normAccount = accountHint?.lowercase()?.trim() ?: "noacc"
        val normMerchant = merchant?.lowercase()?.trim()?.take(15) ?: "nomerchant"

        val rawFingerprint = "WEAK|$normAccount|${eventType.name}|$amountPaise|$normMerchant|$bucketIndex"
        return sha256(rawFingerprint)
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.ParsedEvent
import com.example.expenseauto.core.model.PendingTransaction
import kotlin.math.abs

enum class DedupMatchResult {
    MERGE,              // Strong match or high-confidence weak match -> merge candidate
    POSSIBLE_DUPLICATE, // Grey zone (0.35 <= score < 0.7) -> keep both, flag for user review
    DISTINCT            // Different payment -> create separate record
}

object DeduplicationEngine {
    const val FIVE_MINUTES_MILLIS = 5 * 60 * 1000L

    /**
     * Evaluates a newly parsed event against an existing pending transaction.
     */
    fun evaluateMatch(
        newEvent: ParsedEvent,
        existing: PendingTransaction
    ): DedupMatchResult {
        // Event type must match for deduplication merge (e.g. DEBIT vs REVERSAL are distinct lifecycle events)
        if (newEvent.type != existing.eventType) {
            return DedupMatchResult.DISTINCT
        }

        // 1. Strong match: Matching reference ID (UTR / UPI ref)
        val newRef = newEvent.refId
        val existRef = existing.refId
        if (!newRef.isNullOrBlank() && !existRef.isNullOrBlank()) {
            return if (newRef.trim().equals(existRef.trim(), ignoreCase = true)) {
                DedupMatchResult.MERGE
            } else {
                DedupMatchResult.DISTINCT
            }
        }

        // Amount must match strictly
        if (newEvent.amountPaise != existing.amountPaise) {
            return DedupMatchResult.DISTINCT
        }

        // Time difference must be within 5 minutes
        val timeDelta = abs(newEvent.occurredAt - existing.occurredAt)
        if (timeDelta > FIVE_MINUTES_MILLIS) {
            return DedupMatchResult.DISTINCT
        }

        // Account hint check: if both present, they must match
        val newAcc = newEvent.accountHint
        val existAcc = existing.accountHint
        if (!newAcc.isNullOrBlank() && !existAcc.isNullOrBlank()) {
            if (newAcc.trim() != existAcc.trim()) {
                return DedupMatchResult.DISTINCT
            }
        }

        // Calculate merchant token similarity
        val similarity = calculateMerchantSimilarity(newEvent.merchant, existing.merchant)

        return when {
            similarity >= 0.7f -> DedupMatchResult.MERGE
            similarity >= 0.35f -> DedupMatchResult.POSSIBLE_DUPLICATE
            else -> DedupMatchResult.DISTINCT
        }
    }

    /**
     * Computes token similarity between two merchant strings.
     * Handles containment ("Swiggy" in "Swiggy Bangalore") and Jaccard token overlap.
     */
    fun calculateMerchantSimilarity(merchantA: String?, merchantB: String?): Float {
        val a = cleanMerchant(merchantA)
        val b = cleanMerchant(merchantB)

        if (a.isEmpty() && b.isEmpty()) return 0.5f // Neutral if neither has merchant
        if (a.isEmpty() || b.isEmpty()) return 0.4f // One side missing

        if (a == b) return 1.0f
        if (a.contains(b) || b.contains(a)) return 0.85f

        val tokensA = a.split(Regex("[\\s_\\-\\.]+")).filter { it.length > 2 }.toSet()
        val tokensB = b.split(Regex("[\\s_\\-\\.]+")).filter { it.length > 2 }.toSet()

        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.4f

        val intersection = tokensA.intersect(tokensB).size
        val union = tokensA.union(tokensB).size

        return intersection.toFloat() / union.toFloat()
    }

    private fun cleanMerchant(name: String?): String {
        if (name == null) return ""
        return name.lowercase()
            .replace(Regex("(?i)\\b(pvt|ltd|limited|private|upi|vpa|pay|merchant|store|shop)\\b"), "")
            .trim()
    }
}

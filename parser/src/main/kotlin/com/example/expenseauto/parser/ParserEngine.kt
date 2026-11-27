package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.ParsedEvent
import kotlin.math.roundToLong

object ParserEngine {

    private val CURRENCY_AMOUNT_REGEX = Regex(
        "(?i)(?:Rs\\.?|INR|₹|Amt\\.?|Amount)[:\\.-]?\\s*(\\d+(?:\\.\\d{1,2})?)(?:/-)?|(\\d+(?:\\.\\d{1,2})?)\\s*(?:Rs\\.?|INR|₹|/-)"
    )

    private val BALANCE_KEYWORDS = listOf(
        "bal", "balance", "avl bal", "avail bal", "available balance", "tot bal", "limit"
    )

    private val GENERIC_REF_REGEX = Regex("(?i)(?:Ref|UTR|Txn\\s*ID|Txn\\s*No)[:\\.-]?\\s*([a-zA-Z0-9]{10,16})|UPI/(\\d{12})")
    private val GENERIC_ACCOUNT_REGEX = Regex("(?i)(?:a/c|acct|account|card)\\s*(?:no\\.|number)?\\s*[X\\*]*(\\d{3,4})")

    /**
     * Parses a raw notification message into a structured [ParsedEvent].
     */
    fun parse(
        packageName: String?,
        title: String?,
        text: String,
        timestampMillis: Long,
        activeBankIds: Set<String>? = null,
        customRules: List<BankRule> = emptyList()
    ): ParsedEvent {
        val fullRaw = buildString {
            if (!title.isNullOrBlank()) append(title).append(" ")
            append(text)
        }

        val normalized = TextNormalizer.normalize(fullRaw)
        val textNoCommas = TextNormalizer.removeIndianNumberCommas(normalized)

        val eventType = EventClassifier.classify(textNoCommas)

        // Find matching bank rule among user's active bank rules
        val activeRules = KnownBankRules.getActiveRules(activeBankIds, customRules)
        val rule = activeRules.firstOrNull { r ->
            (packageName != null && r.packageNames.contains(packageName)) ||
                    r.senderPatterns.any { pattern -> title?.contains(pattern, ignoreCase = true) == true || text.contains(pattern, ignoreCase = true) }
        }

        val amountPaise = extractAmountPaise(textNoCommas)
        val refId = extractRefId(textNoCommas, rule)
        val accountHint = extractAccountHint(textNoCommas, rule)
        val merchant = extractMerchant(textNoCommas, rule)

        val confidence = calculateConfidence(
            eventType = eventType,
            amountPaise = amountPaise,
            refId = refId,
            accountHint = accountHint,
            hasMatchingRule = rule != null
        )

        val safeExcerpt = normalized.take(100)

        return ParsedEvent(
            type = eventType,
            amountPaise = amountPaise,
            refId = refId,
            merchant = merchant,
            accountHint = accountHint,
            occurredAt = timestampMillis,
            confidence = confidence.toFloat(),
            rawTextSafeExcerpt = safeExcerpt
        )
    }

    /**
     * Extracts amount in paise (Long). Ensures balance amounts are skipped.
     */
    fun extractAmountPaise(text: String): Long {
        val matches = CURRENCY_AMOUNT_REGEX.findAll(text).toList()

        for (match in matches) {
            val startIdx = maxOf(0, match.range.first - 25)
            val endIdx = minOf(text.length, match.range.last + 25)
            val surroundingContext = text.substring(startIdx, endIdx).lowercase()

            // Skip if match is part of balance context (unless preceded immediately by "debited by" or similar)
            val isBalanceContext = BALANCE_KEYWORDS.any { surroundingContext.contains(it) }
            val isExplicitTransactionContext = surroundingContext.contains("debited") ||
                    surroundingContext.contains("credited") ||
                    surroundingContext.contains("paid") ||
                    surroundingContext.contains("spent") ||
                    surroundingContext.contains("received") ||
                    surroundingContext.contains("withdrawn")

            if (isBalanceContext && !isExplicitTransactionContext) {
                continue
            }

            val amountStr = match.groupValues[1].ifEmpty { match.groupValues[2] }
            val amountDouble = amountStr.toDoubleOrNull()
            if (amountDouble != null && amountDouble > 0) {
                return (amountDouble * 100.0).roundToLong()
            }
        }

        // Fallback: search for numbers after debit/credit keywords
        val keywordRegex = Regex("(?i)(?:debited|credited|paid|spent|received|withdrawn)\\s+(?:by|for|of)?\\s*(?:Rs\\.?|INR|₹|Amt\\.?)?\\s*(\\d+(?:\\.\\d{1,2})?)(?:/-)?")
        val keywordMatch = keywordRegex.find(text)
        if (keywordMatch != null) {
            val amountDouble = keywordMatch.groupValues[1].toDoubleOrNull()
            if (amountDouble != null && amountDouble > 0) {
                return (amountDouble * 100.0).roundToLong()
            }
        }

        return 0L
    }

    private fun extractRefId(text: String, rule: BankRule?): String? {
        rule?.refIdRegexes?.forEach { regex ->
            val m = regex.find(text)
            if (m != null) {
                val ref = m.groupValues[1]
                if (ref.isNotBlank()) return ref.trim()
            }
        }

        val genMatch = GENERIC_REF_REGEX.find(text)
        if (genMatch != null) {
            val ref = genMatch.groupValues[1].ifEmpty { genMatch.groupValues[2] }
            if (ref.isNotBlank()) return ref.trim()
        }

        return null
    }

    private fun extractAccountHint(text: String, rule: BankRule?): String? {
        rule?.accountHintRegexes?.forEach { regex ->
            val m = regex.find(text)
            if (m != null) {
                val hint = m.groupValues[1]
                if (hint.isNotBlank()) return hint.trim()
            }
        }

        val genMatch = GENERIC_ACCOUNT_REGEX.find(text)
        if (genMatch != null) {
            val hint = genMatch.groupValues[1]
            if (hint.isNotBlank()) return hint.trim()
        }

        return null
    }

    private fun extractMerchant(text: String, rule: BankRule?): String? {
        rule?.merchantRegexes?.forEach { regex ->
            val m = regex.find(text)
            if (m != null) {
                val rawMerchant = m.groupValues[1]
                val cleaned = TextNormalizer.cleanMerchant(rawMerchant)
                if (cleaned != null) return cleaned
            }
        }

        // Generic merchant extractors
        val genericMerchantRegex = Regex("(?i)(?:to|at|from|vpa|paid to)\\s+([a-zA-Z0-9_\\-\\s\\.\\@]{3,25})")
        val match = genericMerchantRegex.find(text)
        if (match != null) {
            val raw = match.groupValues[1]
            val cleaned = TextNormalizer.cleanMerchant(raw)
            if (cleaned != null) return cleaned
        }

        return null
    }

    private fun calculateConfidence(
        eventType: EventType,
        amountPaise: Long,
        refId: String?,
        accountHint: String?,
        hasMatchingRule: Boolean
    ): Double {
        if (eventType == EventType.UNKNOWN || amountPaise <= 0) {
            return 0.3
        }

        if (eventType == EventType.FAILED || eventType == EventType.BALANCE_ALERT) {
            return 1.0
        }

        var score = 0.5
        if (hasMatchingRule) score += 0.2
        if (refId != null) score += 0.15
        if (accountHint != null) score += 0.1

        return score.coerceIn(0.0, 1.0)
    }
}

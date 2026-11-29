package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.ParsedEvent
import kotlin.math.roundToLong

object ParserEngine {

    // ₹100 Crore upper sanity bound in paise to prevent integer/double overflow from adversarial text
    const val MAX_VALID_PAISE = 100_000_000_00L

    private val CURRENCY_AMOUNT_REGEX = Regex(
        "(?i)(?:Rs\\.?|INR|₹|Amt\\.?|Amount)[:\\.-]?\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))(?:/-)?|(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))\\s*(?:Rs\\.?|INR|₹|/-)"
    )

    private val BALANCE_PREFIX_REGEX = Regex(
        "(?i)(?:avl\\.?\\s*bal(?:ance)?|avail(?:able)?\\s*bal(?:ance)?|clear(?:ed)?\\s*bal(?:ance)?|closing\\s*bal(?:ance)?|current\\s*bal(?:ance)?|tot(?:al)?(?:\\s+avl\\.?)?\\s*bal(?:ance)?|ledger\\s*bal(?:ance)?|updated\\s*bal(?:ance)?|remaining\\s*bal(?:ance)?|a/c\\s*bal(?:ance)?|\\bbal(?:ance)?\\s*(?:is|:|-|(?=(?:Rs\\.?|INR|₹)))|avl\\.?\\s*limit|avail(?:able)?\\s*limit|minimum\\s*balance|credit\\s*limit|daily\\s*limit)\\s*(?:for\\s+(?:a/c|acct|account)\\s*[x*\\d]+\\s*(?:is|:)?\\s*)?(?:is|of|:|=|-)?\\s*(?:Rs\\.?|INR|₹)?\\s*$"
    )

    private val AVAILABLE_BALANCE_REGEXES = listOf(
        // Pass 1: Balance phrase followed by an explicit currency-tagged amount (handles dates/account numbers in between)
        Regex(
            "(?i)(?:avl\\.?\\s*bal(?:ance)?|avail(?:able)?\\s*bal(?:ance)?|clear(?:ed)?\\s*bal(?:ance)?|closing\\s*bal(?:ance)?|current\\s*bal(?:ance)?|tot(?:al)?(?:\\s+avl\\.?)?\\s*bal(?:ance)?|ledger\\s*bal(?:ance)?|updated\\s*bal(?:ance)?|remaining\\s*bal(?:ance)?|a/c\\s*bal(?:ance)?|\\bbal(?:ance)?)(?:[^.;\\n]{0,48}?)?(?:Rs\\.?|INR|₹)\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))(?:/-)?"
        ),
        // Pass 2: Balance phrase followed by number + currency suffix (e.g. "Avl Bal 15000.00 INR")
        Regex(
            "(?i)(?:avl\\.?\\s*bal(?:ance)?|avail(?:able)?\\s*bal(?:ance)?|clear(?:ed)?\\s*bal(?:ance)?|closing\\s*bal(?:ance)?|current\\s*bal(?:ance)?|tot(?:al)?(?:\\s+avl\\.?)?\\s*bal(?:ance)?|ledger\\s*bal(?:ance)?|updated\\s*bal(?:ance)?|remaining\\s*bal(?:ance)?|a/c\\s*bal(?:ance)?|\\bbal(?:ance)?)\\s*(?:is|of|:|=|-)?\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))\\s*(?:Rs\\.?|INR|₹|/-)"
        ),
        // Pass 3: Bare number immediately following "Avl Bal is/:" with no intervening date/account text
        Regex(
            "(?i)(?:avl\\.?\\s*bal(?:ance)?|avail(?:able)?\\s*bal(?:ance)?|clear(?:ed)?\\s*bal(?:ance)?|closing\\s*bal(?:ance)?|current\\s*bal(?:ance)?|tot(?:al)?(?:\\s+avl\\.?)?\\s*bal(?:ance)?)\\s*(?:is|:|=|-)\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))(?:\\s*(?:Cr|Dr))?(?=$|[\\s.,;])"
        )
    )

    private val AVAILABLE_CREDIT_LIMIT_REGEXES = listOf(
        Regex(
            "(?i)(?:avl\\.?\\s*(?:cr\\.?\\s*)?limit|avail(?:able)?\\s*(?:credit\\s*)?limit|credit\\s*limit\\s*remaining|remaining\\s*(?:credit\\s*)?limit)(?:[^.;\\n]{0,36}?)?(?:Rs\\.?|INR|₹)\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))(?:/-)?"
        ),
        Regex(
            "(?i)(?:avl\\.?\\s*(?:cr\\.?\\s*)?limit|avail(?:able)?\\s*(?:credit\\s*)?limit)\\s*(?:is|of|:|=|-)?\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))\\s*(?:Rs\\.?|INR|₹|/-)"
        ),
        Regex(
            "(?i)(?:avl\\.?\\s*(?:cr\\.?\\s*)?limit|avail(?:able)?\\s*(?:credit\\s*)?limit)\\s*(?:is|:|=|-)\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))(?=$|[\\s.,;])"
        )
    )

    private val NON_AVAILABLE_BALANCE_CONTEXT = Regex(
        "(?i)\\b(?:minimum\\s+balance|min\\s+bal|required\\s+balance|daily\\s+limit|credit\\s+limit|card\\s+limit|avl\\.?\\s*limit|avail(?:able)?\\s*limit)\\b"
    )

    private val TRANSACTION_VERB_REGEX = Regex(
        "(?i)(?:\\b(?:debited|credited|paid|spent|received|withdrawn|refund|reversed|purchase|charged)\\b|\\b(?:dr|cr)\\.?\\s*(?:rs\\.?|inr|₹))"
    )

    private val GENERIC_REF_REGEX = Regex(
        "(?i)(?:Ref|UTR|Txn\\s*ID|Txn\\s*No)[:\\.-]?\\s*([a-zA-Z0-9]{10,16})|UPI\\s*[:\\./-]\\s*(\\d{12})"
    )
    private val GENERIC_ACCOUNT_REGEX = Regex(
        "(?i)(?:a/c|acct|account|credit\\s*card|creditcard|debit\\s*card|card)\\s*(?:no\\.|number)?\\s*[X\\*]*(\\d{3,4})"
    )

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
            if (!title.isNullOrBlank()) append(title.take(200)).append(" ")
            append(text.take(TextNormalizer.MAX_INPUT_LENGTH))
        }

        val normalized = TextNormalizer.normalize(fullRaw)
        val textNoCommas = TextNormalizer.removeIndianNumberCommas(normalized)

        val eventType = EventClassifier.classify(textNoCommas)
        val route = NotificationRouter.decideRoute(textNoCommas, eventType)
        val isCreditCard = route == com.example.expenseauto.core.model.NotificationRoute.CREDIT_CARD_DB ||
            EventClassifier.isCreditCardContext(textNoCommas)
        val paymentMode = NotificationRouter.detectPaymentMode(textNoCommas, route)

        val activeRules = KnownBankRules.getActiveRules(activeBankIds, customRules)
        val rule = activeRules.firstOrNull { r ->
            (packageName != null && r.packageNames.contains(packageName)) ||
                r.senderPatterns.any { pattern ->
                    (!title.isNullOrBlank() && title.contains(pattern, ignoreCase = true)) ||
                        textNoCommas.contains(pattern, ignoreCase = true)
                }
        }

        val amountPaise = if (eventType == EventType.BALANCE_ALERT || eventType == EventType.UNKNOWN) {
            0L
        } else {
            extractAmountPaise(textNoCommas)
        }
        val availableBalancePaise = if (eventType == EventType.UNKNOWN || isCreditCard) {
            null
        } else {
            extractAvailableBalancePaise(textNoCommas)
        }
        val availableCreditLimitPaise = if (eventType == EventType.UNKNOWN) {
            null
        } else {
            extractAvailableCreditLimitPaise(textNoCommas)
        }
        val refId = extractRefId(textNoCommas, rule)
        val accountHint = extractAccountHint(textNoCommas, rule)
        val merchant = extractMerchant(textNoCommas, rule)

        val confidence = calculateConfidence(
            eventType = eventType,
            amountPaise = amountPaise,
            availableBalancePaise = availableBalancePaise,
            availableCreditLimitPaise = availableCreditLimitPaise,
            refId = refId,
            accountHint = accountHint,
            hasMatchingRule = rule != null
        )

        val safeExcerpt = normalized.take(120)

        return ParsedEvent(
            type = eventType,
            amountPaise = amountPaise,
            refId = refId,
            merchant = merchant,
            accountHint = accountHint,
            occurredAt = timestampMillis,
            confidence = confidence.toFloat(),
            rawTextSafeExcerpt = safeExcerpt,
            availableBalancePaise = availableBalancePaise,
            availableCreditLimitPaise = availableCreditLimitPaise,
            isCreditCard = isCreditCard,
            paymentMode = paymentMode,
            route = route
        )
    }

    /**
     * Extracts the reported available bank balance in paise (Long?), or null if not present.
     */
    fun extractAvailableBalancePaise(text: String): Long? {
        for (regex in AVAILABLE_BALANCE_REGEXES) {
            for (match in regex.findAll(text)) {
                val contextStart = maxOf(0, match.range.first - 24)
                val contextWindow = text.substring(contextStart, minOf(text.length, match.range.last + 12))
                if (NON_AVAILABLE_BALANCE_CONTEXT.containsMatchIn(contextWindow)) {
                    continue
                }
                val paise = parseBoundedPaise(match.groupValues[1], allowZero = true)
                if (paise != null) {
                    return paise
                }
            }
        }
        return null
    }

    /**
     * Extracts the reported available credit card limit in paise (Long?), or null if not present.
     */
    fun extractAvailableCreditLimitPaise(text: String): Long? {
        for (regex in AVAILABLE_CREDIT_LIMIT_REGEXES) {
            for (match in regex.findAll(text)) {
                val paise = parseBoundedPaise(match.groupValues[1], allowZero = true)
                if (paise != null) {
                    return paise
                }
            }
        }
        return null
    }

    /**
     * Extracts transaction amount in paise (Long). Strictly skips available-balance amounts.
     */
    fun extractAmountPaise(text: String): Long {
        val matches = CURRENCY_AMOUNT_REGEX.findAll(text).toList()

        for (match in matches) {
            val clauseStart = findClauseStart(text, match.range.first)
            val prefixInClause = text.substring(clauseStart, match.range.first)

            // Skip if this amount immediately follows a balance keyword in the same clause
            // without a transaction verb between the balance keyword and the number.
            if (BALANCE_PREFIX_REGEX.containsMatchIn(prefixInClause)) {
                continue
            }

            val suffixStart = match.range.last + 1
            val suffixEnd = minOf(text.length, suffixStart + 18)
            val suffix = text.substring(suffixStart, suffixEnd).lowercase()
            if (suffix.startsWith(" bal") || suffix.startsWith(" avl") || suffix.startsWith(" available balance")) {
                if (!TRANSACTION_VERB_REGEX.containsMatchIn(prefixInClause)) {
                    continue
                }
            }

            val amountStr = match.groupValues[1].ifEmpty { match.groupValues[2] }
            val paise = parseBoundedPaise(amountStr, allowZero = false)
            if (paise != null) {
                return paise
            }
        }

        val keywordRegex = Regex(
            "(?i)(?:debited|credited|paid|spent|received|withdrawn)\\s+(?:by|for|of)?\\s*(?:Rs\\.?|INR|₹|Amt\\.?)?\\s*(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))(?:/-)?"
        )
        val keywordMatch = keywordRegex.find(text)
        if (keywordMatch != null) {
            val paise = parseBoundedPaise(keywordMatch.groupValues[1], allowZero = false)
            if (paise != null) {
                return paise
            }
        }

        val amountBeforeVerbRegex = Regex(
            "(?i)(?:^|[\\s;])(?<![\\d.])(\\d+(?:\\.\\d{1,2})?)(?!(?:\\d|\\.\\d))\\s+(?:debited|credited|paid|spent|received|withdrawn)\\b"
        )
        val beforeVerbMatch = amountBeforeVerbRegex.find(text)
        if (beforeVerbMatch != null) {
            val paise = parseBoundedPaise(beforeVerbMatch.groupValues[1], allowZero = false)
            if (paise != null) {
                return paise
            }
        }

        return 0L
    }

    private fun findClauseStart(text: String, index: Int): Int {
        val searchLimit = maxOf(0, index - 64)
        for (i in index - 1 downTo searchLimit) {
            val ch = text[i]
            if (ch == ';' || ch == '\n' || (ch == '.' && (i + 1 >= text.length || text[i + 1] == ' '))) {
                return i + 1
            }
        }
        return searchLimit
    }

    private fun parseBoundedPaise(raw: String, allowZero: Boolean): Long? {
        if (raw.isBlank()) return null
        val parsed = raw.toDoubleOrNull() ?: return null
        if (!parsed.isFinite()) return null
        if (parsed < 0.0 || (!allowZero && parsed <= 0.0)) return null
        val paiseDouble = parsed * 100.0
        if (!paiseDouble.isFinite() || paiseDouble > MAX_VALID_PAISE.toDouble()) return null
        val paise = paiseDouble.roundToLong()
        return if (paise > MAX_VALID_PAISE || (!allowZero && paise <= 0L)) null else paise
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
        availableBalancePaise: Long?,
        availableCreditLimitPaise: Long?,
        refId: String?,
        accountHint: String?,
        hasMatchingRule: Boolean
    ): Double {
        if (eventType == EventType.FAILED ||
            (eventType == EventType.BALANCE_ALERT && (availableBalancePaise != null || availableCreditLimitPaise != null))
        ) {
            return 1.0
        }

        if (eventType == EventType.UNKNOWN || amountPaise <= 0) {
            return 0.3
        }

        var score = 0.5
        if (hasMatchingRule) score += 0.2
        if (refId != null) score += 0.15
        if (accountHint != null) score += 0.1

        return score.coerceIn(0.0, 1.0)
    }
}

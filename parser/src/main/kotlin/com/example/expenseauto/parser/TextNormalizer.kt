package com.example.expenseauto.parser

import java.text.Normalizer

object TextNormalizer {

    const val MAX_INPUT_LENGTH = 2000

    private val BIDI_AND_INVISIBLE_REGEX =
        "[\u200B-\u200F\u202A-\u202E\u2060-\u206F\uFEFF]".toRegex()

    private val CONTROL_CHAR_REGEX =
        "[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F-\\u009F]".toRegex()

    /**
     * Normalizes notification text by:
     * - Capping excessive length to prevent regex/memory abuse
     * - Stripping zero-width spaces, bidirectional override characters, and control chars
     * - Decomposing diacritics
     * - Collapsing multiple whitespaces and newlines
     */
    fun normalize(rawText: String): String {
        if (rawText.isBlank()) return ""

        val bounded = if (rawText.length > MAX_INPUT_LENGTH) {
            rawText.take(MAX_INPUT_LENGTH)
        } else {
            rawText
        }

        val strippedUnsafe = bounded
            .replace(BIDI_AND_INVISIBLE_REGEX, "")
            .replace(CONTROL_CHAR_REGEX, "")

        val normalizedUnicode = Normalizer.normalize(strippedUnsafe, Normalizer.Form.NFD)
            .replace("\\p{M}".toRegex(), "")

        val cleanedChars = normalizedUnicode
            .replace("[\\r\\n\\t]".toRegex(), " ")

        return cleanedChars.replace("\\s+".toRegex(), " ").trim()
    }

    /**
     * Normalizes formatted currency numbers before regex extraction:
     * - Repairs trailing 2-digit comma decimals such as "1,433,33" -> "1,433.33"
     * - Strips thousands commas inside numbers (e.g. "1,00,000.00" -> "100000.00")
     */
    fun removeIndianNumberCommas(text: String): String {
        val withFixedDecimalComma = text.replace(
            "(?<=\\d,\\d{3}),(?=\\d{2}(?![\\d.,]))".toRegex(),
            "."
        )
        return withFixedDecimalComma.replace("(?<=\\d),(?=\\d)".toRegex(), "")
    }

    /**
     * Cleans up merchant strings (removes excess tokens like VPA handles, dates, UPI noise, etc.)
     * and normalizes title casing.
     */
    fun cleanMerchant(rawMerchant: String?): String? {
        if (rawMerchant.isNullOrBlank()) return null
        val m = rawMerchant.trim()
            .replace("(?i)^(?:to|at|for|via|from|vpa|info\\s*:)\\s+".toRegex(), "")
            .replace("(?i)\\s+@[a-zA-Z0-9_\\-]+".toRegex(), "")
            .replace("(?i)@[a-zA-Z0-9_\\-]+".toRegex(), "")
            .replace("(?i)\\s+vpa\\b.*".toRegex(), "")
            .replace("(?i)\\s+(?:on|dated|at)\\s+\\d{1,2}[-/\\s][a-zA-Z0-9]+.*".toRegex(), "")
            .replace("(?i)\\s+(?:ref|utr|upi|avl|bal|avail|total|clear|closing).*".toRegex(), "")
            .replace("[.,;:\\-]+$".toRegex(), "")
            .trim()

        if (m.matches("(?i)^(?:a/c|acct|account|card|bank)\\b.*".toRegex())) return null
        if (m.length < 2) return null

        return m.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { char -> char.uppercase() }
            }
            .ifEmpty { null }
    }
}

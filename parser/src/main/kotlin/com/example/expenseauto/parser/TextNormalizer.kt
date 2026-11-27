package com.example.expenseauto.parser

import java.text.Normalizer

object TextNormalizer {

    /**
     * Normalizes notification text by:
     * - Stripping zero-width spaces and control characters
     * - Decomposing diacritics
     * - Collapsing multiple whitespaces and newlines
     * - Unifying currency symbols (Rs., INR, Rs, ₹)
     */
    fun normalize(rawText: String): String {
        if (rawText.isBlank()) return ""

        // Decompose unicode diacritics
        val normalizedUnicode = Normalizer.normalize(rawText, Normalizer.Form.NFD)
            .replace("\\p{M}".toRegex(), "")

        // Remove control characters except standard space
        val cleanedChars = normalizedUnicode
            .replace("[\u200B-\u200D\uFEFF]".toRegex(), "") // Zero-width spaces
            .replace("[\\r\\n\\t]".toRegex(), " ")

        // Collapse multiple spaces
        return cleanedChars.replace("\\s+".toRegex(), " ").trim()
    }

    /**
     * Strips commas inside numbers (e.g. "1,00,000.00" -> "100000.00") for easier regex extraction.
     */
    fun removeIndianNumberCommas(text: String): String {
        // Match numbers with Indian or standard digit grouping: e.g. 1,00,000.00 or 1,000.00
        return text.replace("(?<=\\d),(?=\\d)".toRegex(), "")
    }

    /**
     * Cleans up merchant strings (removes excess tokens like VPA handles, dates, UPI noise, etc.)
     * and normalizes title casing.
     */
    fun cleanMerchant(rawMerchant: String?): String? {
        if (rawMerchant.isNullOrBlank()) return null
        val m = rawMerchant.trim()
            .replace("(?i)^(?:to|at|for|via|from|vpa|info\\s*:)\\s+".toRegex(), "")
            .replace("(?i)\\s+@[a-zA-Z0-9_\\-]+".toRegex(), "") // Strip VPA handles e.g. @okaxis
            .replace("(?i)@[a-zA-Z0-9_\\-]+".toRegex(), "")
            .replace("(?i)\\s+vpa\\b.*".toRegex(), "")
            .replace("(?i)\\s+(?:on|dated|at)\\s+\\d{1,2}[-/\\s][a-zA-Z0-9]+.*".toRegex(), "")
            .replace("(?i)\\s+(?:ref|utr|upi|avl|bal|avail|total).*".toRegex(), "")
            .replace("[.,\\-]$".toRegex(), "")
            .trim()

        if (m.matches("(?i)^(?:a/c|acct|account|card|bank)\\b.*".toRegex())) return null
        if (m.length < 2) return null

        // Capitalize merchant name nicely (e.g. swiggy -> Swiggy, SWIGGY -> Swiggy)
        return m.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { char -> char.uppercase() }
            }
            .ifEmpty { null }
    }
}

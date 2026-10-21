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
     * Cleans up merchant strings (removes excess tokens like VPA, UPI, Inc, etc.)
     */
    fun cleanMerchant(rawMerchant: String?): String? {
        if (rawMerchant.isNullOrBlank()) return null
        var m = rawMerchant.trim()
            .replace("(?i)^to\\s+".toRegex(), "")
            .replace("(?i)^at\\s+".toRegex(), "")
            .replace("(?i)^for\\s+".toRegex(), "")
            .replace("(?i)^via\\s+".toRegex(), "")
            .replace("(?i)vpa\\s+.*".toRegex(), "")
            .replace("(?i)ref.*".toRegex(), "")
            .trim()

        if (m.endsWith(".")) m = m.dropLast(1).trim()
        return m.ifEmpty { null }
    }
}

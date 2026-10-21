package com.example.expenseauto.core.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Money utilities adhering to the principle:
 * All monetary amounts are stored and calculated as integer Paise (1 Rupee = 100 Paise)
 * to eliminate floating point rounding errors.
 */
object Money {
    const val PAISE_PER_RUPEE = 100L

    fun fromRupees(rupees: Double): Long = Math.round(rupees * PAISE_PER_RUPEE)

    fun fromRupeesString(rupeesString: String): Long {
        val cleaned = rupeesString.replace(",", "").trim()
        val value = cleaned.toDoubleOrNull() ?: 0.0
        return fromRupees(value)
    }

    fun toRupees(paise: Long): Double = paise / 100.0

    /**
     * Formats paise into an Indian Rupee string, e.g. "₹1,23,456.78" or "₹500.00"
     */
    fun formatPaise(paise: Long, includeSymbol: Boolean = true): String {
        val isNegative = paise < 0
        val absPaise = Math.abs(paise)
        val rupees = absPaise / 100
        val remainderPaise = absPaise % 100

        val formattedRupees = formatIndianGrouping(rupees)
        val formattedRemainder = String.format(Locale.US, "%02d", remainderPaise)

        val prefix = if (isNegative) "-" else ""
        val symbol = if (includeSymbol) "₹" else ""
        return "$prefix$symbol$formattedRupees.$formattedRemainder"
    }

    /**
     * Formats integer rupees according to Indian numbering system:
     * Last three digits separated, then grouped in pairs (e.g. 12,34,567).
     */
    private fun formatIndianGrouping(value: Long): String {
        if (value < 1000) return value.toString()
        val s = value.toString()
        val lastThree = s.substring(s.length - 3)
        val rest = s.substring(0, s.length - 3)
        val paired = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$paired,$lastThree"
    }
}

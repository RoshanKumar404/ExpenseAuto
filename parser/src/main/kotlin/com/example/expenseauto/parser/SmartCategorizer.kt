package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType

/**
 * Intelligent on-device categorizer that matches merchant names and notification text
 * to standard category IDs using curated keyword dictionaries.
 */
object SmartCategorizer {

    // Category IDs aligning with CategoryRepository defaults
    const val CAT_FOOD = "cat_food"
    const val CAT_GROCERIES = "cat_groceries"
    const val CAT_SHOPPING = "cat_shopping"
    const val CAT_TRANSPORT = "cat_transport"
    const val CAT_BILLS = "cat_bills"
    const val CAT_ENTERTAINMENT = "cat_entertainment"
    const val CAT_MEDICAL = "cat_medical"
    const val CAT_SALARY = "cat_salary"
    const val CAT_INVESTMENTS = "cat_investments"
    const val CAT_OTHER_INCOME = "cat_other_income"

    private val FOOD_KEYWORDS = listOf(
        "swiggy", "zomato", "mcdonald", "burger king", "domino", "pizza hut", "kfc",
        "starbucks", "cafe coffee day", "ccd", "eatclub", "behrouz", "faasos",
        "chaayos", "chai point", "haldiram", "bikanervala", "restaurant", "cafe",
        "barbeque", "dhaba", "bakery", "sweets", "biryani", "dineout", "subway",
        "taco bell", "wow momo", "pizzas", "burger", "food"
    )

    private val GROCERY_KEYWORDS = listOf(
        "blinkit", "zepto", "instamart", "bigbasket", "bbnow", "dunzo", "dmart",
        "spencer", "reliance fresh", "more retail", "nature basket", "milk",
        "country delight", "grocery", "supermarket", "kirana", "provision",
        "amul", "mother dairy"
    )

    private val SHOPPING_KEYWORDS = listOf(
        "amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "tata cliq",
        "croma", "reliance digital", "vijay sales", "ikea", "zara", "h&m",
        "uniqlo", "lenskart", "decathlon", "shoppers stop", "lifestyle",
        "retail", "shopping", "department store", "apparel", "clothing", "footwear"
    )

    private val TRANSPORT_KEYWORDS = listOf(
        "uber", "ola", "rapido", "irctc", "makemytrip", "goibibo", "yatra",
        "redbus", "abhibus", "indigo", "air india", "spicejet", "akasa", "vistara",
        "fastag", "toll", "shell", "hpcl", "bpcl", "iocl", "petrol", "diesel",
        "fuel", "cng", "metro", "auto", "cab", "taxi", "flight", "railway"
    )

    private val BILLS_KEYWORDS = listOf(
        "electricity", "bescom", "tneb", "cesc", "discom", "broadband", "wifi",
        "airtel", "jio", "vodafone", "vi", "recharge", "bill", "dth", "tataplay",
        "tata sky", "gas", "cylinder", "indane", "bharatgas", "water", "municipal",
        "cred", "postpaid", "post-paid", "insurance", "lic"
    )

    private val ENTERTAINMENT_KEYWORDS = listOf(
        "netflix", "spotify", "amazon prime", "hotstar", "disney", "youtube",
        "apple music", "bookmyshow", "pvr", "inox", "cinepolis", "playstation",
        "steam", "gaming", "cinema", "movie"
    )

    private val MEDICAL_KEYWORDS = listOf(
        "apollo", "1mg", "tata 1mg", "pharmeasy", "medplus", "netmeds",
        "hospital", "clinic", "pharmacy", "chemist", "diagnostic", "dr lal",
        "thyrocare", "dentist", "medical", "health", "healthcare"
    )

    private val SALARY_KEYWORDS = listOf(
        "salary", "payroll", "stipend", "wages", "monthly payout", "bonus"
    )

    private val INVESTMENT_KEYWORDS = listOf(
        "zerodha", "groww", "upstox", "angelone", "indmoney", "kuvera",
        "mutual fund", "dividend", "interest credited", "securities", "coin"
    )

    private fun matchesAny(text: String, keywords: List<String>): Boolean {
        if (text.isBlank()) return false
        return keywords.any { kw ->
            if (kw.contains(' ') || kw.contains('-')) {
                text.contains(kw)
            } else {
                Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(text)
            }
        }
    }

    /**
     * Determines a suggested category based on merchant name, notification text, and event type.
     */
    fun suggestCategory(
        merchant: String?,
        rawText: String,
        eventType: EventType
    ): String? {
        val cleanMerchant = merchant?.lowercase()?.trim().orEmpty()
        val cleanText = rawText.lowercase()

        fun matches(keywords: List<String>): Boolean {
            return matchesAny(cleanMerchant, keywords) || matchesAny(cleanText, keywords)
        }

        // 1. Credits / Income / Card Repayment
        if (eventType == EventType.CC_REPAYMENT) {
            return CAT_BILLS
        }
        if (eventType == EventType.CREDIT) {
            if (matches(SALARY_KEYWORDS)) {
                return CAT_SALARY
            }
            if (matches(INVESTMENT_KEYWORDS)) {
                return CAT_INVESTMENTS
            }
            if (matchesAny(cleanMerchant, listOf("refund", "cashback")) ||
                matchesAny(cleanText, listOf("refund", "cashback"))) {
                return CAT_OTHER_INCOME
            }
        }

        // 2. Debits / Expenses
        if (matches(FOOD_KEYWORDS)) {
            return CAT_FOOD
        }

        if (matches(GROCERY_KEYWORDS)) {
            return CAT_GROCERIES
        }

        if (matches(TRANSPORT_KEYWORDS)) {
            return CAT_TRANSPORT
        }

        if (matches(SHOPPING_KEYWORDS)) {
            return CAT_SHOPPING
        }

        if (matches(BILLS_KEYWORDS)) {
            return CAT_BILLS
        }

        if (matches(ENTERTAINMENT_KEYWORDS)) {
            return CAT_ENTERTAINMENT
        }

        if (matches(MEDICAL_KEYWORDS)) {
            return CAT_MEDICAL
        }

        if (matches(INVESTMENT_KEYWORDS)) {
            return CAT_INVESTMENTS
        }

        // Default fallbacks based on event type
        return when (eventType) {
            EventType.CREDIT -> CAT_OTHER_INCOME
            EventType.CC_REPAYMENT -> CAT_BILLS
            EventType.DEBIT -> null
            EventType.REFUND, EventType.REVERSAL -> CAT_OTHER_INCOME
            else -> null
        }
    }
}

package com.example.expenseauto.parser

data class BankRule(
    val id: String,
    val name: String,
    val packageNames: List<String>,
    val senderPatterns: List<String>,
    val refIdRegexes: List<Regex> = emptyList(),
    val accountHintRegexes: List<Regex> = emptyList(),
    val merchantRegexes: List<Regex> = emptyList()
)

object KnownBankRules {

    val HDFC = BankRule(
        id = "hdfc",
        name = "HDFC Bank",
        packageNames = listOf("com.snapwork.hdfc", "com.hdfc.bank"),
        senderPatterns = listOf("HDFCBK", "HDFCBN", "HDFC"),
        refIdRegexes = listOf(
            Regex("(?i)UPI/(\\d{12})"),
            Regex("(?i)Ref\\s*[:\\.-]?\\s*(\\d{10,12})"),
            Regex("(?i)UTR\\s*[:\\.-]?\\s*([a-zA-Z0-9]{10,16})")
        ),
        accountHintRegexes = listOf(
            Regex("(?i)a/c\\s*\\*{0,6}(\\d{4})"),
            Regex("(?i)acct\\s*\\*{0,6}(\\d{4})")
        ),
        merchantRegexes = listOf(
            Regex("(?i)to\\s+VPA\\s+([^\\s]+)"),
            Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|\\s+on|\\s+Avl)"),
            Regex("(?i)from\\s+([^\\.]+?)(?:\\.|\n|\\s+on|\\s+Avl|\\s+UPI|$)")
        )
    )

    val SBI = BankRule(
        id = "sbi",
        name = "State Bank of India",
        packageNames = listOf("com.sbi.lotusintouch"),
        senderPatterns = listOf("SBIBNK", "SBIINB", "SBIPSG"),
        refIdRegexes = listOf(
            Regex("(?i)UPI/(\\d{12})"),
            Regex("(?i)Ref\\s*(\\d{10,12})")
        ),
        accountHintRegexes = listOf(
            Regex("(?i)a/c\\s*no\\.\\s*X*(\\d{4})"),
            Regex("(?i)account\\s*X*(\\d{4})")
        ),
        merchantRegexes = listOf(
            Regex("(?i)by\\s+UPI/\\d+/([^\\.]+?)(?:\\.|\n|\\s+Total)"),
            Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Total)")
        )
    )

    val ICICI = BankRule(
        id = "icici",
        name = "ICICI Bank",
        packageNames = listOf("com.csam.icici.bank.imobile"),
        senderPatterns = listOf("ICICIB", "ICICIP"),
        refIdRegexes = listOf(
            Regex("(?i)UPI/(\\d{12})"),
            Regex("(?i)Ref\\s*(\\d{10,12})")
        ),
        accountHintRegexes = listOf(
            Regex("(?i)Acct\\s*XX(\\d{3,4})"),
            Regex("(?i)Account\\s*XX(\\d{3,4})")
        ),
        merchantRegexes = listOf(
            Regex("(?i)UPI/\\d+/([^\\.]+?)(?:\\.|\n|\\s+Avbl)"),
            Regex("(?i)info\\s*:\\s*([^\\.]+?)(?:\\.|\n|\\s+Avbl)")
        )
    )

    val AXIS = BankRule(
        id = "axis",
        name = "Axis Bank",
        packageNames = listOf("com.axis.mobile"),
        senderPatterns = listOf("AXISBK", "AXISBN"),
        refIdRegexes = listOf(
            Regex("(?i)Ref\\s*(\\d{10,12})"),
            Regex("(?i)UPI/(\\d{12})")
        ),
        accountHintRegexes = listOf(
            Regex("(?i)A/c\\s*no\\.\\s*XX(\\d{4})")
        ),
        merchantRegexes = listOf(
            Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|\\s+Ref|\\s+Avail)")
        )
    )

    val UPI_APPS = BankRule(
        id = "upi_apps",
        name = "UPI Applications",
        packageNames = listOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app", // PhonePe
            "net.one97.paytm", // Paytm
            "com.dreamplug.androidapp" // CRED
        ),
        senderPatterns = listOf("PAYTM", "PHONEPE", "GOOGLEPAY", "CRED"),
        refIdRegexes = listOf(
            Regex("(?i)Ref\\s*(?:No|ID)?\\s*[:\\.-]?\\s*(\\d{10,12})"),
            Regex("(?i)UPI\\s*Ref\\s*[:\\.-]?\\s*(\\d{12})")
        ),
        accountHintRegexes = listOf(
            Regex("(?i)(?:bank|a/c|card)\\s*(?:ending|x+)\\s*in\\s*(\\d{4})")
        ),
        merchantRegexes = listOf(
            Regex("(?i)paid\\s+(?:Rs\\.?|INR|₹)?\\s*\\d+(?:\\.\\d{1,2})?\\s+to\\s+([^\\.]+?)(?:via|ref|using|\\.|$)"),
            Regex("(?i)received\\s+(?:Rs\\.?|INR|₹)?\\s*\\d+(?:\\.\\d{1,2})?\\s+from\\s+([^\\.]+?)(?:via|ref|using|\\.|$)")
        )
    )

    val ALL_RULES = listOf(HDFC, SBI, ICICI, AXIS, UPI_APPS)
}

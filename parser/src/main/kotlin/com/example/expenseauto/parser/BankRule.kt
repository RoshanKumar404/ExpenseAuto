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
            Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+on|\\s+Avl|\\s+UPI|$)"),
            Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|\\s+on|\\s+Avl)"),
            Regex("(?i)from\\s+(?!a/c|acct|account)([^\\.]+?)(?:\\.|\n|\\s+on|\\s+Avl|\\s+UPI|$)")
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

    val KOTAK = BankRule(
        id = "kotak",
        name = "Kotak Mahindra Bank",
        packageNames = listOf("com.kotak.mobilebanking"),
        senderPatterns = listOf("KOTAKB", "KOTAKM", "KOTAK"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|\\s+UPI|$)"))
    )

    val PNB = BankRule(
        id = "pnb",
        name = "Punjab National Bank",
        packageNames = listOf("com.pnb.mobile"),
        senderPatterns = listOf("PNBSMS", "PNBBNK", "PNB"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val BOB = BankRule(
        id = "bob",
        name = "Bank of Baroda",
        packageNames = listOf("com.bankofbaroda.mconnect"),
        senderPatterns = listOf("BARODA", "BOBTXN", "BOB"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val CANARA = BankRule(
        id = "canara",
        name = "Canara Bank",
        packageNames = listOf("com.canarabank.ai1"),
        senderPatterns = listOf("CANBNK", "CANARA"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val UNION = BankRule(
        id = "union",
        name = "Union Bank of India",
        packageNames = listOf("com.infrasofttech.uboi"),
        senderPatterns = listOf("UNIONB", "UBIN"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val IDFC = BankRule(
        id = "idfc",
        name = "IDFC FIRST Bank",
        packageNames = listOf("com.idfcfirstbank.optimus"),
        senderPatterns = listOf("IDFCFB", "IDFCBK", "IDFC"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val INDUSIND = BankRule(
        id = "indusind",
        name = "IndusInd Bank",
        packageNames = listOf("com.indusind.indusmobile"),
        senderPatterns = listOf("INDUSI", "INDUSB"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val FEDERAL = BankRule(
        id = "federal",
        name = "Federal Bank",
        packageNames = listOf("com.fedmobile"),
        senderPatterns = listOf("FEDBNK", "FEDERAL"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val YES = BankRule(
        id = "yes",
        name = "YES Bank",
        packageNames = listOf("com.yesbank"),
        senderPatterns = listOf("YESBNK", "YESBK"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val RBL = BankRule(
        id = "rbl",
        name = "RBL Bank",
        packageNames = listOf("com.rblbank.mobank"),
        senderPatterns = listOf("RBLBNK"),
        refIdRegexes = listOf(Regex("(?i)UPI/(\\d{12})"), Regex("(?i)Ref\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)a/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val AIRTEL = BankRule(
        id = "airtel",
        name = "Airtel Payments Bank",
        packageNames = listOf("com.airtel.bank"),
        senderPatterns = listOf("AIRTEL"),
        refIdRegexes = listOf(Regex("(?i)Txn\\s*ID[:\\.-]?\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)A/c\\s*X*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)paid\\s+to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)"))
    )

    val FINTECHS = BankRule(
        id = "fintechs",
        name = "Fintechs (Jupiter, Fi, OneCard, Slice)",
        packageNames = listOf("com.sliceit", "com.onecard"),
        senderPatterns = listOf("JUPITR", "FIMONE", "ONECRD", "SLICEI", "UNINOW"),
        refIdRegexes = listOf(Regex("(?i)Ref[:\\.-]?\\s*(\\d{10,12})")),
        accountHintRegexes = listOf(Regex("(?i)card\\s*ending\\s*(\\d{4})")),
        merchantRegexes = listOf(Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|$)"))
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

    val ALL_RULES = listOf(
        HDFC, SBI, ICICI, AXIS, KOTAK, PNB, BOB, CANARA, UNION, IDFC, INDUSIND,
        FEDERAL, YES, RBL, AIRTEL, FINTECHS, UPI_APPS
    )

    val SMS_PACKAGES = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
        "com.miui.smsextra",
        "com.oneplus.mms",
        "com.coloros.mms",
        "com.vivo.mms",
        "com.bbk.mms"
    )

    private val FINANCIAL_KEYWORD_REGEX = Regex(
        "(?i)\\b(?:debited|credited|spent|paid|received|refund|reversal|a/c|account|avl bal|available balance|upi/|utr)\\b"
    )

    fun createCustomRule(name: String, senderPattern: String? = null): BankRule {
        val cleanName = name.trim()
        val id = "custom_" + cleanName.lowercase().replace("\\s+".toRegex(), "_")
        val pattern = senderPattern?.trim()?.uppercase()?.ifEmpty { null }
            ?: cleanName.uppercase().take(6)

        return BankRule(
            id = id,
            name = cleanName,
            packageNames = emptyList(),
            senderPatterns = listOf(pattern, cleanName.uppercase()),
            refIdRegexes = listOf(
                Regex("(?i)UPI/(\\d{12})"),
                Regex("(?i)Ref\\s*[:\\.-]?\\s*(\\d{10,12})"),
                Regex("(?i)Txn\\s*ID[:\\.-]?\\s*([a-zA-Z0-9]{10,16})")
            ),
            accountHintRegexes = listOf(
                Regex("(?i)a/c\\s*\\*{0,6}(\\d{4})"),
                Regex("(?i)acct\\s*\\*{0,6}(\\d{4})"),
                Regex("(?i)account\\s*\\*{0,6}(\\d{4})")
            ),
            merchantRegexes = listOf(
                Regex("(?i)to\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|\\s+UPI|$)"),
                Regex("(?i)at\\s+([^\\.]+?)(?:\\.|\n|\\s+Avl|$)")
            )
        )
    }

    fun getAllRules(customRules: List<BankRule> = emptyList()): List<BankRule> {
        return ALL_RULES + customRules
    }

    fun getActiveRules(
        activeBankIds: Set<String>?,
        customRules: List<BankRule> = emptyList()
    ): List<BankRule> {
        val allCombined = getAllRules(customRules)
        if (activeBankIds.isNullOrEmpty()) return allCombined
        return allCombined.filter { activeBankIds.contains(it.id) || it.id == "upi_apps" }
    }

    /**
     * Determines whether an incoming notification package/sender is an allowed financial source.
     * Respects user's active bank selection (including custom bank rules) and discards unselected sources.
     */
    fun isAllowedSource(
        packageName: String?,
        title: String?,
        text: String,
        activeBankIds: Set<String>? = null,
        customRules: List<BankRule> = emptyList()
    ): Boolean {
        if (text.isBlank()) return false

        val activeRules = getActiveRules(activeBankIds, customRules)
        val activePackages = activeRules.flatMap { it.packageNames }.toSet()
        val activeSenderPatterns = activeRules.flatMap { it.senderPatterns }

        // 1. Direct match with an active bank/UPI application package
        if (!packageName.isNullOrEmpty() && activePackages.contains(packageName)) {
            return true
        }

        // 2. Direct match with an active bank sender ID pattern in title or body (e.g. HDFCBK, SBIBNK)
        val senderMatch = activeSenderPatterns.any { pattern ->
            (!title.isNullOrBlank() && title.contains(pattern, ignoreCase = true)) ||
                    text.contains(pattern, ignoreCase = true)
        }
        if (senderMatch) {
            return true
        }

        // 3. System SMS app notification containing explicit financial payment keywords
        if (!packageName.isNullOrEmpty() && SMS_PACKAGES.contains(packageName)) {
            return FINANCIAL_KEYWORD_REGEX.containsMatchIn(text) ||
                    (!title.isNullOrBlank() && FINANCIAL_KEYWORD_REGEX.containsMatchIn(title))
        }

        // 4. All other non-financial or unselected bank sources are discarded
        return false
    }
}

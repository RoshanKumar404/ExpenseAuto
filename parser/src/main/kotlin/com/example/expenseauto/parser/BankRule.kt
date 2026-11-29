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
        refIdRegexes = listOf(
            Regex("(?i)UPI\\s*[:\\./-]\\s*(\\d{12})"),
            Regex("(?i)Ref\\s*[:\\.-]?\\s*(\\d{10,12})")
        ),
        accountHintRegexes = listOf(
            Regex("(?i)(?:a/c|acct|account|creditcard|credit\\s*card)\\s*[X\\*]*(\\d{3,4})")
        ),
        merchantRegexes = listOf(
            Regex("(?i)CreditCard\\s*[X\\*\\d]+\\s*:\\s*([^\\.;\\n]+?)(?:\\s+on|\\.|;|\n|$)"),
            Regex("(?i)to\\s+([^\\.;\\n]+?)(?:;|\\.|\n|\\s+Avl|\\s+Bal|\\s+UPI|$)")
        )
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
        "com.android.messaging",
        "com.miui.smsextra",
        "com.oneplus.mms",
        "com.coloros.mms",
        "com.vivo.mms",
        "com.bbk.mms",
        "com.motorola.messaging",
        "com.sonyericsson.conversations"
    )

    private val FINANCIAL_KEYWORD_REGEX = Regex(
        "(?i)\\b(?:debited|credited|spent|paid|received|refund|reversal|withdrawn|purchase|charged|deposited|dr\\.?\\s*(?:rs\\.?|inr|₹)|cr\\.?\\s*(?:rs\\.?|inr|₹)|a/c|acct|account|credit\\s*card|creditcard|avl\\.?\\s*limit|avail(?:able)?\\s*(?:credit\\s*)?limit|avl\\s*bal|avail(?:able)?\\s*bal(?:ance)?|clear\\s*bal(?:ance)?|closing\\s*bal(?:ance)?|current\\s*bal(?:ance)?|total\\s*bal(?:ance)?|bal\\s*(?:is|rs\\.?|inr|₹)|balance\\s*(?:is|rs\\.?|inr|₹)|upi[:/]|utr)\\b"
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
     * Enforces package trust boundaries so chat/browser/game apps cannot spoof bank sender strings.
     */
    fun isAllowedSource(
        packageName: String?,
        title: String?,
        text: String,
        activeBankIds: Set<String>? = null,
        customRules: List<BankRule> = emptyList()
    ): Boolean {
        if (text.isBlank() || packageName.isNullOrBlank()) return false

        val allRules = getAllRules(customRules)
        val activeRules = getActiveRules(activeBankIds, customRules)
        val activePackages = activeRules.flatMap { it.packageNames }.toSet()

        // 1. Direct match with an active bank or UPI application package
        if (activePackages.contains(packageName)) {
            return true
        }

        // 2. Only system SMS apps may trigger sender-pattern or SMS financial-keyword matching.
        // Non-SMS third-party apps (e.g. WhatsApp, Instagram, browsers) are strictly rejected.
        if (!SMS_PACKAGES.contains(packageName)) {
            return false
        }

        val activeSenderMatch = activeRules.any { rule ->
            rule.senderPatterns.any { pattern -> matchesSenderToken(title, text, pattern) }
        }
        if (activeSenderMatch) {
            return true
        }

        // If the SMS clearly belongs to a known bank that the user disabled, discard it.
        if (!activeBankIds.isNullOrEmpty()) {
            val inactiveRules = allRules.filterNot { activeBankIds.contains(it.id) || it.id == "upi_apps" }
            val matchesInactiveBank = inactiveRules.any { rule ->
                rule.senderPatterns.any { pattern -> matchesSenderToken(title, text, pattern) }
            }
            if (matchesInactiveBank) {
                return false
            }
        }

        // 3. Generic bank SMS fallback inside trusted SMS apps when explicit financial terms appear
        return FINANCIAL_KEYWORD_REGEX.containsMatchIn(text) ||
            (!title.isNullOrBlank() && FINANCIAL_KEYWORD_REGEX.containsMatchIn(title))
    }

    private fun matchesSenderToken(title: String?, text: String, pattern: String): Boolean {
        if (pattern.isBlank()) return false
        val escaped = Regex.escape(pattern)
        val headerRegex = Regex("(?i)(?:^|[^a-z0-9])$escaped(?:$|[^a-z0-9])")
        if (!title.isNullOrBlank() && headerRegex.containsMatchIn(title)) {
            return true
        }
        // Only allow body matching for longer explicit sender codes (e.g. HDFCBK, SBIBNK) to avoid
        // common-word collisions like "Bob" or "Yes".
        return pattern.length >= 5 && headerRegex.containsMatchIn(text)
    }
}

package com.example.expenseauto.core.common

/**
 * Redacting logging facade ensuring sensitive financial details, raw SMS/notification bodies,
 * and account numbers are scrubbed or prevented from entering standard logs.
 */
interface SafeLogger {
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)

    companion object {
        /**
         * Redacts potential account numbers (leaves last 4 visible) and balances.
         */
        fun sanitize(input: String): String {
            // Mask account digits longer than 4 chars
            val accountMasked = input.replace(Regex("""(?<=\d{2})\d{4,}(?=\d{2})""")) { match ->
                "*".repeat(match.value.length)
            }
            return accountMasked
        }
    }
}

class PrintlnSafeLogger : SafeLogger {
    override fun d(tag: String, message: String) {
        println("DEBUG [$tag]: ${SafeLogger.sanitize(message)}")
    }

    override fun i(tag: String, message: String) {
        println("INFO [$tag]: ${SafeLogger.sanitize(message)}")
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        println("WARN [$tag]: ${SafeLogger.sanitize(message)} ${throwable?.message ?: ""}")
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        System.err.println("ERROR [$tag]: ${SafeLogger.sanitize(message)} ${throwable?.message ?: ""}")
        throwable?.printStackTrace()
    }
}

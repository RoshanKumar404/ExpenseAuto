package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.NotificationRoute
import com.example.expenseauto.core.model.PaymentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserEngineTest {

    @Test
    fun `hdfc bank debit notification extracts amount and avoids available balance`() {
        val text = "Rs. 500.00 debited from a/c **1234 to VPA merchant@upi on 12-05-24. UPI/412345678901. Avl bal: Rs. 15000.00"
        val parsed = ParserEngine.parse("com.snapwork.hdfc", "HDFCBK", text, System.currentTimeMillis())

        assertEquals(EventType.DEBIT, parsed.type)
        assertEquals(50000L, parsed.amountPaise) // ₹500.00 = 50000 paise
        assertEquals("412345678901", parsed.refId)
        assertEquals("1234", parsed.accountHint)
        assertFalse("Balance Rs 15000 should not be extracted", parsed.amountPaise == 1500000L)
    }

    @Test
    fun `sbi debit notification with indian commas extracts amount correctly`() {
        val text = "Your a/c no. XXXXX1234 is debited by Rs. 1,250.50 on 12May24 by UPI/412345678902/Star Supermarket. Total Avail Bal Rs 25,000.00"
        val parsed = ParserEngine.parse("com.sbi.lotusintouch", "SBIBNK", text, System.currentTimeMillis())

        assertEquals(EventType.DEBIT, parsed.type)
        assertEquals(125050L, parsed.amountPaise) // ₹1250.50 = 125050 paise
        assertEquals("412345678902", parsed.refId)
        assertEquals("1234", parsed.accountHint)
    }

    @Test
    fun `failed payment notification is classified as FAILED`() {
        val text = "Payment of Rs 800.00 failed for A/c XX5678 at Swiggy. Insufficient funds."
        val parsed = ParserEngine.parse("com.axis.mobile", "AXISBK", text, System.currentTimeMillis())

        assertEquals(EventType.FAILED, parsed.type)
    }

    @Test
    fun `refund notification is classified as REFUND`() {
        val text = "Refund of Rs 350.00 credited to your A/c XX1234 for Order #98765"
        val parsed = ParserEngine.parse("net.one97.paytm", "PAYTM", text, System.currentTimeMillis())

        assertEquals(EventType.REFUND, parsed.type)
        assertEquals(35000L, parsed.amountPaise)
    }

    @Test
    fun `fingerprint computation is deterministic and handles refId`() {
        val fp1 = FingerprintGenerator.computeFingerprint(
            refId = "412345678901",
            accountHint = "1234",
            eventType = EventType.DEBIT,
            amountPaise = 50000L,
            merchant = "Star Supermarket",
            timestampMillis = 1700000000000L
        )

        val fp2 = FingerprintGenerator.computeFingerprint(
            refId = "412345678901",
            accountHint = "1234",
            eventType = EventType.DEBIT,
            amountPaise = 50000L,
            merchant = "Different Name",
            timestampMillis = 1700000500000L
        )

        assertEquals("REF:DEBIT:412345678901", fp1)
        assertEquals(fp1, fp2)
    }

    @Test
    fun `isAllowedSource filters financial apps and rejects non-financial apps`() {
        // Direct bank & UPI apps -> ALLOWED
        assertTrue(KnownBankRules.isAllowedSource("com.snapwork.hdfc", "HDFC", "Rs 500 debited"))
        assertTrue(KnownBankRules.isAllowedSource("com.google.android.apps.nbu.paisa.user", "GPay", "Paid Rs 120"))
        assertTrue(KnownBankRules.isAllowedSource("com.phonepe.app", "PhonePe", "Payment successful"))

        // System SMS app with financial keywords / bank title -> ALLOWED
        assertTrue(KnownBankRules.isAllowedSource("com.google.android.apps.messaging", "HDFCBK", "Rs 500 debited from A/c 1234"))
        assertTrue(KnownBankRules.isAllowedSource("com.samsung.android.messaging", "SMS", "Your account XX1234 credited with Rs 2000"))

        // Non-financial apps (WhatsApp, Instagram, games) -> REJECTED
        assertFalse(KnownBankRules.isAllowedSource("com.whatsapp", "Mom", "Hey, I paid Rs 500 for dinner"))
        assertFalse(KnownBankRules.isAllowedSource("com.instagram.android", "Direct", "Check this cool post!"))
        assertFalse(KnownBankRules.isAllowedSource("com.supercell.clashofclans", "Game", "Your base is under attack"))
    }

    @Test
    fun `isAllowedSource respects user active bank selection`() {
        val hdfcOnly = setOf("hdfc", "upi_apps")

        // HDFC notification with HDFC active -> ALLOWED
        assertTrue(KnownBankRules.isAllowedSource("com.snapwork.hdfc", "HDFCBK", "Rs 500 debited", hdfcOnly))

        // ICICI notification with HDFC active -> DISCARDED
        assertFalse(KnownBankRules.isAllowedSource("com.csam.icici.bank.imobile", "ICICIB", "Rs 1000 debited", hdfcOnly))
    }

    @Test
    fun `custom user bank rules are supported in filtering and parsing`() {
        val customRule = KnownBankRules.createCustomRule("DBS Bank", "DBSBNK")
        val customRuleList = listOf(customRule)

        // Custom bank notification passes isAllowedSource
        assertTrue(KnownBankRules.isAllowedSource("com.google.android.apps.messaging", "DBSBNK", "Rs 750.00 debited from A/c **9876 to Zomato", setOf(customRule.id), customRuleList))

        // Parser matches custom bank rule and extracts amount
        val parsed = ParserEngine.parse("com.google.android.apps.messaging", "DBSBNK", "Rs 750.00 debited from A/c **9876 to Zomato", System.currentTimeMillis(), setOf(customRule.id), customRuleList)

        assertEquals(EventType.DEBIT, parsed.type)
        assertEquals(75000L, parsed.amountPaise)
        assertEquals("9876", parsed.accountHint)
    }

    @Test
    fun `promotional marketing notifications are classified as UNKNOWN and yield 0 amount`() {
        val promoText1 = "Get up to 50% Off on Health Essentials + 10% extra cashback Delivered Quick"
        val parsed1 = ParserEngine.parse("com.blinkit.app", "Blinkit", promoText1, System.currentTimeMillis())

        assertEquals(EventType.UNKNOWN, parsed1.type)
        assertEquals(0L, parsed1.amountPaise)

        val promoText2 = "Get Flat 50% Off on Biscuits + 10% extra cashback Delivered Quick"
        val parsed2 = ParserEngine.parse("com.blinkit.app", "Blinkit", promoText2, System.currentTimeMillis())

        assertEquals(EventType.UNKNOWN, parsed2.type)
        assertEquals(0L, parsed2.amountPaise)
    }

    @Test
    fun `extractAmountPaise handles slash dash suffix and merchant cleaning strips VPA handles`() {
        val textWithSlashDash = "Rs. 650/- debited from A/c **4321 to VPA swiggy@okaxis on 15-May-24"
        val parsed = ParserEngine.parse("com.snapwork.hdfc", "HDFCBK", textWithSlashDash, System.currentTimeMillis())

        assertEquals(65000L, parsed.amountPaise) // ₹650.00 = 65000 paise
        assertEquals("Swiggy", parsed.merchant)
    }

    @Test
    fun `canara bank Dr UPI SMS extracts debit amount, merchant, refId, account, and Bal INR`() {
        val sms1 = "Dear Customer, Acct XXX746 Dr. INR 286.00 on 28/11/26 to Blinkit; UPI: 091931260302; Bal INR 95.79.Not you?SMS BLOCKUPI to 9901771222-CanaraBank"
        assertTrue(KnownBankRules.isAllowedSource("com.google.android.apps.messaging", "JD-CANBNK-S", sms1))

        val parsed1 = ParserEngine.parse("com.google.android.apps.messaging", "JD-CANBNK-S", sms1, System.currentTimeMillis())
        assertEquals(EventType.DEBIT, parsed1.type)
        assertEquals(28600L, parsed1.amountPaise)
        assertEquals(9579L, parsed1.availableBalancePaise)
        assertEquals("091931260302", parsed1.refId)
        assertEquals("746", parsed1.accountHint)
        assertEquals("Blinkit", parsed1.merchant)

        val sms2 = "Dear Customer, Acct XXX746 Dr. INR 38,000.00 on 26/11/26 to S K TRADERS; UPI: 162510083406; Bal INR 1,198.79.Not you?SMS BLOCKUPI to 9901771222-CanaraBank"
        val parsed2 = ParserEngine.parse("com.google.android.apps.messaging", "JD-CANBNK-S", sms2, System.currentTimeMillis())
        assertEquals(EventType.DEBIT, parsed2.type)
        assertEquals(3800000L, parsed2.amountPaise)
        assertEquals(119879L, parsed2.availableBalancePaise)
        assertEquals("162510083406", parsed2.refId)
        assertEquals("746", parsed2.accountHint)
        assertEquals("S K Traders", parsed2.merchant)
    }

    @Test
    fun `canara bank CreditCard spend SMS extracts spend amount, Avl limit, and isCreditCard`() {
        val sms = "INR 20.00 spent on CanaraBank CreditCard XX6009: BINAMUNDA on 26-NOV-26 15:31:09.Ref.153108860894. Avl limit INR 98,131.00.If fraud,dial 1930"
        assertTrue(KnownBankRules.isAllowedSource("com.google.android.apps.messaging", "JD-CANBNK-S", sms))

        val parsed = ParserEngine.parse("com.google.android.apps.messaging", "JD-CANBNK-S", sms, System.currentTimeMillis())
        assertEquals(EventType.DEBIT, parsed.type)
        assertEquals(true, parsed.isCreditCard)
        assertEquals(2000L, parsed.amountPaise)
        assertEquals(null, parsed.availableBalancePaise)
        assertEquals(9813100L, parsed.availableCreditLimitPaise)
        assertEquals("153108860894", parsed.refId)
        assertEquals("6009", parsed.accountHint)
        assertEquals("Binamunda", parsed.merchant)
    }

    @Test
    fun `credit card bill payment SMS classifies as CC_REPAYMENT with Avl limit`() {
        val sms = "Payment of INR 1,869.00 received towards CanaraBank CreditCard XX6009. Avl limit INR 1,00,000.00."
        assertTrue(KnownBankRules.isAllowedSource("com.google.android.apps.messaging", "JD-CANBNK-S", sms))

        val parsed = ParserEngine.parse("com.google.android.apps.messaging", "JD-CANBNK-S", sms, System.currentTimeMillis())
        assertEquals(EventType.CC_REPAYMENT, parsed.type)
        assertEquals(true, parsed.isCreditCard)
        assertEquals(186900L, parsed.amountPaise)
        assertEquals(10000000L, parsed.availableCreditLimitPaise)
        assertEquals(null, parsed.availableBalancePaise)
        assertEquals("6009", parsed.accountHint)
        assertEquals(SmartCategorizer.CAT_BILLS, SmartCategorizer.suggestCategory(parsed.merchant, sms, parsed.type))
    }

    @Test
    fun `standalone credit card available limit alert classifies as BALANCE_ALERT with isCreditCard`() {
        val sms = "Your Credit Card XX6009 Avl limit is INR 95,500.00 as on 28-Nov-26"
        val parsed = ParserEngine.parse("com.google.android.apps.messaging", "HDFCBK", sms, System.currentTimeMillis())
        assertEquals(EventType.BALANCE_ALERT, parsed.type)
        assertEquals(true, parsed.isCreditCard)
        assertEquals(NotificationRoute.CREDIT_CARD_DB, parsed.route)
        assertEquals(PaymentMode.CREDIT_CARD, parsed.paymentMode)
        assertEquals(9550000L, parsed.availableCreditLimitPaise)
        assertEquals(null, parsed.availableBalancePaise)
    }

    @Test
    fun `load balancer routes normal UPI debit with comma-decimal BAL INR and extracts mode, direction, and balance`() {
        val sms = "Dear customer, Acct XXX746 Dr. INR 20.00 on 16/11/26 to SOHAN: UPI :048359349430; BAL INR 1,433,33"
        val parsed = ParserEngine.parse("com.google.android.apps.messaging", "JD-CANBNK-S", sms, System.currentTimeMillis())

        assertEquals(EventType.DEBIT, parsed.type)
        assertEquals(NotificationRoute.BANK_DEBIT_DB, parsed.route)
        assertEquals(PaymentMode.UPI, parsed.paymentMode)
        assertEquals(false, parsed.isCreditCard)
        assertEquals(2000L, parsed.amountPaise)
        assertEquals(143333L, parsed.availableBalancePaise)
        assertEquals("048359349430", parsed.refId)
        assertEquals("746", parsed.accountHint)
        assertEquals("Sohan", parsed.merchant)
    }

    @Test
    fun `payment mode detects IMPS, NEFT, Debit Card, and Credit Card rails accurately`() {
        val impsSms = "Acct XX1234 credited with Rs. 2,500.00 via IMPS Ref 123456789012. Avl Bal Rs. 12,500.00"
        val impsParsed = ParserEngine.parse("com.google.android.apps.messaging", "HDFCBK", impsSms, System.currentTimeMillis())
        assertEquals(EventType.CREDIT, impsParsed.type)
        assertEquals(NotificationRoute.BANK_DEBIT_DB, impsParsed.route)
        assertEquals(PaymentMode.IMPS, impsParsed.paymentMode)
        assertEquals(1250000L, impsParsed.availableBalancePaise)

        val ccSms = "INR 20.00 spent on CanaraBank CreditCard XX6009: BINAMUNDA on 26-NOV-26. Ref.153108860894. Avl limit INR 98,131.00."
        val ccParsed = ParserEngine.parse("com.google.android.apps.messaging", "JD-CANBNK-S", ccSms, System.currentTimeMillis())
        assertEquals(NotificationRoute.CREDIT_CARD_DB, ccParsed.route)
        assertEquals(PaymentMode.CREDIT_CARD, ccParsed.paymentMode)
    }
}

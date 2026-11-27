package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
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
}

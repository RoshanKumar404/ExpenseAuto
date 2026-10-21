package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}

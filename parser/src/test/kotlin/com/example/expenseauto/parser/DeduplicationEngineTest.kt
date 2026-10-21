package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.ParsedEvent
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class DeduplicationEngineTest {

    @Test
    fun `strong match merges on matching refId even if merchant format differs`() {
        val event = ParsedEvent(
            type = EventType.DEBIT,
            amountPaise = 50000L,
            refId = "UPI987654321012",
            merchant = "Swiggy",
            accountHint = "1234",
            occurredAt = 1715000000000L,
            confidence = 0.95f,
            rawTextSafeExcerpt = "Swiggy ₹500"
        )

        val existing = PendingTransaction(
            id = "pending_1",
            fingerprint = "fp1",
            refId = "UPI987654321012",
            amountPaise = 50000L,
            direction = TransactionType.EXPENSE,
            eventType = EventType.DEBIT,
            merchant = "Swiggy Bangalore Pvt Ltd",
            accountHint = "1234",
            occurredAt = 1715000060000L, // 1 minute later
            categoryId = null,
            confidence = 0.95f,
            needsReview = false,
            status = PendingStatus.PENDING,
            evidenceJson = "Bank Alert ₹500"
        )

        val result = DeduplicationEngine.evaluateMatch(event, existing)
        assertEquals(DedupMatchResult.MERGE, result)
    }

    @Test
    fun `weak match merges when bank alert and upi app notification describe same payment within 5 minutes`() {
        val bankAlert = ParsedEvent(
            type = EventType.DEBIT,
            amountPaise = 120000L, // ₹1,200.00
            refId = null, // Bank SMS without ref
            merchant = "Zomato",
            accountHint = "4321",
            occurredAt = 1715000000000L,
            confidence = 0.8f,
            rawTextSafeExcerpt = "Bank alert"
        )

        val upiAppSuccess = PendingTransaction(
            id = "pending_2",
            fingerprint = "fp2",
            refId = "UPI112233445566",
            amountPaise = 120000L,
            direction = TransactionType.EXPENSE,
            eventType = EventType.DEBIT,
            merchant = "Zomato Media Pvt Ltd",
            accountHint = "4321",
            occurredAt = 1715000120000L, // 2 minutes later
            categoryId = null,
            confidence = 0.9f,
            needsReview = false,
            status = PendingStatus.PENDING,
            evidenceJson = "UPI success"
        )

        val result = DeduplicationEngine.evaluateMatch(bankAlert, upiAppSuccess)
        assertEquals(DedupMatchResult.MERGE, result)
    }

    @Test
    fun `two identical amounts with different merchants never merge`() {
        val purchaseA = ParsedEvent(
            type = EventType.DEBIT,
            amountPaise = 80000L, // ₹800.00
            refId = null,
            merchant = "Starbucks Coffee",
            accountHint = "4321",
            occurredAt = 1715000000000L,
            confidence = 0.85f,
            rawTextSafeExcerpt = "Starbucks ₹800"
        )

        val purchaseB = PendingTransaction(
            id = "pending_3",
            fingerprint = "fp3",
            refId = null,
            amountPaise = 80000L, // Also ₹800.00
            direction = TransactionType.EXPENSE,
            eventType = EventType.DEBIT,
            merchant = "BookMyShow Movies",
            accountHint = "4321",
            occurredAt = 1715000030000L, // 30 seconds apart
            categoryId = null,
            confidence = 0.85f,
            needsReview = false,
            status = PendingStatus.PENDING,
            evidenceJson = "BookMyShow ₹800"
        )

        val result = DeduplicationEngine.evaluateMatch(purchaseA, purchaseB)
        // Two distinct purchases must stay distinct
        assertEquals(DedupMatchResult.DISTINCT, result)
    }

    @Test
    fun `same amount outside 5 minute window never merges`() {
        val event1 = ParsedEvent(
            type = EventType.DEBIT,
            amountPaise = 50000L,
            refId = null,
            merchant = "Swiggy",
            accountHint = "1234",
            occurredAt = 1715000000000L,
            confidence = 0.85f,
            rawTextSafeExcerpt = "Swiggy ₹500"
        )

        val event2 = PendingTransaction(
            id = "pending_4",
            fingerprint = "fp4",
            refId = null,
            amountPaise = 50000L,
            direction = TransactionType.EXPENSE,
            eventType = EventType.DEBIT,
            merchant = "Swiggy",
            accountHint = "1234",
            occurredAt = 1715000600000L, // 10 minutes later
            categoryId = null,
            confidence = 0.85f,
            needsReview = false,
            status = PendingStatus.PENDING,
            evidenceJson = "Swiggy ₹500"
        )

        val result = DeduplicationEngine.evaluateMatch(event1, event2)
        assertEquals(DedupMatchResult.DISTINCT, result)
    }
}

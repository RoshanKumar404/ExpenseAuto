package com.example.expenseauto.core.data

import com.example.expenseauto.core.model.CategoryKind
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.ParserEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryTest {

    @Test
    fun `parse and calculate transaction values correctly`() {
        val text = "Your A/c **4321 is debited for Rs 1,500.00 at Swiggy on 15-May-24. UPI/498765432100"
        val parsed = ParserEngine.parse("com.snapwork.hdfc", "HDFC", text, System.currentTimeMillis())

        assertEquals(EventType.DEBIT, parsed.type)
        assertEquals(150000L, parsed.amountPaise)
        assertEquals("498765432100", parsed.refId)
        assertEquals("4321", parsed.accountHint)
    }
}

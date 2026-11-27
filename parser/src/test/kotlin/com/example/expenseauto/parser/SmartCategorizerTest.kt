package com.example.expenseauto.parser

import com.example.expenseauto.core.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartCategorizerTest {

    @Test
    fun `food merchants are categorized as CAT_FOOD`() {
        val result1 = SmartCategorizer.suggestCategory(
            merchant = "Swiggy",
            rawText = "Paid Rs 349 at Swiggy via UPI",
            eventType = EventType.DEBIT
        )
        assertEquals(SmartCategorizer.CAT_FOOD, result1)

        val result2 = SmartCategorizer.suggestCategory(
            merchant = "ZOMATO RESTAURANTS",
            rawText = "Debited Rs 520 for Zomato order",
            eventType = EventType.DEBIT
        )
        assertEquals(SmartCategorizer.CAT_FOOD, result2)

        val result3 = SmartCategorizer.suggestCategory(
            merchant = "Domino's Pizza",
            rawText = "Paid Rs 499 at Dominos",
            eventType = EventType.DEBIT
        )
        assertEquals(SmartCategorizer.CAT_FOOD, result3)
    }

    @Test
    fun `quick commerce and grocery merchants are categorized as CAT_GROCERIES`() {
        val blinkit = SmartCategorizer.suggestCategory("Blinkit", "Paid Rs 290 at Blinkit", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_GROCERIES, blinkit)

        val zepto = SmartCategorizer.suggestCategory("Zepto", "Paid Rs 199 at Zepto", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_GROCERIES, zepto)

        val bigbasket = SmartCategorizer.suggestCategory("BigBasket", "Debited Rs 1200 at Bigbasket", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_GROCERIES, bigbasket)

        val dmart = SmartCategorizer.suggestCategory("DMart Ready", "Paid Rs 3400 at DMart", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_GROCERIES, dmart)
    }

    @Test
    fun `e-commerce merchants are categorized as CAT_SHOPPING`() {
        val amazon = SmartCategorizer.suggestCategory("Amazon India", "Debited Rs 1499 at Amazon", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_SHOPPING, amazon)

        val flipkart = SmartCategorizer.suggestCategory("Flipkart", "Paid Rs 899 at Flipkart", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_SHOPPING, flipkart)

        val myntra = SmartCategorizer.suggestCategory("Myntra Designs", "Paid Rs 2100 at Myntra", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_SHOPPING, myntra)
    }

    @Test
    fun `rides and commute merchants are categorized as CAT_TRANSPORT`() {
        val uber = SmartCategorizer.suggestCategory("Uber India", "Paid Rs 340 at Uber", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_TRANSPORT, uber)

        val ola = SmartCategorizer.suggestCategory("Ola Cabs", "Paid Rs 180 at Ola", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_TRANSPORT, ola)

        val irctc = SmartCategorizer.suggestCategory("IRCTC", "Rs 850 debited for IRCTC ticket", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_TRANSPORT, irctc)

        val fastag = SmartCategorizer.suggestCategory(null, "Toll paid Rs 60 via Fastag at Toll Plaza", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_TRANSPORT, fastag)
    }

    @Test
    fun `utility bill and recharge keywords are categorized as CAT_BILLS`() {
        val electricity = SmartCategorizer.suggestCategory("BESCOM", "Electricity bill paid Rs 1400", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_BILLS, electricity)

        val airtel = SmartCategorizer.suggestCategory("Airtel Prepaid", "Recharge successful Rs 399", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_BILLS, airtel)

        val cred = SmartCategorizer.suggestCategory("CRED", "Credit card bill payment via CRED Rs 15000", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_BILLS, cred)
    }

    @Test
    fun `entertainment and streaming services are categorized as CAT_ENTERTAINMENT`() {
        val netflix = SmartCategorizer.suggestCategory("Netflix", "Rs 649 debited for Netflix subscription", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_ENTERTAINMENT, netflix)

        val bms = SmartCategorizer.suggestCategory("BookMyShow", "Paid Rs 700 at Bookmyshow", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_ENTERTAINMENT, bms)
    }

    @Test
    fun `healthcare and pharmacies are categorized as CAT_MEDICAL`() {
        val apollo = SmartCategorizer.suggestCategory("Apollo Pharmacy", "Paid Rs 450 at Apollo", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_MEDICAL, apollo)

        val pharmeasy = SmartCategorizer.suggestCategory("PharmEasy", "Debited Rs 1200 at Pharmeasy", EventType.DEBIT)
        assertEquals(SmartCategorizer.CAT_MEDICAL, pharmeasy)
    }

    @Test
    fun `salary and income credits are categorized as CAT_SALARY or CAT_INVESTMENTS`() {
        val salary = SmartCategorizer.suggestCategory(
            merchant = "Acme Corp",
            rawText = "A/c credited by Rs 75,000 towards Salary for Oct 2024",
            eventType = EventType.CREDIT
        )
        assertEquals(SmartCategorizer.CAT_SALARY, salary)

        val investment = SmartCategorizer.suggestCategory(
            merchant = "Zerodha Broking",
            rawText = "A/c credited with Rs 5,000 from Zerodha payout",
            eventType = EventType.CREDIT
        )
        assertEquals(SmartCategorizer.CAT_INVESTMENTS, investment)

        val refund = SmartCategorizer.suggestCategory(
            merchant = "Amazon Pay",
            rawText = "Refund of Rs 499 credited to A/c",
            eventType = EventType.CREDIT
        )
        assertEquals(SmartCategorizer.CAT_OTHER_INCOME, refund)
    }

    @Test
    fun `unrecognized debit returns null for manual categorization`() {
        val unknown = SmartCategorizer.suggestCategory(
            merchant = "Random XYZ",
            rawText = "Rs 150 debited to Random XYZ",
            eventType = EventType.DEBIT
        )
        assertNull(unknown)
    }
}

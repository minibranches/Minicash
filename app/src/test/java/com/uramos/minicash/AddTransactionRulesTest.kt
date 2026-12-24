package com.uramos.minicash

import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.ui.transactions.FormStep
import com.uramos.minicash.ui.transactions.amountFromConcept
import com.uramos.minicash.ui.transactions.autoFillSource
import com.uramos.minicash.ui.transactions.nextFormStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddTransactionRulesTest {
    private fun tx(note: String, category: Long, account: Long = 1L, type: TransactionType = TransactionType.EXPENSE) =
        TransactionEntity(sourceAccountId = account, categoryId = category, amount = 100L, type = type, date = 0L, note = note)

    private fun fill(concept: String, history: List<TransactionEntity>, type: TransactionType = TransactionType.EXPENSE) =
        autoFillSource(concept, type, history, categoryIds = setOf(10L, 11L), accountIds = setOf(1L, 2L))

    @Test
    fun takesTheMostRecentExactMatchIgnoringAccentsAndNotes() {
        val history = listOf(tx("Café • con leche", 10L, 2L), tx("cafe", 11L))
        assertEquals(history[0], fill("  CAFE ", history))
        assertNull(fill("Caf", history))
        assertNull(fill("", history))
    }

    @Test
    fun skipsOtherTypesAndDeletedCategoriesOrAccounts() {
        val history = listOf(tx("Café", 99L), tx("Café", 10L, 9L), tx("Café", 11L))
        assertEquals(history[2], fill("Café", history))
        assertNull(fill("Café", history, TransactionType.INCOME))
    }

    @Test
    fun amountWrittenAsConcept() {
        assertEquals("8500", amountFromConcept("8500"))
        assertEquals("85.50", amountFromConcept("$85.50"))
        assertEquals("8500", amountFromConcept(" 8,500 "))
        assertEquals("7", amountFromConcept("007"))
        assertNull(amountFromConcept("3 cafés"))
        assertNull(amountFromConcept("0"))
        assertNull(amountFromConcept("1.234"))
        assertNull(amountFromConcept(""))
    }

    @Test
    fun buttonSaysTheNextStep() {
        fun step(concept: String = "Café", cents: Long = 100L, account: Boolean = true, category: Boolean = true) =
            nextFormStep(TransactionType.EXPENSE, concept, cents, account, false, category)
        assertEquals(FormStep.CONCEPT, step(concept = " ", cents = 0L, category = false))
        assertEquals(FormStep.AMOUNT, step(cents = 0L, category = false))
        assertEquals(FormStep.CATEGORY, step(category = false))
        assertEquals(FormStep.ACCOUNT, step(account = false))
        assertEquals(FormStep.READY, step())
    }

    @Test
    fun transferNeedsTwoAccountsAndAnAmount() {
        fun step(cents: Long, destination: Boolean) = nextFormStep(TransactionType.TRANSFER, "", cents, true, destination, false)
        assertEquals(FormStep.NEEDS_TWO_ACCOUNTS, step(100L, false))
        assertEquals(FormStep.AMOUNT, step(0L, true))
        assertEquals(FormStep.READY, step(100L, true))
    }
}

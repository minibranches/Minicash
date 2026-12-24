package com.uramos.minicash

import com.uramos.minicash.data.Ledger
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.BudgetItemEntity
import com.uramos.minicash.data.local.entities.BudgetItemType
import com.uramos.minicash.data.local.entities.CreditEntity
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.ui.transactions.AddTransactionViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** El formulario de alta: monto tecleado o precargado y sugerencias por concepto. */
@RunWith(RobolectricTestRunner::class)
class AddTransactionFormTest {

    private lateinit var db: MinicashDatabase
    private lateinit var add: AddTransactionViewModel

    @Before
    fun setUp() {
        db = TestSupport.database()
        runBlocking {
            TestSupport.seed(db)
            listOf("Café de olla", "Cine").forEachIndexed { i, note ->
                db.transactionDao().insertTransaction(
                    TransactionEntity(sourceAccountId = 1, categoryId = 1, amount = 100, type = TransactionType.EXPENSE, date = i.toLong(), note = note)
                )
            }
        }
        add = AddTransactionViewModel(Ledger(db), db.accountDao(), db.categoryDao(), db.transactionDao())
    }

    @After
    fun tearDown() = db.close()

    private fun suggestions() = add.uiState.value.autocompleteSuggestions.map { it.concept }

    private fun type(concept: String) {
        add.setConcept(concept)
        TestSupport.settle()
    }

    @Test
    fun elTecladoNoAdmiteMasDeDosDecimales() {
        "1.999".forEach { add.onKeypadPress(it.toString()) }

        assertEquals("1.99", add.uiState.value.amountExpression)
    }

    @Test
    fun unPlaneadoGrandeSePrecargaComoNumeroNormal() {
        add.prefillForBudgetItem(
            BudgetItemEntity(concept = "Enganche", amount = 1_000_000_000, type = BudgetItemType.EXPENSE, responsible = "", fortnightKey = "2026-12-Q1")
        )

        assertEquals("10000000", add.uiState.value.amountExpression)
    }

    private fun planned() = runBlocking {
        db.budgetDao().insertItem(
            BudgetItemEntity(id = 7, concept = "Renta", amount = 500, type = BudgetItemType.EXPENSE, responsible = "", fortnightKey = "2026-12-Q1")
        )
        db.budgetDao().getAllBudgetItemsList().single()
    }

    private fun paid() = runBlocking { db.budgetDao().getAllBudgetItemsList().single().isPaid }

    private fun save() {
        val before = runBlocking { db.transactionDao().getAllTransactionsList().size }
        add.setSourceAccount(1)
        add.onCategorySelect(1)
        add.saveTransaction {}
        TestSupport.settle()
        assertEquals(before + 1, runBlocking { db.transactionDao().getAllTransactionsList().size })
    }

    @Test
    fun elPlaneadoSeMarcaPagadoAlGuardarYNoAntes() {
        add.prefillForBudgetItem(planned())
        assertEquals(false, paid())

        save()

        assertEquals(true, paid())
    }

    @Test
    fun cerrarLaHojaNoMarcaNiSeArrastraAlSiguienteMovimiento() {
        add.prefillForBudgetItem(planned())
        add.resetForm()
        add.setConcept("Otra cosa")
        add.onKeypadPress("3")

        save()

        assertEquals(false, paid())
    }

    @Test
    fun laCuotaSeCuentaAlGuardarElPago() {
        runBlocking {
            db.creditDao().insertCredit(
                CreditEntity(id = 4, article = "Tele", institution = "", originalPrice = 0, totalInstallments = 3, paidInstallments = 1, monthlyAmount = 200, purchaseDate = 0, responsible = "", totalAmount = 600)
            )
        }
        fun installments() = runBlocking { db.creditDao().getAllCreditsList().single().paidInstallments }
        add.prefillForCredit(4, 200, "Tele", "")
        assertEquals(1, installments())

        save()

        assertEquals(2, installments())
    }

    @Test
    fun sugiereSinImportarAcentosYSigueLoUltimoEscrito() {
        type("cafe")
        assertEquals(listOf("Café de olla"), suggestions())

        add.setConcept("ca")
        type("ci")
        assertEquals(listOf("Cine"), suggestions())

        type("c")
        assertEquals(emptyList<String>(), suggestions())
    }

    @Test
    fun unConceptoYaUsadoLlenaCategoriaYCuentaYLasRetiraAlCambiarlo() {
        type("cine")
        assertEquals(1L, add.uiState.value.selectedCategoryId)
        assertEquals(1L, add.uiState.value.selectedAccountId)

        type("cines")
        assertEquals(null, add.uiState.value.selectedCategoryId)
        assertEquals(null, add.uiState.value.selectedAccountId)
    }

    @Test
    fun loElegidoAManoNoLoPisaElLlenado() {
        add.onAccountSelect(2)
        add.onCategorySelect(5)

        type("cine")

        assertEquals(5L, add.uiState.value.selectedCategoryId)
        assertEquals(2L, add.uiState.value.selectedAccountId)
    }

    @Test
    fun unNumeroEnElConceptoPasaAlMonto() {
        add.setConcept("8,500")

        assertEquals(true, add.moveConceptToAmount())
        assertEquals("8500", add.uiState.value.amountExpression)
        assertEquals("", add.uiState.value.concept)

        add.setConcept("12")
        assertEquals(false, add.moveConceptToAmount())
    }

    @Test
    fun elBorradorSeRetomaConSuPagoPendienteOSeDescarta() {
        add.prefillForBudgetItem(planned())
        add.keepDraft()
        add.resetForm()
        assertEquals("", add.uiState.value.concept)

        add.resumeDraft()

        assertEquals("Renta", add.uiState.value.concept)
        assertEquals(true, add.uiState.value.resumed)
        assertEquals(null, add.draft.value)
        save()
        assertEquals(true, paid())

        add.setConcept("Otro")
        add.keepDraft()
        add.resetForm()
        add.discardDraft()
        add.resumeDraft()
        assertEquals("", add.uiState.value.concept)
    }
}

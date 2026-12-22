package com.uramos.minicash

import com.uramos.minicash.data.Ledger
import com.uramos.minicash.data.Settles
import com.uramos.minicash.data.local.entities.CreditEntity
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

/** «Pagar mes» cuenta la mensualidad y anota el mes cubierto, con movimiento o sin él. */
@RunWith(RobolectricTestRunner::class)
class PaidCreditLedgerTest {

    private fun credit(paymentDay: Int? = 15) = CreditEntity(
        id = 1, article = "Sala", institution = "Banco", responsible = "Yo", purchaseDate = 0,
        totalInstallments = 12, paidInstallments = 3, monthlyAmount = 1_000, originalPrice = 12_000,
        totalAmount = 12_000, paymentDay = paymentDay, paymentOverride = true
    )

    private fun millis(date: LocalDate) = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun sinMovimientoAnotaElMesYUnDobleToqueNoCuentaDos() = runBlocking {
        val db = TestSupport.database()
        db.creditDao().insertCredits(listOf(credit()))
        val ledger = Ledger(db)

        ledger.payInstallment(1, expectedPaid = 3, today = LocalDate.of(2026, 12, 12))
        ledger.payInstallment(1, expectedPaid = 3, today = LocalDate.of(2026, 12, 12))

        val paid = db.creditDao().getCredit(1)!!
        assertEquals(4, paid.paidInstallments)
        assertEquals("2026-12", paid.paidThroughMonth)
        db.close()
    }

    @Test
    fun conMovimientoUsaLaFechaDelPago() = runBlocking {
        val db = TestSupport.database()
        TestSupport.seed(db)
        db.creditDao().insertCredits(listOf(credit()))

        Ledger(db).add(
            TransactionEntity(
                sourceAccountId = 1, categoryId = null, amount = 1_000, type = TransactionType.EXPENSE,
                date = millis(LocalDate.of(2026, 11, 14)), note = null
            ),
            Settles.Installment(1)
        )

        assertEquals("2026-11", db.creditDao().getCredit(1)!!.paidThroughMonth)
        db.close()
    }

    @Test
    fun sinDiaDePagoSoloCuentaLaMensualidad() = runBlocking {
        val db = TestSupport.database()
        db.creditDao().insertCredits(listOf(credit(paymentDay = null)))

        Ledger(db).payInstallment(1)

        val paid = db.creditDao().getCredit(1)!!
        assertEquals(4, paid.paidInstallments)
        assertNull(paid.paidThroughMonth)
        db.close()
    }
}

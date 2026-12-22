package com.uramos.minicash

import com.uramos.minicash.data.util.PaymentSchedule
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaidCreditTest {

    private fun date(m: Int, d: Int, y: Int = 2026) = LocalDate.of(y, m, d)
    private fun month(m: Int, y: Int = 2026) = YearMonth.of(y, m)
    private fun covered(day: Int, through: YearMonth?, today: LocalDate) =
        PaymentSchedule.monthCoveredByPayment(day, through, today)

    @Test
    fun `sin registro cubre el vencimiento mas cercano`() {
        assertEquals(month(12), covered(15, null, date(12, 12)))   // adelantado
        assertEquals(month(12), covered(15, null, date(12, 15)))   // el mismo día
        assertEquals(month(12), covered(15, null, date(12, 18)))   // tarde por unos días
        assertEquals(month(1, 2027), covered(3, null, date(12, 29))) // cambio de año
    }

    @Test
    fun `con registro cubre el mes siguiente al ya cubierto`() {
        assertEquals(month(12), covered(15, month(11), date(12, 10)))
        // Atrasado: cubre noviembre y el aviso de diciembre sigue
        assertEquals(month(11), covered(10, month(10), date(12, 1)))
        // Dos pagos seguidos cubren dos meses
        assertEquals(month(1, 2027), covered(15, month(12), date(12, 12)))
    }

    @Test
    fun `un registro muy viejo salta al ultimo vencimiento`() {
        assertEquals(month(12), covered(10, month(7), date(12, 20)))
    }

    @Test
    fun `el aviso se omite solo si el vencimiento esta cubierto`() {
        assertTrue(PaymentSchedule.isCovered(date(12, 15), month(12)))
        assertFalse(PaymentSchedule.isCovered(date(1, 15, 2027), month(12)))
        assertFalse(PaymentSchedule.isCovered(date(12, 15), null))
    }

    @Test
    fun `el proximo pago pendiente salta lo ya pagado, tambien con dia 31`() {
        assertEquals(date(1, 15, 2027), PaymentSchedule.nextUnpaidPayment(15, month(12), date(12, 12)))
        assertEquals(date(12, 15), PaymentSchedule.nextUnpaidPayment(15, month(11), date(12, 12)))
        assertEquals(date(2, 28, 2027), PaymentSchedule.nextUnpaidPayment(31, month(1, 2027), date(1, 20, 2027)))
    }

    @Test
    fun `un mes mal escrito se ignora`() {
        assertNull(PaymentSchedule.parseMonth("diciembre"))
        assertNull(PaymentSchedule.parseMonth(null))
        assertEquals(month(12), PaymentSchedule.parseMonth("2026-12"))
    }
}

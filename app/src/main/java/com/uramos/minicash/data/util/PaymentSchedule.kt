package com.uramos.minicash.data.util

import com.uramos.minicash.data.local.entities.CreditEntity
import com.uramos.minicash.data.local.entities.CreditInstitutionEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Cálculo de fechas de pago de compras a meses con un día fijo del mes. */
object PaymentSchedule {

    /**
     * Día de pago y aviso que aplican a [credit]: los propios si los sobrescribe, y si no los de su
     * [institution] (null si la compra no tiene institución).
     */
    fun effectivePayment(credit: CreditEntity, institution: CreditInstitutionEntity?): Pair<Int?, Int?> =
        if (credit.paymentOverride) credit.paymentDay to credit.reminderDaysBefore
        else institution?.let { it.paymentDay to it.reminderDaysBefore } ?: (null to null)

    /** Fecha del pago en [month]; si el mes no tiene ese día (29, 30, 31) se usa el último día del mes. */
    fun dateIn(month: YearMonth, paymentDay: Int): LocalDate =
        month.atDay(paymentDay.coerceIn(1, month.lengthOfMonth()))

    /** Próximo pago a partir de [today] (hoy cuenta si es el día de pago). */
    fun nextPayment(paymentDay: Int, today: LocalDate): LocalDate {
        val thisMonth = dateIn(YearMonth.from(today), paymentDay)
        return if (!thisMonth.isBefore(today)) thisMonth else dateIn(YearMonth.from(today).plusMonths(1), paymentDay)
    }

    fun daysUntilNextPayment(paymentDay: Int, today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, nextPayment(paymentDay, today))

    /** Mes guardado como «2026-12»; nulo si no hay o no se entiende. */
    fun parseMonth(raw: String?): YearMonth? = raw?.let { runCatching { YearMonth.parse(it) }.getOrNull() }

    /**
     * Mes de pago que cubre una mensualidad pagada en [today]. Con un mes ya cubierto es el siguiente, así un pago
     * atrasado no silencia el próximo aviso y dos pagos seguidos cubren dos meses; si el registro quedó muy atrás, es
     * el último vencimiento. Sin registro, es el vencimiento más cercano a hoy (anterior o siguiente).
     */
    fun monthCoveredByPayment(paymentDay: Int, paidThrough: YearMonth?, today: LocalDate): YearMonth {
        val next = nextPayment(paymentDay, today)
        val last = if (next == today) next else dateIn(YearMonth.from(next).minusMonths(1), paymentDay)
        if (paidThrough != null) return maxOf(paidThrough.plusMonths(1), YearMonth.from(last))
        val nextIsCloser = ChronoUnit.DAYS.between(today, next) <= ChronoUnit.DAYS.between(last, today)
        return YearMonth.from(if (nextIsCloser) next else last)
    }

    /** `true` si el pago que vence en [due] ya se hizo. */
    fun isCovered(due: LocalDate, paidThrough: YearMonth?): Boolean =
        paidThrough != null && YearMonth.from(due) <= paidThrough

    /** Próximo pago que todavía falta hacer: el siguiente vencimiento, o el primero después de lo ya cubierto. */
    fun nextUnpaidPayment(paymentDay: Int, paidThrough: YearMonth?, today: LocalDate): LocalDate {
        val next = nextPayment(paymentDay, today)
        return if (paidThrough != null && isCovered(next, paidThrough)) dateIn(paidThrough.plusMonths(1), paymentDay) else next
    }

    /** `true` si hoy toca avisar: faltan exactamente [daysBefore] días para el próximo pago (0 = el mismo día). */
    fun shouldNotify(paymentDay: Int, daysBefore: Int, today: LocalDate): Boolean =
        daysUntilNextPayment(paymentDay, today) == daysBefore.toLong()
}
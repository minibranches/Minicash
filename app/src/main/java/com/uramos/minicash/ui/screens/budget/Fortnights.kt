package com.uramos.minicash.ui.screens.budget

import com.uramos.minicash.data.local.entities.BudgetItemEntity
import com.uramos.minicash.data.local.entities.BudgetItemType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** Una quincena: la primera (días 1 a 15) o la segunda (del 16 al fin de mes) de un mes. */
data class Fortnight(val year: Int, val month: Int, val half: Int) {
    /** Clave con la que se guardan sus planeados («2026-12-Q1»). */
    val key: String get() = String.format(Locale.US, "%04d-%02d-Q%d", year, month, half)

    /** La quincena [delta] lugares después (o antes, si es negativo), pasando de mes y de año cuando toca. */
    fun shifted(delta: Int): Fortnight {
        val index = year * 24 + (month - 1) * 2 + (half - 1) + delta
        return Fortnight(Math.floorDiv(index, 24), Math.floorMod(index, 24) / 2 + 1, Math.floorMod(index, 2) + 1)
    }

    companion object {
        /** La quincena a la que pertenece [date]. */
        fun containing(date: LocalDate) = Fortnight(date.year, date.monthValue, if (date.dayOfMonth <= 15) 1 else 2)

        /** Lee una clave «aaaa-mm-Qn»; nulo si no tiene ese formato. */
        fun parse(key: String): Fortnight? {
            val match = Regex("""^(\d{4})-(\d{2})-Q([12])$""").find(key) ?: return null
            return Fortnight(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
        }
    }
}

/**
 * La quincena con la que abre la pantalla: la del último pago recibido (la anterior a la de hoy) o, si sus gastos ya
 * están cubiertos y la siguiente tiene algún gasto planeado, la siguiente. Una sola quincena más: nunca se salta de largo.
 */
fun defaultFortnight(today: LocalDate, itemsOf: (Fortnight) -> List<BudgetItemEntity>): Fortnight {
    val last = Fortnight.containing(today).shifted(-1)
    val next = last.shifted(1)
    val advance = isFortnightCovered(itemsOf(last)) && itemsOf(next).any { it.type == BudgetItemType.EXPENSE }
    return if (advance) next else last
}

/** Una quincena está cubierta si tiene gastos y todos ya se ejecutaron; los ingresos pendientes no cuentan. */
fun isFortnightCovered(items: List<BudgetItemEntity>): Boolean {
    val expenses = items.filter { it.type == BudgetItemType.EXPENSE }
    return expenses.isNotEmpty() && expenses.all { it.isPaid }
}

/** Planeados por fecha ascendente; los que no tienen fecha van al final y los empates siguen el orden de captura (id). */
fun sortBudgetItems(items: List<BudgetItemEntity>): List<BudgetItemEntity> =
    items.sortedWith(compareBy<BudgetItemEntity> { it.dueDate == null }.thenBy { it.dueDate ?: 0L }.thenBy { it.id })

/**
 * Fecha de un planeado al copiarlo de la quincena [sourceKey] al mes [targetYear]-[targetMonth]: conserva el día y la
 * hora, y también cuántos meses antes o después de su quincena caía (un planeado de la 2ª de noviembre con fecha 5 de
 * diciembre cae el 5 de enero al copiarlo a la 2ª de diciembre). El día se ajusta al largo del mes.
 */
fun shiftDueDate(dueDate: Long, sourceKey: String, targetYear: Int, targetMonth: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
    val original = Instant.ofEpochMilli(dueDate).atZone(zone)
    val source = Fortnight.parse(sourceKey)
    val offset = if (source == null) 0
    else (original.year * 12 + original.monthValue) - (source.year * 12 + source.month)
    val targetIndex = targetYear * 12 + (targetMonth - 1) + offset
    val target = YearMonth.of(Math.floorDiv(targetIndex, 12), Math.floorMod(targetIndex, 12) + 1)
    val day = original.dayOfMonth.coerceAtMost(target.lengthOfMonth())
    return original.withYear(target.year).withMonth(target.monthValue).withDayOfMonth(day).toInstant().toEpochMilli()
}

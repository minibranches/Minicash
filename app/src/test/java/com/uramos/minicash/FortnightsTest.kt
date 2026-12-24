package com.uramos.minicash

import com.uramos.minicash.data.local.entities.BudgetItemEntity
import com.uramos.minicash.data.local.entities.BudgetItemType
import com.uramos.minicash.ui.screens.budget.Fortnight
import com.uramos.minicash.ui.screens.budget.defaultFortnight
import com.uramos.minicash.ui.screens.budget.isFortnightCovered
import com.uramos.minicash.ui.screens.budget.shiftDueDate
import com.uramos.minicash.ui.screens.budget.sortBudgetItems
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FortnightsTest {

    private val zone = ZoneId.systemDefault()
    private fun millis(y: Int, m: Int, d: Int, h: Int = 0) =
        LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun item(id: Long, type: BudgetItemType = BudgetItemType.EXPENSE, paid: Boolean = false, due: Long? = null) =
        BudgetItemEntity(id = id, type = type, concept = "c$id", amount = 100, dueDate = due, responsible = "", fortnightKey = "k", isPaid = paid)

    @Test
    fun `avanzar y retroceder pasa de mes y de ano`() {
        assertEquals(Fortnight(2026, 12, 2), Fortnight(2026, 12, 1).shifted(1))
        assertEquals(Fortnight(2027, 1, 1), Fortnight(2026, 12, 2).shifted(1))
        assertEquals(Fortnight(2025, 12, 2), Fortnight(2026, 1, 1).shifted(-1))
        assertEquals(Fortnight(2026, 3, 1), Fortnight(2026, 1, 1).shifted(4))
        assertEquals(Fortnight(2026, 6, 2), Fortnight(2026, 6, 2).shifted(0))
    }

    @Test
    fun `la clave se escribe y se lee igual`() {
        val f = Fortnight(2026, 3, 2)
        assertEquals("2026-03-Q2", f.key)
        assertEquals(f, Fortnight.parse(f.key))
        assertNull(Fortnight.parse("2026-3-Q2"))
        assertNull(Fortnight.parse("2026-03-Q3"))
    }

    @Test
    fun `la quincena de hoy depende del dia del mes`() {
        assertEquals(Fortnight(2026, 12, 1), Fortnight.containing(LocalDate.of(2026, 12, 15)))
        assertEquals(Fortnight(2026, 12, 2), Fortnight.containing(LocalDate.of(2026, 12, 16)))
    }

    @Test
    fun `sin gastos cubiertos abre la del ultimo pago`() {
        // 19 dic: hoy es la 2ª de diciembre, el último pago fue la 1ª de diciembre
        assertEquals(Fortnight(2026, 12, 1), defaultFortnight(LocalDate.of(2026, 12, 19)) { emptyList() })
        // 3 ene: hoy es la 1ª de enero, el último pago fue la 2ª de diciembre
        assertEquals(Fortnight(2026, 12, 2), defaultFortnight(LocalDate.of(2027, 1, 3)) { emptyList() })
    }

    private val covered = listOf(item(1, paid = true), item(2, paid = true), item(3, BudgetItemType.INCOME, paid = false))

    private fun defaultWith(today: LocalDate, vararg items: Pair<Fortnight, List<BudgetItemEntity>>) =
        defaultFortnight(today) { items.toMap()[it].orEmpty() }

    @Test
    fun `cubierta y con gastos en la siguiente, abre la siguiente`() {
        val today = LocalDate.of(2026, 12, 19)
        val next = Fortnight(2026, 12, 2)
        assertEquals(next, defaultWith(today, Fortnight(2026, 12, 1) to covered, next to listOf(item(4))))
        // Ya pagada también cuenta como que hay algo planeado
        assertEquals(next, defaultWith(today, Fortnight(2026, 12, 1) to covered, next to listOf(item(4, paid = true))))
    }

    @Test
    fun `el avance tambien cruza de diciembre a enero`() {
        assertEquals(
            Fortnight(2027, 1, 1),
            defaultWith(LocalDate.of(2027, 1, 3), Fortnight(2026, 12, 2) to covered, Fortnight(2027, 1, 1) to listOf(item(4)))
        )
    }

    @Test
    fun `cubierta pero sin gastos en la siguiente, se queda`() {
        val today = LocalDate.of(2026, 12, 19)
        val last = Fortnight(2026, 12, 1)
        assertEquals(last, defaultWith(today, last to covered))
        assertEquals(last, defaultWith(today, last to covered, Fortnight(2026, 12, 2) to listOf(item(4, BudgetItemType.INCOME))))
    }

    @Test
    fun `sin cubrir se queda aunque la siguiente tenga gastos`() {
        val last = Fortnight(2026, 12, 1)
        assertEquals(
            last,
            defaultWith(LocalDate.of(2026, 12, 19), last to listOf(item(1)), Fortnight(2026, 12, 2) to listOf(item(4)))
        )
    }

    @Test
    fun `solo cuenta como cubierta si hay gastos y todos estan ejecutados`() {
        assertFalse(isFortnightCovered(emptyList()))
        assertFalse(isFortnightCovered(listOf(item(1, BudgetItemType.INCOME, paid = true))))
        assertFalse(isFortnightCovered(listOf(item(1, paid = true), item(2, paid = false))))
        assertTrue(isFortnightCovered(listOf(item(1, paid = true), item(2, BudgetItemType.INCOME, paid = false))))
    }

    @Test
    fun `se ordena por fecha ascendente con los sin fecha al final`() {
        val items = listOf(
            item(1, due = millis(2026, 12, 20)),
            item(2, due = null),
            item(3, due = millis(2026, 12, 5)),
            item(4, due = millis(2026, 12, 5)),
            item(5, due = null)
        )
        assertEquals(listOf(3L, 4L, 1L, 2L, 5L), sortBudgetItems(items).map { it.id })
    }

    @Test
    fun `al copiar conserva el dia, la hora y el mes relativo`() {
        // Misma quincena: día 5 de diciembre copiado a enero → 5 de enero, a las 9
        assertEquals(millis(2027, 1, 5, 9), shiftDueDate(millis(2026, 12, 5, 9), "2026-12-Q1", 2027, 1))
        // La 2ª de noviembre con fecha 5 de diciembre cae el 5 de enero al copiarla a la 2ª de diciembre
        assertEquals(millis(2027, 1, 5), shiftDueDate(millis(2026, 12, 5), "2026-11-Q2", 2026, 12))
    }

    @Test
    fun `al copiar a un mes mas corto ajusta el dia`() {
        assertEquals(millis(2027, 2, 28), shiftDueDate(millis(2026, 12, 31), "2026-12-Q2", 2027, 2))
    }
}

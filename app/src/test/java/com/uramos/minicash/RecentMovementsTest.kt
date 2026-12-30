package com.uramos.minicash

import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.data.preferences.DEFAULT_RECENT_COUNT
import com.uramos.minicash.data.preferences.recentCountOf
import com.uramos.minicash.ui.utils.endOfDayMillis
import com.uramos.minicash.ui.utils.groupTransactionsByDate
import com.uramos.minicash.ui.utils.netTotalOf
import com.uramos.minicash.ui.utils.startOfDayMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class RecentMovementsTest {

    private fun at(day: Int, hour: Int): Long =
        LocalDateTime.of(2026, 3, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun tx(id: Long, type: TransactionType, amount: Long, date: Long) =
        TransactionEntity(id = id, amount = amount, type = type, sourceAccountId = 1, date = date)

    private val day = listOf(
        tx(1, TransactionType.EXPENSE, 700, at(10, 9)),
        tx(2, TransactionType.INCOME, 5_000, at(10, 12)),
        tx(3, TransactionType.TRANSFER, 9_999, at(10, 15)),
        tx(4, TransactionType.EXPENSE, 300, at(10, 23))
    )

    @Test
    fun `el total del dia incluye filas no visibles y omite transferencias`() {
        val visible = day.takeLast(1)
        val totals = mapOf(startOfDayMillis(at(10, 23)) to netTotalOf(day))
        assertEquals(4_000L, groupTransactionsByDate(visible, totals).single().dayNetTotal)
    }

    @Test
    fun `sin totales dados el grupo suma sus filas`() {
        assertEquals(-300L, groupTransactionsByDate(day.takeLast(1)).single().dayNetTotal)
    }

    @Test
    fun `los limites del dia abarcan sus movimientos y nada mas`() {
        val start = startOfDayMillis(at(10, 12))
        val end = endOfDayMillis(at(10, 12))
        assertEquals(at(10, 0), start)
        assertEquals(at(11, 0) - 1, end)
        assertTrue(day.all { it.date in start..end })
    }

    @Test
    fun `la cantidad de recientes invalida vuelve a la de fabrica`() {
        assertEquals(20, recentCountOf(20))
        assertEquals(DEFAULT_RECENT_COUNT, recentCountOf(null))
        assertEquals(DEFAULT_RECENT_COUNT, recentCountOf(7))
    }
}

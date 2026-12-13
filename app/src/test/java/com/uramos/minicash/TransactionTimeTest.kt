package com.uramos.minicash

import com.uramos.minicash.ui.screens.budget.executedAt
import com.uramos.minicash.ui.utils.combineDayAndTime
import com.uramos.minicash.ui.utils.hasTimeOfDay
import com.uramos.minicash.ui.utils.hourAndMinute
import com.uramos.minicash.ui.utils.withPickedDate
import com.uramos.minicash.ui.utils.withTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionTimeTest {

    private val zone = ZoneId.systemDefault()
    private fun millis(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, s: Int = 0) =
        LocalDateTime.of(y, m, d, h, min, s).atZone(zone).toInstant().toEpochMilli()
    private fun utcMidnight(y: Int, m: Int, d: Int) =
        LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `elegir otro dia conserva la hora del movimiento`() {
        val current = millis(2026, 12, 10, 14, 32, 45)
        val result = withPickedDate(utcMidnight(2026, 12, 3), current)
        assertEquals(millis(2026, 12, 3, 14, 32, 45), result)
    }

    @Test
    fun `cambiar la hora conserva el dia y deja en cero segundos`() {
        val current = millis(2026, 12, 10, 14, 32, 45)
        assertEquals(millis(2026, 12, 10, 9, 5), withTime(current, 9, 5))
        assertEquals(9 to 5, hourAndMinute(withTime(current, 9, 5)))
    }

    @Test
    fun `la medianoche exacta se considera sin hora`() {
        assertFalse(hasTimeOfDay(millis(2026, 12, 10)))
        assertTrue(hasTimeOfDay(millis(2026, 12, 10, 0, 1)))
        assertTrue(hasTimeOfDay(millis(2026, 12, 10, 23, 59)))
    }

    @Test
    fun `dos movimientos del mismo dia se ordenan por su hora`() {
        val manana = withTime(millis(2026, 12, 10, 12), 8, 0)
        val tarde = withTime(millis(2026, 12, 10, 12), 18, 30)
        assertTrue(tarde > manana)
    }

    @Test
    fun `un planeado ejecutado toma su dia y la hora de ahora`() {
        val due = millis(2026, 12, 5)
        val now = millis(2026, 12, 12, 16, 20, 11)
        assertEquals(millis(2026, 12, 5, 16, 20, 11), executedAt(due, now))
        assertEquals(now, executedAt(null, now))
        assertEquals(millis(2026, 12, 5, 16, 20, 11), combineDayAndTime(due, now))
    }
}

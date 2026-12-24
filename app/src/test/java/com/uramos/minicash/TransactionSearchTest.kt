package com.uramos.minicash

import com.uramos.minicash.ui.screens.transactions.matchesSearch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSearchTest {

    @Test
    fun `busca en el concepto y las notas sin distinguir mayusculas`() {
        assertTrue(matchesSearch("Gas", "gas"))
        assertTrue(matchesSearch("Factura de gas", "GAS"))
        assertTrue(matchesSearch("Recibo • pagado en la gasera", "gas"))
    }

    @Test
    fun `un movimiento sin la palabra no coincide aunque sea un gasto`() {
        assertFalse(matchesSearch("Tortillas", "gas"))
        assertFalse(matchesSearch(null, "gas"))
    }

    @Test
    fun `la busqueda vacia muestra todo`() {
        assertTrue(matchesSearch("Tortillas", ""))
        assertTrue(matchesSearch(null, "  "))
    }
}

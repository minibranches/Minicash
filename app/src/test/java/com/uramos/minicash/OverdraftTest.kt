package com.uramos.minicash

import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.AccountType
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.data.util.balanceAfterSave
import com.uramos.minicash.data.util.overdraftBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OverdraftTest {

    private fun account(id: Long, balance: Long, type: AccountType = AccountType.DEBIT) =
        AccountEntity(id = id, name = "Cuenta $id", type = type, balance = balance)

    private fun tx(source: Long, amount: Long, type: TransactionType, destination: Long? = null) =
        TransactionEntity(sourceAccountId = source, destinationAccountId = destination, categoryId = null, amount = amount, type = type, date = 0L, note = null)

    @Test
    fun `un gasto mayor al saldo avisa con el saldo resultante`() {
        assertEquals(-2_000L, overdraftBalance(account(1, 10_000), TransactionType.EXPENSE, 12_000))
    }

    @Test
    fun `un gasto que cabe o deja saldo en cero no avisa`() {
        assertNull(overdraftBalance(account(1, 10_000), TransactionType.EXPENSE, 10_000))
        assertNull(overdraftBalance(account(1, 10_000), TransactionType.EXPENSE, 4_000))
    }

    @Test
    fun `una transferencia que rebasa el saldo de origen avisa`() {
        assertEquals(-500L, overdraftBalance(account(1, 1_000), TransactionType.TRANSFER, 1_500))
    }

    @Test
    fun `los ingresos y las tarjetas de credito no avisan`() {
        assertNull(overdraftBalance(account(1, 0), TransactionType.INCOME, 9_999))
        assertNull(overdraftBalance(account(2, -5_000, AccountType.CREDIT_CARD), TransactionType.EXPENSE, 3_000))
    }

    @Test
    fun `sin cuenta o sin monto no hay aviso`() {
        assertNull(overdraftBalance(null, TransactionType.EXPENSE, 1_000))
        assertNull(overdraftBalance(account(1, 100), TransactionType.EXPENSE, 0))
    }

    @Test
    fun `al editar se revierte primero el movimiento original`() {
        // Saldo actual 2 000 ya incluye un gasto de 8 000: sin ese gasto había 10 000
        val original = tx(source = 1, amount = 8_000, type = TransactionType.EXPENSE)
        assertNull(overdraftBalance(account(1, 2_000), TransactionType.EXPENSE, 9_000, original))
        assertEquals(-1_000L, overdraftBalance(account(1, 2_000), TransactionType.EXPENSE, 11_000, original))
        assertEquals(1_000L, balanceAfterSave(account(1, 2_000), TransactionType.EXPENSE, 9_000, original))
    }

    @Test
    fun `una cuenta que era destino del original recupera lo que recibio`() {
        val original = tx(source = 1, amount = 3_000, type = TransactionType.TRANSFER, destination = 2)
        // La cuenta 2 recibió 3 000 (saldo 5 000 actual); sin esa transferencia tenía 2 000
        assertEquals(-1_000L, overdraftBalance(account(2, 5_000), TransactionType.EXPENSE, 3_000, original))
    }
}

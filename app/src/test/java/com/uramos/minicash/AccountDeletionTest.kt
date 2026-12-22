package com.uramos.minicash

import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.AccountType
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.data.preferences.UserPreferences
import com.uramos.minicash.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountDeletionTest {

    private lateinit var db: MinicashDatabase
    private lateinit var settings: SettingsViewModel

    @Before
    fun setUp() {
        db = TestSupport.database()
        runBlocking {
            TestSupport.seed(db)
            db.transactionDao().insertTransaction(
                TransactionEntity(type = TransactionType.TRANSFER, amount = 100, date = 1, sourceAccountId = 1, destinationAccountId = 2)
            )
        }
        settings = SettingsViewModel(db.accountDao(), db.categoryDao(), UserPreferences(TestSupport.context), db)
        TestSupport.settle()
    }

    @After
    fun tearDown() = db.close()

    private fun delete(id: Long) {
        settings.deleteAccount(runBlocking { db.accountDao().getAccountById(id)!! })
        TestSupport.settle()
    }

    private fun accountIds() = runBlocking { db.accountDao().getAllAccountsList().map { it.id }.sorted() }

    @Test
    fun noSeBorraUnaCuentaQueEsOrigenDeMovimientos() {
        delete(1)
        assertEquals(listOf(1L, 2L), accountIds())
    }

    @Test
    fun noSeBorraUnaCuentaQueEsDestinoDeMovimientos() {
        delete(2)
        assertEquals(listOf(1L, 2L), accountIds())
    }

    @Test
    fun unaCuentaSinMovimientosSiSeBorra() {
        runBlocking { db.accountDao().insertAccount(AccountEntity(id = 3, name = "Nueva", type = AccountType.CASH, balance = 0)) }
        delete(3)
        assertEquals(listOf(1L, 2L), accountIds())
    }
}

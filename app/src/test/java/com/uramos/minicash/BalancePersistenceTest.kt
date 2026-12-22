package com.uramos.minicash

import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.data.Ledger
import com.uramos.minicash.ui.screens.home.HomeViewModel
import com.uramos.minicash.ui.transactions.AddTransactionViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Alta, edición, borrado y deshacer contra una base real: el saldo debe acompañar siempre al movimiento. */
@RunWith(RobolectricTestRunner::class)
class BalancePersistenceTest {

    private lateinit var db: MinicashDatabase
    private lateinit var add: AddTransactionViewModel
    private lateinit var home: HomeViewModel
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @Before
    fun setUp() {
        db = TestSupport.database()
        runBlocking { TestSupport.seed(db) }
        add = AddTransactionViewModel(Ledger(db), db.accountDao(), db.categoryDao(), db.transactionDao())
        home = HomeViewModel(Ledger(db), db.accountDao(), db.transactionDao(), db.categoryDao())
        scope.launch { add.accounts.collect() }
        TestSupport.settle()
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun balances() = runBlocking { db.accountDao().getAllAccountsList().sortedBy { it.id }.map { it.balance } }
    private fun transactions() = runBlocking { db.transactionDao().getAllTransactionsList() }

    private fun save(type: TransactionType): TransactionEntity {
        add.onTypeChange(type)
        "250".forEach { add.onKeypadPress(it.toString()) }
        add.setSourceAccount(1)
        add.setDestinationAccount(2)
        add.onCategorySelect(1)
        add.setConcept("Prueba")
        add.saveTransaction {}
        TestSupport.settle()
        return transactions().single()
    }

    private val expected = mapOf(
        TransactionType.EXPENSE to listOf(75_000L, 50_000L),
        TransactionType.INCOME to listOf(125_000L, 50_000L),
        TransactionType.TRANSFER to listOf(75_000L, 75_000L)
    )
    private val untouched = listOf(100_000L, 50_000L)

    private fun cycle(type: TransactionType) {
        val saved = save(type)
        assertEquals(expected[type], balances())

        home.deleteTransaction(saved)
        TestSupport.settle()
        assertEquals(untouched, balances())
        assertEquals(emptyList<TransactionEntity>(), transactions())

        home.restoreTransactions(listOf(saved))
        TestSupport.settle()
        assertEquals(expected[type], balances())

        home.updateTransaction(saved.copy(amount = 1_000))
        TestSupport.settle()
        val delta = when (type) {
            TransactionType.EXPENSE -> listOf(99_000L, 50_000L)
            TransactionType.INCOME -> listOf(101_000L, 50_000L)
            TransactionType.TRANSFER -> listOf(99_000L, 51_000L)
        }
        assertEquals(delta, balances())
    }

    @Test
    fun gasto() = cycle(TransactionType.EXPENSE)

    @Test
    fun ingreso() = cycle(TransactionType.INCOME)

    @Test
    fun transferencia() = cycle(TransactionType.TRANSFER)

    /** Hace fallar la segunda mitad de una transferencia: el cambio de saldo de la cuenta destino. */
    private fun failOnDestination() = db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER fallo BEFORE UPDATE ON accounts WHEN NEW.id = 2 BEGIN SELECT RAISE(ABORT, 'fallo provocado'); END"
    )

    @Test
    fun unFalloAlBorrarNoDejaSaldosDescuadrados() {
        val saved = save(TransactionType.TRANSFER)
        failOnDestination()

        val result = runCatching { runBlocking { Ledger(db).remove(listOf(saved)) } }

        assertEquals(true, result.isFailure)
        assertEquals(expected[TransactionType.TRANSFER], balances())
        assertEquals(listOf(saved), transactions())
    }

    @Test
    fun unFalloAlGuardarOEditarNoDejaNadaAMedias() {
        val saved = save(TransactionType.TRANSFER)
        failOnDestination()
        val ledger = Ledger(db)

        runCatching { runBlocking { ledger.add(saved.copy(id = 0)) } }
        runCatching { runBlocking { ledger.update(saved.copy(amount = 1_000)) } }

        assertEquals(expected[TransactionType.TRANSFER], balances())
        assertEquals(listOf(saved), transactions())
    }

    @Test
    fun repetirBorrarODeshacerNoMueveElSaldoDosVeces() {
        val saved = save(TransactionType.TRANSFER)
        val ledger = Ledger(db)

        runBlocking { ledger.restore(listOf(saved)) }
        assertEquals(expected[TransactionType.TRANSFER], balances())

        runBlocking {
            ledger.remove(listOf(saved))
            ledger.remove(listOf(saved))
        }
        assertEquals(untouched, balances())

        runBlocking { ledger.update(saved) }
        assertEquals(untouched, balances())
    }

    @Test
    fun unDobleToqueEnGuardarRegistraUnSoloMovimiento() {
        add.onTypeChange(TransactionType.TRANSFER)
        "250".forEach { add.onKeypadPress(it.toString()) }
        add.setSourceAccount(1)
        add.setDestinationAccount(2)

        add.saveTransaction {}
        add.saveTransaction {}
        TestSupport.settle()

        assertEquals(1, transactions().size)
        assertEquals(expected[TransactionType.TRANSFER], balances())
    }
}

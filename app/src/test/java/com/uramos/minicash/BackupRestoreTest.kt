package com.uramos.minicash

import android.net.Uri
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.backup.AutoBackupManager
import com.uramos.minicash.data.local.backup.internalBackupsDir
import com.uramos.minicash.data.local.backup.listInternalBackups
import com.uramos.minicash.data.local.backup.BackupManager
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.data.preferences.UserPreferences
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class BackupRestoreTest {

    private lateinit var db: MinicashDatabase
    private lateinit var manager: BackupManager

    @Before
    fun setUp() = runBlocking {
        db = TestSupport.database()
        manager = BackupManager(db, UserPreferences(TestSupport.context))
        TestSupport.seed(db)
        db.transactionDao().insertTransaction(
            TransactionEntity(id = 1, type = TransactionType.TRANSFER, amount = 100, date = 10, sourceAccountId = 1, destinationAccountId = 2)
        )
        Unit
    }

    @After
    fun tearDown() = db.close()

    private fun restore(json: String): Result<Unit> = runBlocking {
        val file = File.createTempFile("copia", ".json", TestSupport.context.cacheDir).apply { writeText(json) }
        manager.importBackup(TestSupport.context, Uri.fromFile(file))
    }

    private fun accounts() = runBlocking { db.accountDao().getAllAccountsList() }
    private fun transactions() = runBlocking { db.transactionDao().getAllTransactionsList() }

    private fun assertRejected(json: String) {
        val accounts = accounts()
        val transactions = transactions()
        assertTrue("debía rechazarse: $json", restore(json).isFailure)
        assertEquals(accounts, accounts())
        assertEquals(transactions, transactions())
    }

    /** Una copia completa con los cinco arreglos que escribe cualquier versión de la app. */
    private fun backup(
        version: Int = 5,
        accounts: String = """{"id":9,"name":"Otra","type":"CASH","balance":700,"colorHex":"#000000","iconName":"x"}""",
        transactions: String = ""
    ) = """{"version":$version,"exportDate":1,"accounts":[$accounts],"categories":[],""" +
        """"transactions":[$transactions],"budgetItems":[],"credits":[]}"""

    @Test
    fun exportarYRestaurarDevuelveLosMismosDatos() {
        val accounts = accounts()
        val transactions = transactions()
        val file = File(TestSupport.context.cacheDir, "ida.json")
        runBlocking { manager.exportBackup(TestSupport.context, Uri.fromFile(file)).getOrThrow() }
        runBlocking { manager.wipeAllData(TestSupport.context).getOrThrow() }
        assertTrue(accounts().isEmpty())

        restore(file.readText()).getOrThrow()

        assertEquals(accounts, accounts())
        assertEquals(transactions, transactions())
    }

    @Test
    fun aceptaLasCopiasDeTodasLasVersiones() {
        (1..5).forEach { version ->
            restore(backup(version)).getOrThrow()
            assertEquals(listOf("Otra"), accounts().map { it.name })
        }
    }

    @Test
    fun unaCopiaDeUnaAppVaciaSigueSiendoValida() {
        restore(backup(accounts = "")).getOrThrow()
        assertTrue(accounts().isEmpty())
    }

    @Test
    fun rechazaUnObjetoVacio() = assertRejected("{}")

    @Test
    fun rechazaElJsonDeOtraApp() = assertRejected("""{"name":"otra app","items":[1,2]}""")

    @Test
    fun rechazaLoQueNoEsUnObjetoJson() {
        assertRejected("hola")
        assertRejected("[1,2]")
        assertRejected("")
    }

    @Test
    fun rechazaArreglosAusentesONulos() {
        assertRejected("""{"version":5}""")
        assertRejected(backup().replace(""""credits":[]""", """"credits":null"""))
        assertRejected(backup().replace(""","budgetItems":[]""", ""))
    }

    @Test
    fun rechazaRegistrosIncompletosOConTiposDesconocidos() {
        assertRejected(backup(accounts = """{"id":1,"name":"x","balance":5}"""))
        assertRejected(backup(accounts = """{"id":1,"name":"x","type":"NOPE","balance":5}"""))
        assertRejected(backup(transactions = """{"id":1,"type":"EXPENSE","amount":5,"sourceAccountId":9}"""))
    }

    @Test
    fun rechazaUnaVersionFutura() = assertRejected(backup(version = 99))

    @Test
    fun conElRespaldoDiarioApagadoNoSeGuardaNadaSolo() = runBlocking {
        val preferences = UserPreferences(TestSupport.context)
        preferences.saveLastAutoBackupTimestamp(0)
        preferences.setAutoBackupEnabled(false)

        AutoBackupManager.checkAndTriggerAutoBackup(TestSupport.context, db, preferences)

        assertTrue(listInternalBackups(internalBackupsDir(TestSupport.context)).isEmpty())
    }

    @Test
    fun unaCopiaPreviaABorrarSePuedeListarYRestaurar() {
        val accounts = accounts()
        runBlocking { manager.wipeAllData(TestSupport.context).getOrThrow() }
        val internal = listInternalBackups(internalBackupsDir(TestSupport.context)).single()
        assertEquals(false, internal.automatic)

        runBlocking { manager.importBackup(TestSupport.context, Uri.fromFile(internal.file)).getOrThrow() }

        assertEquals(accounts, accounts())
    }

    @Test
    fun sinDatosNoSeGuardaUnaCopiaAutomatica() = runBlocking {
        manager.wipeAllData(TestSupport.context).getOrThrow()
        internalBackupsDir(TestSupport.context).deleteRecursively()

        AutoBackupManager.performAutoBackup(TestSupport.context, db, UserPreferences(TestSupport.context)).getOrThrow()

        assertTrue(listInternalBackups(internalBackupsDir(TestSupport.context)).isEmpty())
    }

    @Test
    fun rechazaMontosNoPositivos() =
        assertRejected(backup(transactions = """{"id":1,"type":"EXPENSE","amount":0,"date":1,"sourceAccountId":9}"""))
}

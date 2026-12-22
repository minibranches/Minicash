package com.uramos.minicash

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.uramos.minicash.data.local.MIGRATION_3_4
import com.uramos.minicash.data.local.MIGRATION_4_5
import com.uramos.minicash.data.local.MIGRATION_5_6
import com.uramos.minicash.data.local.MIGRATION_6_7
import com.uramos.minicash.data.local.MIGRATION_7_8
import com.uramos.minicash.data.local.MinicashDatabase
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Crea la base con el esquema exportado de una versión vieja y la abre como lo haría la app actual. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    private fun createOldDatabase(version: Int, name: String): SQLiteDatabase {
        val schema = JSONObject(File("schemas/com.uramos.minicash.data.local.MinicashDatabase/$version.json").readText())
        val entities = schema.getJSONObject("database").getJSONArray("entities")
        val path = TestSupport.context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val db = SQLiteDatabase.openOrCreateDatabase(path, null)
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        db.version = version
        return db
    }

    private fun migrate(name: String) = Room.databaseBuilder(TestSupport.context, MinicashDatabase::class.java, name)
        .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
        .allowMainThreadQueries()
        .build()

    @Test
    fun de5a7ConservaLosCreditos() {
        createOldDatabase(5, "m5.db").apply {
            execSQL("INSERT INTO credit_institutions (id, name, colorHex) VALUES (1, 'Banco', '#000000')")
            execSQL(
                "INSERT INTO credits (id, article, institution, responsible, purchaseDate, totalInstallments, " +
                    "paidInstallments, monthlyAmount, originalPrice, totalAmount, institutionId) " +
                    "VALUES (1, 'Sala', 'Banco', 'Yo', 1, 12, 3, 1000, 12000, 12000, 1)"
            )
            close()
        }

        val db = migrate("m5.db")
        val credit = runBlocking { db.creditDao().getAllCreditsList() }.single()

        assertEquals("Sala", credit.article)
        assertEquals(3, credit.paidInstallments)
        assertEquals(1L, credit.institutionId)
        assertEquals(false, credit.paymentOverride)
        db.close()
    }

    @Test
    fun de6a7UnaCompraConDiaDePagoLoConservaComoPropio() {
        createOldDatabase(6, "m6.db").apply {
            execSQL(
                "INSERT INTO credits (id, article, institution, responsible, purchaseDate, totalInstallments, " +
                    "paidInstallments, monthlyAmount, originalPrice, totalAmount, paymentDay) " +
                    "VALUES (1, 'Sala', 'Banco', 'Yo', 1, 12, 3, 1000, 12000, 12000, 15)"
            )
            close()
        }

        val db = migrate("m6.db")
        val credit = runBlocking { db.creditDao().getAllCreditsList() }.single()

        assertEquals(15, credit.paymentDay)
        assertEquals(true, credit.paymentOverride)
        db.close()
    }

    @Test
    fun de7a8LosCreditosQuedanSinMesCubierto() {
        createOldDatabase(7, "m7.db").apply {
            execSQL(
                "INSERT INTO credits (id, article, institution, responsible, purchaseDate, totalInstallments, " +
                    "paidInstallments, monthlyAmount, originalPrice, totalAmount, paymentOverride) " +
                    "VALUES (1, 'Sala', 'Banco', 'Yo', 1, 12, 3, 1000, 12000, 12000, 0)"
            )
            close()
        }

        val db = migrate("m7.db")
        val credit = runBlocking { db.creditDao().getAllCreditsList() }.single()

        assertEquals(3, credit.paidInstallments)
        assertEquals(null, credit.paidThroughMonth)
        db.close()
    }
}

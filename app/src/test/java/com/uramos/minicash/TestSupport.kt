package com.uramos.minicash

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.AccountType
import com.uramos.minicash.data.local.entities.CategoryEntity
import com.uramos.minicash.data.local.entities.TransactionType
import org.robolectric.Shadows.shadowOf

/** Contexto y base en memoria para las pruebas que necesitan Android. */
object TestSupport {
    val context: Context get() = ApplicationProvider.getApplicationContext()

    fun database(): MinicashDatabase {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        return Room.inMemoryDatabaseBuilder(context, MinicashDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .build()
    }

    /** Cuentas 1 (saldo 1,000.00) y 2 (saldo 500.00) y la categoría de gasto 1. */
    suspend fun seed(db: MinicashDatabase) {
        db.accountDao().insertAccounts(
            listOf(
                AccountEntity(id = 1, name = "Banco", type = AccountType.DEBIT, balance = 100_000),
                AccountEntity(id = 2, name = "Efectivo", type = AccountType.CASH, balance = 50_000)
            )
        )
        db.categoryDao().insertCategory(CategoryEntity(id = 1, name = "Comida", type = TransactionType.EXPENSE))
    }

    /** Deja que terminen las corrutinas que el ViewModel lanzó en el hilo principal. */
    fun settle() {
        repeat(5) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }
}

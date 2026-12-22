package com.uramos.minicash

import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.uramos.minicash.data.worker.CreditPaymentScheduler
import com.uramos.minicash.data.worker.CreditPaymentWorker
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class CreditReminderScheduleTest {

    @Before
    fun setUp() {
        TestSupport.database().close() // Deja listo el WorkManager de pruebas
        WorkManager.getInstance(TestSupport.context).cancelAllWork().result.get()
    }

    private fun schedule(hour: Int, minute: Int) = runBlocking {
        CreditPaymentScheduler.schedule(TestSupport.context, hour, minute)
    }

    private fun pending(): WorkInfo = WorkManager.getInstance(TestSupport.context)
        .getWorkInfosForUniqueWork(CreditPaymentWorker.WORK_NAME).get().single { !it.state.isFinished }

    private fun nextRun(): Pair<Int, Int> = Calendar.getInstance().run {
        timeInMillis = pending().nextScheduleTimeMillis + 500 // margen por los milisegundos entre ambos relojes
        get(Calendar.HOUR_OF_DAY) to get(Calendar.MINUTE)
    }

    @Test
    fun cambiarLaHoraMueveLaSiguienteRevision() {
        schedule(9, 0)
        assertEquals(9 to 0, nextRun())

        schedule(18, 30)
        assertEquals(18 to 30, nextRun())
    }

    @Test
    fun volverAAbrirLaAppNoReprograma() {
        schedule(9, 0)
        val first = pending().id

        schedule(9, 0)

        assertEquals(first, pending().id)
    }

    @Test
    fun reemplazaLaTareaProgramadaPorVersionesAnteriores() {
        val old = PeriodicWorkRequestBuilder<CreditPaymentWorker>(24, TimeUnit.HOURS).setInitialDelay(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(TestSupport.context)
            .enqueueUniquePeriodicWork(CreditPaymentWorker.WORK_NAME, androidx.work.ExistingPeriodicWorkPolicy.KEEP, old).result.get()

        schedule(9, 0)

        assertNotEquals(old.id, pending().id)
    }
}

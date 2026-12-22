package com.uramos.minicash

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.work.testing.TestListenableWorkerBuilder
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.CreditEntity
import com.uramos.minicash.data.worker.CreditPaymentWorker
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.YearMonth

/** El aviso diario se salta los créditos cuyo próximo vencimiento ya se pagó. */
@RunWith(RobolectricTestRunner::class)
class PaidCreditReminderTest {

    private val context get() = TestSupport.context
    private val due = LocalDate.now().plusDays(2)

    private fun credit(id: Long, article: String, paidThrough: YearMonth?) = CreditEntity(
        id = id, article = article, institution = "Banco", responsible = "Yo", purchaseDate = 0,
        totalInstallments = 12, paidInstallments = 3, monthlyAmount = 1_000, originalPrice = 12_000,
        totalAmount = 12_000, paymentDay = due.dayOfMonth, reminderDaysBefore = 2, paymentOverride = true,
        paidThroughMonth = paidThrough?.toString()
    )

    /** La base es única por proceso: se suelta para que cada prueba abra la suya. */
    private fun releaseDatabase() {
        MinicashDatabase::class.java.getDeclaredField("INSTANCE").apply {
            isAccessible = true
            (get(null) as MinicashDatabase?)?.close()
            set(null, null)
        }
    }

    private fun notificationsFor(vararg credits: CreditEntity): List<Notification> = runBlocking {
        MinicashDatabase.getDatabase(context).creditDao().insertCredits(credits.toList())
        TestListenableWorkerBuilder<CreditPaymentWorker>(context).build().doWork()
        shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications
    }

    @Before
    fun setUp() {
        releaseDatabase()
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() = releaseDatabase()

    @Test
    fun unCreditoPagadoPorAdelantadoNoAvisa() {
        assertTrue(notificationsFor(credit(1, "Sala", YearMonth.from(due))).isEmpty())
    }

    @Test
    fun entreVariosSoloAvisaDeLosPendientes() {
        val notification = notificationsFor(
            credit(1, "Sala", YearMonth.from(due)),
            credit(2, "Laptop", YearMonth.from(due).minusMonths(1))
        ).single()

        val text = notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
        assertEquals(1, text.lines().size)
        assertTrue(text.startsWith("Laptop"))
        assertFalse(text.contains("Sala"))
    }
}

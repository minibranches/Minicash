package com.uramos.minicash.data

import androidx.room.withTransaction
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.util.PaymentSchedule
import com.uramos.minicash.data.util.transactionEffect
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pago pendiente que un movimiento viene a saldar. */
sealed interface Settles {
    data class BudgetItem(val id: Long) : Settles
    data class Installment(val creditId: Long) : Settles
}

/**
 * Único camino para registrar, cambiar o borrar movimientos: cada operación escribe el movimiento y los saldos juntos,
 * o no escribe nada. Repetir un borrado o un deshacer no vuelve a mover el saldo.
 */
class Ledger(private val database: MinicashDatabase) {
    private val transactions = database.transactionDao()
    private val accounts = database.accountDao()

    /** Para operaciones que además escriben otra cosa (como marcar un planeado) y deben confirmarse con ella. */
    suspend fun <T> atomically(block: suspend Ledger.() -> T): T = database.withTransaction { block() }

    /** [settles]: lo que este movimiento paga; queda marcado solo si el movimiento se guarda. */
    suspend fun add(transaction: TransactionEntity, settles: Settles? = null) = atomically {
        transactions.insertTransaction(transaction)
        apply(transaction, 1)
        when (settles) {
            is Settles.BudgetItem -> database.budgetDao().markPaid(settles.id)
            is Settles.Installment -> payInstallment(settles.creditId, today = dateOf(transaction.date))
            null -> Unit
        }
    }

    /**
     * Cuenta una mensualidad de la compra y anota qué mes de pago quedó cubierto. Con [expectedPaid] no hace nada si
     * el contador ya no es ese (un doble toque no cuenta dos veces).
     */
    suspend fun payInstallment(creditId: Long, expectedPaid: Int? = null, today: LocalDate = LocalDate.now()) = atomically {
        val credits = database.creditDao()
        val credit = credits.getCredit(creditId) ?: return@atomically
        if (credit.paidInstallments >= credit.totalInstallments) return@atomically
        if (expectedPaid != null && credit.paidInstallments != expectedPaid) return@atomically
        val institution = database.creditInstitutionDao().getAllInstitutionsList()
            .firstOrNull { it.id == credit.institutionId }
        val covered = PaymentSchedule.effectivePayment(credit, institution).first?.let { day ->
            PaymentSchedule.monthCoveredByPayment(day, PaymentSchedule.parseMonth(credit.paidThroughMonth), today).toString()
        }
        credits.updateCredit(
            credit.copy(
                paidInstallments = credit.paidInstallments + 1,
                paidThroughMonth = covered ?: credit.paidThroughMonth
            )
        )
    }

    private fun dateOf(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    /** Revierte lo que está guardado (no la copia que tenga la pantalla) y aplica lo nuevo. */
    suspend fun update(updated: TransactionEntity) = atomically {
        val stored = transactions.getTransaction(updated.id) ?: return@atomically
        apply(stored, -1)
        transactions.updateTransaction(updated)
        apply(updated, 1)
    }

    /** Devuelve los que de verdad se borraron. */
    suspend fun remove(list: List<TransactionEntity>): List<TransactionEntity> = atomically {
        list.mapNotNull { transactions.getTransaction(it.id) }.distinctBy { it.id }.onEach {
            apply(it, -1)
            transactions.deleteTransaction(it)
        }
    }

    /**
     * Deshace [remove]: vuelve a insertar cada movimiento con su mismo id. Se omiten los que ya están y aquellos cuya
     * cuenta de origen ya no existe.
     */
    suspend fun restore(list: List<TransactionEntity>) = atomically {
        list.forEach { tx ->
            if (transactions.getTransaction(tx.id) != null) return@forEach
            if (runCatching { transactions.insertTransaction(tx) }.isSuccess) apply(tx, 1)
        }
    }

    private suspend fun apply(transaction: TransactionEntity, sign: Int) {
        transactionEffect(transaction).forEach { (accountId, delta) -> accounts.updateBalance(accountId, sign * delta) }
    }
}

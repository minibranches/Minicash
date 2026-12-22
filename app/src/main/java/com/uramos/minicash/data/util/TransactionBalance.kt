package com.uramos.minicash.data.util

import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType

/** Cambio de saldo (cuenta, centavos) que produce un movimiento ya registrado. */
fun transactionEffect(tx: TransactionEntity): List<Pair<Long, Long>> = when (tx.type) {
    TransactionType.INCOME -> listOf(tx.sourceAccountId to tx.amount)
    TransactionType.EXPENSE -> listOf(tx.sourceAccountId to -tx.amount)
    TransactionType.TRANSFER -> buildList {
        add(tx.sourceAccountId to -tx.amount)
        tx.destinationAccountId?.let { add(it to tx.amount) }
    }
}

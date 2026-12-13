package com.uramos.minicash.data.util

import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.AccountType
import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType

/**
 * Saldo en que quedaría [account] (cuenta de origen) al guardar un movimiento de [type] por [amountCents]. Si se está
 * editando [original], primero se revierte lo que ese movimiento ya había hecho en la cuenta, igual que al guardar.
 */
fun balanceAfterSave(
    account: AccountEntity,
    type: TransactionType,
    amountCents: Long,
    original: TransactionEntity? = null
): Long {
    var balance = account.balance
    original?.let { o ->
        transactionEffect(o).filter { it.first == account.id }.forEach { balance -= it.second }
    }
    return when (type) {
        TransactionType.INCOME -> balance + amountCents
        TransactionType.EXPENSE, TransactionType.TRANSFER -> balance - amountCents
    }
}

/**
 * Saldo negativo con el que quedaría la cuenta de origen tras un gasto o una transferencia, o nulo si no hay nada que
 * avisar: sin cuenta, monto vacío, ingresos, tarjetas de crédito (su saldo negativo es deuda) o saldo suficiente.
 */
fun overdraftBalance(
    account: AccountEntity?,
    type: TransactionType,
    amountCents: Long,
    original: TransactionEntity? = null
): Long? {
    if (account == null || amountCents <= 0L) return null
    if (type == TransactionType.INCOME || account.type == AccountType.CREDIT_CARD) return null
    return balanceAfterSave(account, type, amountCents, original).takeIf { it < 0L }
}

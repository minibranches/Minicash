package com.uramos.minicash.ui.transactions

import com.uramos.minicash.data.local.entities.TransactionEntity
import com.uramos.minicash.data.local.entities.TransactionType

/** Sin acentos ni mayúsculas, para comparar conceptos. */
fun normalizeConcept(input: String): String =
    java.text.Normalizer.normalize(input.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase()

/** El concepto de un movimiento guardado: su nota sin las notas adicionales. */
fun TransactionEntity.concept(): String = note?.substringBefore(" • ")?.trim().orEmpty()

/**
 * El movimiento del que se toman categoría y cuenta al escribir [concept]: el más reciente del mismo tipo con
 * ese concepto exacto cuya categoría y cuenta sigan existiendo. [history] viene del más nuevo al más viejo.
 */
fun autoFillSource(
    concept: String,
    type: TransactionType,
    history: List<TransactionEntity>,
    categoryIds: Set<Long>,
    accountIds: Set<Long>
): TransactionEntity? {
    val query = normalizeConcept(concept)
    if (query.isEmpty() || type == TransactionType.TRANSFER) return null
    return history.firstOrNull {
        it.type == type && normalizeConcept(it.concept()) == query &&
            it.categoryId in categoryIds && it.sourceAccountId in accountIds
    }
}

private val ONLY_AMOUNT = Regex("""\$?\s*(\d{1,3}(?:,\d{3})+|\d+)(\.\d{1,2})?""")

/** El monto que hay en un concepto que es solo un número («8500», «$85.50», «8,500»), como lo teclea el teclado. */
fun amountFromConcept(concept: String): String? {
    val match = ONLY_AMOUNT.matchEntire(concept.trim()) ?: return null
    val number = match.groupValues[1].replace(",", "").trimStart('0').ifEmpty { "0" } + match.groupValues[2]
    return number.takeIf { (it.toDoubleOrNull() ?: 0.0) > 0.0 }
}

/** Lo siguiente que falta en el formulario; el botón lo dice y lleva ahí. */
enum class FormStep {
    CONCEPT, AMOUNT, CATEGORY, ACCOUNT,
    /** No se puede resolver desde el formulario: falta una segunda cuenta para transferir. */
    NEEDS_TWO_ACCOUNTS,
    READY
}

fun nextFormStep(
    type: TransactionType,
    concept: String,
    amountCents: Long,
    hasAccount: Boolean,
    hasDestination: Boolean,
    hasCategory: Boolean
): FormStep = if (type == TransactionType.TRANSFER) {
    when {
        !hasAccount || !hasDestination -> FormStep.NEEDS_TWO_ACCOUNTS
        amountCents <= 0L -> FormStep.AMOUNT
        else -> FormStep.READY
    }
} else {
    when {
        concept.isBlank() -> FormStep.CONCEPT
        amountCents <= 0L -> FormStep.AMOUNT
        !hasCategory -> FormStep.CATEGORY
        !hasAccount -> FormStep.ACCOUNT
        else -> FormStep.READY
    }
}

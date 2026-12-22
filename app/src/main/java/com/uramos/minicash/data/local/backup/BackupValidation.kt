package com.uramos.minicash.data.local.backup

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uramos.minicash.data.local.entities.AccountType
import com.uramos.minicash.data.local.entities.BudgetItemType
import com.uramos.minicash.data.local.entities.TransactionType

/**
 * Comprueba que el texto sea de verdad una copia de Minicash antes de convertirlo. Gson rellena con valores
 * predeterminados lo que no encuentra, así que sin esto un `{}` o el JSON de otra app pasaban por una copia vacía
 * y restaurarlos borraba todo.
 */
fun looksLikeMinicashBackup(json: String): Boolean {
    val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return false
    val version = runCatching { root.get("version").asInt }.getOrNull() ?: return false
    if (version !in 1..BACKUP_FORMAT_VERSION) return false

    // Los cinco arreglos se escriben desde la primera versión, aunque vayan vacíos
    val institutions = root.get("creditInstitutions")
    return root.records("accounts", listOf("id", "name", "balance"), AccountType.entries) &&
        root.records("categories", listOf("id", "name"), TransactionType.entries) &&
        root.records("transactions", listOf("id", "amount", "date", "sourceAccountId"), TransactionType.entries) &&
        root.records("budgetItems", listOf("id", "concept", "amount", "responsible", "fortnightKey"), BudgetItemType.entries) &&
        root.records(
            "credits",
            listOf("id", "article", "institution", "responsible", "purchaseDate", "totalInstallments", "monthlyAmount")
        ) &&
        (institutions == null || institutions.isJsonNull || root.records("creditInstitutions", listOf("id", "name")))
}

/** El arreglo [key] existe y cada elemento trae los campos [required] y, si aplica, un `type` conocido. */
private fun JsonObject.records(key: String, required: List<String>, types: List<Enum<*>>? = null): Boolean {
    val array = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return false
    return array.all { element: JsonElement ->
        val record = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@all false
        required.all { field -> record.get(field)?.isJsonNull == false } &&
            (types == null || types.any { it.name == record.get("type")?.takeIf { t -> t.isJsonPrimitive }?.asString })
    }
}

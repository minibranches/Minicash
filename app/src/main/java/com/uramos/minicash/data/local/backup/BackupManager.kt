package com.uramos.minicash.data.local.backup

import com.uramos.minicash.i18n.AppStrings
import com.uramos.minicash.R
import android.content.Context
import com.uramos.minicash.data.util.CsvRange
import com.uramos.minicash.data.util.buildTransactionsCsv
import android.net.Uri
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.uramos.minicash.data.local.MinicashDatabase
import com.uramos.minicash.data.local.entities.CreditInstitutionEntity
import com.uramos.minicash.data.local.entities.TransactionType
import com.uramos.minicash.data.preferences.UserPreferences
import com.uramos.minicash.data.worker.AutoBackupScheduler
import com.uramos.minicash.data.worker.CreditPaymentScheduler
import com.uramos.minicash.data.worker.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Fallo con un mensaje escrito para la persona; de los demás solo se muestra qué no se pudo hacer. */
class BackupException(message: String) : IOException(message)

/** El mensaje propio del fallo o, si es del sistema (en otro idioma y lleno de tecnicismos), [fallback]. */
fun backupErrorMessage(error: Throwable, fallback: String): String = (error as? BackupException)?.message ?: fallback

class BackupManager(
    private val database: MinicashDatabase,
    private val userPreferences: UserPreferences
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun validateBackupStructure(backup: MinicashBackup?): Boolean {
        if (backup == null) return false
        if (backup.version !in 1..BACKUP_FORMAT_VERSION) return false
        val invalidTx = backup.transactions.any { it.amount <= 0L && it.type != TransactionType.TRANSFER }
        return !invalidTx
    }

    suspend fun exportBackup(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonString = gson.toJson(buildBackup(database, userPreferences))
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(jsonString.toByteArray(Charsets.UTF_8))
                outputStream.flush()
            } ?: throw BackupException(AppStrings.get(R.string.set_err_open_write))
        }
    }

    suspend fun importBackup(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonString = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } ?: throw BackupException(AppStrings.get(R.string.set_err_open_read))

            if (!looksLikeMinicashBackup(jsonString)) {
                throw BackupException(AppStrings.get(R.string.set_msg_invalid_backup))
            }

            val backup = try {
                gson.fromJson(jsonString, MinicashBackup::class.java)
            } catch (_: Exception) {
                throw BackupException(AppStrings.get(R.string.set_msg_invalid_backup))
            }

            if (!validateBackupStructure(backup)) {
                throw BackupException(AppStrings.get(R.string.set_msg_invalid_backup))
            }

            // Red de seguridad: copia de los datos actuales antes de reemplazarlos.
            writePreRestoreCopy(context)

            database.withTransaction {
                // 1. Limpiar registros existentes respetando restricciones de llave foránea
                database.transactionDao().clearAllTransactions()
                database.budgetDao().clearAllBudgetItems()
                database.creditDao().clearAllCredits()
                database.accountDao().clearAllAccounts()
                database.categoryDao().clearAllCategories()

                // 2. Instituciones primero (los créditos las referencian por llave foránea).
                //    Solo existen en respaldos v2+; un v1 no debe borrar el catálogo actual.
                val institutionDao = database.creditInstitutionDao()
                backup.creditInstitutions?.let { institutions ->
                    institutionDao.clearAllInstitutions()
                    if (institutions.isNotEmpty()) {
                        institutionDao.insertInstitutions(institutions)
                    }
                }

                // 3. Insertar registros del archivo de respaldo
                if (backup.accounts.isNotEmpty()) {
                    database.accountDao().insertAccounts(backup.accounts)
                }
                if (backup.categories.isNotEmpty()) {
                    database.categoryDao().insertCategories(backup.categories)
                }
                if (backup.transactions.isNotEmpty()) {
                    database.transactionDao().insertTransactions(backup.transactions)
                }
                if (backup.budgetItems.isNotEmpty()) {
                    database.budgetDao().insertItems(backup.budgetItems)
                }
                if (backup.credits.isNotEmpty()) {
                    // Respaldos v1/v2 traen solo el nombre: se enlaza con el catálogo y, si falta, se crea.
                    val catalog = institutionDao.getAllInstitutionsList().toMutableList()
                    val linked = backup.credits.map { credit ->
                        val name = credit.institution.trim()
                        val match = catalog.firstOrNull { it.id == credit.institutionId }
                            ?: catalog.firstOrNull { it.name.equals(name, ignoreCase = true) }
                            ?: if (name.isNotEmpty()) {
                                val created = CreditInstitutionEntity(name = name)
                                created.copy(id = institutionDao.insertInstitution(created)).also { catalog += it }
                            } else null
                        credit.copy(
                            institution = match?.name ?: credit.institution,
                            institutionId = match?.id,
                            // Antes de v5 el día de pago era siempre propio de la compra.
                            paymentOverride = credit.paymentOverride || (backup.version < 5 && credit.paymentDay != null)
                        )
                    }
                    database.creditDao().insertCredits(linked)
                }
            }

            // 4. Ajustes (fuera de la transacción de Room) y reprogramación de tareas
            // Los datos ya se reemplazaron: un fallo aquí no puede anunciarse como «todo sigue igual»
            backup.preferences?.let { snapshot ->
                try {
                    userPreferences.restoreSnapshot(snapshot)
                    rescheduleWorkers(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    throw BackupException(AppStrings.get(R.string.set_err_restore_settings))
                }
            }
            Unit
        }
    }

    /** Guarda todas las transacciones en un CSV (una fila por movimiento) para hojas de cálculo. */
    suspend fun exportCsv(context: Context, uri: Uri, range: CsvRange = CsvRange.ALL): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val accounts = database.accountDao().getAllAccountsList().associate { it.id to it.name }
            val categories = database.categoryDao().getAllCategoriesList().associate { it.id to it.name }
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.LocalDate.now(zone)
            val transactions = database.transactionDao().getAllTransactionsList()
                .filter { range.contains(it.date, today, zone) }
            val csv = buildTransactionsCsv(
                transactions, accounts, categories, zone,
                header = com.uramos.minicash.i18n.AppStrings.get(com.uramos.minicash.R.string.csv_header),
                typeLabel = { it.displayName }
            )
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())) // BOM para que Excel lea UTF-8
                out.write(csv.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw BackupException(AppStrings.get(R.string.set_err_open_write))
            transactions.size
        }
    }

    /** Borra todos los datos de la app. Antes guarda una copia de seguridad interna para poder deshacerlo. */
    suspend fun wipeAllData(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            writePreRestoreCopy(context)
            database.withTransaction {
                database.transactionDao().clearAllTransactions()
                database.budgetDao().clearAllBudgetItems()
                database.creditDao().clearAllCredits()
                database.creditInstitutionDao().clearAllInstitutions()
                database.accountDao().clearAllAccounts()
                database.categoryDao().clearAllCategories()
            }
        }
    }

    /** Saca una copia interna a un archivo elegido por la persona. */
    suspend fun exportInternalBackup(context: Context, source: File, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            } ?: throw BackupException(AppStrings.get(R.string.set_err_open_write))
            Unit
        }
    }

    private suspend fun writePreRestoreCopy(context: Context) {
        val dir = internalBackupsDir(context).apply { mkdirs() }
        val file = File(dir, "$PRE_RESTORE_PREFIX${System.currentTimeMillis()}.json")
        file.writeText(gson.toJson(buildBackup(database, userPreferences)), Charsets.UTF_8)
        dir.listFiles { _, name -> name.startsWith(PRE_RESTORE_PREFIX) && name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(3)
            ?.forEach { it.delete() }
    }

    private suspend fun rescheduleWorkers(context: Context) {
        CreditPaymentScheduler.schedule(
            context,
            userPreferences.creditReminderHour.first(),
            userPreferences.creditReminderMinute.first()
        )
        if (userPreferences.dailyReminderEnabled.first()) {
            ReminderScheduler.scheduleDailyReminder(
                context,
                userPreferences.dailyReminderHour.first(),
                userPreferences.dailyReminderMinute.first()
            )
        } else {
            ReminderScheduler.cancelDailyReminder(context)
        }
        if (userPreferences.autoBackupEnabled.first()) {
            AutoBackupScheduler.scheduleAutoBackup(
                context,
                userPreferences.autoBackupHour.first(),
                userPreferences.autoBackupMinute.first()
            )
        } else {
            AutoBackupScheduler.cancelAutoBackup(context)
        }
    }

    companion object {
        const val PRE_RESTORE_PREFIX = "minicash_pre_restore_"

        /** Única fuente del contenido del respaldo, compartida por exportación manual y automática. */
        suspend fun buildBackup(database: MinicashDatabase, userPreferences: UserPreferences): MinicashBackup {
            return MinicashBackup(
                version = BACKUP_FORMAT_VERSION,
                exportDate = System.currentTimeMillis(),
                accounts = database.accountDao().getAllAccountsList(),
                categories = database.categoryDao().getAllCategoriesList(),
                transactions = database.transactionDao().getAllTransactionsList(),
                budgetItems = database.budgetDao().getAllBudgetItemsList(),
                credits = database.creditDao().getAllCreditsList(),
                creditInstitutions = database.creditInstitutionDao().getAllInstitutionsList(),
                preferences = userPreferences.exportSnapshot()
            )
        }
    }
}

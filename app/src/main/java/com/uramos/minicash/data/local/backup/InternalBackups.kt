package com.uramos.minicash.data.local.backup

import android.content.Context
import java.io.File

/** Copia que la app guardó sola en su almacenamiento interno. */
data class InternalBackup(val file: File, val automatic: Boolean, val timestamp: Long)

const val AUTO_BACKUP_PREFIX = "minicash_auto_backup_"

fun internalBackupsDir(context: Context): File = File(context.filesDir, "backups")

/** Copias automáticas y previas a restaurar o borrar, de la más reciente a la más antigua. */
fun listInternalBackups(dir: File): List<InternalBackup> =
    dir.listFiles().orEmpty().mapNotNull { file ->
        val automatic = when {
            file.name.startsWith(AUTO_BACKUP_PREFIX) -> true
            file.name.startsWith(BackupManager.PRE_RESTORE_PREFIX) -> false
            else -> return@mapNotNull null
        }
        val prefix = if (automatic) AUTO_BACKUP_PREFIX else BackupManager.PRE_RESTORE_PREFIX
        val timestamp = file.name.removePrefix(prefix).removeSuffix(".json").toLongOrNull() ?: return@mapNotNull null
        InternalBackup(file, automatic, timestamp)
    }.sortedByDescending { it.timestamp }

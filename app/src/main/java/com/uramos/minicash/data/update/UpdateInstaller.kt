package com.uramos.minicash.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** SHA-256 en hexadecimal (minúsculas) del contenido de [file]. */
fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/** La descarga no coincide con el SHA-256 que publicó GitHub. */
class ChecksumMismatchException : IOException("Checksum mismatch")

/** Carpeta de descargas de actualizaciones; es la que expone el FileProvider. */
private fun updatesDir(context: Context) = File(context.cacheDir, "updates").apply { mkdirs() }

/** Si la app puede pedir la instalación de un APK; si no, la persona debe permitirlo una vez en los ajustes. */
fun canInstallUpdates(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

/** Abre los ajustes donde se permite a Minicash instalar apps. */
fun openInstallPermissionSettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

/**
 * Descarga el APK del release a la caché, informando el avance (0 a 1), y verifica su SHA-256 si GitHub lo publica.
 * Un archivo que no coincide se borra y se lanza [ChecksumMismatchException].
 */
suspend fun downloadUpdate(context: Context, info: ReleaseInfo, onProgress: (Float) -> Unit): Result<File> =
    withContext(Dispatchers.IO) {
        runCatching {
            val dir = updatesDir(context)
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "Minicash-${info.version}.apk")
            val connection = URL(info.apkUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("User-Agent", "Minicash")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("HTTP ${connection.responseCode}")
                }
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: info.apkSizeBytes
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            if (info.sha256 != null && sha256Hex(target) != info.sha256) {
                target.delete()
                throw ChecksumMismatchException()
            }
            target
        }
    }

/** Abre el instalador del sistema con el APK descargado; Android solo lo instala si trae la misma firma. */
fun installUpdate(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

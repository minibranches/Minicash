package com.uramos.minicash.data.update

import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Release publicado en GitHub: versión, notas y el APK que se puede instalar. */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    /** SHA-256 en hexadecimal que GitHub publica para el asset; nulo si no lo trae. */
    val sha256: String?
)

const val RELEASES_API_URL = "https://api.github.com/repos/minibranches/Minicash/releases/latest"

/** Solo se descargan APK que vivan en los releases del repositorio. */
const val APK_URL_PREFIX = "https://github.com/minibranches/Minicash/releases/download/"

private val VERSION_REGEX = Regex("""^v?(\d+)\.(\d+)\.(\d+)""")

/** Mayor, menor y parche de una versión («1.7.0», «v1.7.0», «1.7.0-perf»); nulo si no tiene ese formato. */
fun parseVersion(raw: String): Triple<Int, Int, Int>? {
    val m = VERSION_REGEX.find(raw.trim()) ?: return null
    return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
}

/** Si [remote] es una versión posterior a [local]. Con formatos que no se entienden, nunca ofrece actualizar. */
fun isNewerVersion(remote: String, local: String): Boolean {
    val r = parseVersion(remote) ?: return false
    val l = parseVersion(local) ?: return false
    return compareValuesBy(r, l, { it.first }, { it.second }, { it.third }) > 0
}

/** Lee la respuesta de `releases/latest`; nulo si no trae versión o un APK válido del repositorio. */
fun parseLatestRelease(json: String): ReleaseInfo? = runCatching {
    val root = JsonParser.parseString(json).asJsonObject
    val tag = root.get("tag_name")?.takeIf { !it.isJsonNull }?.asString ?: return null
    val asset = root.getAsJsonArray("assets")
        ?.map { it.asJsonObject }
        ?.firstOrNull { it.get("name")?.asString?.endsWith(".apk") == true }
        ?: return null
    val url = asset.get("browser_download_url")?.asString ?: return null
    if (!url.startsWith(APK_URL_PREFIX)) return null
    ReleaseInfo(
        version = tag.removePrefix("v"),
        notes = root.get("body")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim(),
        apkUrl = url,
        apkSizeBytes = asset.get("size")?.takeIf { !it.isJsonNull }?.asLong ?: 0L,
        sha256 = asset.get("digest")?.takeIf { !it.isJsonNull }?.asString
            ?.removePrefix("sha256:")?.lowercase()?.takeIf { it.length == 64 }
    )
}.getOrNull()

/** Consulta el último release. Solo se llama cuando la persona toca «Buscar actualizaciones». */
suspend fun fetchLatestRelease(): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
    runCatching {
        val connection = URL(RELEASES_API_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Minicash")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw java.io.IOException("HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseLatestRelease(body) ?: throw java.io.IOException("Release sin APK")
        } finally {
            connection.disconnect()
        }
    }
}

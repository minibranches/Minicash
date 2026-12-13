package com.uramos.minicash

import com.uramos.minicash.data.update.isNewerVersion
import com.uramos.minicash.data.update.parseLatestRelease
import com.uramos.minicash.data.update.parseVersion
import com.uramos.minicash.data.update.sha256Hex
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private val hash = "a".repeat(64)

    private fun releaseJson(
        tag: String = "v1.8.0",
        assetUrl: String = "https://github.com/minibranches/Minicash/releases/download/v1.8.0/Minicash-1.8.0.apk",
        digest: String? = "sha256:$hash"
    ) = """
        {
          "tag_name": "$tag",
          "body": "Notas de la versión",
          "assets": [
            {"name": "notas.txt", "size": 10, "browser_download_url": "https://example.com/notas.txt"},
            {"name": "Minicash-1.8.0.apk", "size": 12345678, "browser_download_url": "$assetUrl",
             "digest": ${if (digest == null) "null" else "\"$digest\""}}
          ]
        }
    """.trimIndent()

    @Test
    fun `lee mayor menor y parche con o sin v y sufijo`() {
        assertEquals(Triple(1, 7, 0), parseVersion("1.7.0"))
        assertEquals(Triple(1, 7, 0), parseVersion("v1.7.0"))
        assertEquals(Triple(1, 7, 0), parseVersion("1.7.0-perf"))
        assertNull(parseVersion("beta"))
    }

    @Test
    fun `solo ofrece versiones posteriores`() {
        assertTrue(isNewerVersion("1.7.1", "1.7.0"))
        assertTrue(isNewerVersion("1.10.0", "1.9.9"))
        assertTrue(isNewerVersion("2.0.0", "1.99.99"))
        assertFalse(isNewerVersion("1.7.0", "1.7.0"))
        assertFalse(isNewerVersion("1.6.9", "1.7.0"))
        assertFalse(isNewerVersion("1.7.0", "1.7.0-perf"))
    }

    @Test
    fun `una version que no se entiende nunca ofrece actualizar`() {
        assertFalse(isNewerVersion("latest", "1.7.0"))
        assertFalse(isNewerVersion("1.8.0", "dev"))
    }

    @Test
    fun `lee el release con su APK, tamano y huella`() {
        val release = parseLatestRelease(releaseJson())
        assertNotNull(release)
        assertEquals("1.8.0", release!!.version)
        assertEquals("Notas de la versión", release.notes)
        assertEquals(12_345_678L, release.apkSizeBytes)
        assertEquals(hash, release.sha256)
        assertTrue(release.apkUrl.endsWith("Minicash-1.8.0.apk"))
    }

    @Test
    fun `sin huella el release sigue siendo valido`() {
        assertNull(parseLatestRelease(releaseJson(digest = null))!!.sha256)
    }

    @Test
    fun `rechaza APK de fuera del repositorio y respuestas sin APK`() {
        assertNull(parseLatestRelease(releaseJson(assetUrl = "https://evil.example.com/Minicash-1.8.0.apk")))
        assertNull(parseLatestRelease("""{"tag_name":"v1.8.0","assets":[]}"""))
        assertNull(parseLatestRelease("no es json"))
    }

    @Test
    fun `el SHA-256 de un archivo coincide con el conocido`() {
        val file = File.createTempFile("minicash", ".txt")
        try {
            file.writeText("abc")
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256Hex(file))
        } finally {
            file.delete()
        }
    }
}

package com.uramos.minicash

import com.uramos.minicash.data.local.backup.BackupException
import com.uramos.minicash.data.local.backup.backupErrorMessage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class BackupErrorMessageTest {
    @Test
    fun `el mensaje propio se muestra tal cual`() {
        assertEquals("Archivo no válido", backupErrorMessage(BackupException("Archivo no válido"), "No se pudo"))
    }

    @Test
    fun `el mensaje tecnico del sistema no llega a la pantalla`() {
        val system = IOException("open failed: EACCES (Permission denied)")
        assertEquals("No se pudo", backupErrorMessage(system, "No se pudo"))
        assertEquals("No se pudo", backupErrorMessage(IllegalStateException(), "No se pudo"))
    }
}

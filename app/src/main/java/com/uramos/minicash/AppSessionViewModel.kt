package com.uramos.minicash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.uramos.minicash.data.util.shouldLock

/** Estado del bloqueo de la app: CHECKING solo dura el instante en que se lee si el bloqueo está activo. */
enum class LockStatus { CHECKING, LOCKED, UNLOCKED }

/**
 * Lo que debe sobrevivir a un giro de pantalla pero no al cierre del proceso: si la app está desbloqueada y el atajo
 * que aún no se atiende. Tras un cierre del proceso se vuelve a pedir el desbloqueo.
 */
class AppSessionViewModel : ViewModel() {
    var lockStatus by mutableStateOf(LockStatus.CHECKING)
    var pendingShortcut by mutableStateOf<String?>(null)

    /** Momento (reloj monotónico) en que se salió de la app; nulo mientras no se haya salido. */
    private var leftAt: Long? = null

    /** La actividad se detiene. Girar la pantalla no es salir, ni detenerse estando bloqueada. */
    fun onStop(changingConfigurations: Boolean, now: Long) {
        if (!changingConfigurations && lockStatus == LockStatus.UNLOCKED) leftAt = now
    }

    /** La actividad vuelve a verse: decide si queda bloqueada o desbloqueada. [canLock]: hay bloqueo de pantalla. */
    fun onReturn(enabled: Boolean, canLock: Boolean, timeoutMinutes: Int, now: Long) {
        // Desbloqueada y sin haber salido (un giro, el diálogo del sistema) no se vuelve a pedir nada
        if (lockStatus == LockStatus.UNLOCKED && leftAt == null) return
        val lock = canLock && shouldLock(enabled, timeoutMinutes, leftAt, now)
        lockStatus = if (lock) LockStatus.LOCKED else LockStatus.UNLOCKED
        leftAt = null
    }
}

package com.uramos.minicash

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSessionTest {

    private fun unlocked() = AppSessionViewModel().apply { lockStatus = LockStatus.UNLOCKED }

    private fun AppSessionViewModel.comeBack(at: Long, timeout: Int = 0): LockStatus {
        onReturn(enabled = true, canLock = true, timeoutMinutes = timeout, now = at)
        return lockStatus
    }

    @Test
    fun alAbrirConElBloqueoActivoSePideDesbloquear() = assertEquals(LockStatus.LOCKED, AppSessionViewModel().comeBack(0))

    @Test
    fun girarLaPantallaNoBloquea() {
        val session = unlocked()
        session.onStop(changingConfigurations = true, now = 1_000)

        assertEquals(LockStatus.UNLOCKED, session.comeBack(1_100))
    }

    @Test
    fun salirDeLaAppSiBloquea() {
        val session = unlocked()
        session.onStop(changingConfigurations = false, now = 1_000)

        assertEquals(LockStatus.LOCKED, session.comeBack(1_100))
    }

    @Test
    fun dentroDelMargenNoBloqueaYGirarDespuesTampoco() {
        val session = unlocked()
        session.onStop(changingConfigurations = false, now = 0)
        assertEquals(LockStatus.UNLOCKED, session.comeBack(30_000, timeout = 1))

        session.onStop(changingConfigurations = true, now = 600_000)

        assertEquals(LockStatus.UNLOCKED, session.comeBack(600_100, timeout = 1))
    }
}

package com.uramos.minicash

import com.uramos.minicash.data.local.entities.AccountEntity
import com.uramos.minicash.data.local.entities.AccountType
import com.uramos.minicash.ui.transactions.editDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditDestinationTest {

    private fun account(id: Long, visible: Boolean = true) =
        AccountEntity(id = id, name = "Cuenta $id", type = AccountType.DEBIT, balance = 0, isVisibleInHome = visible)

    private val accounts = listOf(account(1), account(2), account(3, visible = false))

    @Test
    fun conservaUnDestinoOculto() = assertEquals(3L, editDestination(accounts, 3, 1)?.id)

    @Test
    fun noSustituyeUnDestinoQueNoEsta() = assertNull(editDestination(accounts, 9, 1))

    @Test
    fun sinEleccionOSiCoincideConElOrigenProponeOtra() {
        assertEquals(2L, editDestination(accounts, null, 1)?.id)
        assertEquals(1L, editDestination(accounts, 2, 2)?.id)
    }
}

package com.uramos.minicash

import com.uramos.minicash.ui.screens.home.HomeUiState
import com.uramos.minicash.ui.screens.reports.ReportsUiState
import com.uramos.minicash.ui.screens.settings.SettingsUiState
import org.junit.Assert.assertTrue
import org.junit.Test

/** Antes de leer la base de datos no se sabe si está vacía: el estado inicial es «cargando». */
class InitialStateTest {
    @Test
    fun `las pantallas arrancan cargando y no vacias`() {
        assertTrue(HomeUiState().isLoading)
        assertTrue(ReportsUiState().isLoading)
        assertTrue(SettingsUiState().isLoading)
    }
}

package com.uramos.minicash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uramos.minicash.data.preferences.UserPreferences
import com.uramos.minicash.data.update.ReleaseInfo
import com.uramos.minicash.data.update.fetchLatestRelease
import com.uramos.minicash.data.update.shouldCheckOnOpen
import com.uramos.minicash.data.update.shouldSuggest
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Revisa al abrir la app si hay una versión nueva, como mucho una vez al día y solo si la persona no lo apagó. Sin
 * conexión no dice nada y lo vuelve a intentar la próxima vez.
 */
class UpdateViewModel(
    private val userPreferences: UserPreferences,
    private val currentVersion: String,
    private val fetch: suspend () -> Result<ReleaseInfo> = ::fetchLatestRelease,
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val _suggested = MutableStateFlow<ReleaseInfo?>(null)

    /** Versión que se le ofrece a la persona; nula si no hay nada que sugerir. */
    val suggested: StateFlow<ReleaseInfo?> = _suggested.asStateFlow()

    /** Revisión en curso; las pruebas esperan a que termine. */
    internal var checking: Job? = null
        private set

    fun checkOnOpen() {
        if (checking?.isActive == true || _suggested.value != null) return
        checking = viewModelScope.launch {
            if (!userPreferences.isOnboardingCompleted.first()) return@launch
            if (!shouldCheckOnOpen(userPreferences.updateCheckEnabled.first(), userPreferences.lastUpdateCheck.first(), now())) return@launch
            val release = fetch().getOrNull() ?: return@launch
            userPreferences.setLastUpdateCheck(now())
            if (shouldSuggest(release.version, currentVersion, userPreferences.dismissedUpdate.first())) _suggested.value = release
        }
    }

    /** «Ahora no»: esta versión no se vuelve a sugerir al abrir; sigue en Acerca de. */
    fun later() {
        val version = _suggested.value?.version ?: return
        _suggested.value = null
        viewModelScope.launch { userPreferences.setDismissedUpdate(version) }
    }

    /** Terminó la descarga (bien o mal): se cierra sin contar como rechazo. */
    fun close() {
        _suggested.value = null
    }
}

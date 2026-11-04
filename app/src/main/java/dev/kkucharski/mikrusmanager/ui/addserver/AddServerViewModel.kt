package dev.kkucharski.mikrusmanager.ui.addserver

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.ui.errorMessage
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.worker.StatusWork

data class AddServerUiState(
    val srv: String = "",
    val apiKey: String = "",
    val testing: Boolean = false,
    val saving: Boolean = false,
    val addingAll: Boolean = false,
    val testResult: ServerInfo? = null,
    /** Wszystkie serwery konta (z `/serwery`) — każdy ma własny klucz API, więc reszta poczeka na klucz. */
    val accountServers: List<ServerInfo> = emptyList(),
    val error: String? = null,
    val saved: Boolean = false,
) {
    val canTest: Boolean get() = srv.isNotBlank() && apiKey.isNotBlank() && !testing && !saving && !addingAll
    val canSave: Boolean get() = testResult != null && !saving && !addingAll
}

@SuppressLint("StaticFieldLeak") // `appContext` z AppContainer, nie Activity.
class AddServerViewModel(
    private val context: android.content.Context,
    private val serverRepository: ServerRepository,
    private val profileRepository: ProfileRepository,
    private val statusRepository: StatusRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AddServerUiState())
    val state: StateFlow<AddServerUiState> = _state.asStateFlow()

    fun onSrv(value: String) = _state.update { it.copy(srv = value.trim(), error = null, testResult = null, accountServers = emptyList()) }
    fun onApiKey(value: String) = _state.update { it.copy(apiKey = value.trim(), error = null, testResult = null, accountServers = emptyList()) }

    fun testConnection() {
        val current = _state.value
        if (!current.canTest) return
        viewModelScope.launch {
            _state.update { it.copy(testing = true, error = null, testResult = null) }
            when (val result = serverRepository.ping(current.srv, current.apiKey)) {
                is ApiResult.Success -> {
                    // Jedno zapytanie do `/serwery` — lista całego konta (bez dodatkowych zapytań per serwer).
                    val account = serverRepository.listServersWithKey(current.srv, current.apiKey)
                    _state.update {
                        it.copy(
                            testing = false,
                            testResult = result.data,
                            accountServers = (account as? ApiResult.Success)?.data.orEmpty(),
                            // Gdy lista konta się nie pobrała, mówimy o tym wprost — inaczej
                            // użytkownik nie wie, czemu nie ma opcji „Dodaj wszystkie serwery z konta”.
                            error = if (account is ApiResult.Success) {
                                null
                            } else {
                                context.getString(dev.kkucharski.mikrusmanager.R.string.add_server_account_error)
                            },
                        )
                    }
                }
                else -> _state.update {
                    it.copy(
                        testing = false,
                        error = result.errorMessage(context, context.getString(dev.kkucharski.mikrusmanager.R.string.err_connect_failed)),
                    )
                }
            }
        }
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            try {
                // Nazwa = przydomek z API (`server_name`); użytkownik nie wpisuje nazwy ręcznie.
                profileRepository.addProfile(
                    srv = current.srv,
                    alias = current.testResult?.serverName?.takeIf { it.isNotBlank() },
                    apiKey = current.apiKey,
                    expires = current.testResult?.expires,
                    ramMb = current.testResult?.ramMb,
                    diskGb = current.testResult?.diskGb,
                )
                _state.update { it.copy(saving = false, saved = true) }
                // Worker przeżyje zamknięcie ekranu; sam wykryje host i odczyta status.
                StatusWork.refreshNow(context)
                viewModelScope.launch { runCatching { statusRepository.detectHost(current.srv) } }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        saving = false,
                        error = e.message ?: context.getString(dev.kkucharski.mikrusmanager.R.string.err_save_failed),
                    )
                }
            }
        }
    }

    /**
     * Dodaje wszystkie serwery konta i ustawia aktywny na wybrany.
     *
     * Klucz zapisujemy **tylko** dla przetestowanego serwera: `/serwery` zwraca całe konto panelu,
     * ale `/info` wymaga klucza konkretnego serwera (potwierdzone 2026-10-16: klucz `srv1`
     * daje 403 dla `srv2`). Pozostałe profile zakładamy bez klucza — dashboard poprosi o niego.
     *
     * Import jest **idempotentny** i atomowy per serwer (`ProfileRepository.importServer` pod
     * `mutations`): istniejący profil zachowuje `id` i klucz, a metadane z `/serwery` są
     * odświeżane. Jeden nieprawidłowy rekord nie przerywa całego importu.
     */
    fun addAllFromAccount() {
        val current = _state.value
        // Ochrona przed dwuklikiem: drugi przebieg mógłby zdublować profile przed zakończeniem pierwszego.
        if (current.addingAll || current.accountServers.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(addingAll = true, error = null) }
            try {
                var added = 0
                var updated = 0
                var skipped = 0
                var testedProfile: ServerProfile? = null

                current.accountServers
                    .distinctBy { it.serverId }
                    .forEach { server ->
                        val srv = server.serverId.trim()
                        if (srv.isEmpty()) {
                            // Rekord bez identyfikatora nie może udawać poprawnego serwera.
                            skipped++
                            return@forEach
                        }
                        // Klucz formularza trafia wyłącznie do serwera, który został przetestowany.
                        val key = if (server.serverId == current.srv) current.apiKey else ""
                        try {
                            val imported = profileRepository.importServer(
                                srv = srv,
                                alias = server.serverName?.takeIf { it.isNotBlank() },
                                apiKey = key,
                                expires = server.expires,
                                ramMb = server.ramMb,
                                diskGb = server.diskGb,
                            )
                            if (imported.created) added++ else updated++
                            if (server.serverId == current.srv) testedProfile = imported.profile
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // Jeden zepsuty rekord nie może wywrócić całego importu.
                            skipped++
                        }
                    }

                if (added + updated == 0 && skipped > 0) {
                    _state.update {
                        it.copy(
                            addingAll = false,
                            error = context.getString(dev.kkucharski.mikrusmanager.R.string.err_add_failed),
                        )
                    }
                    return@launch
                }

                // Aktywny ustawiamy na profil przetestowanego srv (nowy albo istniejący).
                val target = testedProfile
                    ?: profileRepository.profiles.first().filter { it.srv == current.srv }.singleOrNull()
                target?.let { profileRepository.setActive(it.id) }

                _state.update { it.copy(addingAll = false, saved = true) }
                StatusWork.refreshNow(context)
                viewModelScope.launch {
                    runCatching {
                        statusRepository.detectMissingHosts(profileRepository.profiles.first().map { it.srv })
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        addingAll = false,
                        error = e.message ?: context.getString(dev.kkucharski.mikrusmanager.R.string.err_add_failed),
                    )
                }
            }
        }
    }
}

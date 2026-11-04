package dev.kkucharski.mikrusmanager.ui.start

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.domain.model.RecyclingServer
import dev.kkucharski.mikrusmanager.domain.repository.RecyclingRepository

data class StartUiState(
    val loading: Boolean = false,
    val servers: List<RecyclingServer> = emptyList(),
    val error: String? = null,
    val loaded: Boolean = false,
)

@SuppressLint("StaticFieldLeak") // `appContext` z AppContainer, nie Activity.
class StartViewModel(
    private val context: android.content.Context,
    private val recyclingRepository: RecyclingRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(StartUiState())
    val state: StateFlow<StartUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            recyclingRepository.fetch()
                .onSuccess { list ->
                    _state.update { it.copy(loading = false, servers = list, loaded = true, error = null) }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            loading = false,
                            error = e.message ?: context.getString(dev.kkucharski.mikrusmanager.R.string.err_list_failed),
                        )
                    }
                }
        }
    }
}

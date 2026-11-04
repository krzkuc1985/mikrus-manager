package dev.kkucharski.mikrusmanager.domain.usecase

import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.repository.AmfetaminaStateStore
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository

/** Wynik udanej aktywacji: znacznik startu + stan optymistyczny (bez Androida). */
data class AmfetaminaActivation(
    val startMs: Long,
    val cooldownMs: Long,
    val status: AmfetaminaStatus?,
)

/** Wynik aktywacji amfetaminy — sukces z danymi lub błąd API. */
sealed interface ActivationResult {
    data class Success(val activation: AmfetaminaActivation) : ActivationResult
    data class Failed(val error: ApiResult<String>) : ActivationResult
}

/**
 * Aktywacja amfetaminy: HTTP 200 = start. Use case zapisuje optymistyczny stan w wspólnym
 * magazynie, a warstwa UI/widgetu tylko planuje powiadomienia i przerysowanie (bez logiki API).
 */
class ActivateAmfetaminaUseCase(
    private val repository: ServerRepository,
    private val state: AmfetaminaStateStore,
) {

    suspend operator fun invoke(
        srv: String,
        isPro: Boolean,
        apiKey: String,
    ): ActivationResult {
        require(apiKey.isNotBlank()) { "Aktywacja amfetaminy wymaga klucza API" }
        val result = repository.amfetaminaWithKey(srv, apiKey)
        if (result !is ApiResult.Success) return ActivationResult.Failed(result)

        val now = System.currentTimeMillis()
        val cooldownMs = if (isPro) {
            AmfetaminaStatus.PRO_COOLDOWN_MS
        } else {
            AmfetaminaStatus.COOLDOWN_MS
        }
        state.setOptimisticActivation(srv, now, cooldownMs)

        return ActivationResult.Success(
            AmfetaminaActivation(
                startMs = now,
                cooldownMs = cooldownMs,
                status = state.optimisticStatus(srv, now),
            ),
        )
    }
}

package dev.kkucharski.mikrusmanager.domain.repository

import kotlinx.coroutines.flow.StateFlow
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState

/**
 * Stan amfetaminy per serwer — kontrakt domenowy dla `AmfetaminaStore`.
 *
 * Dzięki interfejsowi use case’y (`ActivateAmfetaminaUseCase`) nie zależą od warstwy `data`
 * ani od Androida.
 */
interface AmfetaminaStateStore {
    val changes: StateFlow<Long>

    fun lastActivationMs(srv: String): Long?

    fun setLastActivationMs(srv: String, ms: Long)

    fun setOptimisticActivation(srv: String, startMs: Long, cooldownMs: Long)

    fun clearOptimistic(srv: String)

    fun optimisticStatus(srv: String, now: Long): AmfetaminaStatus?

    fun isOptimisticFresh(srv: String, now: Long): Boolean

    fun effectiveStatus(
        api: AmfetaminaStatus?,
        srv: String,
        now: Long,
    ): AmfetaminaStatus?

    fun displayState(
        api: WidgetAmfetaminaState,
        srv: String,
        now: Long,
    ): WidgetAmfetaminaState
}

package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaOptimistic
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.repository.AmfetaminaStateStore

/**
 * Wspólny, trwały stan amfetaminy **per serwer** — jedno źródło dla dashboardu, listy serwerów
 * i widgetu.
 *
 * - `lastActivationMs` — ostatnia znana aktywacja (z `/logs` lub z udanej aktywacji).
 * - `optimistic*` — po **HTTP 200** z `/amfetamina` uznajemy, że działa (panel: do 3 minut).
 *   Przez [AmfetaminaOptimistic.CONFIRM_WINDOW_MS] ten stan wygrywa z `/info`; potem API koryguje.
 *
 * [changes] emituje po każdej zmianie, żeby otwarte ekrany (lista serwerów) odświeżyły piorun
 * natychmiast, także gdy aktywacja przyszła z widgetu.
 */
class AmfetaminaStore(context: Context) : AmfetaminaStateStore {

    private val prefs = context.applicationContext
        .getSharedPreferences("mikrus_amfetamina", Context.MODE_PRIVATE)

    private val _changes = MutableStateFlow(0L)

    /** Wersja stanu — rośnie po każdej zmianie (optymistyczna aktywacja / wycofanie). */
    override val changes: StateFlow<Long> = _changes.asStateFlow()

    override fun lastActivationMs(srv: String): Long? =
        prefs.getLong("last_$srv", -1L).takeIf { it > 0L }

    /** Zapisuje tylko nowszy czas (nigdy nie cofa). */
    override fun setLastActivationMs(srv: String, ms: Long) {
        if (ms <= (lastActivationMs(srv) ?: 0L)) return
        prefs.edit().putLong("last_$srv", ms).apply()
    }

    // --- Optymistyczna aktywacja (200 z REST) -------------------------------------------------

    fun optimisticStartMs(srv: String): Long? =
        prefs.getLong("optStart_$srv", -1L).takeIf { it > 0L }

    fun optimisticCooldownMs(srv: String): Long =
        prefs.getLong("optCd_$srv", AmfetaminaStatus.COOLDOWN_MS).takeIf { it > 0L }
            ?: AmfetaminaStatus.COOLDOWN_MS

    /**
     * Zapisuje udaną aktywację: od teraz stan jest ACTIVE przez 30 min, a cooldown liczy się
     * od [startMs]. [cooldownMs] = 6 h (lub 4 h z PRO).
     */
    override fun setOptimisticActivation(srv: String, startMs: Long, cooldownMs: Long) {
        prefs.edit()
            .putLong("optStart_$srv", startMs)
            .putLong("optCd_$srv", cooldownMs)
            .apply()
        setLastActivationMs(srv, startMs)
        notifyChanged()
    }

    /** Czyści optymizm (API potwierdziło inny stan albo minęło okno potwierdzenia). */
    override fun clearOptimistic(srv: String) {
        if (!prefs.contains("optStart_$srv") && !prefs.contains("optCd_$srv")) return
        prefs.edit()
            .remove("optStart_$srv")
            .remove("optCd_$srv")
            .apply()
        notifyChanged()
    }

    /** Usuwa stan amfetaminy dla serwera (np. po usunięciu profilu). */
    fun remove(srv: String) {
        val has = prefs.contains("last_$srv") ||
            prefs.contains("optStart_$srv") ||
            prefs.contains("optCd_$srv")
        if (!has) return
        prefs.edit()
            .remove("last_$srv")
            .remove("optStart_$srv")
            .remove("optCd_$srv")
            .apply()
        notifyChanged()
    }

    /** Stan z udanej aktywacji (bez sieci); `null`, gdy brak albo minęło 30 min. */
    override fun optimisticStatus(srv: String, now: Long): AmfetaminaStatus? {
        val start = optimisticStartMs(srv) ?: return null
        return AmfetaminaOptimistic.status(start, optimisticCooldownMs(srv), now)
    }

    /** Czy optymizm jest jeszcze świeży (przed oknem potwierdzenia). */
    override fun isOptimisticFresh(srv: String, now: Long): Boolean {
        val start = optimisticStartMs(srv) ?: return false
        return AmfetaminaOptimistic.withinConfirmWindow(start, now)
    }

    /**
     * Rozstrzyga konflikt „optymizm vs `/info`”:
     * - API mówi ACTIVE → potwierdzone, optymizm zbędny,
     * - API mówi `NIE`, ale jesteśmy w oknie potwierdzenia → pokazujemy optymizm,
     * - po oknie → API jest prawdą (optymizm wycofany).
     */
    override fun effectiveStatus(
        api: AmfetaminaStatus?,
        srv: String,
        now: Long,
    ): AmfetaminaStatus? {
        val start = optimisticStartMs(srv) ?: return api
        if (api?.isActive == true) {
            clearOptimistic(srv)
            return api
        }
        if (!AmfetaminaOptimistic.withinConfirmWindow(start, now)) {
            clearOptimistic(srv)
            return api
        }
        return optimisticStatus(srv, now) ?: api
    }

    /**
     * Wersja dla listy serwerów — tylko stan do pokazania (bez zapisów, żeby `combine`
     * nie wywoływał pętli aktualizacji).
     */
    override fun displayState(
        api: WidgetAmfetaminaState,
        srv: String,
        now: Long,
    ): WidgetAmfetaminaState {
        if (api == WidgetAmfetaminaState.ACTIVE) return api
        val start = optimisticStartMs(srv) ?: return api
        return if (AmfetaminaOptimistic.withinConfirmWindow(start, now)) {
            WidgetAmfetaminaState.ACTIVE
        } else {
            api
        }
    }

    private fun notifyChanged() {
        _changes.value = System.currentTimeMillis()
    }
}

package dev.kkucharski.mikrusmanager.domain.model

/**
 * Stan amfetaminy. Od 2026-10-16 źródłem jest **API** (`/info` → `amfetamina_active`,
 * `amfetamina_until`, `amfetamina_available_at`) — nie trzeba już liczyć z logów ani znać Mikrus PRO.
 * Wyliczenia z logów (gdy `fromApi` = false) zostają jako awaryjna ścieżka dla starszego API.
 *
 * Aktywacja: +512 MB RAM, działa 30 min. Kolejna aktywacja: 6 h, a z Mikrus PRO 4 h.
 */
data class AmfetaminaStatus(
    val isActive: Boolean = false,
    val canActivate: Boolean = true,
    /** Koniec działania (`amfetamina_until`). */
    val activeUntilEpochMs: Long? = null,
    /** Najbliższy możliwy ponowny start (`amfetamina_available_at`). */
    val nextAvailableEpochMs: Long? = null,
    /** Czas ostatniej aktywacji (z logów lub zapamiętany) — tylko informacyjnie. */
    val lastActivationEpochMs: Long? = null,
    val lastOutput: String? = null,
    /** Długość cooldownu w godzinach — wyłącznie do proporcji pierścienia w widżecie. */
    val cooldownHours: Int = 6,
    /** `true` gdy stan pochodzi z API (pola `amfetamina_*`), `false` gdy wyliczony z logów. */
    val fromApi: Boolean = false,
    /**
     * Aktywacja zlecona, ale panel jeszcze jej nie potwierdził (do 3 minut).
     * Flaga jest lokalna — znika przy pierwszej odpowiedzi `/info`.
     */
    val activating: Boolean = false,
) {
    /**
     * Przelicza `isActive`/`canActivate` na bieżącą chwilę (licznik w UI).
     * Gdy nie znamy końca aktywności, zostawiamy wcześniej ustalone flagi.
     */
    fun at(now: Long): AmfetaminaStatus {
        val activeUntil = activeUntilEpochMs
        if (activeUntil == null) {
            // Nie znamy końca aktywności — nie zgadujemy stanu, ale cooldown z konkretną datą
            // nadal może się zakończyć.
            val canActivateNow = nextAvailableEpochMs?.let { now >= it } ?: canActivate
            return if (canActivateNow == canActivate) this else copy(canActivate = canActivateNow)
        }
        val stillActive = now < activeUntil
        val canActivateNow = when {
            stillActive -> false
            nextAvailableEpochMs != null -> now >= nextAvailableEpochMs
            else -> true
        }
        if (stillActive == isActive && canActivateNow == canActivate) return this
        return copy(isActive = stillActive, canActivate = canActivateNow)
    }

    companion object {
        const val ACTIVE_DURATION_MS: Long = 30L * 60L * 1000L
        const val COOLDOWN_MS: Long = 6L * 60L * 60L * 1000L
        const val PRO_COOLDOWN_MS: Long = 4L * 60L * 60L * 1000L

        /** Bonus RAM przyznawany przez amfetaminę (MB) — używany do projekcji, zanim `/stats` to pokaże. */
        const val RAM_BONUS_MB: Long = 512L
    }
}

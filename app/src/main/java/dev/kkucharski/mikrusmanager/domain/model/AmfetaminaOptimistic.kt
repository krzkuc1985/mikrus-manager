package dev.kkucharski.mikrusmanager.domain.model

/**
 * Optymistyczna aktywacja amfetaminy.
 *
 * Po **HTTP 200** z `POST /amfetamina` uznajemy, że amfetamina wystartowała. Panel robi to
 * asynchronicznie („do 3 minut”), więc przez [CONFIRM_WINDOW_MS] pokazujemy stan aktywny także
 * wtedy, gdy `/info` jeszcze mówi `NIE` (świeży cache / opóźnienie panelu). Po tym oknie API jest
 * prawdą: jeśli nadal `NIE`, przy najbliższym odświeżeniu wracamy do faktycznego stanu.
 */
object AmfetaminaOptimistic {

    /** Okno, w którym ufamy 200 bardziej niż `/info` (panel: „do 3 minut” + zapas). */
    const val CONFIRM_WINDOW_MS: Long = CacheTtl.AMF_RECONCILE_MS

    /**
     * Stan „aktywna” liczony od znacznika startu. `null` po 30 minutach — wtedy działanie
     * i tak się kończy, a dalszy stan (cooldown) bierze się z API.
     */
    fun status(startMs: Long, cooldownMs: Long, now: Long): AmfetaminaStatus? {
        if (startMs <= 0L) return null
        val activeUntil = startMs + AmfetaminaStatus.ACTIVE_DURATION_MS
        if (now >= activeUntil) return null

        val cooldown = if (cooldownMs > 0L) cooldownMs else AmfetaminaStatus.COOLDOWN_MS
        return AmfetaminaStatus(
            isActive = true,
            canActivate = false,
            activeUntilEpochMs = activeUntil,
            nextAvailableEpochMs = startMs + cooldown,
            lastActivationEpochMs = startMs,
            cooldownHours = (cooldown / 3_600_000L).toInt().coerceAtLeast(1),
            fromApi = false,
        )
    }

    /** Czy nadal wolno nadpisywać `/info` optymizmem (okno potwierdzenia). */
    fun withinConfirmWindow(startMs: Long, now: Long): Boolean =
        startMs > 0L && now < startMs + CONFIRM_WINDOW_MS
}

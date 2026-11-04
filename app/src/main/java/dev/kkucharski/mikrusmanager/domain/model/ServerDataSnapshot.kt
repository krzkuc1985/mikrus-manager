package dev.kkucharski.mikrusmanager.domain.model

/**
 * Wspólna migawka danych serwera z `/info` + `/stats` — jedno źródło dla **widgetu, listy i dashboardu**.
 *
 * Trzyma dane już sparsowane (bez `/db` i bez logów — te są wrażliwe/ulotne) oraz znaczniki pobrania,
 * żeby każda powierzchnia mogła **najpierw** przeczytać zapis, a do API wyjść dopiero po [TTL_MS].
 */
data class ServerDataSnapshot(
    val info: ServerInfo? = null,
    /** Podsumowanie z `/serwery` — używane, gdy nie ma `/info` (Frog, serwer bez klucza). */
    val summary: ServerInfo? = null,
    val stats: ServerStats? = null,
    val infoAt: Long = 0L,
    val summaryAt: Long = 0L,
    val statsAt: Long = 0L,
) {
    /** Co pokazać na liście: pełne `/info`, a gdy go brak — podsumowanie `/serwery`. */
    val displayInfo: ServerInfo?
        get() = info ?: summary

    fun isInfoFresh(now: Long = System.currentTimeMillis()): Boolean =
        info != null && infoAt > 0L && now - infoAt <= TTL_MS

    fun isStatsFresh(now: Long = System.currentTimeMillis()): Boolean =
        stats != null && statsAt > 0L && now - statsAt <= TTL_MS

    /** Najstarszy znacznik pobrania — do etykiety „Aktualizacja: …” (dane mogą mieć do 60 s). */
    val dataAt: Long?
        get() = listOf(infoAt, statsAt).filter { it > 0L }.minOrNull()

    /**
     * Maksymalny wiek danych, które wolno pokazać bez odświeżenia (spójnie z dashboardem).
     * Starsze dane traktujemy jak brak cache — nie udajemy, że są aktualne.
     */
    fun isInfoUsable(now: Long = System.currentTimeMillis()): Boolean =
        info != null && infoAt > 0L && (now - infoAt).coerceAtLeast(0L) <= MAX_DISPLAY_AGE_MS

    fun isSummaryUsable(now: Long = System.currentTimeMillis()): Boolean =
        summary != null && summaryAt > 0L && (now - summaryAt).coerceAtLeast(0L) <= MAX_DISPLAY_AGE_MS

    fun isStatsUsable(now: Long = System.currentTimeMillis()): Boolean =
        stats != null && statsAt > 0L && (now - statsAt).coerceAtLeast(0L) <= MAX_DISPLAY_AGE_MS

    /**
     * Co pokazać z cache bez odświeżania: `/info` (jeśli używalne), a gdy go brak —
     * podsumowanie `/serwery` (jeśli używalne). W przeciwnym razie `null`.
     */
    fun usableDisplayInfo(now: Long = System.currentTimeMillis()): ServerInfo? = when {
        isInfoUsable(now) -> info
        isSummaryUsable(now) -> summary
        else -> null
    }

    companion object {
        /** Zgodne z cache API i `ApiCache`: częstsze pytanie i tak zwróci to samo. */
        const val TTL_MS: Long = CacheTtl.INFO_MS

        /**
         * Maksymalny wiek danych pokazywanych bez odświeżenia — ten sam próg co
         * `DashboardCachePolicy.MAX_AGE_MS` (jeden wspólny limit dla wszystkich powierzchni).
         */
        const val MAX_DISPLAY_AGE_MS: Long = 24L * 60L * 60L * 1000L
    }
}

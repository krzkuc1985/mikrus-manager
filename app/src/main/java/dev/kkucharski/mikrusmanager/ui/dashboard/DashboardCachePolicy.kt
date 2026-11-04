package dev.kkucharski.mikrusmanager.ui.dashboard

import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot

/**
 * Zasady pokazywania lokalnego cache dashboardu.
 *
 * - dane starsze niż [MAX_AGE_MS] traktujemy jak brak cache (nie pokazujemy ich),
 * - etykietę „Z lokalnego cache” pokazujemy dopiero, gdy dane mają ponad [CACHE_LABEL_AFTER_MS]
 *   i nie zostały jeszcze odświeżone.
 */
internal object DashboardCachePolicy {

    const val MAX_AGE_MS: Long = ServerDataSnapshot.MAX_DISPLAY_AGE_MS
    const val CACHE_LABEL_AFTER_MS: Long = 60_000L

    fun isUsable(dataAt: Long?, now: Long): Boolean {
        if (dataAt == null || dataAt <= 0L) return false
        return (now - dataAt).coerceAtLeast(0L) <= MAX_AGE_MS
    }

    fun showsCacheLabel(fromLocalCache: Boolean, updatedAt: Long?, now: Long): Boolean =
        fromLocalCache && updatedAt != null &&
            (now - updatedAt).coerceAtLeast(0L) > CACHE_LABEL_AFTER_MS
}

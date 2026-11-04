package dev.kkucharski.mikrusmanager.ui.dashboard

import dev.kkucharski.mikrusmanager.domain.model.CacheTtl

/**
 * Krótki cache (60 s) ostatniego stanu dashboardu **per serwer**. Dzięki temu przy ponownym wejściu
 * na serwer pokazujemy dane od razu i **nie odpytujemy API**, jeśli dane są świeże (młodsze niż minuta).
 * Gdy brak danych albo są starsze niż 60 s — dashboard odświeża.
 *
 * Poza TTL pilnuje dwóch rzeczy:
 * - **Hasła do baz nie wchodzą do cache.** `put` zapisuje stan z wyczyszczonymi danymi z `/db`
 *   (`databasesLoaded = false`), bo cache jest **statyczny** i żyje dłużej niż ekran — a bez tego wpis
 *   dla serwera, do którego już nie wrócimy, trzymałby hasła do końca życia procesu. Dane z `/db`
 *   i tak są pobierane na żądanie (po biometrii) i pokazywane w oknie, które samo się zamyka.
 * - **Limit rozmiaru (LRU).** Mapa nie może rosnąć z liczbą kiedykolwiek odwiedzonych serwerów; trzymamy
 *   kilka ostatnich wpisów, więc pusty wpis nie zostaje w pamięci na zawsze.
 */
object DashboardMemoryCache {

    private const val TTL_MS = CacheTtl.DASHBOARD_MEMORY_MS

    /** Ile profili trzymamy w cache. Więcej niż realna liczba monitorowanych serwerów to strata pamięci. */
    internal const val MAX_SERVERS = 4

    // Klucz to `profileId`, nie `srv`: dwa profile mogą wskazywać ten sam serwer, ale mieć różne klucze API.
    // accessOrder = true → `get` odświeża pozycję wpisu, a `removeEldestEntry` usuwa najdawniej użyty.
    private val entries = object : LinkedHashMap<Long, Pair<DashboardUiState, Long>>(MAX_SERVERS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Pair<DashboardUiState, Long>>?): Boolean =
            size > MAX_SERVERS
    }

    fun get(profileId: Long): DashboardUiState? = synchronized(entries) {
        val entry = entries[profileId] ?: return null
        if (System.currentTimeMillis() - entry.second > TTL_MS) {
            entries.remove(profileId)
            return null
        }
        entry.first
    }

    fun put(profileId: Long, state: DashboardUiState) {
        val sanitized = state.copy(
            databases = emptyList(),
            databasesLoaded = false,
            databasesLoading = false,
            databasesRevealed = false,
            databasesError = null,
        )
        synchronized(entries) {
            entries[profileId] = sanitized to System.currentTimeMillis()
        }
    }

    fun clear(profileId: Long) {
        synchronized(entries) {
            entries.remove(profileId)
        }
    }
}

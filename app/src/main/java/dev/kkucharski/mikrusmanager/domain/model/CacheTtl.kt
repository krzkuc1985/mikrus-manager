package dev.kkucharski.mikrusmanager.domain.model

/**
 * Wspólne TTL (ms) — jedno miejsce zamiast stałych rozsypanych po warstwach.
 *
 * Wartości są zgodne z cache API mikr.us; `ApiCache`, `ServerDataStore`, `DashboardMemoryCache`
 * i limiter ręcznego odświeżania muszą używać tych samych progów.
 */
object CacheTtl {
    /** `/info` — 60 s (API i wspólna baza). */
    const val INFO_MS = 60_000L

    /** `/stats` — 60 s. */
    const val STATS_MS = 60_000L

    /** `/serwery` — 60 s. */
    const val SERVERS_MS = 60_000L

    /** `/db` — 60 s (odczyt po biometrii). */
    const val DB_MS = 60_000L

    /** `/porty` — 60 s. */
    const val PORTS_MS = 60_000L

    /** `/logs` — 30 s (dashboard). */
    const val LOGS_MS = 30_000L

    /** `/domain` i `/cloud` — 300 s. */
    const val DOMAINS_MS = 300_000L
    const val CLOUD_MS = 300_000L

    /** Minimalny odstęp ręcznego odświeżenia dashboardu. */
    const val MANUAL_REFRESH_MS = 60_000L

    /** Pamięć UI dashboardu (powrót na ekran). */
    const val DASHBOARD_MEMORY_MS = 60_000L

    /** Trwały cache sekcji `/porty`, `/domain`, `/cloud` — tylko do natychmiastowego podglądu. */
    const val SECTIONS_MS = 24L * 60L * 60L * 1000L

    /** Okno potwierdzenia optymistycznej aktywacji amfetaminy (panel: do 3 min). */
    const val AMF_RECONCILE_MS = 4L * 60L * 1000L
}

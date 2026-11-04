package dev.kkucharski.mikrusmanager.domain.model

import androidx.annotation.StringRes
import dev.kkucharski.mikrusmanager.R

/**
 * Sekcje pulpitu. [PLAN] („Serwer”) jest **przypięta na górze** i nie da się jej wyłączyć ani przestawić.
 * Pozostałe ([configurable]) użytkownik może włączać/wyłączać i układać w dowolnej kolejności.
 *
 * Etykiety i opisy trzymamy w zasobach (`@StringRes`), żeby działała wersja angielska.
 */
enum class DashboardSection(
    val key: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    PLAN("plan", R.string.section_plan, R.string.section_plan_desc),
    RESOURCES("resources", R.string.section_resources, R.string.section_resources_desc),
    PORTS("ports", R.string.section_ports, R.string.section_ports_desc),
    DOMAINS("domains", R.string.section_domains, R.string.section_domains_desc),
    CLOUD("cloud", R.string.section_cloud, R.string.section_cloud_desc),
    LOGS("logs", R.string.section_logs, R.string.section_logs_desc),
    ;

    /**
     * Ile milisekund dane sekcji uznajemy za świeże, zanim po wejściu karty na ekran znów zapytamy API.
     * `null` = sekcja nie jest dociągana leniwie (leci w pierwszym strzale odświeżania pulpitu).
     *
     * Wartości odpowiadają TTL-om w `CacheInterceptor`: `/porty` → 60 s, `/domain` i `/cloud` → 300 s.
     */
    val lazyTtlMs: Long?
        get() = when (this) {
            PORTS -> 60_000L
            DOMAINS, CLOUD -> 300_000L
            PLAN, RESOURCES, LOGS -> null
        }

    /** Czy sekcję dociągamy dopiero, gdy jej karta wjedzie na ekran (oszczędność limitu API). */
    val isLazy: Boolean get() = lazyTtlMs != null

    companion object {
        /** Sekcje dociągane leniwie — patrz `DashboardViewModel.onSectionVisible`. */
        val lazySections: List<DashboardSection> get() = entries.filter { it.isLazy }

        val configurable: List<DashboardSection> get() = entries.filter { it != PLAN }

        fun byKey(key: String): DashboardSection? = entries.firstOrNull { it.key == key }

        fun defaultOrder(): List<String> = configurable.map { it.key }
    }
}

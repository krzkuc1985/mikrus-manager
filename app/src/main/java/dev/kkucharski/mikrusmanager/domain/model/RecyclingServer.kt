package dev.kkucharski.mikrusmanager.domain.model

/**
 * Serwer dostępny w recyklingu. Realny format `recykling.txt`:
 * `id;wersja;RAM/dysk;dni=NN;status=...`, np. `karol136;3.5;4096M/40G;dni=100;status=wolny`.
 */
data class RecyclingServer(
    val id: String,
    val version: String? = null,
    val ram: String? = null,
    val disk: String? = null,
    val daysLeft: String? = null,
    val status: String? = null,
    val raw: String,
    /** Dodatkowe pary z źródła (poza RAM/dysk, dni, status) — np. usługi dodatkowe. */
    val extras: Map<String, String> = emptyMap(),
) {
    /** Status ze źródła zmapowany na znany zbiór (`wolny` / `opłacany` / zablokowany / nieznany). */
    val statusKind: RecyclingStatus
        get() = RecyclingStatus.from(status)

    /** np. "4096 MB / 40 GB". */
    val params: String?
        get() = listOfNotNull(ram, disk)
            .map(::normalizeSize)
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" / ")

    /** np. "karol136 · 3.5 · 4096 MB / 40 GB · 100 dni · wolny". */
    val summary: String
        get() = buildList {
            add(id)
            version?.let { add(it) }
            params?.let { add(it) }
            daysLeft?.let { add("$it dni") }
            status?.let { add(it) }
        }.joinToString(" \u00b7 ")

    private fun normalizeSize(value: String): String {
        val m = Regex("(?i)^(\\d+)\\s?([KMGT])B?$").find(value.trim()) ?: return value
        return "${m.groupValues[1]} ${m.groupValues[2].uppercase()}B"
    }
}

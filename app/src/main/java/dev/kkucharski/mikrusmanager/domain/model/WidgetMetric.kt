package dev.kkucharski.mikrusmanager.domain.model

/**
 * Co pokazywać na widgecie — wybór użytkownika w konfiguratorze widgetu.
 *
 * Kolejność wpisów = kolejność pierścieni od lewej. [bit] pozwala zapisać wybór jedną liczbą
 * (SharedPreferences), a [fromMask] odtworzyć listę w tej samej kolejności.
 */
enum class WidgetMetric(val bit: Int) {
    RAM(1),
    DISK(2),

    /** Dokupiony `/storage` — widget pokazuje go tylko wtedy, gdy serwer naprawdę go ma. */
    STORAGE(4),
    LOAD(8),
    AMFETAMINA(16),
    ;

    companion object {
        /** Domyślnie wszystkie — storage sam zniknie, gdy serwer go nie ma. */
        val ALL: Int = entries.sumOf { it.bit }

        fun maskOf(metrics: Collection<WidgetMetric>): Int = metrics.sumOf { it.bit }

        /** Zamienia zapisane bity na listę w kolejności pierścieni. */
        fun fromMask(mask: Int): List<WidgetMetric> = entries.filter { mask and it.bit != 0 }
    }
}

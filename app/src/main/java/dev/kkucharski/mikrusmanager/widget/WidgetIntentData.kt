package dev.kkucharski.mikrusmanager.widget

/**
 * Unikalne `data` dla `PendingIntentów` widgetu.
 *
 * `Intent.filterEquals()` ignoruje extras, więc o tożsamości intencji decyduje `data`.
 * Dlatego profile i stare widgety muszą mieć **osobne namespace**:
 * - `mikrusmanager://dashboard/profile/<id>` — nowy widget,
 * - `mikrusmanager://dashboard/srv/<srv>` — stary widget (tylko `srv`),
 * - `mikrusmanager://widget-config/<appWidgetId>` — konfigurator.
 *
 * Dzięki temu `profileId = 1` i `srv = "1"` nie kolidują ze sobą.
 */
internal object WidgetIntentData {

    private const val DASHBOARD_BASE = "mikrusmanager://dashboard"
    private const val CONFIG_BASE = "mikrusmanager://widget-config"
    private const val HEX = "0123456789ABCDEF"

    fun dashboard(profileId: Long?, srv: String?): String? = when {
        profileId != null -> "$DASHBOARD_BASE/profile/$profileId"
        !srv.isNullOrBlank() -> "$DASHBOARD_BASE/srv/${encodePathSegment(srv)}"
        else -> null
    }

    fun config(appWidgetId: Int): String = "$CONFIG_BASE/$appWidgetId"

    /**
     * Czy dotknięcie widgetu ma otworzyć konfigurator zamiast dashboardu?
     * Każdy widget bez `profileId` musi najpierw dostać jawne powiązanie.
     */
    fun shouldOpenConfig(profileId: Long?, notice: WidgetNotice?): Boolean =
        profileId == null ||
            notice == WidgetNotice.NO_PROFILE ||
            notice == WidgetNotice.NO_SERVER

    /** Procentowe kodowanie segmentu ścieżki bez zależności od Androida (testowalne na JVM). */
    internal fun encodePathSegment(value: String): String = buildString {
        value.toByteArray(Charsets.UTF_8).forEach { byte ->
            val b = byte.toInt() and 0xFF
            if (isUnreserved(b)) {
                append(b.toChar())
            } else {
                append('%')
                append(HEX[b shr 4])
                append(HEX[b and 0x0F])
            }
        }
    }

    private fun isUnreserved(b: Int): Boolean =
        b in 'a'.code..'z'.code ||
            b in 'A'.code..'Z'.code ||
            b in '0'.code..'9'.code ||
            b == '-'.code ||
            b == '_'.code ||
            b == '.'.code ||
            b == '~'.code
}

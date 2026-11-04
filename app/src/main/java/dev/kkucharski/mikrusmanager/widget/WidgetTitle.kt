package dev.kkucharski.mikrusmanager.widget

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot

/** Co pokazać w nagłówku widgetu: identyfikator serwera (domyślnie) albo nazwę z API. */
enum class WidgetTitle {
    SERVER_ID,
    SERVER_NAME,
}

/**
 * Czy wybór `server_name` ma sens dla danego profilu.
 *
 * Nazwa jest zapisywana jako alias profilu przy imporcie / teście połączenia.
 * Gdy jej brak, konfigurator zostawia `server_id` i blokuje drugą opcję.
 */
internal fun hasWidgetServerName(profile: ServerProfile?): Boolean =
    profile?.alias?.isNotBlank() == true

/**
 * Tekst nagłówka widgetu.
 *
 * - [WidgetTitle.SERVER_ID] — `srv` (np. `srv25`); domyślny wybór, bo jest stabilny i krótki.
 * - [WidgetTitle.SERVER_NAME] — `server_name` z `/info` (np. alias z panelu).
 *
 * Gdy wybrane źródło jest puste, wracamy do drugiego, a ostatecznie do „Mikrus” — nagłówek
 * nigdy nie może zniknąć.
 */
internal fun widgetTitleText(
    title: WidgetTitle,
    srv: String?,
    snapshot: WidgetSnapshot?,
): String {
    val id = srv?.takeIf { it.isNotBlank() }
    val name = snapshot?.name?.takeIf { it.isNotBlank() }
    return when (title) {
        WidgetTitle.SERVER_ID -> id ?: name
        WidgetTitle.SERVER_NAME -> name ?: id
    } ?: "Mikrus"
}

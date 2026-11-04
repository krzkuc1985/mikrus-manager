package dev.kkucharski.mikrusmanager.ui.widgetconfig

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

/**
 * Etykieta serwera w konfiguratorze widgetu: **`server_id`** jako główny tekst,
 * a `server_name` (alias) w nawiasie — np. `srv25 (Moj serwer)`.
 *
 * Nazwa jest pomijana, gdy jest pusta albo identyczna z `server_id`. Przy duplikatach
 * `srv` dopisujemy `· #profileId`, żeby wpisy były rozróżnialne.
 */
internal fun widgetServerLabel(profile: ServerProfile, duplicateSrv: Boolean): String {
    val name = profile.alias?.takeIf { it.isNotBlank() && it != profile.srv }
    val base = if (name != null) "${profile.srv} ($name)" else profile.srv
    return if (duplicateSrv) "$base · #${profile.id}" else base
}

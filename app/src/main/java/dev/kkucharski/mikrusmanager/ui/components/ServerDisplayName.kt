package dev.kkucharski.mikrusmanager.ui.components

import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

/**
 * Nazwa serwera pokazywana **pod** `server_id`: alias zapisany przy imporcie albo
 * `server_name` z `/info`. `null` oznacza brak nazwy — wtedy druga linia się nie pojawia.
 *
 * Wspólne dla listy serwerów i dashboardu, żeby oba ekrany prezentowały identyczne dane.
 */
internal fun serverDisplayName(profile: ServerProfile?, info: ServerInfo?): String? =
    profile?.alias?.takeIf { it.isNotBlank() } ?: info?.serverName?.takeIf { it.isNotBlank() }

/**
 * Druga linia nagłówka serwera (lista i dashboard): nazwa z API, ale tylko jeśli różni się
 * od `server_id` — nie powielamy identyfikatora, gdy serwer nie ma własnej nazwy.
 */
internal fun serverSubtitle(profile: ServerProfile?, srv: String?, info: ServerInfo?): String? =
    serverDisplayName(profile, info)?.takeIf { it != srv }

package dev.kkucharski.mikrusmanager.ui

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

/**
 * Profil, który ma otworzyć deep-link z widgetu.
 *
 * 1. Nowy widget przekazuje `profileId` — on jest rozstrzygający (nawet przy kilku profilach
 *    z tym samym `srv`).
 * 2. Stary widget przekazuje tylko `srv` — wybieramy profil **wyłącznie** wtedy, gdy pasuje
 *    dokładnie jeden. Przy kilku pasujących nie zgadujemy, żeby nie otworzyć konta innego
 *    użytkownika i nie pokazać jego danych.
 * 3. `profileId` wskazujący usunięty profil nie spada na `srv` (to mogłoby być inne konto).
 */
internal fun resolveDeepLinkProfile(
    profiles: List<ServerProfile>,
    srv: String?,
    profileId: Long?,
): ServerProfile? {
    if (profileId != null) return profiles.firstOrNull { it.id == profileId }
    if (srv.isNullOrBlank()) return null
    return profiles.filter { it.srv == srv }.singleOrNull()
}

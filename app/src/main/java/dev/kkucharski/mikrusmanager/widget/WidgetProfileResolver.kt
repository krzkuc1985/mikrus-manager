package dev.kkucharski.mikrusmanager.widget

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

/**
 * Wynik przypisania widgetu do profilu.
 *
 * Widget **bez `profileId` nigdy nie jest wiązany automatycznie** — nawet jeśli istnieje
 * dokładnie jeden profil o pasującym `srv`. Wymagany jest jawny wybór użytkownika.
 */
internal sealed interface WidgetProfileResolution {
    data class Bound(val profile: ServerProfile) : WidgetProfileResolution

    /** Brak profilu o wskazanym `profileId`. */
    data object NoProfile : WidgetProfileResolution

    /** Stary widget bez `profileId` — trzeba go skonfigurować ponownie. */
    data object NeedsConfiguration : WidgetProfileResolution

    /**
     * `profileId` istnieje, ale `config.srv` nie zgadza się z `profile.srv`.
     * Nie wolno szukać innego profilu po `srv`.
     */
    data object Mismatch : WidgetProfileResolution
}

/**
 * Przypisuje konfigurację widgetu do profilu:
 * 1. brak `profileId` → [WidgetProfileResolution.NeedsConfiguration] (bez żadnego zgadywania),
 * 2. `profileId` wskazuje nieistniejący profil → [WidgetProfileResolution.NoProfile],
 * 3. `profileId` istnieje, ale `profile.srv != config.srv` → [WidgetProfileResolution.Mismatch],
 * 4. w przeciwnym razie → [WidgetProfileResolution.Bound].
 */
internal fun resolveWidgetProfile(
    config: WidgetConfig,
    profiles: List<ServerProfile>,
): WidgetProfileResolution {
    val profileId = config.profileId
        ?: return WidgetProfileResolution.NeedsConfiguration

    val profile = profiles.firstOrNull { it.id == profileId }
        ?: return WidgetProfileResolution.NoProfile

    return if (profile.srv == config.srv) {
        WidgetProfileResolution.Bound(profile)
    } else {
        WidgetProfileResolution.Mismatch
    }
}

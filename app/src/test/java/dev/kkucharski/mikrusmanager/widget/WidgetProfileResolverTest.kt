package dev.kkucharski.mikrusmanager.widget

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Widget bez `profileId` nie może zostać automatycznie przypisany do profilu — nawet gdy
 * istnieje dokładnie jeden pasujący `srv`. Wymagany jest jawny wybór użytkownika.
 */
class WidgetProfileResolverTest {

    private fun profile(id: Long, srv: String) = ServerProfile(id = id, srv = srv, alias = "alias-$id")

    private fun config(profileId: Long?, srv: String = "srv1") =
        WidgetConfig(srv = srv, intervalSeconds = 900, profileId = profileId)

    @Test
    fun `nowy widget z profileId trafia w konkretny profil`() {
        val target = profile(2, "srv1")
        val result = resolveWidgetProfile(
            config(profileId = 2),
            listOf(profile(1, "srv1"), target),
        )

        assertTrue(result is WidgetProfileResolution.Bound)
        assertEquals(target, (result as WidgetProfileResolution.Bound).profile)
    }

    @Test
    fun `stary widget bez profileId nie jest wiazany z jedynym profilem`() {
        val result = resolveWidgetProfile(
            config(profileId = null),
            listOf(profile(1, "srv1")),
        )

        assertEquals(WidgetProfileResolution.NeedsConfiguration, result)
    }

    @Test
    fun `stary widget bez profileId nie jest wiazany przy kilku profilach`() {
        val result = resolveWidgetProfile(
            config(profileId = null),
            listOf(profile(1, "srv1"), profile(2, "srv1")),
        )

        assertEquals(WidgetProfileResolution.NeedsConfiguration, result)
    }

    @Test
    fun `stary widget bez pasujacego profilu nadal wymaga konfiguracji`() {
        val result = resolveWidgetProfile(
            config(profileId = null, srv = "missing"),
            listOf(profile(1, "srv1")),
        )

        assertEquals(WidgetProfileResolution.NeedsConfiguration, result)
    }

    @Test
    fun `profileId wskazujacy usuniety profil nie spada na srv`() {
        val result = resolveWidgetProfile(
            config(profileId = 99, srv = "srv1"),
            listOf(profile(1, "srv1")),
        )

        assertEquals(WidgetProfileResolution.NoProfile, result)
    }

    @Test
    fun `nowy widget nie staje sie niejednoznaczny po dodaniu drugiego profilu z tym samym srv`() {
        val result = resolveWidgetProfile(
            config(profileId = 1),
            listOf(profile(1, "srv1"), profile(2, "srv1")),
        )

        assertTrue(result is WidgetProfileResolution.Bound)
        assertEquals(profile(1, "srv1"), (result as WidgetProfileResolution.Bound).profile)
    }

    @Test
    fun `profileId z innym srv nie jest wiazany i nie szuka fallbacku`() {
        val result = resolveWidgetProfile(
            config(profileId = 1, srv = "srv1"),
            listOf(profile(1, "srv2"), profile(2, "srv1")),
        )

        assertEquals(WidgetProfileResolution.Mismatch, result)
    }

    @Test
    fun `po jawnym wyborze profilu widget jest poprawnie wiazany`() {
        // Symulacja zapisu z konfiguratora: profileId trafia do WidgetConfig.
        val selected = profile(7, "srv1")
        val config = config(profileId = selected.id)
        val result = resolveWidgetProfile(config, listOf(profile(1, "srv1"), selected))

        assertTrue(result is WidgetProfileResolution.Bound)
        assertEquals(selected, (result as WidgetProfileResolution.Bound).profile)
    }
}

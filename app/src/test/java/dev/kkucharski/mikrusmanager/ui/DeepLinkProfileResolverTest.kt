package dev.kkucharski.mikrusmanager.ui

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Klik w widget nie może otworzyć dashboardu innego konta. Nowe widgety przekazują `profileId`,
 * stare tylko `srv` — i wtedy wybieramy profil wyłącznie przy dokładnie jednym dopasowaniu.
 */
class DeepLinkProfileResolverTest {

    private val first = ServerProfile(id = 1, srv = "same-srv", alias = "A")
    private val second = ServerProfile(id = 2, srv = "same-srv", alias = "B")

    @Test
    fun `profileId wygrywa przy dwoch profilach z tym samym srv`() {
        val result = resolveDeepLinkProfile(listOf(first, second), "same-srv", profileId = 2)

        assertEquals(second, result)
    }

    @Test
    fun `profileId usunietego profilu nie spada na srv`() {
        val result = resolveDeepLinkProfile(listOf(first, second), "same-srv", profileId = 99)

        assertNull(result)
    }

    @Test
    fun `stary widget z jednym pasujacym profilem otwiera go`() {
        val other = ServerProfile(id = 3, srv = "other-srv")

        val result = resolveDeepLinkProfile(listOf(other, second), "same-srv", profileId = null)

        assertEquals(second, result)
    }

    @Test
    fun `stary widget przy kilku profilach z tym samym srv nie wybiera zadnego`() {
        val result = resolveDeepLinkProfile(listOf(first, second), "same-srv", profileId = null)

        assertNull(result)
    }

    @Test
    fun `stary widget bez pasujacego profilu nie wybiera zadnego`() {
        val result = resolveDeepLinkProfile(listOf(first), "missing", profileId = null)

        assertNull(result)
    }

    @Test
    fun `brak srv i profileId nie wskazuje profilu`() {
        assertNull(resolveDeepLinkProfile(listOf(first), null, null))
        assertNull(resolveDeepLinkProfile(listOf(first), "  ", null))
    }
}

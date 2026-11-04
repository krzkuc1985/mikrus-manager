package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection

/**
 * Leniwe dociąganie sekcji pulpitu: `/porty`, `/domain` i `/cloud` pytamy dopiero, gdy karta
 * wjedzie na ekran. Reszta sekcji leci w pierwszym strzale odświeżania.
 */
class DashboardSectionTest {

    @Test
    fun `sekcje sieciowe sa leniwe`() {
        assertEquals(setOf(DashboardSection.PORTS, DashboardSection.DOMAINS, DashboardSection.CLOUD), DashboardSection.lazySections.toSet())
    }

    @Test
    fun `sekcje z pierwszego strzalu nie sa leniwe`() {
        assertFalse(DashboardSection.PLAN.isLazy)
        assertFalse(DashboardSection.RESOURCES.isLazy)
        assertFalse(DashboardSection.LOGS.isLazy)
    }

    @Test
    fun `ttl leniwych sekcji zgadza sie z cache endpointow`() {
        // /porty — 60 s, /domain i /cloud — 300 s (patrz CacheInterceptor).
        assertEquals(60_000L, DashboardSection.PORTS.lazyTtlMs)
        assertEquals(300_000L, DashboardSection.DOMAINS.lazyTtlMs)
        assertEquals(300_000L, DashboardSection.CLOUD.lazyTtlMs)
    }

    @Test
    fun `zwykle sekcje nie maja ttl lazy`() {
        assertEquals(null, DashboardSection.PLAN.lazyTtlMs)
        assertEquals(null, DashboardSection.RESOURCES.lazyTtlMs)
        assertEquals(null, DashboardSection.LOGS.lazyTtlMs)
    }

    @Test
    fun `kazda leniwa sekcja jest konfigurowalna`() {
        // Sekcji nie da się ukryć i zarazem dociągać leniwie — PLAN jest przypięty na górze.
        assertTrue(DashboardSection.lazySections.none { it == DashboardSection.PLAN })
        assertTrue(DashboardSection.lazySections.all { it in DashboardSection.configurable })
    }
}

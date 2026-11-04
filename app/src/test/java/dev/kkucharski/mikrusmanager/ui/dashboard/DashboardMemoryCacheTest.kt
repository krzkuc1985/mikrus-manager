package dev.kkucharski.mikrusmanager.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

/**
 * Cache dashboardu to **statyczny** obiekt, więc obowiązują go dwie zasady bezpieczeństwa:
 * dane dostępowe z `/db` nie mogą w nim zostać, a mapa nie może rosnąć z liczbą kiedykolwiek
 * odwiedzonych serwerów. Ten test pilnuje obu.
 */
class DashboardMemoryCacheTest {

    @Test
    fun `hasla do baz nie trafiaja do cache`() {
        DashboardMemoryCache.put(
            1001L,
            DashboardUiState(
                databases = listOf(
                    DatabaseCredential(type = "mysql", login = "root", password = "TAJNE-HASLO-123"),
                ),
                databasesLoaded = true,
                databasesRevealed = true,
                databasesError = null,
            ),
        )

        val cached = DashboardMemoryCache.get(1001L)

        assertNotNull("wpis powinien być w cache", cached)
        assertTrue("cache nie może trzymać danych z /db", cached!!.databases.isEmpty())
        assertFalse("po powrocie na serwer dane z /db pobieramy ponownie (po biometrii)", cached.databasesLoaded)
        assertFalse("hasła nie mogą być odsłonięte z cache", cached.databasesRevealed)
    }

    @Test
    fun `cache zachowuje pozostaly stan serwera`() {
        DashboardMemoryCache.put(
            1002L,
            DashboardUiState(
                profile = ServerProfile(id = 7, srv = "xavier657", alias = "Demo"),
                ports = listOf(22, 80, 443),
                lastUpdatedEpochMs = 1234L,
                databasesLoaded = false,
            ),
        )

        val cached = DashboardMemoryCache.get(1002L)

        assertEquals("xavier657", cached?.profile?.srv)
        assertEquals("Demo", cached?.profile?.alias)
        assertEquals(listOf(22, 80, 443), cached?.ports)
        assertEquals(1234L, cached?.lastUpdatedEpochMs)
    }

    @Test
    fun `dwa profile z tym samym srv maja osobny cache`() {
        DashboardMemoryCache.put(
            3001L,
            DashboardUiState(
                profile = ServerProfile(id = 3001, srv = "same-srv", alias = "A"),
                ports = listOf(1),
            ),
        )
        DashboardMemoryCache.put(
            3002L,
            DashboardUiState(
                profile = ServerProfile(id = 3002, srv = "same-srv", alias = "B"),
                ports = listOf(2),
            ),
        )

        assertEquals(listOf(1), DashboardMemoryCache.get(3001L)?.ports)
        assertEquals(listOf(2), DashboardMemoryCache.get(3002L)?.ports)
        assertEquals("A", DashboardMemoryCache.get(3001L)?.profile?.alias)
        assertEquals("B", DashboardMemoryCache.get(3002L)?.profile?.alias)
    }

    @Test
    fun `cache trzyma tylko kilka ostatnich serwerow`() {
        repeat(6) { index ->
            DashboardMemoryCache.put(2000L + index, DashboardUiState(ports = listOf(index)))
        }

        assertNotNull("najnowszy wpis musi zostać", DashboardMemoryCache.get(2005L))
        assertNull("najstarszy wpis wypada z LRU", DashboardMemoryCache.get(2000L))
    }
}

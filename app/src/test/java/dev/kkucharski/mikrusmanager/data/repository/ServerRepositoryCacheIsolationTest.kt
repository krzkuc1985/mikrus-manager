package dev.kkucharski.mikrusmanager.data.repository

import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.remote.MikrusApi
import dev.kkucharski.mikrusmanager.data.remote.NetworkFactory
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerSummaryDto
import dev.kkucharski.mikrusmanager.data.remote.dto.StatsDto
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.testing.FakeSharedPreferences
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

/**
 * Izolacja wspólnego cache po kluczu API — testy **rzeczywistego** [ServerRepositoryImpl]
 * z prawdziwą logiką [ServerDataStore] i kontrolowanym API (MockK).
 *
 * Sedno: dane zapisane kluczem `KEY-A` nie mogą być zwrócone dla `KEY-B`,
 * a `KEY-B` musi wykonać własne żądanie HTTP.
 */
class ServerRepositoryCacheIsolationTest {

    private val srv = "srv1"

    private lateinit var network: NetworkFactory
    private lateinit var apiA: MikrusApi
    private lateinit var apiB: MikrusApi
    private lateinit var apiC: MikrusApi
    private lateinit var prefs: FakeSharedPreferences
    private lateinit var dataStore: ServerDataStore
    private lateinit var repository: ServerRepositoryImpl

    @Before
    fun setUp() {
        network = mockk()
        apiA = mockk()
        apiB = mockk()
        apiC = mockk()
        every { network.createFor("KEY-A") } returns apiA
        every { network.createFor("KEY-B") } returns apiB
        every { network.createFor("KEY-C") } returns apiC
        prefs = FakeSharedPreferences()
        dataStore = ServerDataStore(prefs)
        repository = ServerRepositoryImpl(network, dataStore)
    }

    @Test
    fun `KEY-B nie dostaje info zapisanego przez KEY-A i wykonuje wlasne zadanie`() = runTest {
        coEvery { apiA.info(srv) } returns Response.success(info("A"))
        coEvery { apiB.info(srv) } returns Response.success(info("B"))

        val first = repository.getInfoWithKey(srv, "KEY-A")
        assertEquals("A", (first as ApiResult.Success).data.serverName)

        val second = repository.getInfoWithKey(srv, "KEY-B")
        assertEquals("B", (second as ApiResult.Success).data.serverName)

        coVerify(exactly = 1) { apiA.info(srv) }
        coVerify(exactly = 1) { apiB.info(srv) }
    }

    @Test
    fun `KEY-B nie dostaje stats zapisanych przez KEY-A i wykonuje wlasne zadanie`() = runTest {
        coEvery { apiA.stats(srv) } returns Response.success(stats())
        coEvery { apiB.stats(srv) } returns Response.success(stats())

        val first = repository.getStatsWithKey(srv, "KEY-A")
        assertTrue(first is ApiResult.Success)

        val second = repository.getStatsWithKey(srv, "KEY-B")
        assertTrue(second is ApiResult.Success)

        coVerify(exactly = 1) { apiA.stats(srv) }
        coVerify(exactly = 1) { apiB.stats(srv) }
    }

    @Test
    fun `KEY-B nie odczyta summary zapisanego przez KEY-A`() = runTest {
        coEvery { apiA.servers(srv) } returns Response.success(
            listOf(ServerSummaryDto(serverId = srv, serverName = "A")),
        )

        repository.listServersWithKey(srv, "KEY-A")

        assertNull(repository.cached(srv, "KEY-B"))
        val snapshot = repository.cached(srv, "KEY-A")
        assertNotNull(snapshot?.summary)
        assertEquals("A", snapshot?.summary?.serverName)
    }

    @Test
    fun `KEY-B po wlasnym pobraniu korzysta z wlasnego cache`() = runTest {
        coEvery { apiB.info(srv) } returns Response.success(info("B"))

        repository.getInfoWithKey(srv, "KEY-B")
        val second = repository.getInfoWithKey(srv, "KEY-B")

        assertEquals("B", (second as ApiResult.Success).data.serverName)
        coVerify(exactly = 1) { apiB.info(srv) }
    }

    @Test
    fun `zmiana klucza pomija stary cache i pobiera dane nowym kluczem`() = runTest {
        coEvery { apiA.info(srv) } returns Response.success(info("A"))
        coEvery { apiC.info(srv) } returns Response.success(info("C"))

        repository.getInfoWithKey(srv, "KEY-A")
        val changed = repository.getInfoWithKey(srv, "KEY-C")

        assertEquals("C", (changed as ApiResult.Success).data.serverName)
        coVerify(exactly = 1) { apiC.info(srv) }
    }

    @Test
    fun `stary wpis bez fingerprintu jest traktowany jak cache miss`() = runTest {
        val now = System.currentTimeMillis()
        // Wpis w formacie sprzed P2-01A: bez odcisków klucza.
        prefs.edit().putString(
            "data_$srv",
            """{"info":{"server_id":"$srv","server_name":"stary"},"infoAt":$now}""",
        ).apply()
        val repo = ServerRepositoryImpl(network, ServerDataStore(prefs))
        coEvery { apiA.info(srv) } returns Response.success(info("nowy"))

        assertNull(repo.cached(srv, "KEY-A"))

        val result = repo.getInfoWithKey(srv, "KEY-A")
        assertEquals("nowy", (result as ApiResult.Success).data.serverName)
        coVerify(exactly = 1) { apiA.info(srv) }
    }

    @Test
    fun `pusty klucz nie ma dostepu do zadnego cache`() = runTest {
        coEvery { apiA.info(srv) } returns Response.success(info("A"))
        repository.getInfoWithKey(srv, "KEY-A")

        assertNull(repository.cached(srv, ""))
        assertNull(repository.cached(srv, "   "))
        assertNull(repository.cached(srv, "KEY-B"))
    }

    @Test
    fun `cache jest swiezy 60 s ale pokazywany do limitu wieku`() = runTest {
        val oldAt = System.currentTimeMillis() - 61_000L
        val fingerprint = ApiKeyFingerprint.of("KEY-A")!!
        dataStore.putInfo(srv, info("stary"), fingerprint, at = oldAt)

        val snapshot = repository.cached(srv, "KEY-A")!!
        assertEquals(oldAt, snapshot.infoAt)
        // 60 s: to juz nie jest "swieze" dla repozytorium (wykona realne zadanie)...
        assertFalse(snapshot.isInfoFresh())
        // ...ale wciaz nadaje sie do pokazania bez odswiezenia (limit 24 h).
        assertTrue(snapshot.isInfoUsable())
    }

    @Test
    fun `nieaktualne info jest pobierane ponownie`() = runTest {
        val oldAt = System.currentTimeMillis() - 61_000L
        val fingerprint = ApiKeyFingerprint.of("KEY-A")!!
        dataStore.putInfo(srv, info("stary"), fingerprint, at = oldAt)
        coEvery { apiA.info(srv) } returns Response.success(info("nowy"))

        val result = repository.getInfoWithKey(srv, "KEY-A")

        assertEquals("nowy", (result as ApiResult.Success).data.serverName)
        coVerify(exactly = 1) { apiA.info(srv) }
    }

    @Test
    fun `info i stats maja niezalezne fingerprinty w jednym wpisie`() = runTest {
        coEvery { apiA.info(srv) } returns Response.success(info("A"))
        coEvery { apiB.stats(srv) } returns Response.success(stats())

        repository.getInfoWithKey(srv, "KEY-A")
        repository.getStatsWithKey(srv, "KEY-B")

        val data = dataStore.get(srv)!!
        assertEquals(ApiKeyFingerprint.of("KEY-A"), data.infoFingerprint)
        assertEquals(ApiKeyFingerprint.of("KEY-B"), data.statsFingerprint)
        assertNotNull(data.infoFor(ApiKeyFingerprint.of("KEY-A")))
        assertNull(data.infoFor(ApiKeyFingerprint.of("KEY-B")))
        assertNull(data.statsFor(ApiKeyFingerprint.of("KEY-A")))
        assertNotNull(data.statsFor(ApiKeyFingerprint.of("KEY-B")))
    }

    private fun info(name: String) = ServerInfoDto(
        serverId = srv,
        serverName = name,
        paramRam = "1280",
        paramDisk = "15",
    )

    private fun stats() = StatsDto(
        free = "Mem: 1792 29 1723 0 38 1762",
        df = "Filesystem Size Used Avail Use% Mounted on\n/dev/vda 15G 1G 14G 1% /storage",
        uptime = " 10:00:00 up 5 min, 1 user, load average: 0.1, 0.2, 0.3",
        ps = "USER PID %CPU %MEM VSZ RSS TTY STAT START TIME COMMAND\nroot 1 0.0 0.1 1000 100 ? S 10:00 0:00 init",
    )
}

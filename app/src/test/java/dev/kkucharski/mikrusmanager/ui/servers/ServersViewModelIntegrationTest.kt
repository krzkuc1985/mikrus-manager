package dev.kkucharski.mikrusmanager.ui.servers

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import dev.kkucharski.mikrusmanager.data.local.AmfetaminaStore
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.DiskUsage
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.testing.FakeProfileRepository
import dev.kkucharski.mikrusmanager.testing.FakeServerRepository
import dev.kkucharski.mikrusmanager.testing.FakeSettingsRepository
import dev.kkucharski.mikrusmanager.ui.dashboard.DashboardMemoryCache
import dev.kkucharski.mikrusmanager.worker.StatusWork
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Testy integracyjne **rzeczywistego** [ServersViewModel] z fake'ami repozytoriów.
 *
 * Cel: dwa profile wskazujące ten sam `srv` muszą korzystać z **własnych** kluczy API,
 * a wyniki `/info` i `/stats` muszą trafiać pod właściwe `profileId`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServersViewModelIntegrationTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var profiles: FakeProfileRepository
    private lateinit var servers: FakeServerRepository
    private lateinit var settings: FakeSettingsRepository
    private lateinit var serverDataStore: ServerDataStore
    private lateinit var dataChanges: MutableStateFlow<Long>
    private lateinit var statusStore: StatusStore
    private lateinit var amfetaminaStore: AmfetaminaStore
    private lateinit var sectionCache: SectionCache
    private lateinit var statusRepository: StatusRepository
    private lateinit var viewModel: ServersViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        prefs = mockk(relaxed = true)
        every { prefs.all } returns emptyMap()
        context = mockk(relaxed = true)
        every { context.applicationContext } returns context
        every { context.getSharedPreferences(any(), any()) } returns prefs
        every { context.getString(any()) } returns "error"

        profiles = FakeProfileRepository()
        servers = FakeServerRepository()
        settings = FakeSettingsRepository()

        serverDataStore = mockk(relaxed = true)
        dataChanges = MutableStateFlow(0L)
        every { serverDataStore.changes } returns dataChanges

        statusStore = mockk(relaxed = true)
        every { statusStore.changes } returns MutableStateFlow(0L)
        every { statusStore.statusFor(any()) } returns ServerStatus.UNKNOWN
        every { statusStore.hostFor(any()) } returns null

        amfetaminaStore = mockk(relaxed = true)
        every { amfetaminaStore.changes } returns MutableStateFlow(0L)
        every { amfetaminaStore.displayState(any(), any(), any()) } returns WidgetAmfetaminaState.READY

        sectionCache = mockk(relaxed = true)
        statusRepository = mockk(relaxed = true)

        mockkObject(DashboardMemoryCache)
        every { DashboardMemoryCache.clear(any()) } just Runs

        mockkObject(StatusWork)
        every { StatusWork.refreshNow(any()) } just Runs
    }

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        unmockkAll()
        Dispatchers.resetMain()
    }

    // ---------------------------------------------------------------- 1-5

    @Test
    fun `dwa profile z tym samym srv pobieraja info wlasnym kluczem`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        val info = calls("info")
        assertEquals(2, info.size)
        assertEquals(setOf("KEY-A", "KEY-B"), info.map { it.key }.toSet())
        assertTrue(info.all { it.srv == "srvA" })
    }

    @Test
    fun `profil A pobiera info i stats kluczem KEY-A`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key ->
            ApiResult.Success(
                ServerInfo("srvA", serverName = "name-$key", expiresStorage = "2027-01-01"),
            )
        }
        servers.statsHandler = { _, key ->
            val gb = if (key == "KEY-A") 12L else 7L
            ApiResult.Success(ServerStats(disks = listOf(storageDisk(gb))))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertTrue(calls("info").any { it.srv == "srvA" && it.key == "KEY-A" })
        assertTrue(calls("stats").any { it.srv == "srvA" && it.key == "KEY-A" })
        assertEquals("12 GB", viewModel.state.value.extrasByProfileId[1]?.storageGb)
    }

    @Test
    fun `profil B pobiera info i stats kluczem KEY-B`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key ->
            ApiResult.Success(
                ServerInfo("srvA", serverName = "name-$key", expiresStorage = "2027-01-01"),
            )
        }
        servers.statsHandler = { _, key ->
            val gb = if (key == "KEY-A") 12L else 7L
            ApiResult.Success(ServerStats(disks = listOf(storageDisk(gb))))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertTrue(calls("info").any { it.srv == "srvA" && it.key == "KEY-B" })
        assertTrue(calls("stats").any { it.srv == "srvA" && it.key == "KEY-B" })
        assertEquals("7 GB", viewModel.state.value.extrasByProfileId[2]?.storageGb)
    }

    @Test
    fun `wyniki info sa zapisane osobno pod profileId`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[1]?.serverName)
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[2]?.serverName)
    }

    @Test
    fun `wynik z klucza B nigdy nie trafia do profilu A`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        val state = viewModel.state.value
        // Każdy profil ma dane tylko z własnego klucza.
        assertTrue(state.infoByProfileId[1]?.serverName != "name-KEY-B")
        assertTrue(state.infoByProfileId[2]?.serverName != "name-KEY-A")
        // Żadne zapytanie nie poszło bez klucza.
        assertTrue(servers.calls.none { it.endpoint in setOf("info", "stats") && it.key.isBlank() })
    }

    // ------------------------------------------------------------------ 6

    @Test
    fun `profil bez klucza nie wykonuje zadnych zapytan`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val c = ServerProfile(2, "srvC", "C")
        profiles.setProfiles(listOf(a, c))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = null
        servers.accountServers = listOf(
            ServerInfo("srvA", serverName = "A-api"),
            ServerInfo("srvC", serverName = "C-api"),
        )
        servers.infoHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv, serverName = "api")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertTrue(calls("info").none { it.srv == "srvC" })
        assertTrue(calls("stats").none { it.srv == "srvC" })
        // P2-01B: profil bez klucza nie dostaje podsumowania `/serwery` pobranego cudzym kluczem.
        assertNull(viewModel.state.value.infoByProfileId[2])
        assertNull(viewModel.state.value.extrasByProfileId[2])
    }

    // ------------------------------------------------------------------ 7

    @Test
    fun `usuniecie profilu A nie usuwa danych profilu B`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        viewModel.delete(1)
        runCurrent()

        val state = viewModel.state.value
        assertNull(state.infoByProfileId[1])
        assertEquals("name-KEY-B", state.infoByProfileId[2]?.serverName)
        assertEquals("KEY-B", profiles.keys[2])
        assertTrue(profiles.profilesNow().none { it.id == 1L })
        // Wspólny cache VPS zostaje — drugi profil nadal używa tego samego `srv`.
        verify(exactly = 0) { serverDataStore.remove("srvA") }
    }

    @Test
    fun `usuniecie ostatniego profilu dla srv czysci wspolny cache`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))

        startViewModel()
        viewModel.refresh()
        runCurrent()

        viewModel.delete(1)
        runCurrent()
        verify(exactly = 0) { serverDataStore.remove("srvA") }

        viewModel.delete(2)
        runCurrent()
        verify(exactly = 1) { serverDataStore.remove("srvA") }
    }

    // ------------------------------------------------------------------ 8

    @Test
    fun `zmiana klucza profilu A nie wplywa na profil B`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[1]?.serverName)

        servers.calls.clear()
        profiles.changeKey(1, "KEY-A2")
        runCurrent()
        viewModel.refresh()
        runCurrent()

        val info = calls("info")
        assertEquals(listOf("KEY-A2", "KEY-B"), info.map { it.key })
        assertEquals("name-KEY-A2", viewModel.state.value.infoByProfileId[1]?.serverName)
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[2]?.serverName)
    }

    // ------------------------------------------------------------------ 9

    @Test
    fun `stara odpowiedz po usunieciu profilu nie aktualizuje stanu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        val gate = CompletableDeferred<ApiResult<ServerInfo>>()
        servers.infoHandler = { _, key ->
            if (key == "KEY-A") gate.await() else ApiResult.Success(ServerInfo("srvA", serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        // A wciąż czeka na odpowiedź — usuwamy profil w trakcie zapytania.
        viewModel.delete(1)
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[1])

        gate.complete(ApiResult.Success(ServerInfo("srvA", serverName = "name-KEY-A")))
        runCurrent()

        val state = viewModel.state.value
        assertNull(state.infoByProfileId[1])
        assertNull(state.extrasByProfileId[1])
        assertEquals("name-KEY-B", state.infoByProfileId[2]?.serverName)
        assertTrue(profiles.profilesNow().none { it.id == 1L })
    }

    // ----------------------------------------------------------------- 10

    @Test
    fun `rownolegle odswiezenie nie nadpisuje stanu nowszymi danymi`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        val gate = CompletableDeferred<ApiResult<ServerInfo>>()
        servers.infoHandler = { _, _ -> gate.await() }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        // Drugie odświeżenie w trakcie pierwszego — nie może zdublować zapytań ani nadpisać wyniku.
        viewModel.refresh()
        runCurrent()

        gate.complete(ApiResult.Success(ServerInfo("srvA", serverName = "ONCE")))
        runCurrent()

        assertEquals(1, calls("list").size)
        assertEquals(1, calls("info").size)
        assertEquals("ONCE", viewModel.state.value.infoByProfileId[1]?.serverName)
    }

    // ----------------------------------------------------------------- 11

    @Test
    fun `kolejnosc profili po move nie zmienia przypisania danych`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvB", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(
            ServerInfo("srvA", serverName = "konto-A"),
            ServerInfo("srvB", serverName = "konto-B"),
        )
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        viewModel.move(0, 1)
        runCurrent()

        val state = viewModel.state.value
        assertEquals(listOf(2L, 1L), state.profiles.map { it.id })
        assertEquals("name-KEY-A", state.infoByProfileId[1]?.serverName)
        assertEquals("name-KEY-B", state.infoByProfileId[2]?.serverName)
    }

    // --------------------------------------------------- wspólny cache VPS

    @Test
    fun `wspolny cache wypelnia tylko brakujace dane profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        val now = System.currentTimeMillis()
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "cache"),
                infoAt = now,
            ),
        )
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, _ -> ApiResult.Success(ServerInfo("srvA", serverName = "api")) }

        startViewModel()

        // Bez sieci: dane ze wspolnej bazy dla tego samego klucza.
        assertEquals("cache", viewModel.state.value.infoByProfileId[1]?.serverName)
        assertTrue(servers.cacheQueries.contains("srvA" to "KEY-A"))

        viewModel.refresh()
        runCurrent()

        // Swieze `/info` tego profilu wygrywa z cache.
        assertEquals("api", viewModel.state.value.infoByProfileId[1]?.serverName)
    }

    @Test
    fun `cache profilu A nie trafia do profilu B o tym samym srv`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        val now = System.currentTimeMillis()
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "cache-A"),
                infoAt = now,
                stats = ServerStats(disks = listOf(storageDisk(20))),
                statsAt = now,
            ),
        )

        startViewModel()

        val state = viewModel.state.value
        assertEquals("cache-A", state.infoByProfileId[1]?.serverName)
        assertNull(state.infoByProfileId[2])
        assertNull(state.extrasByProfileId[2])
        // Kazdy profil pytamy o cache **jego** kluczem.
        assertTrue(servers.cacheQueries.contains("srvA" to "KEY-A"))
        assertTrue(servers.cacheQueries.contains("srvA" to "KEY-B"))
    }

    @Test
    fun `profil bez klucza nie dostaje cache innego profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val c = ServerProfile(2, "srvA", "C")
        profiles.setProfiles(listOf(a, c))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = null
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "cache-A"),
                infoAt = System.currentTimeMillis(),
            ),
        )

        startViewModel()

        assertEquals("cache-A", viewModel.state.value.infoByProfileId[1]?.serverName)
        assertNull(viewModel.state.value.infoByProfileId[2])
        assertTrue(servers.cacheQueries.none { it.second.isBlank() })
    }

    @Test
    fun `zmiana wspolnej bazy nie propaguje danych miedzy kluczami`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        startViewModel()
        assertNull(viewModel.state.value.infoByProfileId[1])

        // Inna powierzchnia (dashboard/widget) zapisala dane kluczem KEY-A.
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "z-widgetu"),
                infoAt = System.currentTimeMillis(),
            ),
        )
        dataChanges.value = System.currentTimeMillis()
        runCurrent()

        assertEquals("z-widgetu", viewModel.state.value.infoByProfileId[1]?.serverName)
        assertNull(viewModel.state.value.infoByProfileId[2])
    }

    @Test
    fun `cache starszy niz limit wieku nie jest pokazywany`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "za-stary"),
                infoAt = System.currentTimeMillis() - ServerDataSnapshot.MAX_DISPLAY_AGE_MS - 1_000,
            ),
        )

        startViewModel()

        assertNull(viewModel.state.value.infoByProfileId[1])
    }

    // --------------------------------------------------- P2-01B: bez klucza

    @Test
    fun `profil bez klucza nie dostaje podsumowania z serwery innego profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = null
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto-A", ramMb = 1280))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        val state = viewModel.state.value
        assertEquals("name-KEY-A", state.infoByProfileId[1]?.serverName)
        // B nie ma klucza -> żadnych szczegółowych danych z pobrania A.
        assertNull(state.infoByProfileId[2])
        assertNull(state.extrasByProfileId[2])
        assertTrue(servers.calls.none { it.key.isBlank() })
        assertTrue(servers.calls.none { it.endpoint in setOf("info", "stats") && it.key != "KEY-A" })
    }

    @Test
    fun `trzy profile z tym samym srv nie mieszaja danych`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvA", "B")
        val c = ServerProfile(3, "srvA", "C")
        profiles.setProfiles(listOf(a, b, c))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        profiles.keys[3] = null
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto-A"))
        servers.infoHandler = { _, key -> ApiResult.Success(ServerInfo("srvA", serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        val state = viewModel.state.value
        assertEquals("name-KEY-A", state.infoByProfileId[1]?.serverName)
        assertEquals("name-KEY-B", state.infoByProfileId[2]?.serverName)
        // B nie dostał podsumowania `/serwery` pobranego kluczem A.
        assertTrue(state.infoByProfileId[2]?.serverName != "konto-A")
        // C bez klucza -> brak danych szczegółowych.
        assertNull(state.infoByProfileId[3])
        assertNull(state.extrasByProfileId[3])

        val infoCalls = calls("info")
        assertEquals(setOf("KEY-A", "KEY-B"), infoCalls.map { it.key }.toSet())
        assertTrue(servers.calls.none { it.key.isBlank() })
    }

    // ------------------------------------------- P2-01B: zmiana/usunięcie klucza

    @Test
    fun `zmiana klucza natychmiast czysci dane tylko tego profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvB", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(
            ServerInfo("srvA", serverName = "konto-A"),
            ServerInfo("srvB", serverName = "konto-B"),
        )
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[1]?.serverName)

        profiles.changeKey(1, "KEY-A2")
        runCurrent()

        // Bez czekania na odświeżenie: dane A znikają, dane B zostają.
        assertNull(viewModel.state.value.infoByProfileId[1])
        assertNull(viewModel.state.value.extrasByProfileId[1])
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[2]?.serverName)
    }

    @Test
    fun `usuniecie klucza czysci dane tego profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        val b = ServerProfile(2, "srvB", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"
        servers.accountServers = listOf(
            ServerInfo("srvA", serverName = "konto-A"),
            ServerInfo("srvB", serverName = "konto-B"),
        )
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.changeKey(1, null)
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[1])
        assertNull(viewModel.state.value.extrasByProfileId[1])
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[2]?.serverName)
    }

    @Test
    fun `opozniona odpowiedz starego klucza nie przywraca danych`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        val gate = CompletableDeferred<ApiResult<ServerInfo>>()
        servers.infoHandler = { _, key ->
            if (key == "KEY-A") gate.await() else ApiResult.Success(ServerInfo("srvA", serverName = "nowe"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.changeKey(1, "KEY-A2")
        runCurrent()

        gate.complete(ApiResult.Success(ServerInfo("srvA", serverName = "stare")))
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[1])
        assertNull(viewModel.state.value.extrasByProfileId[1])
    }

    @Test
    fun `po zmianie klucza profil nie dostaje cache starego fingerprintu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "z-cache"),
                infoAt = System.currentTimeMillis(),
            ),
        )

        startViewModel()
        assertEquals("z-cache", viewModel.state.value.infoByProfileId[1]?.serverName)

        profiles.changeKey(1, "KEY-A2")
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[1])

        // Kolejna zmiana wspólnej bazy nie może wypełnić profilu starym fingerprintem.
        dataChanges.value = System.currentTimeMillis()
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[1])
        assertTrue(servers.cacheQueries.contains("srvA" to "KEY-A2"))
    }

    // -------------------------------------------------- P2-01B: spóźniony /stats

    @Test
    fun `usuniecie profilu podczas stats nie przywraca wpisu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, _ ->
            ApiResult.Success(ServerInfo("srvA", serverName = "A", expiresStorage = "2027-01-01"))
        }
        val statsGate = CompletableDeferred<ApiResult<ServerStats>>()
        servers.statsHandler = { _, _ -> statsGate.await() }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertTrue(calls("stats").isNotEmpty())

        viewModel.delete(1)
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[1])
        assertNull(viewModel.state.value.extrasByProfileId[1])

        statsGate.complete(ApiResult.Success(ServerStats(disks = listOf(storageDisk(5)))))
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[1])
        assertNull(viewModel.state.value.extrasByProfileId[1])
        assertTrue(profiles.profilesNow().none { it.id == 1L })
    }

    @Test
    fun `zmiana klucza podczas stats nie zapisuje wyniku starego klucza`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, _ ->
            ApiResult.Success(ServerInfo("srvA", serverName = "A", expiresStorage = "2027-01-01"))
        }
        val statsGate = CompletableDeferred<ApiResult<ServerStats>>()
        servers.statsHandler = { _, _ -> statsGate.await() }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertTrue(calls("stats").isNotEmpty())

        profiles.changeKey(1, "KEY-A2")
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[1])

        statsGate.complete(ApiResult.Success(ServerStats(disks = listOf(storageDisk(5)))))
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[1])
        assertNull(viewModel.state.value.extrasByProfileId[1])
    }

    // ------------------------------------------------ P2-1: błąd odczytu sekretu

    /**
     * Sprzątanie po testach błędu odczytu: hook musi przestać rzucać (inaczej ponowienia
     * `updateKeyInfo` nigdy się nie kończą), a `viewModelScope` trzeba anulować przed
     * sprzątaniem `runTest` (ticker/retry nie mogą wisieć w kolejce wirtualnego czasu).
     */
    private fun stopViewModel() {
        profiles.beforeGetApiKey = null
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
    }

    @Test(timeout = 120_000)
    fun `blad odczytu klucza w refresh nie wysyla zapytan i nie oznacza braku klucza`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profiles.setProfiles(listOf(a))
            profiles.setActive(a)
            profiles.keys[1] = "KEY-A"
            servers.accountServers = listOf(ServerInfo("srvA"))
            servers.infoHandler = { _, _ -> ApiResult.Success(ServerInfo("srvA", serverName = "A")) }

            startViewModel()
            runCurrent()
            assertTrue("Profil z kluczem nie może być oznaczony jako bez klucza", 1L in viewModel.state.value.apiKeyedIds)

            profiles.beforeGetApiKey = { id -> if (id == 1L) throw IOException("secret read failed") }
            viewModel.refresh()
            runCurrent()

            assertTrue("Bez zweryfikowanego klucza nie wolno pytać API", servers.calls.isEmpty())
            assertFalse("Spinner nie może się zapalić", viewModel.state.value.refreshing)
            assertTrue(
                "Błąd odczytu nie jest brakiem klucza",
                1L in viewModel.state.value.apiKeyedIds,
            )
            assertNull(viewModel.state.value.infoByProfileId[1])

            // Po odzyskaniu dostępu do sekretu zwykłe odświeżenie działa (bez restartu aplikacji).
            profiles.beforeGetApiKey = null
            viewModel.refresh()
            runCurrent()

            assertEquals("A", viewModel.state.value.infoByProfileId[1]?.serverName)
            assertTrue(calls("list").isNotEmpty())
        } finally {
            stopViewModel()
        }
    }

    @Test(timeout = 120_000)
    fun `blad odczytu klucza jednego profilu nie psuje pozostalych`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            val b = ServerProfile(2, "srvB", "B")
            profiles.setProfiles(listOf(a, b))
            profiles.setActive(a)
            profiles.keys[1] = "KEY-A"
            profiles.keys[2] = "KEY-B"
            servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }
            // Błąd odczytu klucza B uzbrajamy dopiero po `/serwery` — czyli już w `load()`.
            servers.listHandler = { _, _ ->
                profiles.beforeGetApiKey = { id -> if (id == 2L) throw IOException("secret read failed") }
                ApiResult.Success(listOf(ServerInfo("srvA"), ServerInfo("srvB")))
            }

            startViewModel()
            viewModel.refresh()
            runCurrent()

            assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[1]?.serverName)
            assertNull("Profil z błędem odczytu nie dostaje danych", viewModel.state.value.infoByProfileId[2])
            assertTrue(
                "Nie wolno pytać kluczem, którego nie udało się zweryfikować",
                calls("info").none { it.key == "KEY-B" },
            )
            assertTrue(
                "Błąd odczytu nie może udawać braku klucza",
                2L in viewModel.state.value.apiKeyedIds,
            )
        } finally {
            stopViewModel()
        }
    }

    @Test(timeout = 120_000)
    fun `po bledzie odczytu kolejne odswiezenie dziala`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profiles.setProfiles(listOf(a))
            profiles.setActive(a)
            profiles.keys[1] = "KEY-A"
            servers.accountServers = listOf(ServerInfo("srvA"))
            servers.infoHandler = { _, _ -> ApiResult.Success(ServerInfo("srvA", serverName = "A")) }

            startViewModel()
            profiles.beforeGetApiKey = { id -> if (id == 1L) throw IOException("secret read failed") }
            viewModel.refresh()
            runCurrent()
            assertNull(viewModel.state.value.infoByProfileId[1])
            assertTrue(servers.calls.isEmpty())

            profiles.beforeGetApiKey = null
            viewModel.refresh()
            runCurrent()

            assertEquals("A", viewModel.state.value.infoByProfileId[1]?.serverName)
        } finally {
            stopViewModel()
        }
    }

    @Test(timeout = 120_000)
    fun `CancellationException z odczytu klucza anuluje przebieg bez retry`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profiles.setProfiles(listOf(a))
            profiles.setActive(a)
            profiles.keys[1] = "KEY-A"

            startViewModel()
            runCurrent()

            profiles.beforeGetApiKey = { id -> if (id == 1L) throw CancellationException("cancelled") }
            viewModel.refresh()
            runCurrent()

            assertTrue("Anulowanie nie może zamienić się w zapytanie", servers.calls.isEmpty())
            assertFalse(viewModel.state.value.refreshing)
            assertTrue("Anulowanie nie jest brakiem klucza", 1L in viewModel.state.value.apiKeyedIds)

            testScheduler.advanceTimeBy(120_000)
            runCurrent()

            assertTrue("Anulowanie nie uruchamia ponowień", servers.calls.isEmpty())
        } finally {
            stopViewModel()
        }
    }

    @Test(timeout = 120_000)
    fun `blad odczytu klucza B nie zmienia danych B ani nie blokuje A`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            val b = ServerProfile(2, "srvB", "B")
            profiles.setProfiles(listOf(a, b))
            profiles.setActive(a)
            profiles.keys[1] = "KEY-A"
            profiles.keys[2] = "KEY-B"
            servers.accountServers = listOf(ServerInfo("srvA"), ServerInfo("srvB"))
            // Alias == server_name, więc `/info` nie wywoła `updateProfile` — a przez to emisji
            // profili i `updateKeyInfo`, które przy błędzie odczytu czyści dane (fail-closed).
            servers.infoHandler = { srv, key ->
                ApiResult.Success(ServerInfo(srv, serverName = if (key == "KEY-A") "A" else "B"))
            }

            startViewModel()
            viewModel.refresh()
            runCurrent()
            assertEquals("A", viewModel.state.value.infoByProfileId[1]?.serverName)
            assertEquals("B", viewModel.state.value.infoByProfileId[2]?.serverName)
            val callsBefore = servers.calls.size

            // Odczyt klucza B zawodzi; A ma działać dalej.
            profiles.beforeGetApiKey = { id -> if (id == 2L) throw IOException("secret read failed") }
            viewModel.refresh()
            runCurrent()

            assertEquals("Dane A odświeżone", "A", viewModel.state.value.infoByProfileId[1]?.serverName)
            assertEquals("Dane B bez zmian", "B", viewModel.state.value.infoByProfileId[2]?.serverName)
            assertTrue(
                "Nie wolno pytać kluczem B, którego nie udało się zweryfikować",
                servers.calls.drop(callsBefore).none { it.key == "KEY-B" },
            )
            assertTrue(
                "A nadal jest odpytywany",
                servers.calls.drop(callsBefore).any { it.key == "KEY-A" },
            )
            assertTrue(
                "B nie może być oznaczony jako bez klucza",
                2L in viewModel.state.value.apiKeyedIds,
            )
        } finally {
            stopViewModel()
        }
    }

    @Test(timeout = 120_000)
    fun `anulowanie podczas odczytu klucza nie planuje retry`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profiles.setProfiles(listOf(a))
            profiles.setActive(a)
            profiles.keys[1] = "KEY-A"

            startViewModel()
            runCurrent()

            var reads = 0
            val gate = CompletableDeferred<Unit>()
            profiles.beforeGetApiKey = { id ->
                if (id == 1L) {
                    reads++
                    gate.await()
                }
            }
            viewModel.refresh()
            runCurrent()
            assertEquals("Odczyt klucza wystartował", 1, reads)

            // Anulowanie właściciela operacji w trakcie odczytu sekretu.
            viewModel.viewModelScope.cancel()
            gate.complete(Unit)
            runCurrent()

            assertEquals("Anulowanie nie ponawia odczytu", 1, reads)
            assertFalse(viewModel.state.value.refreshing)
            assertTrue("Anulowanie nie jest brakiem klucza", 1L in viewModel.state.value.apiKeyedIds)
            assertTrue(servers.calls.isEmpty())

            // Retry (gdyby powstał) czyta sekret — wzrósłby licznik odczytów, nie tylko brak sieci.
            testScheduler.advanceTimeBy(120_000)
            runCurrent()
            assertEquals("Brak retry po anulowaniu", 1, reads)
            assertTrue(servers.calls.isEmpty())
        } finally {
            stopViewModel()
        }
    }

    // -------------------------------------- metadane z `/serwery` dla profili bez klucza

    @Test
    fun `profil bez klucza pokazuje metadane z konta`() = runTest(dispatcher) {
        val p = ServerProfile(
            id = 1,
            srv = "srvA",
            alias = "TestVPS",
            expires = "2027-10-13 00:00:00",
            ramMb = 4096,
            diskGb = 40,
        )
        profiles.setProfiles(listOf(p))
        profiles.setActive(p)
        // Brak wpisu w `keys` = profil bez klucza API.

        startViewModel()
        runCurrent()

        val info = viewModel.state.value.infoByProfileId[1]
        assertEquals("TestVPS", info?.serverName)
        assertEquals("2027-10-13 00:00:00", info?.expires)
        assertEquals(4096, info?.ramMb)
        assertEquals(40, info?.diskGb)
        assertTrue("Bez klucza nie wolno pytać API", servers.calls.isEmpty())
        assertTrue("Profil bez klucza nie jest oznaczony jako kluczowy", 1L !in viewModel.state.value.apiKeyedIds)
    }

    @Test
    fun `automatyczny import zapisuje metadane z serwery`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(
            ServerInfo("srvA"),
            ServerInfo("srvNew", serverName = "Nowy", expires = "2028-01-01 00:00:00", ramMb = 1280, diskGb = 15),
        )

        startViewModel()
        viewModel.refresh()
        runCurrent()

        val added = profiles.profilesNow().single { it.srv == "srvNew" }
        assertEquals("Nowy", added.alias)
        assertEquals("2028-01-01 00:00:00", added.expires)
        assertEquals(1280, added.ramMb)
        assertEquals(15, added.diskGb)
    }

    // ------------------------------------- alias (server_name) nie ginie przy błędzie

    @Test
    fun `nieudane info nie czysci aliasu profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "Zapisana nazwa")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(ServerInfo("srvA"))
        servers.infoHandler = { _, _ -> ApiResult.NetworkError("offline") }
        servers.statsHandler = { _, _ -> ApiResult.NetworkError("offline") }

        try {
            startViewModel()
            viewModel.refresh()
            runCurrent()

            assertEquals(
                "Błąd sieci nie może wyczyścić aliasu",
                "Zapisana nazwa",
                profiles.profilesNow().first { it.id == 1L }.alias,
            )
        } finally {
            stopViewModel()
        }
    }

    @Test
    fun `udane info aktualizuje alias profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "Stara nazwa")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.accountServers = listOf(ServerInfo("srvA"))
        servers.infoHandler = { srv, _ ->
            ApiResult.Success(ServerInfo(srv, serverName = "Nowa nazwa"))
        }
        servers.statsHandler = { _, _ -> ApiResult.Success(ServerStats()) }

        try {
            startViewModel()
            viewModel.refresh()
            runCurrent()

            assertEquals(
                "Nowa nazwa",
                profiles.profilesNow().first { it.id == 1L }.alias,
            )
        } finally {
            stopViewModel()
        }
    }

    // ------------------------------------- kolejność: aktywny profil PRZED nawigacją

    @Test
    fun `aktywacja nawiguje dopiero po zapisaniu aktywnego profilu`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        startViewModel()

        val saveGate = CompletableDeferred<Unit>()
        profiles.beforeSetActive = { saveGate.await() }
        var opened: Long? = null

        try {
            viewModel.activate(b.id) { opened = b.id }
            runCurrent()

            assertNull("Nawigacja przed zapisem profilu", opened)
            assertEquals("Aktywny profil jeszcze się nie zmienił", a.id, profiles.activeNow()?.id)

            saveGate.complete(Unit)
            runCurrent()

            assertEquals("Nawigacja po zapisie", b.id, opened)
            assertEquals("Zapisany profil to wybrany serwer", b.id, profiles.activeNow()?.id)
        } finally {
            profiles.beforeSetActive = null
            stopViewModel()
        }
    }

    @Test
    fun `w callbacku nawigacji aktywny profil jest już wybranym serwerem`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        startViewModel()

        var activeInCallback: Long? = null
        try {
            viewModel.activate(b.id) { activeInCallback = profiles.activeNow()?.id }
            runCurrent()

            assertEquals(b.id, activeInCallback)
        } finally {
            stopViewModel()
        }
    }

    @Test
    fun `szybkie klikniecie X potem Y nawiguje tylko do Y`() = runTest(dispatcher) {
        val x = ServerProfile(1, "srvX")
        val y = ServerProfile(2, "srvY")
        profiles.setProfiles(listOf(x, y))
        profiles.setActive(x)
        startViewModel()

        val xSaveGate = CompletableDeferred<Unit>()
        profiles.beforeSetActive = { id -> if (id == x.id) xSaveGate.await() }
        val opened = mutableListOf<Long>()

        try {
            viewModel.activate(x.id) { opened += x.id }
            runCurrent()
            viewModel.activate(y.id) { opened += y.id }
            runCurrent()

            // Spóźniony zapis X nie może już nawigować ani nadpisać wyboru Y.
            xSaveGate.complete(Unit)
            runCurrent()

            assertEquals("Tylko ostatni wybór nawiguje", listOf(y.id), opened)
            assertEquals("Aktywny jest ostatnio kliknięty serwer", y.id, profiles.activeNow()?.id)
        } finally {
            profiles.beforeSetActive = null
            stopViewModel()
        }
    }

    @Test
    fun `wielokrotne klikniecie tej samej karty nawiguje raz`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        startViewModel()

        val saveGate = CompletableDeferred<Unit>()
        profiles.beforeSetActive = { saveGate.await() }
        val opened = mutableListOf<Long>()

        try {
            repeat(3) { viewModel.activate(a.id) { opened += a.id } }
            runCurrent()
            saveGate.complete(Unit)
            runCurrent()

            assertEquals("Jedna nawigacja mimo serii kliknięć", 1, opened.size)
            assertEquals(a.id, opened.single())
        } finally {
            profiles.beforeSetActive = null
            stopViewModel()
        }
    }

    @Test
    fun `blad zapisu aktywnego profilu nie nawiguje i nie blokuje kolejnego wyboru`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        startViewModel()

        profiles.beforeSetActive = { throw IOException("active write failed") }
        var opened: Long? = null

        try {
            viewModel.activate(b.id) { opened = b.id }
            runCurrent()

            assertNull("Błąd zapisu nie może otwierać dashboardu", opened)
            assertEquals("Zostajemy przy poprzednim profilu", a.id, profiles.activeNow()?.id)

            // Lista nadal działa: kolejny wybór (tym razem udany) nawiguje normalnie.
            profiles.beforeSetActive = null
            viewModel.activate(b.id) { opened = b.id }
            runCurrent()

            assertEquals(b.id, opened)
            assertEquals(b.id, profiles.activeNow()?.id)
        } finally {
            profiles.beforeSetActive = null
            stopViewModel()
        }
    }

    // ------------------------------------------------------------- helpers

    private fun TestScope.startViewModel() {
        viewModel = ServersViewModel(
            profileRepository = profiles,
            serverRepository = servers,
            serverDataStore = serverDataStore,
            sectionCache = sectionCache,
            amfetaminaStore = amfetaminaStore,
            statusStore = statusStore,
            statusRepository = statusRepository,
            settingsRepository = settings,
            appContext = context,
        )
        // `state` używa `WhileSubscribed(5_000)` — bez aktywnego kolektora nie liczy się.
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private fun calls(endpoint: String) = servers.calls.filter { it.endpoint == endpoint }

    private fun storageDisk(gb: Long) = DiskUsage(
        totalBytes = gb * GB,
        usedBytes = GB,
        mount = "/storage",
    )

    private companion object {
        const val GB: Long = 1024L * 1024 * 1024
    }
}

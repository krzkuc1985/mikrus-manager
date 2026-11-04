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
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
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
 * Ochrona przed nieaktualnym `/serwery` po przełączeniu aktywnego profilu (R4).
 *
 * Rzeczywisty [ServersViewModel] + kontrolowane bramki na `/serwery`. Sprawdzamy, że
 * stara operacja nie importuje serwerów, nie psuje spinnera nowszej i nie miesza danych.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServersViewModelRefreshGenerationTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var profiles: FakeProfileRepository
    private lateinit var vmProfiles: ProfileRepository
    private lateinit var servers: FakeServerRepository
    private lateinit var settings: FakeSettingsRepository
    private lateinit var serverDataStore: ServerDataStore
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
        vmProfiles = profiles
        servers = FakeServerRepository()
        settings = FakeSettingsRepository()

        serverDataStore = mockk(relaxed = true)
        every { serverDataStore.changes } returns MutableStateFlow(0L)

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

    // ------------------------------------------------------------------ Test A

    @Test
    fun `stare serwery A nie importuja po przejsciu na B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        servers.listHandler = { srv, _ ->
            if (srv == "srvA") {
                gateA.await()
                ApiResult.Success(
                    listOf(ServerInfo("srvA"), ServerInfo("srvA-new", serverName = "A-new")),
                )
            } else {
                ApiResult.Success(listOf(ServerInfo("srvB")))
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        viewModel.refresh()
        runCurrent()

        gateA.complete(Unit)
        runCurrent()

        assertTrue(
            "Nieaktualne `/serwery` A nie może zaimportować serwera",
            profiles.profilesNow().none { it.srv == "srvA-new" },
        )
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)
        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertFalse(viewModel.state.value.refreshing)
    }

    // ------------------------------------------------------------------ Test B

    @Test
    fun `stara operacja nie zamyka spinnera B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        val gateB = CompletableDeferred<Unit>()
        servers.listHandler = { srv, _ ->
            when (srv) {
                "srvA" -> {
                    gateA.await()
                    ApiResult.Success(listOf(ServerInfo("srvA")))
                }
                else -> {
                    gateB.await()
                    ApiResult.Success(listOf(ServerInfo("srvB")))
                }
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        viewModel.refresh()
        runCurrent()
        assertTrue("B odświeża się", viewModel.state.value.refreshing)

        gateA.complete(Unit)
        runCurrent()
        assertTrue("Stara operacja A nie może zgasić spinnera B", viewModel.state.value.refreshing)

        gateB.complete(Unit)
        runCurrent()
        assertFalse("Po zakończeniu B spinner gaśnie", viewModel.state.value.refreshing)
    }

    // ------------------------------------------------------------------ Test C

    @Test
    fun `blad starej operacji A nie zmienia stanu B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        servers.listHandler = { srv, _ ->
            if (srv == "srvA") {
                gateA.await()
                ApiResult.Unexpected("boom")
            } else {
                ApiResult.Success(listOf(ServerInfo("srvB")))
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)
        assertFalse(viewModel.state.value.refreshing)

        gateA.complete(Unit)
        runCurrent()

        assertEquals(
            "B nie może zostać nadpisany przez starą awarię",
            "name-KEY-B",
            viewModel.state.value.infoByProfileId[b.id]?.serverName,
        )
        assertFalse("Spinner nie może się włączyć po starej awarii", viewModel.state.value.refreshing)
        assertNull(viewModel.state.value.infoByProfileId[a.id])
    }

    // ------------------------------------------------------------------ Test D

    @Test
    fun `zmiana klucza uniewaznia stare serwery`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        servers.listHandler = { _, _ ->
            gateA.await()
            ApiResult.Success(
                listOf(ServerInfo("srvA"), ServerInfo("srvA-new", serverName = "A-new")),
            )
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.changeKey(a.id, "KEY-A2")
        runCurrent()

        gateA.complete(Unit)
        runCurrent()

        assertTrue(
            "Stary wynik nie może zaimportować serwera",
            profiles.profilesNow().none { it.srv == "srvA-new" },
        )
        assertTrue(
            "Do stanu nie mogą trafić dane ze starego klucza",
            viewModel.state.value.infoByProfileId[a.id]?.serverName != "name-KEY-A",
        )

        // Kolejny refresh używa KEY-A2.
        servers.calls.clear()
        servers.listHandler = { _, _ -> ApiResult.Success(listOf(ServerInfo("srvA"))) }
        viewModel.refresh()
        runCurrent()
        assertTrue(servers.calls.any { it.endpoint == "list" && it.key == "KEY-A2" })
    }

    // ------------------------------------------------------------------ Test E

    @Test
    fun `dwa profile o tym samym srv zachowuja izolacje`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvX", "A", "KEY-A")
        val b = profiles.addProfile("srvX", "B", "KEY-B")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        servers.listHandler = { _, key ->
            if (key == "KEY-A") gateA.await()
            ApiResult.Success(listOf(ServerInfo("srvX")))
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        viewModel.refresh()
        runCurrent()
        gateA.complete(Unit)
        runCurrent()

        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)
        assertTrue(
            "Dane profili nie mogą się mieszać",
            viewModel.state.value.infoByProfileId[a.id]?.serverName != "name-KEY-B",
        )
    }

    // ------------------------------------------------------------------ Test F

    @Test
    fun `usuniecie aktywnego profilu podczas serwery nie przywraca go`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        servers.listHandler = { _, _ ->
            gateA.await()
            ApiResult.Success(
                listOf(ServerInfo("srvA"), ServerInfo("srvA-new", serverName = "A-new")),
            )
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        viewModel.delete(a.id)
        runCurrent()

        gateA.complete(Unit)
        runCurrent()

        assertTrue(profiles.profilesNow().isEmpty())
        assertTrue(profiles.profilesNow().none { it.srv == "srvA-new" })
        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertFalse(viewModel.state.value.refreshing)
    }

    // ------------------------------------------------------------------ Test G

    @Test
    fun `spozniona emisja A nie uniewaznia odswiezenia B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        val stale = StaleActiveProfileRepository(profiles)
        vmProfiles = stale

        val gateB = CompletableDeferred<Unit>()
        servers.listHandler = { srv, _ ->
            if (srv == "srvB") gateB.await()
            ApiResult.Success(listOf(ServerInfo(srv)))
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        // Pierwsza emisja — stan UI potrzebuje wartości aktywnego profilu.
        stale.emitActive(a)
        runCurrent()

        // Refresh wykona się już dla B; emisja A jest przetwarzana później (spóźniona).
        viewModel.refresh()
        profiles.setActive(b)
        stale.emitActive(a)
        runCurrent()

        assertTrue("B musi się odświeżać", viewModel.state.value.refreshing)

        gateB.complete(Unit)
        runCurrent()

        assertFalse("Po zakończeniu B spinner gaśnie", viewModel.state.value.refreshing)
        assertEquals(
            "Spóźniona emisja A nie może przerwać B",
            "name-KEY-B",
            viewModel.state.value.infoByProfileId[b.id]?.serverName,
        )
        assertNull(viewModel.state.value.infoByProfileId[a.id])
    }

    // --------------------------------------------------------------- Test A→B→A

    @Test
    fun `A do B do A nie przywraca starej generacji`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        val gateA = CompletableDeferred<Unit>()
        servers.listHandler = { srv, _ ->
            if (srv == "srvA") {
                gateA.await()
                ApiResult.Success(
                    listOf(ServerInfo("srvA"), ServerInfo("srvA-new", serverName = "A-new")),
                )
            } else {
                ApiResult.Success(listOf(ServerInfo("srvB")))
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        viewModel.refresh()
        runCurrent()

        profiles.setActive(a)
        runCurrent()

        gateA.complete(Unit)
        runCurrent()

        assertTrue(
            "Pierwsza operacja A nie może zaimportować serwera",
            profiles.profilesNow().none { it.srv == "srvA-new" },
        )
        assertNull("Pierwsza operacja A nie może zapisać danych", viewModel.state.value.infoByProfileId[a.id])

        // Nowy refresh A ma własną generację i działa normalnie.
        servers.calls.clear()
        servers.listHandler = { _, _ -> ApiResult.Success(listOf(ServerInfo("srvA"))) }
        viewModel.refresh()
        runCurrent()
        assertTrue(servers.calls.any { it.endpoint == "list" && it.key == "KEY-A" })
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)
    }

    // --------------------------------------------- P2-01D: import vs zmiana profilu

    @Test
    fun `zmiana profilu podczas importu zatrzymuje kolejne serwery`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        servers.listHandler = { srv, _ ->
            when (srv) {
                "srvA" -> ApiResult.Success(
                    listOf(ServerInfo("srvA"), ServerInfo("srvA-2"), ServerInfo("srvA-3")),
                )
                else -> ApiResult.Success(listOf(ServerInfo("srvB"), ServerInfo("srvB-2")))
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()

        // Sprawdzenie aktywnego profilu w `addProfileIfActive` zostaje wstrzymane.
        val gate = CompletableDeferred<Unit>()
        profiles.beforeAddProfileIfActive = { srv -> if (srv == "srvA-2") gate.await() }

        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        viewModel.refresh()
        runCurrent()

        gate.complete(Unit)
        runCurrent()

        assertTrue(
            "srvA-2 nie może zostać dodany po przełączeniu",
            profiles.profilesNow().none { it.srv == "srvA-2" },
        )
        assertTrue(
            "srvA-3 nie może zostać dodany po przełączeniu",
            profiles.profilesNow().none { it.srv == "srvA-3" },
        )
        assertTrue(
            "B importuje własne serwery",
            profiles.profilesNow().any { it.srv == "srvB-2" },
        )
    }

    @Test
    fun `zawieszone addProfile konczy sie, ale kolejne serwery sa zatrzymane`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        servers.listHandler = { _, _ ->
            ApiResult.Success(
                listOf(ServerInfo("srvA"), ServerInfo("srvA-2"), ServerInfo("srvA-3")),
            )
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()

        // Zapis profilu (po walidacji aktywnego) zostaje wstrzymany.
        val gate = CompletableDeferred<Unit>()
        profiles.beforeAddProfile = { srv -> if (srv == "srvA-2") gate.await() }

        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()

        gate.complete(Unit)
        runCurrent()

        assertTrue(
            "rozpoczęte dodanie kończy się (już dodanych nie usuwamy)",
            profiles.profilesNow().any { it.srv == "srvA-2" },
        )
        assertTrue(
            "kolejne serwery starego konta nie są dodawane",
            profiles.profilesNow().none { it.srv == "srvA-3" },
        )
    }

    @Test
    fun `nowsza generacja zatrzymuje import starej`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a)
        servers.listHandler = { _, key ->
            if (key == "KEY-A") {
                ApiResult.Success(
                    listOf(ServerInfo("srvA"), ServerInfo("srvA-2"), ServerInfo("srvA-3")),
                )
            } else {
                ApiResult.Success(listOf(ServerInfo("srvA")))
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()

        val gate = CompletableDeferred<Unit>()
        profiles.beforeAddProfile = { srv -> if (srv == "srvA-2") gate.await() }

        viewModel.refresh()
        runCurrent()

        // Nowa generacja (nowy klucz) zastępuje starą.
        profiles.changeKey(a.id, "KEY-A2")
        runCurrent()
        viewModel.refresh()
        runCurrent()

        gate.complete(Unit)
        runCurrent()

        assertTrue(
            "rozpoczęte dodanie starej generacji kończy się",
            profiles.profilesNow().any { it.srv == "srvA-2" },
        )
        assertTrue(
            "stara generacja nie dodaje kolejnych serwerów",
            profiles.profilesNow().none { it.srv == "srvA-3" },
        )
    }

    @Test
    fun `powrot do A nie wznawia starej generacji importu`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        servers.listHandler = { srv, _ ->
            if (srv == "srvA") {
                ApiResult.Success(
                    listOf(ServerInfo("srvA"), ServerInfo("srvA-2"), ServerInfo("srvA-3")),
                )
            } else {
                ApiResult.Success(listOf(ServerInfo("srvB")))
            }
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()

        val gate = CompletableDeferred<Unit>()
        profiles.beforeAddProfile = { srv -> if (srv == "srvA-2") gate.await() }

        viewModel.refresh()
        runCurrent()

        profiles.setActive(b)
        runCurrent()
        profiles.setActive(a)
        runCurrent()

        gate.complete(Unit)
        runCurrent()

        assertTrue(
            "rozpoczęte dodanie kończy się",
            profiles.profilesNow().any { it.srv == "srvA-2" },
        )
        assertTrue(
            "powrót do A nie wznawia starej generacji",
            profiles.profilesNow().none { it.srv == "srvA-3" },
        )
    }

    @Test
    fun `import dziala gdy kontekst sie nie zmienia`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a)
        servers.listHandler = { _, _ ->
            ApiResult.Success(listOf(ServerInfo("srvA"), ServerInfo("srvA-2")))
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertTrue(
            "nowy serwer zostaje zaimportowany",
            profiles.profilesNow().any { it.srv == "srvA-2" },
        )
        assertEquals(
            "istniejący serwer nie jest dublowany",
            1,
            profiles.profilesNow().count { it.srv == "srvA" },
        )
    }

    @Test
    fun `import pomija istniejace serwery`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a)
        servers.listHandler = { _, _ ->
            ApiResult.Success(listOf(ServerInfo("srvA"), ServerInfo("srvB")))
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertEquals(1, profiles.profilesNow().count { it.srv == "srvA" })
        assertEquals(1, profiles.profilesNow().count { it.srv == "srvB" })
    }

    @Test
    fun `zmiana klucza podczas importu blokuje zapis`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a)
        servers.listHandler = { _, _ ->
            ApiResult.Success(
                listOf(ServerInfo("srvA"), ServerInfo("srvA-2"), ServerInfo("srvA-3")),
            )
        }
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()

        // `isCurrentContext()` już przeszło; zatrzymujemy się przed walidacją w repozytorium.
        val gate = CompletableDeferred<Unit>()
        profiles.beforeAddProfileIfActive = { srv -> if (srv == "srvA-2") gate.await() }

        viewModel.refresh()
        runCurrent()

        // Zmiana klucza po walidacji VM, przed atomową walidacją w repozytorium.
        profiles.changeKey(a.id, "KEY-A2")
        runCurrent()

        gate.complete(Unit)
        runCurrent()

        assertTrue(
            "Stary serwer nie może zostać dodany po zmianie klucza",
            profiles.profilesNow().none { it.srv == "srvA-2" },
        )
        assertTrue(
            "Dalsze serwery starego kontekstu nie są dodawane",
            profiles.profilesNow().none { it.srv == "srvA-3" },
        )
    }

    // --------------------------------------------------------------- helpers

    private fun TestScope.startViewModel() {
        viewModel = ServersViewModel(
            profileRepository = vmProfiles,
            serverRepository = servers,
            serverDataStore = serverDataStore,
            sectionCache = sectionCache,
            amfetaminaStore = amfetaminaStore,
            statusStore = statusStore,
            statusRepository = statusRepository,
            settingsRepository = settings,
            appContext = context,
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }
}

/**
 * Repozytorium z niezależnym strumieniem emisji `activeProfile`: test może dostarczyć
 * spóźnioną emisję A, podczas gdy autorytatywny `getActive()` zwraca bieżący profil B.
 */
private class StaleActiveProfileRepository(
    private val base: FakeProfileRepository,
) : ProfileRepository by base {

    private val emissions = MutableSharedFlow<ServerProfile?>(extraBufferCapacity = 16)

    override val activeProfile: Flow<ServerProfile?> = emissions

    override suspend fun getActive(): ServerProfile? = base.getActive()

    fun emitActive(profile: ServerProfile?) {
        emissions.tryEmit(profile)
    }
}

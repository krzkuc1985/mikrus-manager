package dev.kkucharski.mikrusmanager.ui.servers

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import dev.kkucharski.mikrusmanager.data.local.AmfetaminaStore
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.repository.ProfileRepositoryImpl
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.testing.FakeServerRepository
import dev.kkucharski.mikrusmanager.testing.FakeSettingsRepository
import dev.kkucharski.mikrusmanager.testing.GatedSecretStorage
import dev.kkucharski.mikrusmanager.testing.InMemoryProfileStorage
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
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Atomowość zmiany/usunięcia klucza i zatwierdzania danych — **rzeczywisty** [ServersViewModel]
 * z **rzeczywistym** [ProfileRepositoryImpl] i kontrolowanym `SecretStorage`.
 *
 * Bramka w `GatedSecretStorage` zatrzymuje odczyt sekretu w środku walidacji, więc test
 * odtwarza wyścig TOCTOU (a nie tylko zwykłą, sekwencyjną zmianę klucza).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServersViewModelKeyCommitTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var secrets: GatedSecretStorage
    private lateinit var profiles: ProfileRepositoryImpl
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

        secrets = GatedSecretStorage()
        profiles = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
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

    // ------------------------------------------------------------ Test A

    @Test
    fun `zmiana klucza podczas zatwierdzania nie zostawia danych starego klucza`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, _ ->
            // Następny odczyt sekretu to walidacja w commitProfileData().
            secrets.gateNextRead()
            ApiResult.Success(ServerInfo("srvA", serverName = "stare"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        // Commit czeka na bramce (trzyma blokadę per profil), setApiKey czeka na blokadę.
        val change = launch { profiles.setApiKey(a.id, "KEY-A2") }
        runCurrent()

        secrets.releaseRead()
        runCurrent()
        change.join()
        runCurrent()

        assertNull("Dane starego klucza nie mogą zostać", viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.extrasByProfileId[a.id])

        // Kolejny refresh używa już nowego klucza.
        servers.calls.clear()
        servers.infoHandler = { _, key ->
            ApiResult.Success(ServerInfo("srvA", serverName = "name-$key"))
        }
        viewModel.refresh()
        runCurrent()

        assertEquals("name-KEY-A2", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertTrue(servers.calls.any { it.endpoint == "info" && it.key == "KEY-A2" })
        assertTrue(servers.calls.none { it.endpoint == "info" && it.key == "KEY-A" })
    }

    // ------------------------------------------------------------ Test B

    @Test
    fun `usuniecie profilu podczas zatwierdzania nie przywraca wpisow`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { _, _ ->
            secrets.gateNextRead()
            ApiResult.Success(ServerInfo("srvA", serverName = "stare"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        // delete() czeka na blokadę per profil trzymaną przez commit.
        viewModel.delete(a.id)
        runCurrent()

        secrets.releaseRead()
        runCurrent()
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.extrasByProfileId[a.id])
        assertTrue(profiles.profiles.first().isEmpty())
    }

    // ------------------------------------------------------------ Test C

    @Test
    fun `szybkie zmiany klucza koncza sie ostatnim kluczem i nie ruszaja profilu B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)
        servers.accountServers = listOf(
            ServerInfo("srvA", serverName = "konto-A"),
            ServerInfo("srvB", serverName = "konto-B"),
        )
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)

        // Dwie zmiany bez przetwarzania kolejki pomiędzy nimi.
        launch { profiles.setApiKey(a.id, "KEY-A2") }
        launch { profiles.setApiKey(a.id, "KEY-A3") }
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.extrasByProfileId[a.id])
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)

        servers.calls.clear()
        viewModel.refresh()
        runCurrent()

        assertEquals("name-KEY-A3", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertEquals(
            setOf("KEY-A3", "KEY-B"),
            servers.calls.filter { it.endpoint == "info" }.map { it.key }.toSet(),
        )
    }

    // ------------------------------------------- Test A: cache fill (applySnapshots)

    @Test
    fun `zmiana klucza podczas cachedSnapshots nie zapisuje starej migawki`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)

        startViewModel()

        // Cache zawiera dane A zapisane kluczem KEY-A.
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "z-cache-A"),
                infoAt = System.currentTimeMillis(),
            ),
        )
        // Po odczycie migawki A wstrzymaj odczyt klucza B.
        servers.onCached = { srv, _ -> if (srv == "srvA") secrets.gateNextRead() }

        dataChanges.value = 1L
        runCurrent()

        // Odczyt klucza B wisi na bramce — w tym czasie A zmienia klucz.
        secrets.awaitReadStarted()
        profiles.setApiKey(a.id, "KEY-A2")
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[a.id])

        secrets.releaseRead()
        runCurrent()

        assertNull("Stara migawka A nie może wrócić", viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.extrasByProfileId[a.id])
        assertNull("B nie może dostać migawki A", viewModel.state.value.infoByProfileId[b.id])

        // Kolejny odczyt cache A korzysta już wyłącznie z KEY-A2.
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A2") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "z-cache-A2"),
                infoAt = System.currentTimeMillis(),
            ),
        )
        servers.onCached = null
        dataChanges.value = 2L
        runCurrent()

        assertEquals("z-cache-A2", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertTrue(servers.cacheQueries.contains("srvA" to "KEY-A2"))
        assertTrue(servers.cacheQueries.none { it.second == "KEY-A2" && it.first != "srvA" })
    }

    // ------------------------------------------- Test B: fallback /serwery

    @Test
    fun `zmiana klucza podczas odczytu kluczy nie zapisuje podsumowania serwery`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)
        servers.infoHandler = { srv, key ->
            ApiResult.Success(ServerInfo(srv, serverName = "name-$key"))
        }
        servers.listHandler = { _, _ ->
            // Po `/serwery` wstrzymaj odczyt klucza A (pierwszy w keyByProfileId).
            secrets.gateNextRead()
            ApiResult.Success(
                listOf(
                    ServerInfo("srvA", serverName = "konto-A", ramMb = 1280),
                    ServerInfo("srvB", serverName = "konto-B", ramMb = 1280),
                ),
            )
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        // Odczyt klucza A wisi na bramce (wartość sprzed zmiany) — zmieniamy klucz A.
        secrets.awaitReadStarted()
        profiles.setApiKey(a.id, "KEY-A2")
        runCurrent()

        secrets.releaseRead()
        runCurrent()

        // Podsumowanie `/serwery` z KEY-A nie trafia do A (nowy klucz) ani do B (KEY-B).
        assertNull("A nie może dostać podsumowania z KEY-A", viewModel.state.value.infoByProfileId[a.id])
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)
        assertTrue(
            "Podsumowanie z KEY-A nie może trafić do B",
            viewModel.state.value.infoByProfileId[b.id]?.serverName != "konto-B",
        )

        // Kolejne odświeżenie używa KEY-A2.
        servers.calls.clear()
        servers.listHandler = null
        servers.accountServers = listOf(
            ServerInfo("srvA", serverName = "konto-A"),
            ServerInfo("srvB", serverName = "konto-B"),
        )
        viewModel.refresh()
        runCurrent()

        assertTrue(servers.calls.any { it.endpoint == "list" && it.key == "KEY-A2" })
        assertEquals("name-KEY-A2", viewModel.state.value.infoByProfileId[a.id]?.serverName)
    }

    // ------------------------------------------- Test C: usunięcie profilu

    @Test
    fun `usuniecie profilu podczas fallbacku nie przywraca wpisu`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.infoHandler = { _, _ -> ApiResult.Unexpected("no info") }
        servers.listHandler = { _, _ ->
            secrets.gateNextRead()
            ApiResult.Success(listOf(ServerInfo("srvA", serverName = "konto-A")))
        }

        startViewModel()
        viewModel.refresh()
        runCurrent()

        secrets.awaitReadStarted()
        viewModel.delete(a.id)
        runCurrent()

        secrets.releaseRead()
        runCurrent()

        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.extrasByProfileId[a.id])
        assertTrue(profiles.profiles.first().isEmpty())
    }

    // ------------------------------------------- Testy odporności na błąd odczytu sekretu

    @Test
    fun `przejściowa awaria odczytu nie kończy kolektora keyChanges`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA", serverName = "konto"))
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)

        // Sygnał keyChanges bez zmiany klucza; odczyt sekretu zawodzi.
        secrets.failReadsFor(a.id, 1)
        profiles.setApiKey(a.id, "KEY-A")
        runCurrent()

        // Kolektor żyje: kolejna zmiana klucza jest przetwarzana.
        profiles.setApiKey(a.id, "KEY-A2")
        runCurrent()

        servers.calls.clear()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A2", viewModel.state.value.infoByProfileId[a.id]?.serverName)

        // I nadal unieważnia dane po kolejnej zmianie (dowód, że nie umarł).
        profiles.setApiKey(a.id, "KEY-A3")
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[a.id])
    }

    @Test
    fun `awaria odczytu A nie blokuje weryfikacji B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA"), ServerInfo("srvB"))
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)

        secrets.failReadsFor(a.id, 1)
        profiles.setApiKey(b.id, "KEY-B2")
        runCurrent()

        // A: fail-closed; B: poprawnie zweryfikowany (zmiana klucza unieważniła dane).
        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.infoByProfileId[b.id])

        servers.calls.clear()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-B2", viewModel.state.value.infoByProfileId[b.id]?.serverName)
    }

    @Test
    fun `awaria odczytu nie jest traktowana jak brak klucza`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA"))
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)

        secrets.failReadsFor(a.id, 1)
        profiles.setApiKey(a.id, "KEY-A")
        runCurrent()

        // Fail-closed: szczegóły niedostępne...
        assertNull(viewModel.state.value.infoByProfileId[a.id])
        assertNull(viewModel.state.value.extrasByProfileId[a.id])
        // ...ale profil nadal jest oznaczony jako mający klucz (nie „brak klucza”).
        assertTrue(a.id in viewModel.state.value.apiKeyedIds)
        // ...i ma stan „nieznany” — UI nie pokazuje badge’a „brak klucza”.
        assertTrue(a.id in viewModel.state.value.apiKeyUnknownIds)
    }

    @Test
    fun `po odzyskaniu odczytu kolektor uniewaznia dane starego klucza`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA"))
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)

        secrets.failReadsFor(a.id, 2)
        profiles.setApiKey(a.id, "KEY-A")    // 1. awaria
        runCurrent()
        profiles.setApiKey(a.id, "KEY-A2")   // 2. awaria + zmiana klucza
        runCurrent()
        assertNull(viewModel.state.value.infoByProfileId[a.id])

        // Odzyskanie: odczyt działa, kolektor widzi aktualny klucz A2.
        profiles.setApiKey(a.id, "KEY-A2")
        runCurrent()

        servers.calls.clear()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A2", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertTrue(servers.calls.any { it.endpoint == "info" && it.key == "KEY-A2" })
    }

    @Test
    fun `anulowanie ViewModelu przerywa ponawianie odczytu`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        startViewModel()

        secrets.failReadsFor(a.id, 1)
        viewModel.refreshKeyInfo()
        runCurrent()

        val readsBeforeCancel = secrets.readCount
        viewModel.viewModelScope.cancel()
        testScheduler.advanceTimeBy(120_000L)
        runCurrent()

        assertEquals(
            "Po anulowaniu nie może być kolejnych odczytów (ponowień)",
            readsBeforeCancel,
            secrets.readCount,
        )
    }

    @Test
    fun `awaria odczytu jest ponawiana po opoznieniu`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        startViewModel()

        secrets.failReadsFor(a.id, 1)
        viewModel.refreshKeyInfo()
        runCurrent()
        val readsAfterFailure = secrets.readCount

        // Backoff: ponowienie po ~2 s (wirtualny czas), nie w szybkiej pętli.
        testScheduler.advanceTimeBy(2_500L)
        runCurrent()

        assertTrue(
            "Po opóźnieniu musi nastąpić ponowny odczyt",
            secrets.readCount > readsAfterFailure,
        )
        assertTrue(a.id in viewModel.state.value.apiKeyedIds)
    }

    // ------------------------------------------- Test F: trwała awaria A, zdrowy B

    @Test
    fun `trwala awaria A nie jest maskowana sukcesem B i backoff rosnie`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA"), ServerInfo("srvB"))
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        assertEquals("name-KEY-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)

        // A zawodzi stale, B odczytuje się poprawnie.
        secrets.failReadsFor(a.id, Int.MAX_VALUE)
        profiles.setApiKey(b.id, "KEY-B")
        runCurrent()

        val readsAfterSignal = secrets.readsFor(a.id)
        assertNull("A: fail-closed", viewModel.state.value.infoByProfileId[a.id])
        assertNotNull("B: bez zmian (ten sam klucz)", viewModel.state.value.infoByProfileId[b.id])

        // Retry #1 po ~2 s.
        testScheduler.advanceTimeBy(2_500L)
        runCurrent()
        val readsAfterFirstRetry = secrets.readsFor(a.id)
        assertTrue("Retry #1 musi odczytać A", readsAfterFirstRetry > readsAfterSignal)

        // Retry #2 dopiero po ~4 s (backoff 2 → 4).
        testScheduler.advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(
            "Backoff 4 s — brak zbyt wczesnego retry",
            readsAfterFirstRetry,
            secrets.readsFor(a.id),
        )

        testScheduler.advanceTimeBy(1_500L)
        runCurrent()
        val readsAfterSecondRetry = secrets.readsFor(a.id)
        assertTrue("Retry #2 po backoffie 4 s", readsAfterSecondRetry > readsAfterFirstRetry)
        assertNotNull("B nadal przetworzony", viewModel.state.value.infoByProfileId[b.id])
        assertNull("A nadal fail-closed", viewModel.state.value.infoByProfileId[a.id])

        // Odzyskanie: następny retry (backoff 8 s) weryfikuje A i nie planuje kolejnych.
        secrets.failReadsFor(a.id, 0)
        testScheduler.advanceTimeBy(8_500L)
        runCurrent()
        val readsAfterRecovery = secrets.readsFor(a.id)
        assertTrue("Retry po odzyskaniu odczytuje A", readsAfterRecovery > readsAfterSecondRetry)
        assertTrue("A znów ma klucz", a.id in viewModel.state.value.apiKeyedIds)

        testScheduler.advanceTimeBy(120_000L)
        runCurrent()
        assertEquals("Po odzyskaniu brak kolejnych retry", readsAfterRecovery, secrets.readsFor(a.id))
    }

    // ------------------------------------------- Test H: CancellationException

    @Test
    fun `CancellationException z odczytu nie jest traktowany jak awaria`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        servers.accountServers = listOf(ServerInfo("srvA"))
        servers.infoHandler = { srv, key -> ApiResult.Success(ServerInfo(srv, serverName = "name-$key")) }

        startViewModel()
        viewModel.refresh()
        runCurrent()
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)

        secrets.cancelReadsFor(a.id, 1)
        viewModel.refreshKeyInfo()
        runCurrent()

        // Anulowanie nie jest awarią: dane zostają, brak fail-closed i brak retry.
        assertEquals("name-KEY-A", viewModel.state.value.infoByProfileId[a.id]?.serverName)
        val readsAfterCancel = secrets.readsFor(a.id)
        testScheduler.advanceTimeBy(120_000L)
        runCurrent()
        assertEquals("Brak retry po CancellationException", readsAfterCancel, secrets.readsFor(a.id))
    }

    // ------------------------------------------- unknown badge

    @Test
    fun `pierwsza awaria odczytu nowego profilu nie pokazuje braku klucza`() = runTest(dispatcher) {
        startViewModel()

        // Nowy profil (id=1) — pierwszy odczyt sekretu zawodzi.
        secrets.failReadsFor(1L, 10)
        profiles.addProfile("srvA", "A", "KEY-A")
        runCurrent()

        val state = viewModel.state.value
        assertTrue("Stan klucza nieznany", 1L in state.apiKeyUnknownIds)
        assertFalse("Nie pokazujemy fałszywego braku klucza", 1L in state.apiKeyedIds)
    }

    // ------------------------------------------- P2-01B5: odporność cachedSnapshots()

    @Test
    fun `awaria odczytu A nie blokuje migawki B`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)
        val now = System.currentTimeMillis()
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "z-cache-A"),
                infoAt = now,
            ),
            ("srvB" to "KEY-B") to ServerDataSnapshot(
                info = ServerInfo("srvB", serverName = "z-cache-B"),
                infoAt = now,
            ),
        )
        // Dwa pierwsze odczyty A: init fill + początkowa emisja `changes`.
        secrets.failReadsFor(a.id, 2)

        startViewModel()

        assertEquals(
            "B musi dostać własną migawkę",
            "z-cache-B",
            viewModel.state.value.infoByProfileId[b.id]?.serverName,
        )
        assertNull("A bez migawki (błąd odczytu)", viewModel.state.value.infoByProfileId[a.id])
        assertTrue("A nie jest traktowany jako profil bez klucza", a.id in viewModel.state.value.apiKeyedIds)
        assertFalse("A nie jest oznaczony jako unknown po udanym updateKeyInfo", a.id in viewModel.state.value.apiKeyUnknownIds)
    }

    @Test
    fun `kolektor changes dziala po awarii odczytu`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        val b = profiles.addProfile("srvB", "B", "KEY-B")
        profiles.setActive(a.id)
        val now = System.currentTimeMillis()
        servers.cachedSnapshots = mapOf(
            ("srvA" to "KEY-A") to ServerDataSnapshot(
                info = ServerInfo("srvA", serverName = "z-cache-A"),
                infoAt = now,
            ),
            ("srvB" to "KEY-B") to ServerDataSnapshot(
                info = ServerInfo("srvB", serverName = "z-cache-B"),
                infoAt = now,
            ),
        )
        secrets.failReadsFor(a.id, 2)

        startViewModel()
        assertEquals("z-cache-B", viewModel.state.value.infoByProfileId[b.id]?.serverName)
        assertNull(viewModel.state.value.infoByProfileId[a.id])

        // Kolejna emisja `changes` — odczyt A już działa; kolektor nie może być martwy.
        dataChanges.value = System.currentTimeMillis()
        runCurrent()

        assertEquals(
            "A dostaje własną migawkę po odzyskaniu odczytu",
            "z-cache-A",
            viewModel.state.value.infoByProfileId[a.id]?.serverName,
        )
        assertEquals(
            "B zachowuje własne dane",
            "z-cache-B",
            viewModel.state.value.infoByProfileId[b.id]?.serverName,
        )
        assertTrue(servers.cacheQueries.contains("srvA" to "KEY-A"))
    }

    @Test
    fun `CancellationException w cachedSnapshots nie jest traktowany jak awaria`() = runTest(dispatcher) {
        val a = profiles.addProfile("srvA", "A", "KEY-A")
        profiles.setActive(a.id)
        startViewModel()

        secrets.cancelReadsFor(a.id, 1)
        dataChanges.value = System.currentTimeMillis()
        runCurrent()

        // Anulowanie nie jest awarią: brak zapisu i brak retry.
        assertNull(viewModel.state.value.infoByProfileId[a.id])
        val readsAfterCancel = secrets.readsFor(a.id)
        testScheduler.advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(
            "Po CancellationException nie ma ponowień cache fill",
            readsAfterCancel,
            secrets.readsFor(a.id),
        )
    }

    // ------------------------------------------------------------ helpers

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
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }
}

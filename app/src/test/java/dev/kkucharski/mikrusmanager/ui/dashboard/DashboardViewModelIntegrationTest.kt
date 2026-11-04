package dev.kkucharski.mikrusmanager.ui.dashboard

import android.content.Context
import androidx.lifecycle.viewModelScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.AppSettings
import dev.kkucharski.mikrusmanager.domain.model.CloudService
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.repository.AmfetaminaStateStore
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository
import dev.kkucharski.mikrusmanager.domain.usecase.ActivateAmfetaminaUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadDatabasesUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadInfoUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadLogsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadStatsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.RestartServerUseCase
import dev.kkucharski.mikrusmanager.data.local.DashboardConfigStore
import dev.kkucharski.mikrusmanager.data.local.DashboardModeStore
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.session.ProfileStatus
import dev.kkucharski.mikrusmanager.data.local.ServerDashboardConfig
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.worker.AmfetaminaNotifier
import dev.kkucharski.mikrusmanager.widget.WidgetRefreshWork
import dev.kkucharski.mikrusmanager.widget.WidgetUpdater

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelIntegrationTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var profileRepository: FakeProfileRepository
    private lateinit var serverRepository: FakeServerRepository
    private lateinit var statusStore: StatusStore
    private lateinit var modeStore: DashboardModeStore
    private lateinit var configStore: DashboardConfigStore
    private lateinit var sectionCache: SectionCache
    private lateinit var notifier: AmfetaminaNotifier
    private lateinit var settings: FakeSettingsRepository
    private lateinit var amfetaminaStore: FakeAmfetaminaStore
    private lateinit var viewModel: DashboardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = mockk(relaxed = true)
        every { context.getString(any()) } returns "error"
        ProfileStatus.setPro(false)
        ProfileStatus.setServerName(null)
        profileRepository = FakeProfileRepository()
        serverRepository = FakeServerRepository()
        statusStore = mockk(relaxed = true)
        every { statusStore.changes } returns MutableStateFlow(0L)
        every { statusStore.hostFor(any()) } returns null
        every { statusStore.statusFor(any()) } returns ServerStatus.UNKNOWN
        modeStore = mockk(relaxed = true)
        every { modeStore.isAuto(any()) } returns false
        configStore = mockk(relaxed = true)
        every { configStore.config } returns MutableStateFlow(emptyMap())
        every { configStore.forServer(any()) } returns ServerDashboardConfig()
        every { configStore.forServer(null) } returns ServerDashboardConfig()
        sectionCache = mockk(relaxed = true)
        every { sectionCache.get(any(), any()) } returns null
        notifier = mockk(relaxed = true)
        settings = FakeSettingsRepository()
        amfetaminaStore = FakeAmfetaminaStore()

        mockkObject(DashboardMemoryCache)
        every { DashboardMemoryCache.get(any()) } returns null
        every { DashboardMemoryCache.put(any(), any()) } just io.mockk.Runs
        every { DashboardMemoryCache.clear(any()) } just io.mockk.Runs

        mockkObject(WidgetUpdater)
        coEvery { WidgetUpdater.updateFromDashboard(any(), any(), any(), any()) } just io.mockk.Runs
        coEvery { WidgetUpdater.applyOptimisticActivation(any(), any(), any(), any(), any()) } just io.mockk.Runs
        coEvery { WidgetUpdater.render(any()) } just io.mockk.Runs

        mockkObject(WidgetRefreshWork)
        every { WidgetRefreshWork.runReconcileLater(any(), any()) } just io.mockk.Runs
    }

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        unmockkAll()
        Dispatchers.resetMain()
    }

    /**
     * `runTest` + **gwarantowane** sprzątanie `viewModelScope` w `finally`.
     *
     * Ticker dashboardu (`delay(1 s)`) żyje w `viewModelScope`; bez anulowania sprzątanie
     * `runTest` (`advanceUntilIdle`) nie kończy się nigdy — również wtedy, gdy asercja zawiedzie.
     * Dzięki `finally` nieudany test kończy się błędem zamiast zawieszać cały przebieg.
     */
    private fun dashboardTest(block: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            block()
        } finally {
            if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `A do B podczas refreshu A nie aktualizuje B`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profileRepository.setProfiles(listOf(a, b))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        profileRepository.keys[2] = "KEY-B"

        val aInfo = serverRepository.enqueueInfo("srvA")
        val aStats = serverRepository.enqueueStats("srvA")
        val aLogs = serverRepository.enqueueLogs("srvA")
        val bInfo = serverRepository.enqueueInfo("srvB")
        val bStats = serverRepository.enqueueStats("srvB")
        val bLogs = serverRepository.enqueueLogs("srvB")

        viewModel = createViewModel()
        runCurrent()

        profileRepository.setActive(b)
        runCurrent()
        bInfo.complete(ApiResult.Success(ServerInfo("srvB", serverName = "B")))
        bStats.complete(ApiResult.Success(ServerStats()))
        bLogs.complete(ApiResult.Success(emptyList()))
        runCurrent()

        aInfo.complete(ApiResult.Success(ServerInfo("srvA", serverName = "A")))
        aStats.complete(ApiResult.Success(ServerStats()))
        aLogs.complete(ApiResult.Success(emptyList()))
        runCurrent()

        assertEquals("srvB", viewModel.state.value.profile?.srv)
        assertEquals("B", ProfileStatus.activeServerName.value)
        assertTrue(viewModel.state.value.coreLoaded)
        assertFalse(viewModel.state.value.loading)
        verify(exactly = 0) { DashboardMemoryCache.put(1L, any()) }
        coVerify(exactly = 0) {
            WidgetUpdater.updateFromDashboard(any(), 1L, any(), any())
        }
    }

    @Test
    fun `ensureApiKey nie odtwarza starej sesji po zmianie klucza`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        profileRepository.setProfiles(listOf(a))
        profileRepository.setActive(a)
        // Brak klucza na starcie -> okno MISSING, brak sesji.
        viewModel = createViewModel()
        runCurrent()
        assertTrue(viewModel.state.value.apiKeyDialog != null)

        profileRepository.keys[1] = "OLD"
        val oldRead = profileRepository.enqueueKeyRead()
        val ping = serverRepository.enqueuePing("srvA")
        serverRepository.enqueueInfo("srvA")
        serverRepository.enqueueStats("srvA")
        serverRepository.enqueueLogs("srvA")

        viewModel.setForeground(true)
        runCurrent()
        viewModel.submitApiKey("NEW")
        runCurrent()
        ping.complete(ApiResult.Success(ServerInfo("srvA")))
        runCurrent()

        oldRead.complete("OLD")
        runCurrent()

        assertEquals("NEW", profileRepository.keys[1])
        assertNull(viewModel.state.value.apiKeyDialog)
        assertTrue(serverRepository.calls.none { it.key == "OLD" })
    }

    @Test
    fun `nieudany ping nie zmienia klucza ani sesji`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        profileRepository.setProfiles(listOf(a))
        profileRepository.setActive(a)
        viewModel = createViewModel()
        runCurrent()
        val ping = serverRepository.enqueuePing("srvA")

        viewModel.submitApiKey("NEW")
        runCurrent()
        ping.complete(ApiResult.Unexpected("bad key"))
        runCurrent()

        assertNull(profileRepository.keys[1])
        assertTrue(viewModel.state.value.apiKeyDialog?.error != null)
        assertTrue(serverRepository.calls.none { it.endpoint == "info" })
    }

    @Test
    fun `stary restart A nie aktualizuje B`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profileRepository.setProfiles(listOf(a, b))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        profileRepository.keys[2] = "KEY-B"
        serverRepository.enqueueInfo("srvA")
        serverRepository.enqueueStats("srvA")
        serverRepository.enqueueLogs("srvA")
        viewModel = createViewModel()
        runCurrent()
        val restart = serverRepository.enqueueRestart("srvA")

        viewModel.restart()
        runCurrent()
        profileRepository.setActive(b)
        runCurrent()
        restart.complete(ApiResult.Success("ok"))
        runCurrent()

        assertEquals("srvB", viewModel.state.value.profile?.srv)
        assertFalse(viewModel.state.value.actionInProgress)
        assertTrue(serverRepository.calls.any { it.endpoint == "restart" && it.srv == "srvA" && it.key == "KEY-A" })
        assertTrue(serverRepository.calls.none { it.endpoint == "restart" && it.srv == "srvB" })
    }


    @Test
    fun `A do B do A odrzuca stara odpowiedz A`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profileRepository.setProfiles(listOf(a, b))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        profileRepository.keys[2] = "KEY-B"

        val a1Info = serverRepository.enqueueInfo("srvA")
        val a1Stats = serverRepository.enqueueStats("srvA")
        val a1Logs = serverRepository.enqueueLogs("srvA")
        val bInfo = serverRepository.enqueueInfo("srvB")
        val bStats = serverRepository.enqueueStats("srvB")
        val bLogs = serverRepository.enqueueLogs("srvB")
        val a2Info = serverRepository.enqueueInfo("srvA")
        val a2Stats = serverRepository.enqueueStats("srvA")
        val a2Logs = serverRepository.enqueueLogs("srvA")

        viewModel = createViewModel()
        runCurrent()
        profileRepository.setActive(b)
        runCurrent()
        profileRepository.setActive(a)
        runCurrent()

        bInfo.complete(ApiResult.Success(ServerInfo("srvB", serverName = "B")))
        bStats.complete(ApiResult.Success(ServerStats()))
        bLogs.complete(ApiResult.Success(emptyList()))
        a2Info.complete(ApiResult.Success(ServerInfo("srvA", serverName = "A2")))
        a2Stats.complete(ApiResult.Success(ServerStats()))
        a2Logs.complete(ApiResult.Success(emptyList()))
        runCurrent()
        a1Info.complete(ApiResult.Success(ServerInfo("srvA", serverName = "A1")))
        a1Stats.complete(ApiResult.Success(ServerStats()))
        a1Logs.complete(ApiResult.Success(emptyList()))
        runCurrent()

        assertEquals("srvA", viewModel.state.value.profile?.srv)
        assertEquals("A2", viewModel.state.value.info?.serverName)
    }

    @Test
    fun `zmiana profilu podczas cloud nie zapisuje wyniku A`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profileRepository.setProfiles(listOf(a, b))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        profileRepository.keys[2] = "KEY-B"
        val aInfo = serverRepository.enqueueInfo("srvA")
        val aStats = serverRepository.enqueueStats("srvA")
        val aLogs = serverRepository.enqueueLogs("srvA")
        val bInfo = serverRepository.enqueueInfo("srvB")
        val bStats = serverRepository.enqueueStats("srvB")
        val bLogs = serverRepository.enqueueLogs("srvB")
        val cloud = serverRepository.enqueueCloud("srvA")

        viewModel = createViewModel()
        runCurrent()
        aInfo.complete(ApiResult.Success(ServerInfo("srvA")))
        aStats.complete(ApiResult.Success(ServerStats()))
        aLogs.complete(ApiResult.Success(emptyList()))
        runCurrent()

        viewModel.onSectionVisible(dev.kkucharski.mikrusmanager.domain.model.DashboardSection.CLOUD)
        runCurrent()
        profileRepository.setActive(b)
        runCurrent()
        bInfo.complete(ApiResult.Success(ServerInfo("srvB")))
        bStats.complete(ApiResult.Success(ServerStats()))
        bLogs.complete(ApiResult.Success(emptyList()))
        runCurrent()
        cloud.complete(ApiResult.Success(listOf(CloudService("old"))))
        runCurrent()

        assertEquals("srvB", viewModel.state.value.profile?.srv)
        assertTrue(viewModel.state.value.cloud.isEmpty())
        verify(exactly = 0) { sectionCache.putCloud(1L, "srvA", any()) }
    }

    @Test
    fun `dwie zmiany klucza jednego profilu koncza sie nowszym kluczem`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)
            viewModel = createViewModel()
            runCurrent()
            val ping1 = serverRepository.enqueuePing("srvA")
            val ping2 = serverRepository.enqueuePing("srvA")

            viewModel.submitApiKey("KEY-1")
            viewModel.submitApiKey("KEY-2")
            runCurrent()
            ping1.complete(ApiResult.Success(ServerInfo("srvA")))
            runCurrent()
            ping2.complete(ApiResult.Success(ServerInfo("srvA")))
            runCurrent()

            assertEquals("KEY-2", profileRepository.keys[1])
            assertTrue(profileRepository.setKeyCalls.contains(1L to "KEY-2"))
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `usuniety profil podczas ping nie zapisuje klucza`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        profileRepository.setProfiles(listOf(a))
        profileRepository.setActive(a)
        viewModel = createViewModel()
        runCurrent()
        val ping = serverRepository.enqueuePing("srvA")

        viewModel.submitApiKey("KEY-NEW")
        runCurrent()
        profileRepository.removeProfile(1)
        runCurrent()
        ping.complete(ApiResult.Success(ServerInfo("srvA")))
        runCurrent()

        assertTrue(profileRepository.keys.isEmpty())
        assertTrue(profileRepository.setKeyCalls.isEmpty())
    }

    @Test
    fun `wyjatek zapisu klucza nie tworzy sesji`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        profileRepository.setProfiles(listOf(a))
        profileRepository.setActive(a)
        profileRepository.throwOnSetKey = true
        viewModel = createViewModel()
        runCurrent()
        val ping = serverRepository.enqueuePing("srvA")

        viewModel.submitApiKey("KEY-NEW")
        runCurrent()
        ping.complete(ApiResult.Success(ServerInfo("srvA")))
        runCurrent()

        assertTrue(profileRepository.keys.isEmpty())
        assertTrue(serverRepository.calls.none { it.endpoint == "info" })
        assertEquals(false, viewModel.state.value.apiKeyDialog?.verifying)
    }

    @Test
    fun `amfetamina A nie aktualizuje B po przelaczeniu`() = dashboardTest {
        val a = ServerProfile(1, "srvA")
        val b = ServerProfile(2, "srvB")
        profileRepository.setProfiles(listOf(a, b))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        profileRepository.keys[2] = "KEY-B"
        val aInfo = serverRepository.enqueueInfo("srvA")
        val aStats = serverRepository.enqueueStats("srvA")
        val aLogs = serverRepository.enqueueLogs("srvA")
        val bInfo = serverRepository.enqueueInfo("srvB")
        val bStats = serverRepository.enqueueStats("srvB")
        val bLogs = serverRepository.enqueueLogs("srvB")
        viewModel = createViewModel()
        runCurrent()
        aInfo.complete(ApiResult.Success(ServerInfo("srvA")))
        aStats.complete(ApiResult.Success(ServerStats()))
        aLogs.complete(ApiResult.Success(emptyList()))
        runCurrent()

        val activation = serverRepository.enqueueAmfetamina("srvA")
        viewModel.activateAmfetamina()
        runCurrent()
        profileRepository.setActive(b)
        runCurrent()
        activation.complete(ApiResult.Success("ok"))
        runCurrent()

        assertEquals("srvB", viewModel.state.value.profile?.srv)
        assertFalse(viewModel.state.value.actionInProgress)
        assertTrue(serverRepository.calls.any { it.endpoint == "amfetamina" && it.srv == "srvA" && it.key == "KEY-A" })
        assertTrue(serverRepository.calls.none { it.endpoint == "amfetamina" && it.srv == "srvB" })
        coVerify(exactly = 0) { WidgetUpdater.applyOptimisticActivation(any(), 1L, any(), any(), any()) }
        verify(exactly = 0) { WidgetRefreshWork.runReconcileLater(any(), any()) }
    }


    @Test
    fun `dwie zmiany kluczy dwoch profili sa niezalezne`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA")
            val b = ServerProfile(2, "srvB")
            profileRepository.setProfiles(listOf(a, b))
            profileRepository.setActive(a)
            viewModel = createViewModel()
            runCurrent()
            val pingA = serverRepository.enqueuePing("srvA")
            val pingB = serverRepository.enqueuePing("srvB")

            viewModel.submitApiKey("KEY-A")
            runCurrent()
            profileRepository.setActive(b)
            runCurrent()
            viewModel.submitApiKey("KEY-B")
            runCurrent()

            pingA.complete(ApiResult.Success(ServerInfo("srvA")))
            runCurrent()
            pingB.complete(ApiResult.Success(ServerInfo("srvB")))
            runCurrent()

            assertEquals("KEY-A", profileRepository.keys[1])
            assertEquals("KEY-B", profileRepository.keys[2])
            assertTrue(serverRepository.calls.none { it.srv == "srvA" && it.key == "KEY-B" })
            assertTrue(serverRepository.calls.none { it.srv == "srvB" && it.key == "KEY-A" })
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `nowszy refresh manualny wygrywa ze starym automatycznym`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)
            profileRepository.keys[1] = "KEY-A"
            val oldInfo = serverRepository.enqueueInfo("srvA")
            val oldStats = serverRepository.enqueueStats("srvA")
            val oldLogs = serverRepository.enqueueLogs("srvA")
            val newInfo = serverRepository.enqueueInfo("srvA")
            val newStats = serverRepository.enqueueStats("srvA")
            val newLogs = serverRepository.enqueueLogs("srvA")

            viewModel = createViewModel()
            runCurrent()
            viewModel.refresh(manual = true)
            runCurrent()

            newInfo.complete(ApiResult.Success(ServerInfo("srvA", serverName = "NEW")))
            newStats.complete(ApiResult.Success(ServerStats()))
            newLogs.complete(ApiResult.Success(emptyList()))
            runCurrent()
            oldInfo.complete(ApiResult.Success(ServerInfo("srvA", serverName = "OLD")))
            oldStats.complete(ApiResult.Success(ServerStats()))
            oldLogs.complete(ApiResult.Success(emptyList()))
            runCurrent()

            assertEquals("NEW", viewModel.state.value.info?.serverName)
            assertFalse(viewModel.state.value.loading)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    // ------------------------------------------------ P2-1: błąd odczytu sekretu

    @Test(timeout = 120_000)
    fun `blad odczytu klucza nie pokazuje braku klucza ani nie startuje sesji`() = runTest(dispatcher) {
        // Ticker dashboardu (`delay(1 s)`) działa w `viewModelScope`; bez anulowania
        // sprzątanie `runTest` (advanceUntilIdle) nie skończy się nigdy.
        try {
            val a = ServerProfile(1, "srvA", "A")
            val b = ServerProfile(2, "srvB", "B")
            profileRepository.setProfiles(listOf(a, b))
            profileRepository.setActive(a)
            profileRepository.keys[1] = "KEY-A"
            profileRepository.keys[2] = "KEY-B"

            serverRepository.enqueueInfo("srvA").complete(ApiResult.Success(ServerInfo("srvA", serverName = "A")))
            serverRepository.enqueueStats("srvA").complete(ApiResult.Success(ServerStats()))
            serverRepository.enqueueLogs("srvA").complete(ApiResult.Success(emptyList()))

            viewModel = createViewModel()
            runCurrent()
            assertEquals("A", viewModel.state.value.info?.serverName)

            // Odczyt klucza B kończy się błędem sekretu — to stan nieznany, nie brak klucza.
            profileRepository.failingKeyReads += 2L
            profileRepository.setActive(b)
            runCurrent()

            assertNull("Błąd odczytu nie może udawać braku klucza", viewModel.state.value.apiKeyDialog)
            assertEquals("srvB", viewModel.state.value.profile?.srv)
            assertNull("Bez zweryfikowanego klucza nie ma danych", viewModel.state.value.info)
            assertTrue(
                "Bez zweryfikowanego klucza nie wolno pytać API",
                serverRepository.calls.none { it.srv == "srvB" },
            )
            assertFalse(viewModel.state.value.loading)

            // Sekret znów czytelny: ponowienie z backoffem samo wznawia sesję (bez restartu aplikacji).
            serverRepository.enqueueInfo("srvB").complete(ApiResult.Success(ServerInfo("srvB", serverName = "B")))
            serverRepository.enqueueStats("srvB").complete(ApiResult.Success(ServerStats()))
            serverRepository.enqueueLogs("srvB").complete(ApiResult.Success(emptyList()))
            profileRepository.failingKeyReads -= 2L
            testScheduler.advanceTimeBy(5_000)
            runCurrent()

            assertEquals("B", viewModel.state.value.info?.serverName)
            assertNull(viewModel.state.value.apiKeyDialog)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test(timeout = 120_000)
    fun `blad odczytu klucza w ensureApiKey zachowuje dane i nie pokazuje dialogu`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)
            profileRepository.keys[1] = "KEY-A"

            serverRepository.enqueueInfo("srvA").complete(ApiResult.Success(ServerInfo("srvA", serverName = "A")))
            serverRepository.enqueueStats("srvA").complete(ApiResult.Success(ServerStats()))
            serverRepository.enqueueLogs("srvA").complete(ApiResult.Success(emptyList()))

            viewModel = createViewModel()
            runCurrent()
            assertEquals("A", viewModel.state.value.info?.serverName)
            val callsBefore = serverRepository.calls.size

            profileRepository.failingKeyReads += 1L
            viewModel.setForeground(true) // -> ensureApiKey()
            runCurrent()

            assertNull("Błąd odczytu nie może udawać braku klucza", viewModel.state.value.apiKeyDialog)
            assertEquals("Poprawnie wyświetlone dane zostają", "A", viewModel.state.value.info?.serverName)
            assertEquals("Bez zweryfikowanego klucza nie ma nowych zapytań", callsBefore, serverRepository.calls.size)

            // Po odzyskaniu dostępu do sekretu dashboard działa dalej (bez restartu aplikacji).
            profileRepository.failingKeyReads -= 1L
            testScheduler.advanceTimeBy(5_000)
            runCurrent()

            assertEquals("A", viewModel.state.value.info?.serverName)
            assertNull(viewModel.state.value.apiKeyDialog)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test(timeout = 120_000)
    fun `blad odczytu potwierdzajacego klucz nie psuje sesji ani danych`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)
            profileRepository.keys[1] = "KEY-A"

            serverRepository.enqueueInfo("srvA").complete(ApiResult.Success(ServerInfo("srvA", serverName = "A")))
            serverRepository.enqueueStats("srvA").complete(ApiResult.Success(ServerStats()))
            serverRepository.enqueueLogs("srvA").complete(ApiResult.Success(emptyList()))

            viewModel = createViewModel()
            runCurrent()
            assertEquals("A", viewModel.state.value.info?.serverName)
            val callsBefore = serverRepository.calls.size

            // Pierwszy odczyt w `ensureApiKey` poprawny; odczyt potwierdzający — wyjątek sekretu.
            var reads = 0
            profileRepository.beforeGetApiKey = { id ->
                if (id == 1L) {
                    reads++
                    if (reads == 2) throw java.io.IOException("confirm read failed")
                }
            }
            viewModel.setForeground(true) // -> ensureApiKey()
            runCurrent()

            assertEquals("Oba odczyty ensureApiKey wykonane", 2, reads)
            assertNull(
                "Błąd potwierdzenia nie może pokazać okna braku klucza",
                viewModel.state.value.apiKeyDialog,
            )
            assertEquals("Dane zachowane", "A", viewModel.state.value.info?.serverName)
            assertEquals("Sesja nie została zrestartowana", callsBefore, serverRepository.calls.size)
            assertFalse(viewModel.state.value.loading)

            // Po odzyskaniu odczytu retry (backoff) nie restartuje sesji ani nie czyści danych.
            profileRepository.beforeGetApiKey = null
            testScheduler.advanceTimeBy(5_000)
            runCurrent()

            assertEquals("A", viewModel.state.value.info?.serverName)
            assertNull(viewModel.state.value.apiKeyDialog)
            assertEquals("Brak zbędnych zapytań", callsBefore, serverRepository.calls.size)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    // ------------------------------- serwer bez klucza: dialog, „Później”, podanie klucza

    @Test(timeout = 120_000)
    fun `profil bez klucza pokazuje okno podania klucza dla wlasciwego serwera`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)

            viewModel = createViewModel()
            runCurrent()

            val dialog = viewModel.state.value.apiKeyDialog
            assertEquals(ApiKeyDialogState.Reason.MISSING, dialog?.reason)
            assertEquals("srvA", dialog?.srv)
            assertFalse(viewModel.state.value.loading)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test(timeout = 120_000)
    fun `Pozniej zamyka dialog i pozwala wrocic do listy`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)

            viewModel = createViewModel()
            runCurrent()

            assertTrue("Bez sesji ekran powinien wrócić do listy", viewModel.dismissApiKeyDialog())
            assertNull(viewModel.state.value.apiKeyDialog)
            assertFalse(viewModel.state.value.loading)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test(timeout = 120_000)
    fun `podanie klucza zapisuje go dla wybranego serwera i laduje dane`() = runTest(dispatcher) {
        try {
            val a = ServerProfile(1, "srvA", "A")
            profileRepository.setProfiles(listOf(a))
            profileRepository.setActive(a)

            serverRepository.enqueuePing("srvA").complete(ApiResult.Success(ServerInfo("srvA")))
            serverRepository.enqueueInfo("srvA").complete(ApiResult.Success(ServerInfo("srvA", serverName = "A")))
            serverRepository.enqueueStats("srvA").complete(ApiResult.Success(ServerStats()))
            serverRepository.enqueueLogs("srvA").complete(ApiResult.Success(emptyList()))

            viewModel = createViewModel()
            runCurrent()
            assertTrue(viewModel.state.value.apiKeyDialog != null)

            viewModel.submitApiKey("KEY-A")
            runCurrent()

            assertEquals("Klucz zapisany dla właściwego profilu", listOf(1L to "KEY-A"), profileRepository.setKeyCalls)
            assertEquals("A", viewModel.state.value.info?.serverName)
            assertNull(viewModel.state.value.apiKeyDialog)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `nieudane info nie czysci zapisanej nazwy serwera`() = dashboardTest {
        val a = ServerProfile(1, "srvA", "Zapisana nazwa")
        profileRepository.setProfiles(listOf(a))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        serverRepository.enqueueInfo("srvA").complete(ApiResult.NetworkError("offline"))
        serverRepository.enqueueStats("srvA").complete(ApiResult.NetworkError("offline"))
        serverRepository.enqueueLogs("srvA").complete(ApiResult.NetworkError("offline"))

        viewModel = createViewModel()
        runCurrent()

        assertEquals(
            "Błąd sieci nie może wyczyścić aliasu",
            "Zapisana nazwa",
            profileRepository.profilesNow().first { it.id == 1L }.alias,
        )
    }

    @Test
    fun `udane info aktualizuje zapisana nazwe serwera`() = dashboardTest {
        val a = ServerProfile(1, "srvA", "Stara nazwa")
        profileRepository.setProfiles(listOf(a))
        profileRepository.setActive(a)
        profileRepository.keys[1] = "KEY-A"
        serverRepository.enqueueInfo("srvA")
            .complete(ApiResult.Success(ServerInfo("srvA", serverName = "Nowa nazwa")))
        serverRepository.enqueueStats("srvA").complete(ApiResult.Success(ServerStats()))
        serverRepository.enqueueLogs("srvA").complete(ApiResult.Success(emptyList()))

        viewModel = createViewModel()
        runCurrent()

        assertEquals(
            "Nowa nazwa",
            profileRepository.profilesNow().first { it.id == 1L }.alias,
        )
    }

    private fun createViewModel(): DashboardViewModel = DashboardViewModel(
        context = context,
        profileRepository = profileRepository,
        serverRepository = serverRepository,
        statusStore = statusStore,
        settingsRepository = settings,
        modeStore = modeStore,
        configStore = configStore,
        sectionCache = sectionCache,
        amfetaminaStore = amfetaminaStore,
        amfetaminaNotifier = notifier,
        infoUseCase = LoadInfoUseCase(serverRepository),
        statsUseCase = LoadStatsUseCase(serverRepository),
        logsUseCase = LoadLogsUseCase(serverRepository),
        activateUseCase = ActivateAmfetaminaUseCase(serverRepository, amfetaminaStore),
        restartUseCase = RestartServerUseCase(serverRepository),
        databasesUseCase = LoadDatabasesUseCase(serverRepository),
    )
}

private data class ApiCall(val endpoint: String, val srv: String, val key: String)

private class FakeProfileRepository : ProfileRepository {
    private val profilesState = MutableStateFlow<List<ServerProfile>>(emptyList())
    private val activeState = MutableStateFlow<ServerProfile?>(null)
    val keys = ConcurrentHashMap<Long, String?>()
    private val keyReads = ArrayDeque<CompletableDeferred<String?>>()
    val setKeyCalls = mutableListOf<Pair<Long, String>>()
    var throwOnSetKey = false

    override val profiles: Flow<List<ServerProfile>> = profilesState.asStateFlow()
    override val activeProfile: Flow<ServerProfile?> = activeState.asStateFlow()
    override val keyChanges: Flow<Long> = MutableStateFlow(0L)

    fun setProfiles(list: List<ServerProfile>) { profilesState.value = list }
    fun profilesNow(): List<ServerProfile> = profilesState.value
    fun setActive(profile: ServerProfile?) { activeState.value = profile }
    fun enqueueKeyRead(): CompletableDeferred<String?> = CompletableDeferred<String?>().also { keyReads.addLast(it) }

    /** Profile, których odczyt klucza ma się nie udać (błąd sekretu → stan nieznany). */
    val failingKeyReads = mutableSetOf<Long>()

    /** Hook przed odczytem klucza — test może zgłosić wyjątek albo zawiesić odczyt. */
    var beforeGetApiKey: (suspend (profileId: Long) -> Unit)? = null

    override suspend fun addProfile(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ServerProfile {
        val p = ServerProfile(
            (profilesState.value.maxOfOrNull { it.id } ?: 0L) + 1L,
            srv,
            alias,
            expires,
            ramMb,
            diskGb,
        )
        profilesState.value = profilesState.value + p
        keys[p.id] = apiKey
        return p
    }

    override suspend fun importServer(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): dev.kkucharski.mikrusmanager.domain.repository.ImportedServer {
        val existing = profilesState.value.firstOrNull { it.srv == srv }
        if (existing == null) {
            return dev.kkucharski.mikrusmanager.domain.repository.ImportedServer(
                addProfile(srv, alias, apiKey, expires, ramMb, diskGb),
                created = true,
            )
        }
        val merged = existing.copy(expires = expires ?: existing.expires, ramMb = ramMb ?: existing.ramMb, diskGb = diskGb ?: existing.diskGb)
        if (merged != existing) updateProfile(merged)
        return dev.kkucharski.mikrusmanager.domain.repository.ImportedServer(merged, created = false)
    }

    override suspend fun addProfileIfActive(
        expectedActiveProfileId: Long,
        expectedFingerprint: String,
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ServerProfile? {
        val active = activeState.value ?: profilesState.value.firstOrNull()
        if (active?.id != expectedActiveProfileId) return null
        val currentKey = keys[active.id] ?: return null
        if (dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint.of(currentKey) != expectedFingerprint) return null
        return addProfile(srv, alias, apiKey, expires, ramMb, diskGb)
    }
    override suspend fun updateProfile(profile: ServerProfile) {
        profilesState.value = profilesState.value.map { if (it.id == profile.id) profile else it }
        if (activeState.value?.id == profile.id) activeState.value = profile
    }
    override suspend fun removeProfile(id: Long) {
        profilesState.value = profilesState.value.filterNot { it.id == id }
        if (activeState.value?.id == id) activeState.value = profilesState.value.firstOrNull()
        keys.remove(id)
    }
    override suspend fun setActive(id: Long) { activeState.value = profilesState.value.firstOrNull { it.id == id } }
    override suspend fun moveProfile(fromIndex: Int, toIndex: Int) = Unit
    override suspend fun getApiKey(id: Long): String? {
        beforeGetApiKey?.invoke(id)
        if (id in failingKeyReads) throw java.io.IOException("secret read failed")
        return if (keyReads.isNotEmpty()) keyReads.removeFirst().await() else keys[id]
    }
    override suspend fun setApiKey(id: Long, apiKey: String): Boolean {
        if (throwOnSetKey) throw IllegalStateException("save failed")
        setKeyCalls += id to apiKey
        keys[id] = apiKey
        return true
    }

    override suspend fun commitProfileData(
        profileId: Long,
        apiKeyFingerprint: String,
        block: () -> Unit,
    ): ServerProfile? {
        val profile = profilesState.value.firstOrNull { it.id == profileId } ?: return null
        val key = keys[profileId] ?: return null
        if (dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint.of(key) != apiKeyFingerprint) return null
        block()
        return profile
    }
    override suspend fun getActive(): ServerProfile? = activeState.value
}

private class FakeSettingsRepository : SettingsRepository {
    private val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state.asStateFlow()
    override suspend fun setRecyclingNotificationsEnabled(enabled: Boolean) = Unit
    override suspend fun setRecyclingReminderEnabled(enabled: Boolean) = Unit
    override suspend fun setRecyclingReminderLeads(minutes: List<Int>) = Unit
    override suspend fun setStatusMonitoringEnabled(enabled: Boolean) = Unit
    override suspend fun setStatusNotificationsEnabled(enabled: Boolean) = Unit
}

private class FakeAmfetaminaStore : AmfetaminaStateStore {
    override val changes: MutableStateFlow<Long> = MutableStateFlow(0L)
    override fun lastActivationMs(srv: String): Long? = null
    override fun setLastActivationMs(srv: String, ms: Long) = Unit
    override fun setOptimisticActivation(srv: String, startMs: Long, cooldownMs: Long) = Unit
    override fun clearOptimistic(srv: String) = Unit
    override fun optimisticStatus(srv: String, now: Long): AmfetaminaStatus? = null
    override fun isOptimisticFresh(srv: String, now: Long): Boolean = false
    override fun effectiveStatus(api: AmfetaminaStatus?, srv: String, now: Long): AmfetaminaStatus? = api
    override fun displayState(api: WidgetAmfetaminaState, srv: String, now: Long): WidgetAmfetaminaState = api
}

private class FakeServerRepository : ServerRepository {
    val calls = mutableListOf<ApiCall>()
    private val info = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<ServerInfo>>>>()
    private val stats = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<ServerStats>>>>()
    private val logs = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<List<LogEntry>>>>>()
    private val pings = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<ServerInfo>>>>()
    private val restarts = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<String>>>>()
    private val amfetamina = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<String>>>>()
    private val ports = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<List<Int>>>>>()
    private val domains = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<List<String>>>>>()
    private val clouds = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<List<CloudService>>>>>()
    private val databases = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<List<DatabaseCredential>>>>>()

    private fun <T> enqueue(map: MutableMap<String, ArrayDeque<CompletableDeferred<T>>>, srv: String): CompletableDeferred<T> =
        CompletableDeferred<T>().also { map.getOrPut(srv) { ArrayDeque() }.addLast(it) }

    private suspend fun <T> await(map: MutableMap<String, ArrayDeque<CompletableDeferred<T>>>, srv: String): T? =
        map[srv]?.pollFirst()?.await()

    fun enqueueInfo(srv: String) = enqueue(info, srv)
    fun enqueueStats(srv: String) = enqueue(stats, srv)
    fun enqueueLogs(srv: String) = enqueue(logs, srv)
    fun enqueuePing(srv: String) = enqueue(pings, srv)
    fun enqueueRestart(srv: String) = enqueue(restarts, srv)
    fun enqueueCloud(srv: String) = enqueue(clouds, srv)
    fun enqueueAmfetamina(srv: String) = enqueue(amfetamina, srv)

    override fun cached(srv: String, apiKey: String): ServerDataSnapshot? = null
    override suspend fun ping(srv: String, apiKey: String): ApiResult<ServerInfo> {
        calls += ApiCall("ping", srv, apiKey)
        return await(pings, srv) ?: ApiResult.Unexpected("no ping")
    }
    override suspend fun getInfoWithKey(srv: String, apiKey: String): ApiResult<ServerInfo> {
        calls += ApiCall("info", srv, apiKey)
        return await(info, srv) ?: ApiResult.Unexpected("no info")
    }
    override suspend fun listServersWithKey(srv: String, apiKey: String): ApiResult<List<ServerInfo>> = ApiResult.Success(emptyList())
    override suspend fun getStatsWithKey(srv: String, apiKey: String): ApiResult<ServerStats> {
        calls += ApiCall("stats", srv, apiKey)
        return await(stats, srv) ?: ApiResult.Unexpected("no stats")
    }
    override suspend fun getPortsWithKey(srv: String, apiKey: String): ApiResult<List<Int>> {
        calls += ApiCall("ports", srv, apiKey)
        return await(ports, srv) ?: ApiResult.Unexpected("no ports")
    }
    override suspend fun getDomainsWithKey(srv: String, apiKey: String): ApiResult<List<String>> {
        calls += ApiCall("domains", srv, apiKey)
        return await(domains, srv) ?: ApiResult.Unexpected("no domains")
    }
    override suspend fun getCloudWithKey(srv: String, apiKey: String): ApiResult<List<CloudService>> {
        calls += ApiCall("cloud", srv, apiKey)
        return await(clouds, srv) ?: ApiResult.Unexpected("no cloud")
    }
    override suspend fun getLogsWithKey(srv: String, apiKey: String): ApiResult<List<LogEntry>> {
        calls += ApiCall("logs", srv, apiKey)
        return await(logs, srv) ?: ApiResult.Unexpected("no logs")
    }
    override suspend fun getDatabasesWithKey(srv: String, apiKey: String): ApiResult<List<DatabaseCredential>> {
        calls += ApiCall("databases", srv, apiKey)
        return await(databases, srv) ?: ApiResult.Unexpected("no db")
    }
    override suspend fun restartWithKey(srv: String, apiKey: String): ApiResult<String> {
        calls += ApiCall("restart", srv, apiKey)
        return await(restarts, srv) ?: ApiResult.Unexpected("no restart")
    }
    override suspend fun amfetaminaWithKey(srv: String, apiKey: String): ApiResult<String> {
        calls += ApiCall("amfetamina", srv, apiKey)
        return await(amfetamina, srv) ?: ApiResult.Unexpected("no amf")
    }
    override suspend fun getWidgetSnapshot(srv: String, apiKey: String, knownName: String?, knownPro: Boolean?, knownBaseRam: Int?): ApiResult<WidgetSnapshot> =
        ApiResult.Success(WidgetSnapshot(name = srv))
}

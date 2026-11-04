package dev.kkucharski.mikrusmanager.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import dev.kkucharski.mikrusmanager.data.local.DashboardConfigStore
import dev.kkucharski.mikrusmanager.data.local.DashboardModeStore
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.local.ServerDashboardConfig
import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.model.RamUsage
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.UptimeInfo
import dev.kkucharski.mikrusmanager.data.local.AmfetaminaStore
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.usecase.ActivateAmfetaminaUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadDatabasesUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadInfoUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadLogsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadStatsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.RestartServerUseCase
import dev.kkucharski.mikrusmanager.testing.FakeProfileRepository
import dev.kkucharski.mikrusmanager.testing.FakeServerRepository
import dev.kkucharski.mikrusmanager.testing.FakeSettingsRepository
import dev.kkucharski.mikrusmanager.ui.dashboard.ApiKeyDialogState
import dev.kkucharski.mikrusmanager.ui.dashboard.DashboardMemoryCache
import dev.kkucharski.mikrusmanager.ui.dashboard.DashboardUiState
import dev.kkucharski.mikrusmanager.ui.dashboard.DashboardViewModel
import dev.kkucharski.mikrusmanager.ui.servers.ServersViewModel
import dev.kkucharski.mikrusmanager.worker.AmfetaminaNotifier
import dev.kkucharski.mikrusmanager.widget.WidgetRefreshWork
import dev.kkucharski.mikrusmanager.widget.WidgetUpdater
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlin.random.Random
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Testy **przepĹ‚ywu uĹĽytkownika** lista â†’ dashboard â†’ lista, na rzeczywistych
 * [ServersViewModel] i [DashboardViewModel] z fake'owymi repozytoriami.
 *
 * OdwzorowujÄ… dokĹ‚adnie to, co robi UI:
 *  - klik karty = `ServersViewModel.activate(id) { nawigacja }`,
 *  - nawigacja = utworzenie `DashboardViewModel` (jak `composable(DASHBOARD)`),
 *  - powrĂłt = zamkniÄ™cie dashboardu (anulowanie jego `viewModelScope`).
 *
 * DziÄ™ki temu sprawdzamy **to, co trafia na ekran** (`DashboardUiState`: profil, nazwa,
 * RAM, statystyki, dialog klucza) oraz kolejnoĹ›Ä‡ operacji â€” nie pojedyncze metody.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerSelectionJourneyTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var modeStore: DashboardModeStore
    private lateinit var configStore: DashboardConfigStore
    private lateinit var sectionCache: SectionCache
    private lateinit var statusStore: StatusStore
    private lateinit var statusRepository: StatusRepository
    private lateinit var amfetaminaStore: AmfetaminaStore
    private lateinit var notifier: AmfetaminaNotifier
    private lateinit var settings: FakeSettingsRepository
    private lateinit var serverDataStore: ServerDataStore

    private val x = ServerProfile(1, "srvx", "Xavier", ramMb = 256, diskGb = 20)
    private val y = ServerProfile(2, "srvy", "Ypsylon", ramMb = 4096, diskGb = 40)
    private val z = ServerProfile(3, "srvz", "Zulu", ramMb = 1280, diskGb = 15)

    private val keyX = "KEY-X-111"
    private val keyY = "KEY-Y-222"

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        prefs = mockk(relaxed = true)
        every { prefs.all } returns emptyMap()
        context = mockk(relaxed = true)
        every { context.applicationContext } returns context
        every { context.getSharedPreferences(any(), any()) } returns prefs
        every { context.getString(any()) } returns "error"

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

        statusRepository = mockk(relaxed = true)
        notifier = mockk(relaxed = true)
        settings = FakeSettingsRepository()

        amfetaminaStore = mockk(relaxed = true)
        every { amfetaminaStore.changes } returns MutableStateFlow(0L)
        every { amfetaminaStore.effectiveStatus(any(), any(), any()) } answers {
            firstArg<AmfetaminaStatus?>()
        }
        every { amfetaminaStore.displayState(any(), any(), any()) } returns WidgetAmfetaminaState.READY

        serverDataStore = mockk(relaxed = true)
        every { serverDataStore.changes } returns MutableStateFlow(0L)

        mockkObject(DashboardMemoryCache)
        every { DashboardMemoryCache.get(any()) } returns null
        every { DashboardMemoryCache.put(any(), any()) } just Runs
        every { DashboardMemoryCache.clear(any()) } just Runs

        mockkObject(WidgetUpdater)
        io.mockk.coEvery { WidgetUpdater.updateFromDashboard(any(), any(), any(), any()) } just Runs
        io.mockk.coEvery { WidgetUpdater.applyOptimisticActivation(any(), any(), any(), any(), any()) } just Runs
        io.mockk.coEvery { WidgetUpdater.render(any()) } just Runs

        mockkObject(WidgetRefreshWork)
        every { WidgetRefreshWork.runReconcileLater(any(), any()) } just Runs
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    // ------------------------------------------------------------------ A

    @Test
    fun `A - kazda kolejnosc otwiera dashboard wybranego serwera`() = runTest(dispatcher) {
        try {
            val sequences = listOf(
                listOf(x, y),
                listOf(y, x),
                listOf(x, z),
                listOf(z, x),
                listOf(y, z),
                listOf(z, y),
                listOf(x, y, z),
                listOf(z, y, x),
                listOf(y, x, z),
            )
            for (sequence in sequences) {
                val world = newWorld()
                for (target in sequence) {
                    world.click(target)
                    world.settle()
                    world.assertDashboardIs(target)
                    world.back()
                    world.settle()
                }
                world.cancel()
            }
        } finally {
            // kaĹĽdy `world` anulowany w pÄ™tli
        }
    }

    // ------------------------------------------------------------------ B

    @Test
    fun `B - powrot do listy nie wplywa na nastepny wybor`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            listOf(x, y, x, z).forEach { target ->
                world.click(target)
                world.settle()
                world.assertDashboardIs(target)
                world.back()
                world.settle()
                assertTrue("Po powrocie jest lista", world.isOnList)
            }
            world.click(y)
            world.settle()
            world.assertDashboardIs(y)
        } finally {
            world.cancel()
        }
    }

    // ------------------------------------------------------------------ C

    @Test
    fun `C - szybkie klikniecie X i Y otwiera Y`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(x)
            world.click(y)
            world.settle()

            world.assertDashboardIs(y)
            assertEquals("Tylko jedna nawigacja", listOf(y.id), world.navigatedProfileIds)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `C - szybkie klikniecie Y i X otwiera X`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(y)
            world.click(x)
            world.settle()

            world.assertDashboardIs(x)
            assertEquals(listOf(x.id), world.navigatedProfileIds)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `C - wielokrotne klikniecie tej samej karty otwiera ja raz`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            repeat(4) { world.click(x) }
            world.settle()

            world.assertDashboardIs(x)
            assertEquals(1, world.navigatedProfileIds.size)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `C - klik innej karty podczas ladowania konczy sie na ostatniej karcie`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            val slowX = world.gateInfo(x)
            world.click(x)
            world.settle()
            assertTrue("Dashboard X czeka na dane", world.dashboard()?.info == null)

            world.back()
            world.settle()
            world.click(y)
            world.settle()
            world.assertDashboardIs(y)

            // SpĂłĹşniona odpowiedĹş X nie moĹĽe zmieniÄ‡ dashboardu Y.
            slowX.complete(ApiResult.Success(world.infoFor(x)))
            world.settle()
            world.assertDashboardIs(y)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `C - szybkie wejscie i powrot nie zostawia pustego dashboardu`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(x)
            world.settle()
            world.back()
            world.settle()
            assertTrue(world.isOnList)
            assertNull("Po powrocie nie ma dashboardu", world.dashboard())

            world.click(y)
            world.settle()
            world.assertDashboardIs(y)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `C - ponowne otwarcie podczas anulowanego ladowania uzywa nowej sesji`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            val oldX = world.gateInfo(x)
            world.click(x)
            world.settle()
            world.back()
            world.settle()

            world.click(x)
            world.settle()
            world.assertDashboardIs(x)

            // Stara, anulowana odpowiedĹş nie moĹĽe nadpisaÄ‡ nowej sesji.
            oldX.complete(ApiResult.Success(world.infoFor(x).copy(serverName = "STARY-X")))
            world.settle()
            world.assertDashboardIs(x)
            assertEquals(world.infoFor(x).serverName, world.dashboard()?.info?.serverName)
        } finally {
            world.cancel()
        }
    }

    // ------------------------------------------------------------------ D

    @Test
    fun `D - spoznione info X nie nadpisuje danych Y`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            val slowInfo = world.gateInfo(x)
            world.click(x)
            world.settle()

            // Zmiana aktywnego profilu bez wychodzenia z dashboardu (jak deep-link z widgetu).
            world.switchActive(y)
            world.settle()
            world.assertDashboardIs(y, verifyCreation = false)

            slowInfo.complete(ApiResult.Success(world.infoFor(x)))
            world.settle()
            world.assertDashboardIs(y, verifyCreation = false)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `D - spoznione stats X nie nadpisuje danych Y`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            val slowStats = world.gateStats(x)
            world.click(x)
            world.settle()

            world.switchActive(y)
            world.settle()
            world.assertDashboardIs(y, verifyCreation = false)

            slowStats.complete(ApiResult.Success(world.statsFor(x)))
            world.settle()
            world.assertDashboardIs(y, verifyCreation = false)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `D - spoznione logi X nie nadpisuje danych Y`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            val slowLogs = world.gateLogs(x)
            world.click(x)
            world.settle()

            world.switchActive(y)
            world.settle()
            world.assertDashboardIs(y, verifyCreation = false)

            slowLogs.complete(ApiResult.Success(world.logsFor(x)))
            world.settle()
            world.assertDashboardIs(y, verifyCreation = false)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `D - X do Y do X odrzuca pierwsza odpowiedz X`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            val firstX = world.gateInfo(x)
            world.click(x)
            world.settle()

            world.back()
            world.settle()
            world.click(y)
            world.settle()
            world.assertDashboardIs(y)

            world.back()
            world.settle()
            world.click(x)
            world.settle()
            world.assertDashboardIs(x)
            val freshName = world.dashboard()?.info?.serverName

            firstX.complete(ApiResult.Success(world.infoFor(x).copy(serverName = "STARY-X")))
            world.settle()

            assertEquals(freshName, world.dashboard()?.info?.serverName)
            assertFalse(world.dashboard()?.info?.serverName == "STARY-X")
        } finally {
            world.cancel()
        }
    }

    // ------------------------------------------------------------------ E

    @Test
    fun `E - kazdy dashboard pyta wlasnym kluczem i nie miesza danych`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(x)
            world.settle()
            world.assertDashboardIs(x)
            world.back()
            world.settle()

            world.click(y)
            world.settle()
            world.assertDashboardIs(y)
            world.back()
            world.settle()

            world.click(x)
            world.settle()
            world.assertDashboardIs(x)

            val expected = mapOf("srvx" to keyX, "srvy" to keyY)
            world.apiCalls.forEach { call ->
                assertEquals("Klucz dla ${call.srv} (${call.endpoint})", expected[call.srv], call.key)
            }
            assertTrue("Serwer bez klucza nie wykonuje zapytaĹ„", world.apiCalls.none { it.srv == z.srv })
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `E - brak klucza Z nie uzywa klucza innego serwera`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(z)
            world.settle()

            val dialog = world.dashboard()?.apiKeyDialog
            assertNotNull("Bez klucza jest okno podania klucza", dialog)
            assertEquals(ApiKeyDialogState.Reason.MISSING, dialog?.reason)
            assertEquals(z.srv, dialog?.srv)
            assertTrue("Ĺ»adne zapytanie nie uĹĽyĹ‚o klucza X/Y", world.apiCalls.isEmpty())

            // â€žPĂłĹşniejâ€ť = powrĂłt do listy (tak jak `onLeaveWithoutKey`).
            assertTrue(world.dashboardVm()!!.dismissApiKeyDialog())
            world.back()
            world.settle()
            assertTrue(world.isOnList)

            world.click(x)
            world.settle()
            world.assertDashboardIs(x)
        } finally {
            world.cancel()
        }
    }

    // ------------------------------------------------------------------ F

    @Test
    fun `F - odswiezenie nie zmienia tozsamosci dashboardu`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(x)
            world.settle()
            world.assertDashboardIs(x)

            val refreshed = world.gateInfo(x)
            world.dashboardVm()!!.refresh(manual = true)
            world.settle()

            refreshed.complete(ApiResult.Success(world.infoFor(x).copy(serverName = "Xavier-2")))
            world.settle()

            world.assertDashboardIdentity(x)
            assertEquals("Xavier-2", world.dashboard()?.info?.serverName)
        } finally {
            world.cancel()
        }
    }

    @Test
    fun `F - powrot podczas odswiezania nie zostawia dashboardu w ladowaniu`() = runTest(dispatcher) {
        val world = newWorld()
        try {
            world.click(x)
            world.settle()
            val slow = world.gateInfo(x)
            world.dashboardVm()!!.refresh(manual = true)
            world.settle()
            assertTrue(world.dashboard()?.loading == true)

            world.back()
            world.settle()
            assertTrue(world.isOnList)

            slow.complete(ApiResult.Success(world.infoFor(x)))
            world.settle()
            assertTrue(world.isOnList)
        } finally {
            world.cancel()
        }
    }

    // ------------------------------------------------------------------ G

    @Test
    fun `G - losowe sekwencje zachowuja niezmienniki`() = runTest(dispatcher) {
        // 40 deterministycznych sekwencji; seed wypisywany przy bĹ‚Ä™dzie.
        for (seed in 1..40) {
            val random = Random(seed)
            val world = newWorld()
            try {
                repeat(10) { step ->
                    when (random.nextInt(6)) {
                        // Otwarcie serwera jest moĹĽliwe tylko z listy; z dashboardu to powrĂłt.
                        0 -> if (world.isOnList) world.click(x) else world.back()
                        1 -> if (world.isOnList) world.click(y) else world.back()
                        2 -> if (world.isOnList) world.click(z) else world.back()
                        3 -> world.back()
                        4 -> world.dashboardVm()?.let { vm ->
                            if (world.isOnList) world.click(x) else vm.refresh(manual = false)
                        }
                        5 -> {
                            val vm = world.dashboardVm()
                            if (!world.isOnList && vm != null && vm.state.value.apiKeyDialog != null) {
                                vm.dismissApiKeyDialog()
                                world.back()
                            } else {
                                world.back()
                            }
                        }
                    }
                    world.settle()

                    val context = "seed=$seed krok=$step"
                    if (world.isOnList) {
                        assertNull("$context: lista nie ma dashboardu", world.dashboard())
                    } else {
                        val active = world.profiles.activeNow()
                        val state = world.dashboard() ?: error("$context: brak dashboardu przy aktywnym ${active?.srv}")
                        assertEquals("$context: dashboard != aktywny profil", active?.id, state.profile?.id)
                        assertEquals("$context: srv", active?.srv, state.profile?.srv)

                        val info = state.info
                        if (info != null) {
                            assertEquals("$context: dane innego serwera", active?.srv, info.serverId)
                            assertEquals("$context: nazwa", world.infoFor(active!!).serverName, info.serverName)
                            assertEquals("$context: RAM", world.infoFor(active).ramMb, info.ramMb)
                        }
                        state.stats?.ram?.totalMb?.let {
                            assertEquals("$context: stats innego serwera", world.statsFor(active!!).ram?.totalMb, it)
                        }

                        // Z nie ma klucza â€” dashboard musi pokazaÄ‡ dialog, a nie dane.
                        if (active?.id == z.id) {
                            assertNotNull("$context: brak dialogu dla Z", state.apiKeyDialog)
                            assertNull("$context: Z nie moĹĽe mieÄ‡ danych", state.info)
                        } else {
                            assertNull("$context: nieoczekiwany dialog", state.apiKeyDialog)
                        }
                    }

                    world.apiCalls.forEach { call ->
                        val expected = when (call.srv) {
                            x.srv -> keyX
                            y.srv -> keyY
                            else -> null
                        }
                        assertEquals("$context: zĹ‚y klucz dla ${call.srv}", expected, call.key)
                    }
                }
            } finally {
                world.cancel()
            }
        }
    }

    // ------------------------------------------------------------ Ĺ›wiat testowy

    private fun TestScope.newWorld(): World {
        val profiles = FakeProfileRepository()
        profiles.setProfiles(listOf(x, y, z))
        profiles.keys[x.id] = keyX
        profiles.keys[y.id] = keyY
        profiles.setActive(x)

        val servers = FakeServerRepository()
        val world = World(testScope = this, profiles = profiles, servers = servers)
        world.configure()
        world.start()
        return world
    }

    private inner class World(
        private val testScope: TestScope,
        val profiles: FakeProfileRepository,
        val servers: FakeServerRepository,
    ) {
        private val infos = mutableMapOf(
            x.srv to ServerInfo(x.srv, serverName = "Xavier", ramMb = 256, diskGb = 20),
            y.srv to ServerInfo(y.srv, serverName = "Ypsylon", ramMb = 4096, diskGb = 40),
            z.srv to ServerInfo(z.srv, serverName = "Zulu", ramMb = 1280, diskGb = 15),
        )
        private val stats = mutableMapOf(
            x.srv to ServerStats(ram = RamUsage(totalMb = 256, usedMb = 56, availableMb = 200), uptime = UptimeInfo(raw = "up 256 min", uptimeText = "256 min")),
            y.srv to ServerStats(ram = RamUsage(totalMb = 4096, usedMb = 1096, availableMb = 3000), uptime = UptimeInfo(raw = "up 4096 min", uptimeText = "4096 min")),
            z.srv to ServerStats(ram = RamUsage(totalMb = 1280, usedMb = 280, availableMb = 1000), uptime = UptimeInfo(raw = "up 1280 min", uptimeText = "1280 min")),
        )
        private val logs = mutableMapOf(
            x.srv to listOf(LogEntry("x-1", "x-log", null, null, null)),
            y.srv to listOf(LogEntry("y-1", "y-log", null, null, null)),
            z.srv to listOf(LogEntry("z-1", "z-log", null, null, null)),
        )

        private val gatedInfo = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<ServerInfo>>>>()
        private val gatedStats = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<ServerStats>>>>()
        private val gatedLogs = mutableMapOf<String, ArrayDeque<CompletableDeferred<ApiResult<List<LogEntry>>>>>()

        private val opened = mutableListOf<Long>()
        private val dashboards = mutableListOf<DashboardViewModel>()
        /** Profil aktywny w chwili utworzenia dashboardu â€” dashboard nie moĹĽe startowaÄ‡ â€žz poprzednimâ€ť. */
        private val createdAtActive = mutableMapOf<DashboardViewModel, Long?>()
        private var route: Route = Route.SERVERS
        private lateinit var serversVm: ServersViewModel

        fun infoFor(profile: ServerProfile): ServerInfo = infos.getValue(profile.srv)
        fun statsFor(profile: ServerProfile): ServerStats = stats.getValue(profile.srv)
        fun logsFor(profile: ServerProfile): List<LogEntry> = logs.getValue(profile.srv)

        val apiCalls get() = servers.calls
        val navigatedProfileIds get() = opened.toList()

        fun configure() {
            servers.infoHandler = { srv, key ->
                checkKey(srv, key)
                gatedInfo[srv]?.removeFirstOrNull()?.await()
                    ?: ApiResult.Success(infos.getValue(srv))
            }
            servers.statsHandler = { srv, key ->
                checkKey(srv, key)
                gatedStats[srv]?.removeFirstOrNull()?.await()
                    ?: ApiResult.Success(stats.getValue(srv))
            }
            servers.logHandler = { srv, key ->
                checkKey(srv, key)
                gatedLogs[srv]?.removeFirstOrNull()?.await()
                    ?: ApiResult.Success(logs.getValue(srv))
            }
        }

        private fun checkKey(srv: String, key: String) {
            val expected = when (srv) {
                x.srv -> keyX
                y.srv -> keyY
                else -> null
            }
            check(expected != null && key == expected) {
                "API $srv wywoĹ‚ane kluczem innego profilu"
            }
        }

        fun gateInfo(profile: ServerProfile): CompletableDeferred<ApiResult<ServerInfo>> =
            CompletableDeferred<ApiResult<ServerInfo>>().also {
                gatedInfo.getOrPut(profile.srv) { ArrayDeque() }.addLast(it)
            }

        fun gateStats(profile: ServerProfile): CompletableDeferred<ApiResult<ServerStats>> =
            CompletableDeferred<ApiResult<ServerStats>>().also {
                gatedStats.getOrPut(profile.srv) { ArrayDeque() }.addLast(it)
            }

        fun gateLogs(profile: ServerProfile): CompletableDeferred<ApiResult<List<LogEntry>>> =
            CompletableDeferred<ApiResult<List<LogEntry>>>().also {
                gatedLogs.getOrPut(profile.srv) { ArrayDeque() }.addLast(it)
            }

        fun start() {
            serversVm = ServersViewModel(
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
        }

        fun click(profile: ServerProfile) {
            check(route == Route.SERVERS) { "Klik tylko z listy" }
            serversVm.activate(profile.id) {
                route = Route.DASHBOARD
                opened += profile.id
                val vm = createDashboard()
                createdAtActive[vm] = profiles.activeNow()?.id
                dashboards += vm
            }
        }

        suspend fun switchActive(profile: ServerProfile) {
            // Symulacja deep-linku z widgetu: zmiana aktywnego profilu bez klikniÄ™cia w listÄ™.
            profiles.setActive(profile.id)
        }

        fun back() {
            route = Route.SERVERS
            dashboards.lastOrNull()?.viewModelScope?.cancel()
            dashboards.clear()
        }

        fun dashboardVm(): DashboardViewModel? = dashboards.lastOrNull()
        fun dashboard(): DashboardUiState? = dashboards.lastOrNull()?.state?.value
        val isOnList: Boolean get() = route == Route.SERVERS

        fun settle() {
            repeat(3) { testScope.runCurrent() }
        }

        fun assertDashboardIdentity(profile: ServerProfile, verifyCreation: Boolean = true) {
            val vm = dashboards.lastOrNull() ?: error("Brak dashboardu (oczekiwano ${profile.srv})")
            val state = vm.state.value
            if (verifyCreation) {
                assertEquals(
                    "Dashboard wystartowaĹ‚ z innym profilem niĹĽ klikniÄ™ty",
                    profile.id,
                    createdAtActive[vm],
                )
            }
            assertEquals("Aktywny profil", profile.id, state.profile?.id)
            assertEquals("server_id", profile.srv, state.profile?.srv)
            assertEquals("profileId w stanie", profile.id, state.profile?.id)
        }

        fun assertDashboardIs(profile: ServerProfile, verifyCreation: Boolean = true) {
            assertTrue("Ekran nie jest dashboardem", route == Route.DASHBOARD)
            assertDashboardIdentity(profile, verifyCreation)
            val state = dashboard()!!

            if (profile.id == z.id) {
                val dialog = state.apiKeyDialog
                assertNotNull("Z nie ma klucza â€” musi byÄ‡ okno", dialog)
                assertEquals(z.srv, dialog?.srv)
                assertNull("Z nie moĹĽe mieÄ‡ danych", state.info)
                assertFalse("Z nie moĹĽe byÄ‡ w Ĺ‚adowaniu", state.loading)
                return
            }

            assertNull("Nieoczekiwany dialog klucza dla ${profile.srv}", state.apiKeyDialog)
            val expectedInfo = infoFor(profile)
            assertEquals("Nazwa", expectedInfo.serverName, state.info?.serverName)
            assertEquals("server_id z API", profile.srv, state.info?.serverId)
            assertEquals("RAM", expectedInfo.ramMb, state.info?.ramMb)
            assertEquals("Dysk", expectedInfo.diskGb, state.info?.diskGb)
            assertEquals("Statystyki", statsFor(profile).ram?.totalMb, state.stats?.ram?.totalMb)
            assertFalse("Dashboard nie moĹĽe wisieÄ‡ w Ĺ‚adowaniu", state.loading)
        }

        fun cancel() {
            dashboards.forEach { it.viewModelScope.cancel() }
            dashboards.clear()
            if (::serversVm.isInitialized) serversVm.viewModelScope.cancel()
        }

        private fun createDashboard(): DashboardViewModel {
            val vm = DashboardViewModel(
                context = context,
                profileRepository = profiles,
                serverRepository = servers,
                statusStore = statusStore,
                settingsRepository = settings,
                modeStore = modeStore,
                configStore = configStore,
                sectionCache = sectionCache,
                amfetaminaStore = amfetaminaStore,
                amfetaminaNotifier = notifier,
                infoUseCase = LoadInfoUseCase(servers),
                statsUseCase = LoadStatsUseCase(servers),
                logsUseCase = LoadLogsUseCase(servers),
                activateUseCase = ActivateAmfetaminaUseCase(servers, amfetaminaStore),
                restartUseCase = RestartServerUseCase(servers),
                databasesUseCase = LoadDatabasesUseCase(servers),
            )
            return vm
        }
    }

    private enum class Route { SERVERS, DASHBOARD }
}

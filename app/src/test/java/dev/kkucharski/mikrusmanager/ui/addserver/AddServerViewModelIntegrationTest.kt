package dev.kkucharski.mikrusmanager.ui.addserver

import android.content.Context
import androidx.lifecycle.viewModelScope
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.testing.FakeProfileRepository
import dev.kkucharski.mikrusmanager.testing.FakeServerRepository
import dev.kkucharski.mikrusmanager.worker.StatusWork
import dev.kkucharski.mikrusmanager.ui.servers.serverCardTitle
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Testy importu serwerów z konta ([AddServerViewModel.addAllFromAccount]).
 *
 * Polityka bez zmian: istniejące `srv` nie są dodawane ponownie, klucze istniejących profili
 * nie są nadpisywane, a ręczne dodanie drugiego profilu dla tego samego `srv` jest dozwolone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddServerViewModelIntegrationTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var context: Context
    private lateinit var profiles: FakeProfileRepository
    private lateinit var servers: FakeServerRepository
    private lateinit var statusRepository: StatusRepository
    private lateinit var viewModel: AddServerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = mockk(relaxed = true)
        every { context.applicationContext } returns context
        every { context.getString(any()) } returns "error"

        profiles = FakeProfileRepository()
        servers = FakeServerRepository()
        statusRepository = mockk(relaxed = true)

        mockkObject(StatusWork)
        every { StatusWork.refreshNow(any()) } just Runs
    }

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun `import pomija istniejace srv i nie nadpisuje kluczy`() = runTest(dispatcher) {
        val existing = ServerProfile(1, "srv1", "stary")
        profiles.setProfiles(listOf(existing))
        profiles.setActive(existing)
        profiles.keys[1] = "OLD-KEY"

        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv, serverName = "nowy")) }
        servers.listHandler = { _, _ ->
            ApiResult.Success(
                listOf(
                    ServerInfo("srv1", serverName = "stary"),
                    ServerInfo("srv2", serverName = "nowy"),
                    ServerInfo("srv3", serverName = "trzeci"),
                ),
            )
        }

        viewModel = createViewModel()
        viewModel.onSrv("srv2")
        viewModel.onApiKey("KEY-2")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        // srv1 już istnieje -> brak ponownego dodania.
        assertEquals(listOf("srv2", "srv3"), profiles.addCalls.map { it.first })
        // Klucz tylko dla przetestowanego serwera; reszta czeka na własny klucz.
        assertEquals("KEY-2", profiles.addCalls.first { it.first == "srv2" }.second)
        assertEquals("", profiles.addCalls.first { it.first == "srv3" }.second)
        // Stary klucz i profil nietknięte.
        assertEquals("OLD-KEY", profiles.keys[1])
        assertEquals(1, profiles.profilesNow().count { it.srv == "srv1" })
        // Aktywny = nowo dodany profil wybranego srv.
        val added = profiles.profilesNow().first { it.srv == "srv2" }
        assertEquals(added.id, profiles.activeNow()?.id)
        assertTrue(viewModel.state.value.saved)
    }

    @Test
    fun `import bez nowych profili nie wybiera losowo aktywnego`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srv1", "A")
        val b = ServerProfile(2, "srv1", "B")
        profiles.setProfiles(listOf(a, b))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        profiles.keys[2] = "KEY-B"

        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ -> ApiResult.Success(listOf(ServerInfo("srv1"))) }

        viewModel = createViewModel()
        viewModel.onSrv("srv1")
        viewModel.onApiKey("KEY-A")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        // Nic nie dodano, a dopasowanie nie jest jednoznaczne -> aktywny profil bez zmian.
        assertTrue(profiles.addCalls.isEmpty())
        assertEquals(1L, profiles.activeNow()?.id)
        assertEquals("KEY-B", profiles.keys[2])
    }

    @Test
    fun `reczne dodanie drugiego profilu dla tego samego srv jest dozwolone`() = runTest(dispatcher) {
        val existing = ServerProfile(1, "srv1", "stary")
        profiles.setProfiles(listOf(existing))
        profiles.setActive(existing)
        profiles.keys[1] = "OLD-KEY"

        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv, serverName = "drugi")) }

        viewModel = createViewModel()
        viewModel.onSrv("srv1")
        viewModel.onApiKey("NEW-KEY")
        viewModel.testConnection()
        runCurrent()
        viewModel.save()
        runCurrent()

        val sameSrv = profiles.profilesNow().filter { it.srv == "srv1" }
        assertEquals(2, sameSrv.size)
        assertEquals("OLD-KEY", profiles.keys[1])
        assertEquals("NEW-KEY", profiles.keys[2])
        assertTrue(viewModel.state.value.saved)
    }

    // ------------------------------------------- import wszystkich serwerów konta (P2-2)

    private val accountSample = listOf(
        ServerInfo("f3742", serverName = null, expires = "2027-01-06 19:03:19", ramMb = 256, diskGb = 10),
        ServerInfo("patryk102", serverName = "TestVPS", expires = "2027-10-13 00:00:00", ramMb = 4096, diskGb = 40),
        ServerInfo("xavier657", serverName = null, expires = "2029-01-06 21:33:08", ramMb = 1280, diskGb = 15),
    )

    @Test
    fun `import dodaje wszystkie serwery konta z metadanymi`() = runTest(dispatcher) {
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv, serverName = "TestVPS")) }
        servers.listHandler = { _, _ -> ApiResult.Success(accountSample) }

        viewModel = createViewModel()
        viewModel.onSrv("patryk102")
        viewModel.onApiKey("KEY-P")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        val bySrv = profiles.profilesNow().associateBy { it.srv }
        assertEquals(setOf("f3742", "patryk102", "xavier657"), bySrv.keys)
        assertEquals("TestVPS", bySrv.getValue("patryk102").alias)
        assertNull("Brak nazwy w API — alias zostaje pusty (tytuł = srv)", bySrv.getValue("f3742").alias)
        assertEquals("2027-01-06 19:03:19", bySrv.getValue("f3742").expires)
        assertEquals(256, bySrv.getValue("f3742").ramMb)
        assertEquals(10, bySrv.getValue("f3742").diskGb)
        assertEquals(1280, bySrv.getValue("xavier657").ramMb)
        assertEquals(15, bySrv.getValue("xavier657").diskGb)
        // Klucz tylko dla przetestowanego serwera.
        assertEquals("KEY-P", profiles.keys[bySrv.getValue("patryk102").id])
        assertTrue(profiles.keys[bySrv.getValue("f3742").id].isNullOrBlank())
        assertTrue(viewModel.state.value.saved)
    }

    @Test
    fun `serwer bez nazwy ma srv jako tytul`() = runTest(dispatcher) {
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ -> ApiResult.Success(listOf(ServerInfo("f3742", serverName = null))) }

        viewModel = createViewModel()
        viewModel.onSrv("f3742")
        viewModel.onApiKey("KEY-F")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        val profile = profiles.profilesNow().single { it.srv == "f3742" }
        assertNull(profile.alias)
        assertEquals("f3742", serverCardTitle(profile, duplicateSrv = false))
    }

    @Test
    fun `import bez klucza nie pobiera danych dashboardu`() = runTest(dispatcher) {
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ -> ApiResult.Success(accountSample) }

        viewModel = createViewModel()
        viewModel.onSrv("patryk102")
        viewModel.onApiKey("KEY-P")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        // Tylko `ping` i `/serwery` — bez `/info` i `/stats` dla serwerów bez klucza.
        assertTrue(servers.calls.none { it.endpoint == "info" || it.endpoint == "stats" })
        val f3742 = profiles.profilesNow().single { it.srv == "f3742" }
        assertTrue(profiles.keys[f3742.id].isNullOrBlank())
        assertEquals(256, f3742.ramMb)
    }

    @Test
    fun `import zachowuje istniejacy profil i jego klucz oraz odswieza metadane`() = runTest(dispatcher) {
        val existing = ServerProfile(7, "srv1", "Moja nazwa")
        profiles.setProfiles(listOf(existing))
        profiles.setActive(existing)
        profiles.keys[7] = "OLD-KEY"

        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ ->
            ApiResult.Success(
                listOf(
                    ServerInfo("srv1", serverName = "API", expires = "2027-01-01 00:00:00", ramMb = 512, diskGb = 20),
                    ServerInfo("srv2", serverName = "Nowy", expires = "2028-02-02 00:00:00", ramMb = 1024, diskGb = 30),
                ),
            )
        }

        viewModel = createViewModel()
        viewModel.onSrv("srv2")
        viewModel.onApiKey("KEY-2")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        val updated = profiles.profilesNow().first { it.srv == "srv1" }
        assertEquals("profileId zachowany", 7L, updated.id)
        assertEquals("Lokalna nazwa nie jest nadpisywana", "Moja nazwa", updated.alias)
        assertEquals("2027-01-01 00:00:00", updated.expires)
        assertEquals(512, updated.ramMb)
        assertEquals(20, updated.diskGb)
        assertEquals("OLD-KEY", profiles.keys[7])
        assertEquals(1, profiles.profilesNow().count { it.srv == "srv1" })

        val srv2 = profiles.profilesNow().single { it.srv == "srv2" }
        assertEquals("KEY-2", profiles.keys[srv2.id])
        assertEquals("Nowy", srv2.alias)
        assertEquals(1024, srv2.ramMb)
    }

    @Test
    fun `ponowny import nie tworzy duplikatow`() = runTest(dispatcher) {
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ -> ApiResult.Success(accountSample) }

        viewModel = createViewModel()
        viewModel.onSrv("patryk102")
        viewModel.onApiKey("KEY-P")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()
        // Drugie uruchomienie (np. po powrocie na ekran) musi być idempotentne.
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        assertEquals(3, profiles.profilesNow().size)
        val patryk = profiles.profilesNow().single { it.srv == "patryk102" }
        assertEquals("KEY-P", profiles.keys[patryk.id])
        assertEquals(4096, patryk.ramMb)
    }

    @Test
    fun `zmiana aktywnego profilu podczas importu nie miesza kluczy`() = runTest(dispatcher) {
        val a = ServerProfile(1, "srvA", "A")
        profiles.setProfiles(listOf(a))
        profiles.setActive(a)
        profiles.keys[1] = "KEY-A"
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ ->
            ApiResult.Success(listOf(ServerInfo("srvA"), ServerInfo("srvB"), ServerInfo("srvC")))
        }
        // W trakcie importu użytkownik przełącza aktywny profil.
        profiles.beforeAddProfile = { srv -> if (srv == "srvC") profiles.setActive(a) }

        viewModel = createViewModel()
        viewModel.onSrv("srvB")
        viewModel.onApiKey("KEY-B")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        val b = profiles.profilesNow().single { it.srv == "srvB" }
        assertEquals("KEY-B", profiles.keys[b.id])
        assertTrue(profiles.keys[profiles.profilesNow().single { it.srv == "srvC" }.id].isNullOrBlank())
        assertEquals("KEY-A", profiles.keys[1])
        assertEquals("Aktywny = przetestowany serwer", b.id, profiles.activeNow()?.id)
    }

    @Test
    fun `nieprawidlowy rekord nie przerywa importu`() = runTest(dispatcher) {
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ ->
            ApiResult.Success(
                listOf(
                    ServerInfo(""), // brak identyfikatora — pomijany
                    ServerInfo("srv2", serverName = null, expires = null, ramMb = null, diskGb = null),
                    ServerInfo("srv3", serverName = "Trzeci", expires = "2027-01-01 00:00:00"),
                ),
            )
        }

        viewModel = createViewModel()
        viewModel.onSrv("srv2")
        viewModel.onApiKey("KEY-2")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        assertEquals(setOf("srv2", "srv3"), profiles.profilesNow().map { it.srv }.toSet())
        assertTrue(profiles.profilesNow().none { it.srv.isEmpty() })
        assertNull(profiles.profilesNow().single { it.srv == "srv2" }.expires)
        assertTrue(viewModel.state.value.saved)
    }

    @Test
    fun `import bez poprawnych rekordow pokazuje blad`() = runTest(dispatcher) {
        servers.pingHandler = { srv, _ -> ApiResult.Success(ServerInfo(srv)) }
        servers.listHandler = { _, _ -> ApiResult.Success(listOf(ServerInfo(""))) }

        viewModel = createViewModel()
        viewModel.onSrv("srv1")
        viewModel.onApiKey("KEY-1")
        viewModel.testConnection()
        runCurrent()
        viewModel.addAllFromAccount()
        runCurrent()

        assertTrue(profiles.profilesNow().isEmpty())
        assertTrue("Brak sukcesu przy zerowym imporcie", !viewModel.state.value.saved)
        assertEquals("error", viewModel.state.value.error) // mock kontekstu zwraca "error"
    }

    private fun createViewModel(): AddServerViewModel =
        AddServerViewModel(context, servers, profiles, statusRepository)
}

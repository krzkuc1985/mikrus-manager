package dev.kkucharski.mikrusmanager

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.CloudService
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.repository.AmfetaminaStateStore
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.domain.usecase.ActivateAmfetaminaUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadDatabasesUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadInfoUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadLogsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadStatsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.RestartServerUseCase

private data class ApiCall(val endpoint: String, val srv: String, val key: String)

private class RecordingServerRepository : ServerRepository {
    val calls = mutableListOf<ApiCall>()

    private fun record(endpoint: String, srv: String, key: String) {
        calls += ApiCall(endpoint, srv, key)
    }

    override fun cached(srv: String, apiKey: String): ServerDataSnapshot? = null

    override suspend fun ping(srv: String, apiKey: String): ApiResult<ServerInfo> {
        record("ping", srv, apiKey)
        return ApiResult.Success(ServerInfo(serverId = srv))
    }

    override suspend fun getInfoWithKey(srv: String, apiKey: String): ApiResult<ServerInfo> {
        record("info", srv, apiKey)
        return ApiResult.Success(ServerInfo(serverId = srv))
    }

    override suspend fun listServersWithKey(srv: String, apiKey: String): ApiResult<List<ServerInfo>> {
        record("servers", srv, apiKey)
        return ApiResult.Success(emptyList())
    }

    override suspend fun getStatsWithKey(srv: String, apiKey: String): ApiResult<ServerStats> {
        record("stats", srv, apiKey)
        return ApiResult.Success(ServerStats())
    }

    override suspend fun getPortsWithKey(srv: String, apiKey: String): ApiResult<List<Int>> {
        record("ports", srv, apiKey)
        return ApiResult.Success(emptyList())
    }

    override suspend fun getDomainsWithKey(srv: String, apiKey: String): ApiResult<List<String>> {
        record("domains", srv, apiKey)
        return ApiResult.Success(emptyList())
    }

    override suspend fun getCloudWithKey(srv: String, apiKey: String): ApiResult<List<CloudService>> {
        record("cloud", srv, apiKey)
        return ApiResult.Success(emptyList())
    }

    override suspend fun getLogsWithKey(srv: String, apiKey: String): ApiResult<List<LogEntry>> {
        record("logs", srv, apiKey)
        return ApiResult.Success(emptyList())
    }

    override suspend fun getDatabasesWithKey(
        srv: String,
        apiKey: String,
    ): ApiResult<List<DatabaseCredential>> {
        record("databases", srv, apiKey)
        return ApiResult.Success(emptyList())
    }

    override suspend fun restartWithKey(srv: String, apiKey: String): ApiResult<String> {
        record("restart", srv, apiKey)
        return ApiResult.Success("ok")
    }

    override suspend fun amfetaminaWithKey(srv: String, apiKey: String): ApiResult<String> {
        record("amfetamina", srv, apiKey)
        return ApiResult.Success("ok")
    }

    override suspend fun getWidgetSnapshot(
        srv: String,
        apiKey: String,
        knownName: String?,
        knownPro: Boolean?,
        knownBaseRam: Int?,
    ): ApiResult<WidgetSnapshot> {
        record("widget", srv, apiKey)
        return ApiResult.Success(WidgetSnapshot(name = srv))
    }
}

private class RecordingAmfetaminaStore : AmfetaminaStateStore {
    override val changes: StateFlow<Long> = MutableStateFlow(0L)
    override fun lastActivationMs(srv: String): Long? = null
    override fun setLastActivationMs(srv: String, ms: Long) = Unit
    override fun setOptimisticActivation(srv: String, startMs: Long, cooldownMs: Long) = Unit
    override fun clearOptimistic(srv: String) = Unit
    override fun optimisticStatus(srv: String, now: Long): AmfetaminaStatus? = null
    override fun isOptimisticFresh(srv: String, now: Long): Boolean = false
    override fun effectiveStatus(
        api: AmfetaminaStatus?,
        srv: String,
        now: Long,
    ): AmfetaminaStatus? = api
    override fun displayState(
        api: WidgetAmfetaminaState,
        srv: String,
        now: Long,
    ): WidgetAmfetaminaState = api
}

class DashboardApiKeyRoutingTest {

    @Test
    fun `wszystkie use case dashboardu przekazuja wlasciwy klucz`() = runBlocking {
        val repo = RecordingServerRepository()
        val state = RecordingAmfetaminaStore()

        LoadInfoUseCase(repo)("srvA", "KEY-A")
        LoadStatsUseCase(repo)("srvA", "KEY-A")
        LoadLogsUseCase(repo)("srvA", "KEY-A")
        LoadDatabasesUseCase(repo)("srvA", "KEY-A")
        RestartServerUseCase(repo)("srvA", "KEY-A")
        ActivateAmfetaminaUseCase(repo, state)("srvA", isPro = false, apiKey = "KEY-A")

        assertEquals(
            setOf("info", "stats", "logs", "databases", "restart", "amfetamina"),
            repo.calls.map { it.endpoint }.toSet(),
        )
        assertTrue(repo.calls.all { it.srv == "srvA" && it.key == "KEY-A" })
    }

    @Test
    fun `dwa profile nie mieszaja kluczy`() = runBlocking {
        val repo = RecordingServerRepository()

        LoadInfoUseCase(repo)("srvA", "KEY-A")
        LoadInfoUseCase(repo)("srvB", "KEY-B")
        LoadStatsUseCase(repo)("srvB", "KEY-B")

        assertTrue(repo.calls.contains(ApiCall("info", "srvA", "KEY-A")))
        assertTrue(repo.calls.contains(ApiCall("info", "srvB", "KEY-B")))
        assertTrue(repo.calls.none { it.srv == "srvA" && it.key == "KEY-B" })
        assertTrue(repo.calls.none { it.srv == "srvB" && it.key == "KEY-A" })
    }

    @Test
    fun `sekcje dashboardu maja warianty z kluczem`() = runBlocking {
        val repo = RecordingServerRepository()

        repo.getPortsWithKey("srvA", "KEY-A")
        repo.getDomainsWithKey("srvA", "KEY-A")
        repo.getCloudWithKey("srvA", "KEY-A")

        assertEquals(listOf("ports", "domains", "cloud"), repo.calls.map { it.endpoint })
        assertTrue(repo.calls.all { it.key == "KEY-A" })
    }

    @Test
    fun `brak klucza nie uruchamia zadnego zapytania`() = runBlocking {
        val repo = RecordingServerRepository()
        val state = RecordingAmfetaminaStore()

        try {
            ActivateAmfetaminaUseCase(repo, state)("srvA", isPro = false, apiKey = " ")
            throw AssertionError("Oczekiwano IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // oczekiwane
        }

        assertTrue(repo.calls.isEmpty())
    }
}

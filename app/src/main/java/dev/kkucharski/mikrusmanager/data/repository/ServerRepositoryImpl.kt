package dev.kkucharski.mikrusmanager.data.repository

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.mapper.toDomain
import dev.kkucharski.mikrusmanager.data.parser.CloudParser
import dev.kkucharski.mikrusmanager.data.parser.DbCredentialsParser
import dev.kkucharski.mikrusmanager.data.parser.StatsParser
import dev.kkucharski.mikrusmanager.data.remote.NetworkFactory
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.StatsDto
import dev.kkucharski.mikrusmanager.data.remote.mapSuccess
import dev.kkucharski.mikrusmanager.data.remote.rejectErrorBody
import dev.kkucharski.mikrusmanager.data.remote.safeApiCall
import dev.kkucharski.mikrusmanager.data.remote.safeRawCall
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
import dev.kkucharski.mikrusmanager.domain.model.toWidgetState
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint

/**
 * Repozytorium API z **wspólną bazą** `ServerDataStore`.
 *
 * Każdy odczyt `/info` i `/stats` najpierw zagląda do wspólnej bazy (60 s). Trafienie nie wykonuje
 * żadnego zapytania — nawet do `ApiCache` — więc dane pobrane przed chwilą przez widget są od razu
 * dostępne na liście i w dashboardzie (i odwrotnie). Po pobraniu wynik ląduje w bazie.
 *
 * `Mutex` per endpoint+serwer zapewnia single-flight: widget i dashboard nie pobiorą tego samego
 * równolegle.
 *
 * Cache jest **współdzielony tylko dla tego samego klucza API**: każda sekcja jest zapisywana
 * z odciskiem klucza, a `cached`/`freshInfo`/`freshStats` zwracają wyłącznie sekcje zgodne
 * z odciskiem klucza przekazanego przez wywołującego.
 */
class ServerRepositoryImpl(
    private val network: NetworkFactory,
    private val dataStore: ServerDataStore,
) : ServerRepository {

    private val locks = ConcurrentHashMap<String, Mutex>()

    override fun cached(srv: String, apiKey: String): ServerDataSnapshot? {
        // Izolacja profili: sekcje zapisane innym kluczem nie są zwracane.
        val fingerprint = ApiKeyFingerprint.of(apiKey) ?: return null
        val data = dataStore.get(srv) ?: return null
        val info = data.infoFor(fingerprint)
        val summary = data.summaryFor(fingerprint)
        val stats = data.statsFor(fingerprint)
        if (info == null && summary == null && stats == null) return null
        return ServerDataSnapshot(
            info = info?.toDomain(),
            summary = summary?.toDomain(),
            stats = stats?.let(::parseStats),
            // Znaczniki czasu tylko dla sekcji, które faktycznie pochodzą z tego klucza.
            infoAt = if (info != null) data.infoAt else 0L,
            summaryAt = if (summary != null) data.summaryAt else 0L,
            statsAt = if (stats != null) data.statsAt else 0L,
        )
    }

    override suspend fun ping(srv: String, apiKey: String): ApiResult<ServerInfo> =
        safeApiCall { network.createFor(apiKey).info(srv) }.mapSuccess { it.toDomain() }

    override suspend fun getInfoWithKey(srv: String, apiKey: String): ApiResult<ServerInfo> {
        val fingerprint = ApiKeyFingerprint.of(apiKey) ?: return ApiResult.Unexpected("")
        return loadInfo(srv, fingerprint) { network.createFor(apiKey).info(srv) }
    }

    override suspend fun listServersWithKey(srv: String, apiKey: String): ApiResult<List<ServerInfo>> {
        val fingerprint = ApiKeyFingerprint.of(apiKey) ?: return ApiResult.Unexpected("")
        val result = safeApiCall { network.createFor(apiKey).servers(srv) }
        if (result is ApiResult.Success) {
            result.data.forEach { dataStore.putSummary(it.serverId, it, fingerprint) }
        }
        return result.mapSuccess { list -> list.map { it.toDomain() } }
    }

    override suspend fun getStatsWithKey(srv: String, apiKey: String): ApiResult<ServerStats> {
        val fingerprint = ApiKeyFingerprint.of(apiKey) ?: return ApiResult.Unexpected("")
        return loadStats(srv, fingerprint) { network.createFor(apiKey).stats(srv) }
    }

    override suspend fun getLogsWithKey(srv: String, apiKey: String): ApiResult<List<LogEntry>> =
        safeApiCall { network.createFor(apiKey).logs(srv) }.mapSuccess { list -> list.map { it.toDomain() } }

    override suspend fun getPortsWithKey(srv: String, apiKey: String): ApiResult<List<Int>> =
        safeApiCall { network.createFor(apiKey).ports(srv) }

    override suspend fun getDomainsWithKey(srv: String, apiKey: String): ApiResult<List<String>> =
        safeApiCall { network.createFor(apiKey).domain(srv) }.mapSuccess { list ->
            list.mapNotNull { it.name?.takeIf { name -> name.isNotBlank() } }
        }

    override suspend fun getCloudWithKey(srv: String, apiKey: String): ApiResult<List<CloudService>> =
        safeRawCall { network.createFor(apiKey).cloud(srv) }.mapSuccess { CloudParser.parse(it) }

    override suspend fun getDatabasesWithKey(srv: String, apiKey: String): ApiResult<List<DatabaseCredential>> =
        safeApiCall { network.createFor(apiKey).databases(srv) }.mapSuccess { DbCredentialsParser.parse(it) }

    override suspend fun restartWithKey(srv: String, apiKey: String): ApiResult<String> =
        safeRawCall { network.createFor(apiKey).restart(srv) }.rejectErrorBody()
            .also { invalidateOnSuccess(srv, it) }

    override suspend fun amfetaminaWithKey(srv: String, apiKey: String): ApiResult<String> =
        safeRawCall { network.createFor(apiKey).amfetamina(srv) }.rejectErrorBody()
            .also { invalidateOnSuccess(srv, it) }

    override suspend fun getWidgetSnapshot(
        srv: String,
        apiKey: String,
        knownName: String?,
        knownPro: Boolean?,
        knownBaseRam: Int?,
    ): ApiResult<WidgetSnapshot> {
        // Oba odczyty idą przez wspólną bazę: jeśli widget/lista/dashboard pobrały je <60 s temu,
        // nie ma tu żadnego zapytania do API.
        val stats = getStatsWithKey(srv, apiKey)
        if (stats !is ApiResult.Success) {
            return when (stats) {
                is ApiResult.HttpError -> stats
                is ApiResult.NetworkError -> stats
                is ApiResult.Unexpected -> stats
                is ApiResult.Success -> ApiResult.Unexpected("unreachable")
            }
        }
        val parsed = stats.data
        val infoData = (getInfoWithKey(srv, apiKey) as? ApiResult.Success)?.data

        val name = infoData?.serverName?.takeIf { it.isNotBlank() }
            ?: knownName?.takeIf { it.isNotBlank() }
            ?: srv
        val isPro = infoData?.isPro ?: knownPro ?: false
        val baseRam = infoData?.ramMb ?: knownBaseRam

        val nowMs = System.currentTimeMillis()
        // Stan amfetaminy wprost z `/info` (bez logów i bez zgadywania PRO).
        val amfStatus = infoData?.amfetamina?.at(nowMs)
        val amfetaminaState = amfStatus?.toWidgetState() ?: WidgetAmfetaminaState.READY
        val amfetaminaRemainingSec = when (amfetaminaState) {
            WidgetAmfetaminaState.ACTIVE ->
                amfStatus?.activeUntilEpochMs?.let { ((it - nowMs) / 1000L).toInt().coerceAtLeast(0) }
            WidgetAmfetaminaState.COOLDOWN ->
                amfStatus?.nextAvailableEpochMs?.let { ((it - nowMs) / 1000L).toInt().coerceAtLeast(0) }
            WidgetAmfetaminaState.READY -> null
        }
        val amfetaminaTotalSec = when (amfetaminaState) {
            WidgetAmfetaminaState.ACTIVE -> (AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt()
            WidgetAmfetaminaState.COOLDOWN -> (amfStatus?.cooldownHours ?: 6) * 3600
            WidgetAmfetaminaState.READY -> null
        }

        val gib = 1024.0 * 1024.0 * 1024.0
        // „Aktualizacja” = czas pobrania danych, a nie moment rysowania (dane mogą mieć do 60 s).
        val dataAt = cached(srv, apiKey)?.dataAt ?: nowMs
        return ApiResult.Success(
            WidgetSnapshot(
                name = name,
                ramPercent = parsed.ram?.usedPercent,
                ramUsedMb = parsed.ram?.usedMb,
                ramTotalMb = parsed.ram?.totalMb,
                diskPercent = parsed.disk?.usedPercent,
                diskUsedGb = parsed.disk?.usedBytes?.let { it / gib },
                diskTotalGb = parsed.disk?.totalBytes?.let { it / gib },
                storagePercent = parsed.storage?.usedPercent,
                storageUsedGb = parsed.storage?.usedBytes?.let { it / gib },
                storageTotalGb = parsed.storage?.totalBytes?.let { it / gib },
                load1 = parsed.uptime?.load1,
                load5 = parsed.uptime?.load5,
                load15 = parsed.uptime?.load15,
                amfetaminaState = amfetaminaState,
                amfetaminaRemainingSec = amfetaminaRemainingSec,
                amfetaminaTotalSec = amfetaminaTotalSec,
                amfetaminaCooldownTotalSec = amfStatus?.let { it.cooldownHours * 3600 },
                amfetaminaActiveUntilMs = amfStatus?.activeUntilEpochMs,
                amfetaminaAvailableAtMs = amfStatus?.nextAvailableEpochMs,
                isPro = isPro,
                baseRamMb = baseRam,
                updatedAt = dataAt,
            ),
        )
    }

    // --- wspólna baza: odczyt przed API + zapis po pobraniu ------------------------------------

    private suspend fun loadInfo(
        srv: String,
        apiKeyFingerprint: String,
        fetch: suspend () -> Response<ServerInfoDto>,
    ): ApiResult<ServerInfo> {
        freshInfo(srv, apiKeyFingerprint)?.let { return ApiResult.Success(it) }
        return lockFor("info|$srv").withLock {
            freshInfo(srv, apiKeyFingerprint)?.let { return@withLock ApiResult.Success(it) }
            val raw = safeApiCall(fetch)
            if (raw is ApiResult.Success) {
                dataStore.putInfo(srv, raw.data, apiKeyFingerprint)
            }
            raw.mapSuccess { it.toDomain() }
        }
    }

    private suspend fun loadStats(
        srv: String,
        apiKeyFingerprint: String,
        fetch: suspend () -> Response<StatsDto>,
    ): ApiResult<ServerStats> {
        freshStats(srv, apiKeyFingerprint)?.let { return ApiResult.Success(it) }
        return lockFor("stats|$srv").withLock {
            freshStats(srv, apiKeyFingerprint)?.let { return@withLock ApiResult.Success(it) }
            val raw = safeApiCall(fetch)
            if (raw is ApiResult.Success) {
                dataStore.putStats(srv, raw.data, apiKeyFingerprint)
            }
            raw.mapSuccess(::parseStats)
        }
    }

    private fun freshInfo(srv: String, apiKeyFingerprint: String): ServerInfo? {
        val data = dataStore.get(srv) ?: return null
        if (!data.infoFreshFor(apiKeyFingerprint)) return null
        return data.infoFor(apiKeyFingerprint)?.toDomain()
    }

    private fun freshStats(srv: String, apiKeyFingerprint: String): ServerStats? {
        val data = dataStore.get(srv) ?: return null
        if (!data.statsFreshFor(apiKeyFingerprint)) return null
        return data.statsFor(apiKeyFingerprint)?.let(::parseStats)
    }

    private fun parseStats(dto: StatsDto): ServerStats =
        StatsParser.parse(dto.free, dto.df, dto.uptime, dto.ps)

    private fun lockFor(key: String): Mutex = locks.getOrPut(key) { Mutex() }

    private fun invalidateOnSuccess(srv: String, result: ApiResult<String>) {
        if (result is ApiResult.Success) dataStore.invalidate(srv)
    }
}

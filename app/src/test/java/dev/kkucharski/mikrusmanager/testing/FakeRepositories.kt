package dev.kkucharski.mikrusmanager.testing

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.AppSettings
import dev.kkucharski.mikrusmanager.domain.model.CloudService
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.repository.ImportedServer
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Jedno wywołanie API zarejestrowane przez [FakeServerRepository]. */
internal data class ApiCall(val endpoint: String, val srv: String, val key: String)

/**
 * Profil + klucz w pamięci. Duplikaty `srv` są dozwolone — tak jak w produkcyjnym repozytorium.
 * Wątki: testy używają `StandardTestDispatcher` (jednowątkowe), więc zwykłe mapy wystarczą.
 */
internal class FakeProfileRepository : ProfileRepository {

    private val profilesState = MutableStateFlow<List<ServerProfile>>(emptyList())
    private val activeState = MutableStateFlow<ServerProfile?>(null)
    private val keyChangesState = MutableStateFlow(0L)

    val keys = mutableMapOf<Long, String?>()

    /** `(srv, apiKey)` każdego wywołania `addProfile`. */
    val addCalls = mutableListOf<Pair<String, String>>()

    /** Hook przed faktycznym zapisem profilu (zawieszanie importu w testach). */
    var beforeAddProfile: (suspend (srv: String) -> Unit)? = null

    /** Hook przed sprawdzeniem aktywnego profilu w [addProfileIfActive]. */
    var beforeAddProfileIfActive: (suspend (srv: String) -> Unit)? = null

    /** Hook przed odczytem klucza — test może zgłosić wyjątek albo zawiesić odczyt. */
    var beforeGetApiKey: (suspend (profileId: Long) -> Unit)? = null

    /** Hook przed zapisem aktywnego profilu — test może opóźnić zapis albo zgłosić błąd. */
    var beforeSetActive: (suspend (profileId: Long) -> Unit)? = null

    private var nextId = 1L

    override val profiles: Flow<List<ServerProfile>> = profilesState.asStateFlow()
    override val activeProfile: Flow<ServerProfile?> = activeState.asStateFlow()
    override val keyChanges: Flow<Long> = keyChangesState.asStateFlow()

    fun setProfiles(list: List<ServerProfile>) {
        profilesState.value = list
    }

    fun setActive(profile: ServerProfile?) {
        activeState.value = profile
    }

    fun profilesNow(): List<ServerProfile> = profilesState.value

    fun activeNow(): ServerProfile? = activeState.value

    /** Symuluje zmianę/usunięcie klucza (tak jak `ProfileRepositoryImpl.setApiKey`). */
    fun changeKey(id: Long, apiKey: String?) {
        keys[id] = apiKey
        keyChangesState.value += 1L
    }

    override suspend fun addProfile(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ServerProfile {
        beforeAddProfile?.invoke(srv)
        val id = maxOf(nextId, (profilesState.value.maxOfOrNull { it.id } ?: 0L) + 1L)
        nextId = id + 1L
        val profile = ServerProfile(id, srv, alias, expires, ramMb, diskGb)
        profilesState.value = profilesState.value + profile
        keys[id] = apiKey
        keyChangesState.value += 1L
        addCalls += srv to apiKey
        return profile
    }

    override suspend fun importServer(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ImportedServer {
        val existing = profilesState.value.firstOrNull { it.srv == srv }
        if (existing == null) {
            return ImportedServer(
                profile = addProfile(srv, alias, apiKey, expires, ramMb, diskGb),
                created = true,
            )
        }
        val merged = existing.copy(
            alias = existing.alias?.takeIf { it.isNotBlank() } ?: alias,
            expires = expires ?: existing.expires,
            ramMb = ramMb ?: existing.ramMb,
            diskGb = diskGb ?: existing.diskGb,
        )
        if (merged != existing) updateProfile(merged)
        // Brakujący klucz uzupełniamy tylko wtedy, gdy go nie ma (nie nadpisujemy sekretu).
        if (apiKey.isNotBlank() && keys[existing.id].isNullOrBlank()) {
            keys[existing.id] = apiKey
            keyChangesState.value += 1L
        }
        return ImportedServer(merged, created = false)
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
        beforeAddProfileIfActive?.invoke(srv)
        val active = activeState.value ?: profilesState.value.firstOrNull()
        if (active?.id != expectedActiveProfileId) return null
        val currentKey = keys[active.id] ?: return null
        if (ApiKeyFingerprint.of(currentKey) != expectedFingerprint) return null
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
        keyChangesState.value += 1L
    }

    override suspend fun setActive(id: Long) {
        beforeSetActive?.invoke(id)
        activeState.value = profilesState.value.firstOrNull { it.id == id }
    }

    override suspend fun moveProfile(fromIndex: Int, toIndex: Int) {
        val list = profilesState.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        list.add(toIndex, list.removeAt(fromIndex))
        profilesState.value = list
    }

    override suspend fun getApiKey(id: Long): String? {
        beforeGetApiKey?.invoke(id)
        return keys[id]
    }

    override suspend fun setApiKey(id: Long, apiKey: String): Boolean {
        keys[id] = apiKey
        keyChangesState.value += 1L
        return true
    }

    override suspend fun commitProfileData(
        profileId: Long,
        apiKeyFingerprint: String,
        block: () -> Unit,
    ): ServerProfile? {
        val profile = profilesState.value.firstOrNull { it.id == profileId } ?: return null
        val key = keys[profileId] ?: return null
        if (ApiKeyFingerprint.of(key) != apiKeyFingerprint) return null
        block()
        return profile
    }

    override suspend fun getActive(): ServerProfile? = activeState.value
}

/**
 * Serwerowe API w pamięci. Zachowanie `/info`, `/stats`, `/serwery` i `/ping` ustawia się
 * lambdami, więc test może zablokować odpowiedź (`CompletableDeferred`) i sprawdzić wyścigi.
 */
internal class FakeServerRepository : ServerRepository {

    val calls = mutableListOf<ApiCall>()

    /** Odpowiedź `/serwery` (lista serwerów konta). */
    var accountServers: List<ServerInfo> = emptyList()

    /** Migawki zwracane przez [cached] — klucz `(srv, apiKey)`, jak w prawdziwym cache. */
    var cachedSnapshots: Map<Pair<String, String>, ServerDataSnapshot> = emptyMap()

    /** `(srv, apiKey)` każdego odczytu cache — dowód, że profil pyta własnym kluczem. */
    val cacheQueries = mutableListOf<Pair<String, String>>()

    /** Hook wywoływany przy każdym odczycie cache (np. uzbrojenie bramki w teście). */
    var onCached: ((srv: String, apiKey: String) -> Unit)? = null

    var infoHandler: suspend (srv: String, key: String) -> ApiResult<ServerInfo> =
        { srv, _ -> ApiResult.Success(ServerInfo(srv)) }

    var statsHandler: suspend (srv: String, key: String) -> ApiResult<ServerStats> =
        { _, _ -> ApiResult.Unexpected("no stats") }

    var pingHandler: suspend (srv: String, key: String) -> ApiResult<ServerInfo> =
        { srv, _ -> ApiResult.Success(ServerInfo(srv)) }

    var listHandler: (suspend (srv: String, key: String) -> ApiResult<List<ServerInfo>>)? = null

    /** Odpowiedź `/logs`; `null` = jak dotychczas `Unexpected` (testy, które logów nie używają). */
    var logHandler: (suspend (srv: String, key: String) -> ApiResult<List<LogEntry>>)? = null

    override fun cached(srv: String, apiKey: String): ServerDataSnapshot? {
        cacheQueries += srv to apiKey
        onCached?.invoke(srv, apiKey)
        return cachedSnapshots[srv to apiKey]
    }

    override suspend fun ping(srv: String, apiKey: String): ApiResult<ServerInfo> {
        calls += ApiCall("ping", srv, apiKey)
        return pingHandler(srv, apiKey)
    }

    override suspend fun getInfoWithKey(srv: String, apiKey: String): ApiResult<ServerInfo> {
        calls += ApiCall("info", srv, apiKey)
        return infoHandler(srv, apiKey)
    }

    override suspend fun listServersWithKey(srv: String, apiKey: String): ApiResult<List<ServerInfo>> {
        calls += ApiCall("list", srv, apiKey)
        return listHandler?.invoke(srv, apiKey) ?: ApiResult.Success(accountServers)
    }

    override suspend fun getStatsWithKey(srv: String, apiKey: String): ApiResult<ServerStats> {
        calls += ApiCall("stats", srv, apiKey)
        return statsHandler(srv, apiKey)
    }

    override suspend fun getPortsWithKey(srv: String, apiKey: String): ApiResult<List<Int>> =
        ApiResult.Unexpected("no ports")

    override suspend fun getDomainsWithKey(srv: String, apiKey: String): ApiResult<List<String>> =
        ApiResult.Unexpected("no domains")

    override suspend fun getCloudWithKey(srv: String, apiKey: String): ApiResult<List<CloudService>> =
        ApiResult.Unexpected("no cloud")

    override suspend fun getLogsWithKey(srv: String, apiKey: String): ApiResult<List<LogEntry>> {
        calls += ApiCall("logs", srv, apiKey)
        return logHandler?.invoke(srv, apiKey) ?: ApiResult.Unexpected("no logs")
    }

    override suspend fun getDatabasesWithKey(srv: String, apiKey: String): ApiResult<List<DatabaseCredential>> =
        ApiResult.Unexpected("no databases")

    override suspend fun restartWithKey(srv: String, apiKey: String): ApiResult<String> =
        ApiResult.Unexpected("no restart")

    override suspend fun amfetaminaWithKey(srv: String, apiKey: String): ApiResult<String> =
        ApiResult.Unexpected("no amfetamina")

    override suspend fun getWidgetSnapshot(
        srv: String,
        apiKey: String,
        knownName: String?,
        knownPro: Boolean?,
        knownBaseRam: Int?,
    ): ApiResult<WidgetSnapshot> = ApiResult.Success(WidgetSnapshot(name = srv))
}

internal class FakeSettingsRepository : SettingsRepository {
    private val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state.asStateFlow()
    override suspend fun setRecyclingNotificationsEnabled(enabled: Boolean) = Unit
    override suspend fun setRecyclingReminderEnabled(enabled: Boolean) = Unit
    override suspend fun setRecyclingReminderLeads(minutes: List<Int>) = Unit
    override suspend fun setStatusMonitoringEnabled(enabled: Boolean) = Unit
    override suspend fun setStatusNotificationsEnabled(enabled: Boolean) = Unit
}

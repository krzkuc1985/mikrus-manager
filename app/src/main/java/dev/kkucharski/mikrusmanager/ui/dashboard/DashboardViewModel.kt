package dev.kkucharski.mikrusmanager.ui.dashboard

import android.annotation.SuppressLint
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.data.local.DashboardConfigStore
import dev.kkucharski.mikrusmanager.data.local.DashboardModeStore
import dev.kkucharski.mikrusmanager.data.local.ServerDashboardConfig
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.parser.AmfetaminaCalculator
import dev.kkucharski.mikrusmanager.data.session.ProfileStatus
import dev.kkucharski.mikrusmanager.BuildConfig
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaOptimistic
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.CacheTtl
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.CloudService
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.widgetSnapshotFromDashboard
import dev.kkucharski.mikrusmanager.ui.errorMessage
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository
import dev.kkucharski.mikrusmanager.domain.repository.ApiKeyRead
import dev.kkucharski.mikrusmanager.domain.repository.readApiKey
import dev.kkucharski.mikrusmanager.domain.session.DashboardSession
import dev.kkucharski.mikrusmanager.domain.session.ApiKeyChangeAttempts
import dev.kkucharski.mikrusmanager.domain.session.DashboardRefreshRunner
import dev.kkucharski.mikrusmanager.domain.session.DashboardSectionJobs
import dev.kkucharski.mikrusmanager.domain.session.DashboardSessionGuard
import dev.kkucharski.mikrusmanager.domain.session.isKeyChangeTargetValid
import dev.kkucharski.mikrusmanager.domain.repository.AmfetaminaStateStore
import dev.kkucharski.mikrusmanager.domain.usecase.ActivateAmfetaminaUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.ActivationResult
import dev.kkucharski.mikrusmanager.domain.usecase.LoadDatabasesUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadInfoUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadLogsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadStatsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.RestartServerUseCase
import dev.kkucharski.mikrusmanager.worker.AmfetaminaNotifier
import dev.kkucharski.mikrusmanager.widget.WidgetRefreshWork
import dev.kkucharski.mikrusmanager.widget.WidgetUpdater

data class DashboardUiState(
    val profile: ServerProfile? = null,
    /** Host VPS wykryty z redirectu (np. `srv25`), jeśli znany. */
    val host: String? = null,
    val hostStatus: ServerStatus = ServerStatus.UNKNOWN,
    val info: ServerInfo? = null,
    val stats: ServerStats? = null,
    val logs: List<LogEntry> = emptyList(),
    val amfetamina: AmfetaminaStatus = AmfetaminaStatus(),
    val loading: Boolean = false,
    val actionInProgress: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    /** Rdzeń `/info` + `/stats` + `/logs` zakończony — dopiero teraz wolno ruszyć sekcje leniwe. */
    val coreLoaded: Boolean = false,
    // Odświeżanie dashboardu (tryb automatyczny/manualny per serwer, min. 60 s)
    val autoRefreshEnabled: Boolean = false,
    val refreshIntervalSec: Int = 60,
    val secondsUntilAutoRefresh: Int? = null,
    val apiCooldownSec: Int? = null,
    /** Ile sekund zostało do ponownego RĘCZNEGO odświeżenia (0 = gotowe). */
    val manualReadyInSec: Int? = null,
    val lastUpdatedEpochMs: Long? = null,
    /** Dane pochodzą z lokalnego cache (dysk), a nie z bieżącego odświeżenia. */
    val fromLocalCache: Boolean = false,
    /** Ostatnie odświeżenie danych z cache nie udało się — pokazujemy trójkąt ostrzeżenia. */
    val cacheRefreshFailed: Boolean = false,
    val amfetaminaActiveRemainingSec: Int? = null,
    val amfetaminaCooldownRemainingSec: Int? = null,
    val infoMessage: String? = null,
    val databases: List<DatabaseCredential> = emptyList(),
    val databasesLoaded: Boolean = false,
    val databasesLoading: Boolean = false,
    val databasesRevealed: Boolean = false,
    val databasesError: String? = null,
    // Sieć i dodatki (/porty, /domain, /cloud)
    val ports: List<Int> = emptyList(),
    val domains: List<String> = emptyList(),
    val cloud: List<CloudService> = emptyList(),
    // Konfiguracja pulpitu tego serwera (kolejność + wyłączone sekcje)
    val dashboardConfig: ServerDashboardConfig = ServerDashboardConfig(),
    /**
     * Okno „Podaj klucz API” — pokazywane, gdy dla serwera nie ma zapisanego klucza
     * (np. świeżo kupiony serwer) albo gdy API odrzuciło klucz (HTTP 403).
     * `null` = brak okna.
     */
    val apiKeyDialog: ApiKeyDialogState? = null,
)

/**
 * Prośba o klucz API pokazywana na dashboardzie.
 *
 * - [Reason.MISSING] — dla serwera nie mamy zapisanego klucza (nowo wykupiony serwer albo klucz
 *   zniknął z zaszyfrowanego magazynu).
 * - [Reason.REJECTED] — klucz jest, ale API go odrzuciło (`403`: zmieniony/unieważniony w panelu).
 */
data class ApiKeyDialogState(
    val srv: String,
    val reason: Reason,
    val verifying: Boolean = false,
    /** Błąd weryfikacji (np. zły klucz) — pokazywany w treści okna. */
    val error: String? = null,
) {
    enum class Reason { MISSING, REJECTED }
}

@SuppressLint("StaticFieldLeak") // `appContext` z AppContainer, nie Activity.
class DashboardViewModel(
    private val context: android.content.Context,
    private val profileRepository: ProfileRepository,
    private val serverRepository: ServerRepository,
    private val statusStore: StatusStore,
    private val settingsRepository: SettingsRepository,
    private val modeStore: DashboardModeStore,
    private val configStore: DashboardConfigStore,
    private val sectionCache: SectionCache,
    private val amfetaminaStore: AmfetaminaStateStore,
    private val amfetaminaNotifier: AmfetaminaNotifier,
    private val infoUseCase: LoadInfoUseCase,
    private val statsUseCase: LoadStatsUseCase,
    private val logsUseCase: LoadLogsUseCase,
    private val activateUseCase: ActivateAmfetaminaUseCase,
    private val restartUseCase: RestartServerUseCase,
    private val databasesUseCase: LoadDatabasesUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    private var currentSrv: String? = null
    private var currentProfile: ServerProfile? = null
    private var statusMonitoringEnabled = true

    /** Jedno źródło prawdy dla operacji API: profil + srv + klucz + wersja sesji. */
    private val sessionGuard = DashboardSessionGuard()
    private val currentSession: DashboardSession? get() = sessionGuard.current()

    private val refreshRunner by lazy { DashboardRefreshRunner(viewModelScope, sessionGuard) }
    private val sectionJobs by lazy { DashboardSectionJobs(viewModelScope) }
    private val keyChangeAttempts = ApiKeyChangeAttempts()

    /**
     * Kiedy ostatnio dociągnęliśmy daną sekcję sieciową (lazy). Pozwala nie wołać API przy każdej
     * kompozycji karty, a jednocześnie wrócić po dane, gdy lokalny cache (60/300 s) wygaśnie.
     */
    private val sectionFetchedAt = mutableMapOf<DashboardSection, Long>()

    private var autoEnabled = false

    /** Aktywacja amfetaminy zlecona — dopytywanie `/info` aż API potwierdzi (panel potrzebuje do 3 minut). */
    private var pendingActivationUntil = 0L
    private var nextPendingCheckAt = 0L

    // Auto-odświeżanie co 60 s — tylko gdy użytkownik włączy tryb automatyczny.
    private val intervalSec = 60

    // Ręczne odświeżenie: cooldown 60 s.
    private val manualCooldownMs = CacheTtl.MANUAL_REFRESH_MS

    private var cooldownUntil = 0L
    private var manualCooldownUntil = 0L
    private var nextRefreshAt = 0L
    private var foreground = true

    /** Czy dashboard jest widoczny — auto-odświeżanie działa tylko na wierzchu. */
    fun setForeground(value: Boolean) {
        foreground = value
        if (value) {
            // Powrót na dashboard: klucz mógł zniknąć/zmienić się, gdy byliśmy w innym ekranie.
            ensureApiKey()
            scheduleNext()
        }
    }
    private var tickerJob: Job? = null

    init {
        viewModelScope.launch {
            configStore.config.collect {
                _state.update { state -> state.copy(dashboardConfig = configStore.forServer(currentSrv)) }
            }
        }

        viewModelScope.launch {
            profileRepository.activeProfile
                .distinctUntilChangedBy { it?.id }
                .collectLatest { profile ->
                    // Każda zmiana profilu to nowa wersja sesji. Unieważniamy stare joby
                    // **przed** pokazaniem nowego stanu, żeby żadna stara odpowiedź nie mogła
                    // dopisać się do nowego profilu.
                    sessionGuard.invalidate()
                    refreshRunner.cancel()
                    cancelSectionJobs()
                    sectionFetchedAt.clear()

                    currentSrv = profile?.srv
                    currentProfile = profile
                    cooldownUntil = 0L
                    manualCooldownUntil = 0L
                    nextRefreshAt = 0L
                    pendingActivationUntil = 0L
                    nextPendingCheckAt = 0L
                    // Tryb automatyczny/manualny działa tylko dla dashboardu tego serwera (per serwer).
                    autoEnabled = profile?.let { modeStore.isAuto(it.srv) } ?: false
                    val host = if (statusMonitoringEnabled) {
                        profile?.srv?.let { statusStore.hostFor(it) }
                    } else {
                        null
                    }
                    val hostStatus = if (host != null) {
                        profile?.srv?.let { statusStore.statusFor(it) } ?: ServerStatus.UNKNOWN
                    } else {
                        ServerStatus.UNKNOWN
                    }
                    ProfileStatus.setPro(false)
                    ProfileStatus.setServerName(null)
                    val cachedSections = profile?.let { sectionCache.get(it.id, it.srv) }
                    _state.update {
                        it.copy(
                            profile = profile,
                            host = host,
                            hostStatus = hostStatus,
                            info = null,
                            stats = null,
                            logs = emptyList(),
                            ports = cachedSections?.ports.orEmpty(),
                            domains = cachedSections?.domains.orEmpty(),
                            cloud = cachedSections?.cloud.orEmpty(),
                            amfetamina = AmfetaminaStatus(),
                            error = null,
                            message = null,
                            loading = false,
                            actionInProgress = false,
                            coreLoaded = false,
                            autoRefreshEnabled = autoEnabled,
                            refreshIntervalSec = intervalSec,
                            dashboardConfig = configStore.forServer(profile?.srv),
                            secondsUntilAutoRefresh = null,
                            apiCooldownSec = null,
                            apiKeyDialog = null,
                            fromLocalCache = false,
                            cacheRefreshFailed = false,
                            databases = emptyList(),
                            databasesLoaded = false,
                            databasesLoading = false,
                            databasesRevealed = false,
                            databasesError = null,
                        )
                    }
                    if (profile == null) {
                        amfetaminaNotifier.cancelAll()
                        return@collectLatest
                    }

                    // Klucz czytamy raz, przed rozpoczęciem sesji. Późniejsze operacje nie mogą
                    // użyć innego klucza niż ten. Błąd odczytu (uszkodzony sekret) to **stan
                    // nieznany**: nie pokazujemy okna „brak klucza”, nie zaczynamy sesji
                    // z niezweryfikowanym kluczem i próbujemy ponownie z backoffem — bez restartu.
                    val apiKey = when (val read = readApiKey(profileRepository, profile.id)) {
                        ApiKeyRead.Unknown -> {
                            scheduleKeyRetry()
                            return@collectLatest
                        }
                        is ApiKeyRead.Value -> read.key
                    }
                    if (apiKey.isNullOrBlank()) {
                        // Potwierdzony brak klucza — ponawianie odczytu nic nie da.
                        clearKeyRetry()
                        // Bez klucza nie ma sesji i nie wolno wykonać żadnego zapytania API.
                        _state.update { state ->
                            state.copy(
                                loading = false,
                                apiKeyDialog = state.apiKeyDialog
                                    ?: ApiKeyDialogState(
                                        srv = profile.srv,
                                        reason = ApiKeyDialogState.Reason.MISSING,
                                    ),
                            )
                        }
                        return@collectLatest
                    }
                    clearKeyRetry()

                    val session = sessionGuard.begin(profile.id, profile.srv, apiKey)
                    if (!isCurrent(session)) return@collectLatest

                    val cached = DashboardMemoryCache.get(profile.id)
                    if (cached != null) {
                        // Świeże dane (< 60 s) — pokazujemy od razu, ale nakładamy aktualny
                        // stan amfetaminy i sprawdzamy, czy wspólna baza ma nowsze dane.
                        val now = System.currentTimeMillis()
                        val effectiveAmf = amfetaminaStore.effectiveStatus(
                            cached.amfetamina,
                            profile.srv,
                            now,
                        ) ?: cached.amfetamina
                        val sharedAt = serverRepository.cached(profile.srv, apiKey)?.dataAt ?: 0L
                        val needsRefresh = effectiveAmf != cached.amfetamina ||
                            sharedAt > (cached.lastUpdatedEpochMs ?: 0L)
                        _state.update {
                            cached.copy(
                                profile = profile,
                                host = host,
                                hostStatus = hostStatus,
                                ports = cached.ports.ifEmpty { cachedSections?.ports.orEmpty() },
                                domains = cached.domains.ifEmpty { cachedSections?.domains.orEmpty() },
                                cloud = cached.cloud.ifEmpty { cachedSections?.cloud.orEmpty() },
                                amfetamina = effectiveAmf,
                                autoRefreshEnabled = autoEnabled,
                                refreshIntervalSec = intervalSec,
                                dashboardConfig = configStore.forServer(profile.srv),
                                loading = false,
                                error = null,
                                secondsUntilAutoRefresh = null,
                                apiCooldownSec = null,
                                fromLocalCache = false,
                                cacheRefreshFailed = false,
                                coreLoaded = !needsRefresh,
                            )
                        }
                        if (needsRefresh) refreshSession(session, manual = false)
                    } else {
                        // Zimny start: pokazujemy trwały cache, jeśli nie jest starszy niż 24 h.
                        val persisted = serverRepository.cached(profile.srv, apiKey)
                        val now = System.currentTimeMillis()
                        val dataAt = persisted?.dataAt
                        if (persisted != null && dataAt != null &&
                            DashboardCachePolicy.isUsable(dataAt, now) &&
                            (persisted.info != null || persisted.stats != null)
                        ) {
                            val cachedAmf = persisted.info?.amfetamina?.at(now) ?: AmfetaminaStatus()
                            val effectiveAmf = amfetaminaStore.effectiveStatus(
                                cachedAmf,
                                profile.srv,
                                now,
                            ) ?: cachedAmf
                            _state.update {
                                it.copy(
                                    host = host,
                                    hostStatus = hostStatus,
                                    info = persisted.info,
                                    stats = persisted.stats,
                                    amfetamina = effectiveAmf,
                                    lastUpdatedEpochMs = dataAt,
                                    fromLocalCache = true,
                                    cacheRefreshFailed = false,
                                    loading = false,
                                    error = null,
                                )
                            }
                            ProfileStatus.setPro(persisted.info?.isPro ?: false)
                            ProfileStatus.setServerName(persisted.info?.serverName)
                            refreshSession(session, manual = false)
                        } else {
                            refreshSession(session, manual = true)
                        }
                    }
                }
        }
        // Widget lub inna powierzchnia zmieniła stan amfetaminy — odśwież dashboard bez czekania
        // na timer i wyczyść jego pamięć podręczną, żeby ponowne wejście nie pokazało starego RAM.
        viewModelScope.launch {
            amfetaminaStore.changes.collect {
                val session = currentSession ?: return@collect
                if (!isCurrent(session)) return@collect
                val now = System.currentTimeMillis()
                val current = _state.value.amfetamina
                val effective = amfetaminaStore.effectiveStatus(current, session.srv, now) ?: current
                if (effective != current && isCurrent(session)) {
                    _state.update { if (isCurrent(session)) it.copy(amfetamina = effective) else it }
                    DashboardMemoryCache.clear(session.profileId)
                    if (!_state.value.loading && !_state.value.actionInProgress) {
                        refreshSession(session, manual = false)
                    }
                }
            }
        }
        // Status hosta jest wspólny — zmiana z workera/widgetu od razu trafia do karty SERVER.
        viewModelScope.launch {
            statusStore.changes.collect {
                val srv = currentSrv ?: return@collect
                val host = if (statusMonitoringEnabled) statusStore.hostFor(srv) else null
                val status = if (host != null) statusStore.statusFor(srv) else ServerStatus.UNKNOWN
                _state.update { it.copy(host = host, hostStatus = status) }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                statusMonitoringEnabled = settings.statusMonitoringEnabled
                val srv = currentSrv
                val host = if (statusMonitoringEnabled) srv?.let { statusStore.hostFor(it) } else null
                val status = if (srv != null && host != null) {
                    statusStore.statusFor(srv)
                } else {
                    ServerStatus.UNKNOWN
                }
                _state.update { it.copy(host = host, hostStatus = status) }
            }
        }
        startTicker()
    }

    private fun isCurrent(session: DashboardSession): Boolean = sessionGuard.isCurrent(session)

    /**
     * Ponowienie startu sesji po **błędzie odczytu** sekretu (stan nieznany).
     * Jedno oczekujące ponowienie na raz, backoff 2 → 60 s; anulowanie `viewModelScope`
     * przerywa oczekiwanie. Po udanym odczycie ponowienie jest anulowane ([clearKeyRetry]).
     */
    private var keyRetryJob: Job? = null
    private var keyRetryDelayMs = KEY_READ_RETRY_MIN_MS

    private fun scheduleKeyRetry() {
        if (keyRetryJob?.isActive == true) return
        val delayMs = keyRetryDelayMs
        keyRetryDelayMs = (keyRetryDelayMs * 2).coerceAtMost(KEY_READ_RETRY_MAX_MS)
        keyRetryJob = viewModelScope.launch {
            delay(delayMs)
            keyRetryJob = null
            ensureApiKey()
        }
    }

    /** Udany odczyt (albo potwierdzony brak klucza) — nie ma czego ponawiać. */
    private fun clearKeyRetry() {
        keyRetryJob?.cancel()
        keyRetryJob = null
        keyRetryDelayMs = KEY_READ_RETRY_MIN_MS
    }

    private fun cancelSectionJobs() {
        sectionJobs.cancelAll()
    }

    /** Unieważnia sesję i wszystkie operacje, które ją przechwyciły. */
    private fun invalidateSession() {
        sessionGuard.invalidate()
        refreshRunner.cancel()
        cancelSectionJobs()
        sectionFetchedAt.clear()
        // Oczekujące ponowienie odczytu klucza należało do starej sesji/kontekstu — nie może
        // przeżyć unieważnienia (nowa sesja startuje z już zweryfikowanym kluczem).
        clearKeyRetry()
        pendingActivationUntil = 0L
        nextPendingCheckAt = 0L
        _state.update { it.copy(loading = false, actionInProgress = false) }
    }

    fun refresh(manual: Boolean = true) {
        val session = currentSession ?: return
        refreshSession(session, manual)
    }

    private fun refreshSession(session: DashboardSession, manual: Boolean) {
        if (!isCurrent(session)) return
        if (System.currentTimeMillis() < cooldownUntil) return
        // Ręczne odświeżenie startuje cooldown (rączka szara, pierścień odlicza), potem znów gotowa.
        if (manual) manualCooldownUntil = System.currentTimeMillis() + manualCooldownMs
        // Nowy refresh nie może zostać odrzucony tylko dlatego, że poprzedni jeszcze żyje.
        refreshRunner.start(session) { current, runId ->
            performRefresh(current, runId, manual)
        }
    }

    private suspend fun CoroutineScope.performRefresh(
        session: DashboardSession,
        runId: Long,
        manual: Boolean,
    ) {
        val startedAt = SystemClock.elapsedRealtime()
        timing("refresh start srv=${session.srv} manual=$manual gen=${session.generation}")
        val profileAtStart = currentProfile?.takeIf {
            it.id == session.profileId && it.srv == session.srv
        }
        var coreStarted = false
        var infoJob: Deferred<ApiResult<ServerInfo>>? = null
        var statsJob: Deferred<ApiResult<ServerStats>>? = null
        var logsJob: Deferred<ApiResult<List<LogEntry>>>? = null
        try {
            if (!refreshRunner.isCurrent(session, runId)) return
            _state.update { state ->
                if (refreshRunner.isCurrent(session, runId)) {
                    state.copy(loading = true, error = null, coreLoaded = false)
                } else {
                    state
                }
            }

            // Wszystkie zapytania używają wyłącznie kontekstu przechwyconej sesji.
            coreStarted = true
            timing("network start")
            infoJob = async { infoUseCase(session.srv, session.apiKey) }
            statsJob = async { statsUseCase(session.srv, session.apiKey) }
            logsJob = async { logsUseCase(session.srv, session.apiKey) }

            val info = infoJob!!.await()
            timing("info ${elapsed(startedAt)}ms ${info.timingLabel()}")
            if (!refreshRunner.isCurrent(session, runId)) return

            // Faza 1a: najważniejsza karta (nazwa, plan, amfetamina) pojawia się zaraz po `/info`.
            val earlyInfo = (info as? ApiResult.Success)?.data
            if (earlyInfo != null) {
                _state.update { state ->
                    if (refreshRunner.isCurrent(session, runId)) {
                        state.copy(
                            loading = false,
                            info = earlyInfo,
                            lastUpdatedEpochMs = System.currentTimeMillis(),
                        )
                    } else {
                        state
                    }
                }
            }

            val stats = statsJob!!.await()
            timing("stats ${elapsed(startedAt)}ms ${stats.timingLabel()}")
            if (!refreshRunner.isCurrent(session, runId)) return

            // Faza 1b: RAM/dysk/obciążenie — gdy dojdą.
            val earlyStats = (stats as? ApiResult.Success)?.data
            if (earlyStats != null) {
                _state.update { state ->
                    if (refreshRunner.isCurrent(session, runId)) {
                        state.copy(
                            loading = false,
                            stats = earlyStats,
                            lastUpdatedEpochMs = System.currentTimeMillis(),
                        )
                    } else {
                        state
                    }
                }
            }

            // Faza 2: logi (potrzebne dla „ostatniej aktywacji” i kart logów).
            val logs = logsJob!!.await()
            timing("logs ${elapsed(startedAt)}ms ${logs.timingLabel()}")
            if (!refreshRunner.isCurrent(session, runId)) return

            val rateLimited = listOfNotNull(info, stats, logs)
                .any { it is ApiResult.HttpError && it.code == 429 }
            if (rateLimited) {
                cooldownUntil = System.currentTimeMillis() + RATE_LIMIT_BACKOFF_MS
            }
            val keyRejected = info !is ApiResult.Success && stats !is ApiResult.Success &&
                listOfNotNull(info, stats).any { it is ApiResult.HttpError && it.code == HTTP_FORBIDDEN }

            // Wszystkie skutki uboczne są dozwolone tylko dla bieżącej sesji.
            if (!refreshRunner.isCurrent(session, runId)) return
            (info as? ApiResult.Success)?.data?.isPro?.let { ProfileStatus.setPro(it) }
            (info as? ApiResult.Success)?.data?.let { ProfileStatus.setServerName(it.serverName) }

            // Przydomek z API zapisujemy w profilu z chwili rozpoczęcia sesji.
            // Tylko **udana** odpowiedź z niepustą nazwą może nadpisać alias — błąd sieci,
            // 403 albo brak pola nie mogą wyczyścić zapisanej nazwy serwera.
            val apiName = (info as? ApiResult.Success)?.data?.serverName?.takeIf { it.isNotBlank() }
            if (profileAtStart != null && apiName != null && profileAtStart.alias != apiName) {
                val updated = profileAtStart.copy(alias = apiName)
                currentProfile = updated
                profileRepository.updateProfile(updated)
            }

            val logsData = (logs as? ApiResult.Success)?.data ?: _state.value.logs
            val infoData = (info as? ApiResult.Success)?.data ?: _state.value.info
            val isPro = infoData?.isPro ?: false
            val logActivationMs = AmfetaminaCalculator.latestActivationMs(logsData)
            if (logActivationMs != null) amfetaminaStore.setLastActivationMs(session.srv, logActivationMs)
            val lastActivationMs = listOfNotNull(
                logActivationMs,
                amfetaminaStore.lastActivationMs(session.srv),
            ).maxOrNull()
            val apiStatus = infoData?.amfetamina
            val baseStatus = apiStatus?.copy(lastActivationEpochMs = lastActivationMs)
                ?: AmfetaminaCalculator.statusFrom(lastActivationMs, isPro = isPro)
            val amfStatus = amfetaminaStore.effectiveStatus(
                baseStatus,
                session.srv,
                System.currentTimeMillis(),
            ) ?: baseStatus
            amfetaminaNotifier.schedule(session.srv, amfStatus)

            val nowMs = System.currentTimeMillis()
            val amfNotConfirmed = pendingActivationUntil > 0L && nowMs > pendingActivationUntil &&
                !amfStatus.isActive
            if (amfNotConfirmed) pendingActivationUntil = 0L

            val dataAt = serverRepository.cached(session.srv, session.apiKey)?.dataAt
            _state.update { state ->
                if (!refreshRunner.isCurrent(session, runId)) {
                    state
                } else {
                    state.copy(
                        loading = false,
                        info = (info as? ApiResult.Success)?.data ?: state.info,
                        stats = (stats as? ApiResult.Success)?.data ?: state.stats,
                        logs = logsData,
                        amfetamina = amfStatus,
                        lastUpdatedEpochMs = if (info is ApiResult.Success || stats is ApiResult.Success) {
                            dataAt ?: System.currentTimeMillis()
                        } else {
                            state.lastUpdatedEpochMs
                        },
                        fromLocalCache = if (info is ApiResult.Success && stats is ApiResult.Success) {
                            false
                        } else {
                            state.fromLocalCache
                        },
                        cacheRefreshFailed = if (info is ApiResult.Success && stats is ApiResult.Success) {
                            false
                        } else {
                            state.fromLocalCache &&
                                (info !is ApiResult.Success || stats !is ApiResult.Success)
                        },
                        error = when {
                            amfNotConfirmed -> context.getString(
                                dev.kkucharski.mikrusmanager.R.string.err_amf_not_confirmed,
                            )
                            rateLimited -> context.getString(dev.kkucharski.mikrusmanager.R.string.err_rate_limit)
                            keyRejected -> null
                            else -> info.err(context) ?: stats.err(context) ?: logs.err(context)
                        },
                        apiKeyDialog = when {
                            state.apiKeyDialog != null -> state.apiKeyDialog
                            keyRejected -> ApiKeyDialogState(
                                srv = session.srv,
                                reason = ApiKeyDialogState.Reason.REJECTED,
                            )
                            else -> null
                        },
                    )
                }
            }

            // Cache i widget dostają wyłącznie dane bieżącej sesji.
            if (refreshRunner.isCurrent(session, runId) &&
                (info is ApiResult.Success || stats is ApiResult.Success)
            ) {
                val snapshotState = _state.value
                if (snapshotState.profile?.id == session.profileId) {
                    DashboardMemoryCache.put(session.profileId, snapshotState)
                    WidgetUpdater.updateFromDashboard(
                        context = context,
                        profileId = session.profileId,
                        srv = session.srv,
                        snapshot = widgetSnapshotFromDashboard(
                            fallbackName = snapshotState.profile?.alias?.takeIf { it.isNotBlank() }
                                ?: session.srv,
                            info = snapshotState.info,
                            stats = snapshotState.stats,
                            amfetamina = snapshotState.amfetamina,
                            hostStatus = snapshotState.hostStatus,
                            hostName = snapshotState.host,
                            updatedAt = snapshotState.lastUpdatedEpochMs ?: System.currentTimeMillis(),
                        ),
                    )
                }
            }
            timing("refresh ready ${elapsed(startedAt)}ms")
        } finally {
            // Przerwany refresh nie zostawia dzieci pobierających dane w tle.
            infoJob?.cancel()
            statsJob?.cancel()
            logsJob?.cancel()
            // Stary refresh nie może zmienić loading/coreLoaded nowej sesji ani nowszego runu.
            if (refreshRunner.isCurrent(session, runId)) {
                if (coreStarted) {
                    _state.update { it.copy(coreLoaded = true) }
                }
                _state.update { it.copy(loading = false) }
                scheduleNext()
            }
            timing("refresh end ${elapsed(startedAt)}ms")
        }
    }

    /**
     * Zamyka prośbę o klucz („Później” albo anulowanie okna).
     *
     * @return `true`, gdy nie ma sesji — profil nie ma zweryfikowanego klucza, więc ekran
     *         powinien wrócić do listy serwerów zamiast zostawiać pusty dashboard.
     */
    fun dismissApiKeyDialog(): Boolean {
        val leave = currentSession == null
        _state.update { it.copy(apiKeyDialog = null) }
        return leave
    }

    /**
     * Leniwe dociąganie sekcji sieciowych: wołane, gdy karta sekcji **wjedzie na ekran**
     * (`LaunchedEffect` w elemencie `LazyColumn`). Dzięki temu wejście na serwer robi 3 zapytania
     * (`/info`, `/stats`, `/logs`), a `/porty`, `/domain`, `/cloud` dopiero wtedy, gdy są potrzebne —
     * rzadziej łapiemy limit 5/10 s i nie marnujemy zapytań na sekcje, których użytkownik nie widzi.
     *
     * Ponowne sprawdzenie następuje po kolejnym odświeżeniu (efekt jest kluczowany `lastUpdatedEpochMs`),
     * ale i tak odpyta sieć tylko wtedy, gdy lokalny cache (60/300 s) wygasł.
     */
    fun onSectionVisible(section: DashboardSection) {
        val session = currentSession ?: return
        if (!isCurrent(session)) return
        val ttlMs = section.lazyTtlMs ?: return
        if (!sectionEnabled(session.srv, section)) return
        if (!_state.value.coreLoaded) return
        val now = System.currentTimeMillis()
        if (now - (sectionFetchedAt[section] ?: 0L) < ttlMs) return
        sectionFetchedAt[section] = now

        // Stary job tej samej sekcji nie może dalej pisać do nowej sesji.
        sectionJobs.launch(section) {
            if (!isCurrent(session)) return@launch
            when (section) {
                DashboardSection.PORTS -> {
                    val data = (serverRepository.getPortsWithKey(session.srv, session.apiKey)
                        as? ApiResult.Success)?.data ?: return@launch
                    if (!isCurrent(session)) return@launch
                    _state.update { state -> if (isCurrent(session)) state.copy(ports = data) else state }
                    sectionCache.putPorts(session.profileId, session.srv, data)
                }
                DashboardSection.DOMAINS -> {
                    val data = (serverRepository.getDomainsWithKey(session.srv, session.apiKey)
                        as? ApiResult.Success)?.data ?: return@launch
                    if (!isCurrent(session)) return@launch
                    _state.update { state -> if (isCurrent(session)) state.copy(domains = data) else state }
                    sectionCache.putDomains(session.profileId, session.srv, data)
                }
                DashboardSection.CLOUD -> {
                    val data = (serverRepository.getCloudWithKey(session.srv, session.apiKey)
                        as? ApiResult.Success)?.data ?: return@launch
                    if (!isCurrent(session)) return@launch
                    _state.update { state -> if (isCurrent(session)) state.copy(cloud = data) else state }
                    sectionCache.putCloud(session.profileId, session.srv, data)
                }
                else -> Unit
            }
        }
    }

    /**
     * Pokazuje prośbę o klucz, gdy dla bieżącego serwera go nie mamy. Wołane przy każdym wejściu
     * na dashboard, bo klucz mógł zniknąć (np. po przywróceniu kopii) albo dopiero co doszedł serwer.
     */
    fun ensureApiKey() {
        val profile = currentProfile ?: return
        val expectedSrv = profile.srv
        val version = keyChangeAttempts.current(profile.id)
        val revision = keyChangeAttempts.revision(profile.id)
        viewModelScope.launch {
            // Błąd odczytu sekretu to stan nieznany: nie ruszamy bieżącej sesji ani danych
            // (są ważne dla klucza, którym powstały), nie pokazujemy okna „brak klucza”
            // i nie wykonujemy żadnych zapytań. Ponowienie: backoff w [scheduleKeyRetry].
            val read = readApiKey(profileRepository, profile.id)
            if (read !is ApiKeyRead.Value) {
                scheduleKeyRetry()
                return@launch
            }
            val key = read.key

            // Wczesne odrzucenie oczywistego starego odczytu; ostateczna kontrola
            // odbywa się atomowo w commitSession.
            if (currentProfile?.id != profile.id || currentProfile?.srv != expectedSrv) return@launch
            if (!keyChangeAttempts.isLatest(profile.id, version) ||
                keyChangeAttempts.revision(profile.id) != revision
            ) return@launch

            keyChangeAttempts.commitSession(profile.id, version, revision) {
                // Wszystkie odczyty profilu i klucza są nadal pod blokadą per profil.
                val existing = profileRepository.profiles.first()
                    .firstOrNull { it.id == profile.id }
                if (existing == null || existing.srv != expectedSrv) {
                    false
                } else {
                    val confirmation = readApiKey(profileRepository, profile.id)
                    val existingAfterKey = profileRepository.profiles.first()
                        .firstOrNull { it.id == profile.id }
                    when {
                        // Drugi odczyt się nie udał — nie znamy klucza, więc nie tworzymy sesji.
                        confirmation !is ApiKeyRead.Value -> {
                            scheduleKeyRetry()
                            false
                        }
                        // Ktoś zmienił klucz między pierwszym odczytem a zatwierdzeniem.
                        confirmation.key != key -> false
                        // Profil mógł zniknąć podczas drugiego odczytu klucza.
                        existingAfterKey == null || existingAfterKey.srv != expectedSrv -> false
                        currentProfile?.id != profile.id ||
                            currentProfile?.srv != expectedSrv -> false
                        else -> {
                            clearKeyRetry()
                            val session = currentSession
                            if (key.isNullOrBlank()) {
                                if (session != null) {
                                    invalidateSession()
                                    clearAccountData()
                                }
                                _state.update { state ->
                                    state.copy(
                                        loading = false,
                                        apiKeyDialog = state.apiKeyDialog
                                            ?: ApiKeyDialogState(
                                                srv = expectedSrv,
                                                reason = ApiKeyDialogState.Reason.MISSING,
                                            ),
                                    )
                                }
                            } else if (session == null ||
                                session.profileId != profile.id ||
                                session.apiKey != key
                            ) {
                                invalidateSession()
                                DashboardMemoryCache.clear(profile.id)
                                sectionCache.remove(profile.id, expectedSrv)
                                clearAccountData()
                                cooldownUntil = 0L
                                manualCooldownUntil = 0L
                                val newSession = sessionGuard.begin(profile.id, expectedSrv, key)
                                refreshSession(newSession, manual = false)
                            }
                            true
                        }
                    }
                }
            }
        }
    }

    /** Czyści dane zależne od konta, ale zostawia profil/konfigurację UI. */
    private fun clearAccountData() {
        sectionFetchedAt.clear()
        nextRefreshAt = 0L
        ProfileStatus.setPro(false)
        ProfileStatus.setServerName(null)
        _state.update {
            it.copy(
                info = null,
                stats = null,
                logs = emptyList(),
                ports = emptyList(),
                domains = emptyList(),
                cloud = emptyList(),
                amfetamina = AmfetaminaStatus(),
                lastUpdatedEpochMs = null,
                coreLoaded = false,
                loading = false,
                error = null,
                message = null,
                infoMessage = null,
                secondsUntilAutoRefresh = null,
                manualReadyInSec = null,
                apiCooldownSec = null,
                apiKeyDialog = null,
                databases = emptyList(),
                databasesLoaded = false,
                databasesLoading = false,
                databasesRevealed = false,
                databasesError = null,
                fromLocalCache = false,
                cacheRefreshFailed = false,
            )
        }
    }

    /**
     * Weryfikuje klucz podany przez użytkownika i zapisuje go wyłącznie dla profilu,
     * który był celem operacji. Starszy, opóźniony ping nie może nadpisać nowszego.
     */
    fun submitApiKey(rawKey: String) {
        val targetProfile = currentProfile ?: return
        val dialog = _state.value.apiKeyDialog ?: return
        val key = rawKey.trim()
        if (key.isEmpty()) return

        viewModelScope.launch {
            val attempt = keyChangeAttempts.begin(targetProfile.id)
            if (currentProfile?.id == targetProfile.id) {
                _state.update { it.copy(apiKeyDialog = dialog.copy(verifying = true, error = null)) }
            }
            val result = serverRepository.ping(targetProfile.srv, key)

            // Nowsza próba zmiany klucza **dla tego profilu** wygrywa.
            if (!keyChangeAttempts.isLatest(targetProfile.id, attempt)) return@launch

            if (result !is ApiResult.Success) {
                if (currentProfile?.id == targetProfile.id) {
                    _state.update {
                        it.copy(
                            apiKeyDialog = dialog.copy(
                                verifying = false,
                                error = result.errorMessage(
                                    context,
                                    context.getString(dev.kkucharski.mikrusmanager.R.string.err_key_invalid),
                                ),
                            ),
                        )
                    }
                }
                return@launch
            }

            // Ping jest poza sekcją krytyczną. Samo zatwierdzenie zapisu jest serializowane
            // per profil i ponownie sprawdza aktualność próby oraz istnienie profilu.
            val saved = try {
                keyChangeAttempts.commit(targetProfile.id, attempt) {
                    val existing = profileRepository.profiles.first()
                        .firstOrNull { it.id == targetProfile.id }
                    if (!isKeyChangeTargetValid(targetProfile, existing)) {
                        false
                    } else {
                        profileRepository.setApiKey(targetProfile.id, key).also { saved ->
                            if (saved) keyChangeAttempts.markCommitted(targetProfile.id)
                        }
                    }
                } ?: false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }

            if (!saved) {
                if (keyChangeAttempts.isLatest(targetProfile.id, attempt) &&
                    currentProfile?.id == targetProfile.id
                ) {
                    _state.update { it.copy(apiKeyDialog = dialog.copy(verifying = false)) }
                }
                return@launch
            }

            // Zapis klucza i zatwierdzenie sesji muszą mieć wspólną liniowość.
            // Nowa próba czeka na blokadę per profil; stara nie utworzy sesji po jej starcie.
            keyChangeAttempts.commitSession(
                targetProfile.id,
                attempt,
                keyChangeAttempts.revision(targetProfile.id),
            ) {
                // Stare dane konta nie mogą zostać pokazane ani zapisane ponownie.
                DashboardMemoryCache.clear(targetProfile.id)
                sectionCache.remove(targetProfile.id, targetProfile.srv)

                val existing = profileRepository.profiles.first()
                    .firstOrNull { it.id == targetProfile.id }
                if (!isKeyChangeTargetValid(targetProfile, existing)) {
                    false
                } else if (currentProfile?.id != targetProfile.id) {
                    // Klucz zapisany dla właściwego profilu, ale użytkownik jest już gdzie indziej.
                    false
                } else {
                    // Unieważnij starą sesję (generation++, anulowanie refreshu i sekcji)
                    // **przed** wyczyszczeniem stanu i rozpoczęciem nowej sesji.
                    invalidateSession()
                    clearAccountData()
                    cooldownUntil = 0L
                    manualCooldownUntil = 0L
                    val newSession = sessionGuard.begin(targetProfile.id, targetProfile.srv, key)
                    refreshSession(newSession, manual = true)
                    true
                }
            }
        }
    }

    fun restart() {
        val session = currentSession ?: return
        if (!isCurrent(session)) return
        viewModelScope.launch {
            if (!isCurrent(session)) return@launch
            _state.update {
                if (isCurrent(session)) it.copy(actionInProgress = true, error = null, message = null) else it
            }
            when (val result = restartUseCase(session.srv, session.apiKey)) {
                is ApiResult.Success -> {
                    // Wynik może zostać pominięty w UI, jeśli sesja się zmieniła.
                    if (!isCurrent(session)) return@launch
                    _state.update {
                        it.copy(
                            actionInProgress = false,
                            message = context.getString(dev.kkucharski.mikrusmanager.R.string.dash_restart_queued),
                        )
                    }
                    refreshSession(session, manual = true)
                }
                else -> if (isCurrent(session)) {
                    _state.update {
                        it.copy(
                            actionInProgress = false,
                            error = result.errorMessage(
                                context,
                                context.getString(dev.kkucharski.mikrusmanager.R.string.err_restart_failed),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun activateAmfetamina() {
        val session = currentSession ?: return
        if (!isCurrent(session)) return
        val isPro = _state.value.info?.isPro ?: false
        viewModelScope.launch {
            if (!isCurrent(session)) return@launch
            _state.update {
                if (isCurrent(session)) it.copy(actionInProgress = true, error = null, message = null) else it
            }
            when (val result = activateUseCase(session.srv, isPro, session.apiKey)) {
                is ActivationResult.Success -> {
                    // Operacja mogła już wykonać się na VPS. Nie przenosimy jej na inny profil;
                    // przy nieaktualnej sesji po prostu pomijamy skutki w UI.
                    if (!isCurrent(session)) return@launch
                    val activation = result.activation
                    activation.status?.let { amfetaminaNotifier.schedule(session.srv, it) }
                    _state.update {
                        it.copy(
                            actionInProgress = false,
                            amfetamina = activation.status
                                ?: it.amfetamina.copy(activating = true, canActivate = false),
                        )
                    }
                    WidgetUpdater.applyOptimisticActivation(
                        context,
                        session.profileId,
                        session.srv,
                        activation.startMs,
                        activation.cooldownMs,
                    )
                    WidgetRefreshWork.runReconcileLater(
                        context,
                        delaySeconds = AmfetaminaOptimistic.CONFIRM_WINDOW_MS / 1000L,
                    )
                    pendingActivationUntil = activation.startMs + PENDING_ACTIVATION_MS
                    nextPendingCheckAt = activation.startMs + PENDING_CHECK_MS
                    refreshSession(session, manual = false)
                }
                is ActivationResult.Failed -> if (isCurrent(session)) {
                    _state.update {
                        it.copy(
                            actionInProgress = false,
                            error = result.error.errorMessage(
                                context,
                                context.getString(dev.kkucharski.mikrusmanager.R.string.err_amf_failed),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    /**
     * Zegar przełącza tryb dashboardu **tego serwera**: automatyczny (odświeżanie co 60 s)
     * albo manualny (pull-to-refresh). Ustawienie zapisywane per serwer.
     */
    fun toggleRefreshMode() {
        val enableAuto = !_state.value.autoRefreshEnabled
        autoEnabled = enableAuto
        currentSrv?.let { modeStore.setAuto(it, enableAuto) }
        nextRefreshAt = 0L
        scheduleNext()
        _state.update {
            it.copy(
                autoRefreshEnabled = enableAuto,
                secondsUntilAutoRefresh = null,
                infoMessage = if (enableAuto) {
                    context.getString(dev.kkucharski.mikrusmanager.R.string.mode_auto_on, intervalSec)
                } else {
                    context.getString(dev.kkucharski.mikrusmanager.R.string.mode_auto_off)
                },
            )
        }
    }

    /** Ręczne odświeżenie (pull-to-refresh). Jeśli minęło mniej niż 60 s — pokazuje komunikat. */
    fun onPullRefresh() {
        val current = _state.value
        if (current.loading) return
        val remaining = pullRefreshRemainingSec(
            autoRefreshEnabled = current.autoRefreshEnabled,
            manualReadyInSec = current.manualReadyInSec,
            secondsUntilAutoRefresh = current.secondsUntilAutoRefresh,
        )
        if (remaining > 0) {
            _state.update {
                it.copy(
                    infoMessage = clockNotice(
                        remainingSec = remaining,
                        isCooldown = current.apiCooldownSec != null,
                        refreshIntervalSec = current.refreshIntervalSec,
                        lastUpdatedLabel = timeOf(current.lastUpdatedEpochMs),
                        cooldownTemplate = context.getString(dev.kkucharski.mikrusmanager.R.string.clock_cooldown),
                        nextTemplate = context.getString(dev.kkucharski.mikrusmanager.R.string.clock_next),
                    ),
                )
            }
            return
        }
        refresh()
    }

    fun loadDatabases() {
        val session = currentSession ?: return
        if (!isCurrent(session)) return
        viewModelScope.launch {
            if (!isCurrent(session)) return@launch
            _state.update {
                if (isCurrent(session)) it.copy(databasesLoading = true, databasesError = null) else it
            }
            when (val result = databasesUseCase(session.srv, session.apiKey)) {
                is ApiResult.Success -> if (isCurrent(session)) {
                    _state.update {
                        it.copy(
                            databasesLoading = false,
                            databases = result.data,
                            databasesLoaded = true,
                            databasesRevealed = false,
                        )
                    }
                }
                else -> if (isCurrent(session)) {
                    _state.update {
                        it.copy(
                            databasesLoading = false,
                            databasesError = result.errorMessage(
                                context,
                                context.getString(dev.kkucharski.mikrusmanager.R.string.err_db_failed),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun revealDatabases() {
        _state.update { it.copy(databasesRevealed = true) }
    }

    fun hideDatabases() {
        _state.update { it.copy(databasesRevealed = false) }
    }

    fun consumeInfoMessage() {
        _state.update { it.copy(infoMessage = null) }
    }

    fun consumeError() {
        _state.update { it.copy(error = null) }
    }

    private fun sectionEnabled(srv: String, section: DashboardSection): Boolean =
        section.key !in configStore.forServer(srv).disabled

    private fun scheduleNext() {
        if (!autoEnabled) {
            nextRefreshAt = 0L
            return
        }
        val now = System.currentTimeMillis()
        nextRefreshAt = maxOf(now, cooldownUntil) + intervalSec * 1000L
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                // W tle licznik jest zbędny — budzimy się rzadziej (mniej pracy CPU/baterii).
                // Auto-odświeżanie danych i tak działa tylko na wierzchu (patrz `foreground`).
                if (!foreground) {
                    delay(BACKGROUND_TICK_MS)
                    continue
                }
                val now = System.currentTimeMillis()
                val cooldownSec = ((cooldownUntil - now).coerceAtLeast(0L) / 1000L).toInt()
                val autoSec = if (autoEnabled && nextRefreshAt > now) {
                    ((nextRefreshAt - now) / 1000L).toInt()
                } else {
                    null
                }
                // Ręczne odświeżenie gotowe, gdy minie cooldown ręczny, backoff API
                // **oraz 60 s od ostatniego pobrania danych** (dane w tym czasie są i tak cache'owane).
                val cacheGuardUntil = _state.value.lastUpdatedEpochMs?.plus(manualCooldownMs) ?: 0L
                val manualReadySec = (
                    (maxOf(manualCooldownUntil, cooldownUntil, cacheGuardUntil) - now)
                        .coerceAtLeast(0L) / 1000L
                    ).toInt()
                // Licznik amfetaminy przeliczamy lokalnie z zapisanych znaczników — bez API i bez logów.
                val amf = _state.value.amfetamina.at(now)
                val activeLeft = amf.activeUntilEpochMs?.let { ((it - now) / 1000L).toInt().coerceAtLeast(0) }
                val cooldownLeft = amf.nextAvailableEpochMs?.let { ((it - now) / 1000L).toInt().coerceAtLeast(0) }

                // Aktywacja amfetaminy: panel potrzebuje do 3 minut — dopyujemy /info, aż potwierdzi.
                if (amf.activating && !amf.isActive && currentSrv != null && now < pendingActivationUntil &&
                    now >= nextPendingCheckAt
                ) {
                    nextPendingCheckAt = now + PENDING_CHECK_MS
                    refresh(manual = false)
                }

                _state.update { current ->
                    val updated = current.copy(
                        amfetamina = amf,
                        amfetaminaActiveRemainingSec = activeLeft,
                        amfetaminaCooldownRemainingSec = cooldownLeft,
                        apiCooldownSec = cooldownSec.takeIf { c -> c > 0 },
                        secondsUntilAutoRefresh = autoSec,
                        manualReadyInSec = manualReadySec,
                    )
                    // Nowy stan emitujemy tylko, gdy coś się realnie zmieniło — mniej rekompozycji UI.
                    if (updated == current) current else updated
                }

                // Auto-odświeżanie tylko, gdy dashboard jest na wierzchu (nie w tle).
                if (autoEnabled &&
                    foreground &&
                    currentSrv != null &&
                    nextRefreshAt > 0L &&
                    now >= nextRefreshAt &&
                    now >= cooldownUntil &&
                    !_state.value.loading
                ) {
                    refresh(manual = false)
                }
                delay(1_000)
            }
        }
    }

    private companion object {
        const val RATE_LIMIT_BACKOFF_MS = 12_000L

        /** Ponowienie startu sesji po błędzie odczytu sekretu: 2 → 60 s, bez restartu aplikacji. */
        const val KEY_READ_RETRY_MIN_MS = 2_000L
        const val KEY_READ_RETRY_MAX_MS = 60_000L

        /** HTTP 403 — API odrzuciło klucz („Niepoprawny klucz API i/lub serwer nie ma dostepu do API”). */
        const val HTTP_FORBIDDEN = 403

        /** Okno oczekiwania na potwierdzenie aktywacji amfetaminy (panel: „do 3 minut”). */
        const val PENDING_ACTIVATION_MS = 4L * 60L * 1000L

        /** Co ile dopytywać `/info` w trakcie oczekiwania na potwierdzenie. */
        const val PENDING_CHECK_MS = 30L * 1000L

        /** W tle licznik odświeża się rzadziej (dashboard widoczny = co 1 s). */
        const val BACKGROUND_TICK_MS = 5_000L
    }
}

private fun ApiResult<*>.err(context: android.content.Context): String? = when (this) {
    is ApiResult.Success -> null
    else -> errorMessage(context)
}

private const val TIMING_TAG = "DashboardTiming"

private fun elapsed(startedAt: Long): Long = SystemClock.elapsedRealtime() - startedAt

private fun timing(message: String) {
    if (BuildConfig.DEBUG) Log.d(TIMING_TAG, message)
}

private fun ApiResult<*>.timingLabel(): String = when (this) {
    is ApiResult.Success -> "success"
    is ApiResult.HttpError -> "http $code"
    is ApiResult.NetworkError -> "network"
    is ApiResult.Unexpected -> "unexpected"
}

private fun timeOf(epochMs: Long?): String {
    if (epochMs == null) return "\u2014"
    return dev.kkucharski.mikrusmanager.util.TimeFormats.time(epochMs)
}

/**
 * Ile sekund zostało do ręcznego odświeżenia.
 *
 * W trybie manualnym obowiązuje wyłącznie 60-sekundowy cooldown ręczny. W automatycznym
 * nie pozwalamy wyprzedzić zaplanowanego odświeżenia, więc bierzemy większą z dwóch wartości.
 */
internal fun pullRefreshRemainingSec(
    autoRefreshEnabled: Boolean,
    manualReadyInSec: Int?,
    secondsUntilAutoRefresh: Int?,
): Int {
    val manual = manualReadyInSec ?: 0
    val auto = secondsUntilAutoRefresh ?: 0
    return if (autoRefreshEnabled) maxOf(manual, auto) else manual
}

/**
 * Komunikat pokazywany po kliknięciu zegara, gdy nie minął jeszcze czas do odświeżenia.
 * Szablony pochodzą z zasobów (PL/EN) — tutaj tylko podstawiamy wartości.
 */
internal fun clockNotice(
    remainingSec: Int,
    isCooldown: Boolean,
    refreshIntervalSec: Int,
    lastUpdatedLabel: String,
    cooldownTemplate: String,
    nextTemplate: String,
): String = if (isCooldown) {
    String.format(cooldownTemplate, lastUpdatedLabel, remainingSec)
} else {
    String.format(nextTemplate, lastUpdatedLabel, remainingSec, refreshIntervalSec)
}

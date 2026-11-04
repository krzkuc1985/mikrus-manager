package dev.kkucharski.mikrusmanager.ui.servers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import dev.kkucharski.mikrusmanager.data.local.AmfetaminaStore
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.accountInfo
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer
import dev.kkucharski.mikrusmanager.domain.model.toWidgetState
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository
import dev.kkucharski.mikrusmanager.worker.StatusWork
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import dev.kkucharski.mikrusmanager.ui.dashboard.DashboardMemoryCache
import dev.kkucharski.mikrusmanager.widget.WidgetNotice
import dev.kkucharski.mikrusmanager.widget.WidgetStore
import dev.kkucharski.mikrusmanager.widget.WidgetUpdater

/** Dodatkowe usługi serwera (dokupowany storage + status amfetaminy). */
data class ServerExtras(
    val storageGb: String? = null,
    val storageExpires: String? = null,
    val amfetaminaState: WidgetAmfetaminaState = WidgetAmfetaminaState.READY,
)

/** Informacja o kluczach API profili — do ostrzeżenia przy usuwaniu serwera. */
private data class KeyInfo(
    val keyedIds: Set<Long> = emptySet(),
    val sharedCount: Map<Long, Int> = emptyMap(),
    /** Profile, których klucza nie udało się odczytać — nie pokazujemy im badge’a „brak klucza”. */
    val unknownIds: Set<Long> = emptySet(),
    /** `false` dopóki nie odczytaliśmy kluczy — wtedy nie pokazujemy znaczków „brak klucza”. */
    val loaded: Boolean = false,
)

data class ServersUiState(
    val profiles: List<ServerProfile> = emptyList(),
    val activeId: Long? = null,
    val infoByProfileId: Map<Long, ServerInfo> = emptyMap(),
    val extrasByProfileId: Map<Long, ServerExtras> = emptyMap(),
    val statusBySrv: Map<String, ServerStatus> = emptyMap(),
    val hostBySrv: Map<String, String> = emptyMap(),
    val refreshing: Boolean = false,
    /** Id profili, które mają zapisany klucz API (EncryptedSharedPreferences). */
    val apiKeyedIds: Set<Long> = emptySet(),
    /** Id profili, których klucza nie udało się odczytać (stan nieznany — bez badge’a „brak klucza”). */
    val apiKeyUnknownIds: Set<Long> = emptySet(),
    /** Dla profilu z kluczem: ilu **innych** profili używa dokładnie tego samego klucza (to samo konto). */
    val sharedKeyCount: Map<Long, Int> = emptyMap(),
    /** Czy klucze zostały już odczytane (żeby nie mrugać znaczkiem „brak klucza” na starcie). */
    val apiKeyInfoLoaded: Boolean = false,
)

/** Czy po usunięciu profilu można usunąć dane serwera (gdy nie ma innego profilu z tym srv). */
internal fun shouldClearServerData(remaining: List<ServerProfile>, srv: String): Boolean =
    remaining.none { it.srv == srv }

/**
 * Zatwierdza dane profilu przez [ProfileRepository.commitProfileData], rozdzielając wyjątki:
 * - `CancellationException` — zawsze ponownie rzucony,
 * - wyjątek **przed** wejściem do [block] (odczyt sekretu / walidacja) — fail-closed, `null`,
 * - wyjątek **w** [block] (błąd aplikacji) — ponownie rzucony, nigdy nie maskowany.
 */
internal suspend fun commitProfileDataSafely(
    repository: ProfileRepository,
    profileId: Long,
    fingerprint: String,
    block: () -> Unit,
): ServerProfile? {
    var blockStarted = false
    return try {
        repository.commitProfileData(profileId, fingerprint) {
            blockStarted = true
            block()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        // Przed blokiem: nieudany odczyt/walidacja → brak zatwierdzenia.
        // W bloku: błąd aplikacji → propagujemy, nie udajemy awarii odczytu.
        if (blockStarted) throw error
        null
    }
}

class ServersViewModel(
    private val profileRepository: ProfileRepository,
    private val serverRepository: ServerRepository,
    private val serverDataStore: ServerDataStore,
    private val sectionCache: SectionCache,
    private val amfetaminaStore: AmfetaminaStore,
    private val statusStore: StatusStore,
    private val statusRepository: StatusRepository,
    private val settingsRepository: SettingsRepository,
    private val appContext: android.content.Context,
) : ViewModel() {

    private val infoByProfileId = MutableStateFlow<Map<Long, ServerInfo>>(emptyMap())
    private val extrasByProfileId = MutableStateFlow<Map<Long, ServerExtras>>(emptyMap())
    private val refreshing = MutableStateFlow(false)
    private val keyInfo = MutableStateFlow(KeyInfo())
    private val statusBySrv = MutableStateFlow<Map<String, ServerStatus>>(emptyMap())
    private val hostBySrv = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Kontekst odświeżenia konta: kto je zlecił, którym kluczem i w której generacji. */
    private data class RefreshContext(
        val generation: Long,
        val profileId: Long,
        val srv: String,
        val fingerprint: String,
    )

    private var refreshGeneration = 0L
    private var currentRefresh: RefreshContext? = null

    init {
        // Najpierw **wspólna baza** (to, co ostatnio pobrał widget/dashboard/lista) — bez sieci.
        viewModelScope.launch { fillCacheFromStore() }

        // Gdy inna powierzchnia zapisze świeże dane (widget/dashboard), lista aktualizuje się bez API.
        viewModelScope.launch {
            serverDataStore.changes.collect { fillCacheFromStore() }
        }

        // Zmiana aktywnego profilu unieważnia trwające odświeżenie starego konta.
        // Spinner gaśnie od razu; nowa operacja ustawi go ponownie.
        // Emisja to tylko sygnał — autorytatywnie czytamy aktualny profil, więc spóźniona
        // emisja A nie może wyczyścić nowszego kontekstu B.
        viewModelScope.launch {
            profileRepository.activeProfile.collect { emitted ->
                val checked = currentRefresh ?: return@collect
                if (emitted?.id == checked.profileId) return@collect

                val active = try {
                    profileRepository.getActive()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Błąd odczytu nie unieważnia kontekstu — isCurrentContext() zweryfikuje.
                    return@collect
                }

                // Po zawieszalnym odczycie unieważniamy wyłącznie ten sam kontekst (generację),
                // który sprawdzaliśmy; nowsza operacja pozostaje nietknięta.
                val current = currentRefresh
                if (current != null &&
                    current.generation == checked.generation &&
                    active?.id != current.profileId
                ) {
                    currentRefresh = null
                    refreshing.value = false
                }
            }
        }

        // Informacja o kluczach API profili — ostrzeżenie przy usuwaniu serwera i znaczek „brak klucza”.
        // `keyChanges` jest konieczne: sama zmiana klucza nie emituje nowej listy profili,
        // a dane pobrane starym kluczem muszą zostać natychmiast unieważnione.
        viewModelScope.launch {
            combine(profileRepository.profiles, profileRepository.keyChanges) { profiles, _ -> profiles }
                .collect { updateKeyInfo() }
        }

        // Status hosta jest wspólny (StatusStore); zmiana z workera/widżetu od razu trafia na listę.
        viewModelScope.launch {
            combine(
                profileRepository.profiles,
                statusStore.changes,
                settingsRepository.settings,
            ) { profiles, _, settings ->
                if (!settings.statusMonitoringEnabled) {
                    emptyMap<String, ServerStatus>() to emptyMap<String, String>()
                } else {
                    profiles.map { it.srv to statusStore.statusFor(it.srv) }.toMap() to
                        profiles.mapNotNull { p -> statusStore.hostFor(p.srv)?.let { p.srv to it } }.toMap()
                }
            }.collect { (statuses, hosts) ->
                statusBySrv.value = statuses
                hostBySrv.value = hosts
            }
        }
    }

    /**
     * Migawka cache wraz z **profilem i odciskiem klucza**, którym ją odczytano.
     * Sam snapshot nie wystarcza: ostateczna decyzja o zapisie należy do
     * `ProfileRepository.commitProfileData`, które sprawdza aktualny klucz profilu.
     */
    private data class ProfileSnapshot(
        val profileId: Long,
        val fingerprint: String,
        val data: ServerDataSnapshot,
    )

    /**
     * Migawki z jednej bazy — **osobno dla każdego profilu i jego klucza API**.
     * `ServerRepository.cached` filtruje sekcje po odcisku klucza, więc profil nigdy
     * nie dostanie danych zapisanych innym kluczem. Odczyt klucza nie jest jednak
     * autorytatywny — zatwierdzenie wykonuje [applySnapshots] przez `commitProfileData`.
     *
     * `null` oznacza, że nie udało się odczytać listy profili (np. chwilowy błąd DataStore) —
     * **nie** jest to pusta lista. Błąd odczytu sekretu jednego profilu pomija tylko jego migawkę.
     */
    private suspend fun cachedSnapshots(): List<ProfileSnapshot>? {
        val profiles = try {
            profileRepository.profiles.first()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return null
        }
        if (profiles.isEmpty()) return emptyList()
        return profiles.mapNotNull { profile ->
            when (val read = readApiKey(profile.id)) {
                KeyRead.Failed -> null
                is KeyRead.Value -> {
                    val key = read.key?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val fingerprint = ApiKeyFingerprint.of(key)
                        ?: return@mapNotNull null
                    serverRepository.cached(profile.srv, key)?.let {
                        ProfileSnapshot(profile.id, fingerprint, it)
                    }
                }
            }
        }
    }

    /**
     * Wczytuje migawki z cache i zatwierdza je w stanie. Błąd odczytu listy profili
     * (DataStore) nie kończy kolektora — planuje kontrolowane ponowienie.
     */
    private suspend fun fillCacheFromStore() {
        val snapshots = cachedSnapshots()
        if (snapshots == null) {
            scheduleCacheFillRetry()
            return
        }
        cacheFillRetryDelayMs = CACHE_FILL_RETRY_MIN_MS
        applySnapshots(snapshots)
    }

    /** Jedno oczekujące ponowienie cache fill; backoff 2 → 60 s; anulowanie VM przerywa oczekiwanie. */
    private fun scheduleCacheFillRetry() {
        if (cacheFillRetryJob?.isActive == true) return
        val delayMs = cacheFillRetryDelayMs
        cacheFillRetryDelayMs = (cacheFillRetryDelayMs * 2).coerceAtMost(CACHE_FILL_RETRY_MAX_MS)
        cacheFillRetryJob = viewModelScope.launch {
            delay(delayMs)
            cacheFillRetryJob = null
            fillCacheFromStore()
        }
    }

    /**
     * Wypełnia listę danymi ze wspólnej bazy **tylko tam, gdzie nie mamy jeszcze danych
     * dla danego profilu** (fill-only) i tylko dla **aktualnego** klucza profilu.
     *
     * Każda migawka jest zatwierdzana przez `commitProfileData(profileId, fingerprint)`:
     * profil musi nadal istnieć i mieć ten sam klucz. Migawka odczytana przed zmianą
     * klucza nie może więc zostać zapisana po invalidacji.
     */
    private suspend fun applySnapshots(snapshots: List<ProfileSnapshot>) {
        if (snapshots.isEmpty()) return
        val now = System.currentTimeMillis()
        for (snapshot in snapshots) {
            commitProfileDataSafely(profileRepository, snapshot.profileId, snapshot.fingerprint) {
                // Sekcja zatwierdzająca: bez operacji zawieszających, fill-only na bieżącym stanie.
                val profileId = snapshot.profileId
                if (infoByProfileId.value[profileId] == null) {
                    snapshot.data.usableDisplayInfo(now)?.let { displayInfo ->
                        infoByProfileId.value = infoByProfileId.value + (profileId to displayInfo)
                    }
                }
                if (extrasByProfileId.value[profileId] == null && snapshot.data.isStatsUsable(now)) {
                    extrasByProfileId.value = extrasByProfileId.value + (
                        profileId to ServerExtras(
                            storageGb = snapshot.data.stats?.storage?.let {
                                "${it.totalBytes / (1024L * 1024 * 1024)} GB"
                            },
                            storageExpires = snapshot.data.info?.expiresStorage,
                            amfetaminaState = snapshot.data.info?.amfetamina?.toWidgetState()
                                ?: WidgetAmfetaminaState.READY,
                        )
                    )
                }
            }
        }
    }

    /** Ręczne odświeżenie (pull-to-refresh). */
    fun refresh() {
        viewModelScope.launch {
            // Klucz czytamy na świeżo: mógł zostać dopisany na dashboardzie (albo zmieniony w panelu),
            // a lista profili nie zmienia się przy samym zapisie klucza.
            val active = profileRepository.getActive() ?: return@launch
            // Błąd odczytu sekretu to **stan nieznany**, nie brak klucza: bez zapytań sieciowych,
            // bez oznaczania profilu jako „bez klucza”. Kolejne odświeżenie (albo retry odczytów
            // z `updateKeyInfo`) wznowi pracę po odzyskaniu dostępu do sekretu.
            val key = when (val read = readApiKey(active.id)) {
                KeyRead.Failed -> return@launch
                is KeyRead.Value -> read.key
            }
            if (key.isNullOrBlank()) {
                // Bez klucza API nie pobierzemy listy — dashboard poprosi o klucz przy wejściu.
                refreshKeyInfo()
                return@launch
            }
            val fingerprint = ApiKeyFingerprint.of(key) ?: return@launch

            // To samo konto/klucz już się odświeża — scalamy, bo wynik będzie ten sam.
            val running = currentRefresh
            if (running != null && running.profileId == active.id && running.fingerprint == fingerprint) {
                return@launch
            }

            val context = RefreshContext(
                generation = ++refreshGeneration,
                profileId = active.id,
                srv = active.srv,
                fingerprint = fingerprint,
            )
            currentRefresh = context
            refreshing.value = true
            try {
                load(context, key)
            } finally {
                // Tylko bieżąca operacja wyłącza spinner — stara nie zeruje stanu nowszej.
                if (currentRefresh?.generation == context.generation) {
                    currentRefresh = null
                    refreshing.value = false
                }
            }
        }
    }

    /**
     * Czy operacja nadal należy do aktualnego kontekstu (generacja + aktywne `profileId` + klucz)?
     * Wywoływane po istotnych oczekiwaniach; błąd odczytu sekretu = brak zaufania (`false`).
     */
    private suspend fun isCurrentContext(context: RefreshContext): Boolean {
        if (!isCurrentGeneration(context)) return false
        val active = try {
            profileRepository.getActive()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return false
        } ?: return false
        if (active.id != context.profileId) return false
        return when (val read = readApiKey(active.id)) {
            KeyRead.Failed -> false
            is KeyRead.Value -> ApiKeyFingerprint.of(read.key) == context.fingerprint
        }
    }

    private fun isCurrentGeneration(context: RefreshContext): Boolean =
        currentRefresh?.generation == context.generation

    /**
     * Importuje brakujące serwery konta. Przed **każdym** zapisem sprawdza kontekst
     * (generacja, aktywny profil, klucz), a sam zapis jest atomowy względem zmiany
     * aktywnego profilu (`addProfileIfActive` pod wspólną blokadą mutacji).
     *
     * @return `false`, gdy kontekst przestał być aktualny — dalszy import oraz efekty konta
     *         (fallback/status) muszą zostać zatrzymane.
     */
    private suspend fun importNewServers(
        context: RefreshContext,
        servers: List<ServerInfo>,
        existingSrv: Set<String>,
    ): Boolean {
        for (server in servers) {
            if (server.serverId in existingSrv) continue
            if (!isCurrentContext(context)) return false
            profileRepository.addProfileIfActive(
                expectedActiveProfileId = context.profileId,
                expectedFingerprint = context.fingerprint,
                srv = server.serverId,
                alias = server.serverName?.takeIf { it.isNotBlank() },
                apiKey = "",
                // Metadane z `/serwery` — dzięki nim profil bez klucza ma co pokazać na liście.
                expires = server.expires,
                ramMb = server.ramMb,
                diskGb = server.diskGb,
            ) ?: return false
        }
        return true
    }

    /** Odświeża znaczniki „brak klucza” (bez sieci) — np. po powrocie z dashboardu, gdzie dopisano klucz. */
    fun refreshKeyInfo() {
        viewModelScope.launch { updateKeyInfo() }
    }

    /** Odcisk klucza per profil — pozwala wykryć zmianę klucza bez trzymania sekretu. */
    private val knownKeyFingerprints = mutableMapOf<Long, String?>()

    /** Oczekujące ponowienie odczytu sekretów (jedno na raz) i aktualny backoff. */
    private var keyInfoRetryJob: Job? = null
    private var keyInfoRetryDelayMs = KEY_INFO_RETRY_MIN_MS

    /** Oczekujące ponowienie cache fill po błędzie odczytu listy profili (jedno na raz). */
    private var cacheFillRetryJob: Job? = null
    private var cacheFillRetryDelayMs = CACHE_FILL_RETRY_MIN_MS

    /**
     * Serializuje przebiegi [updateKeyInfo]: kolektor `combine` i `refreshKeyInfo()` nie mogą
     * się przeplatać, bo starszy przebieg nadpisałby `knownKeyFingerprints` nowszego.
     */
    private val keyInfoMutex = Mutex()

    /** Wynik odczytu klucza: udany (klucz albo jego brak) lub błąd odczytu. */
    private sealed interface KeyRead {
        data class Value(val key: String?) : KeyRead
        data object Failed : KeyRead
    }

    private suspend fun updateKeyInfo() {
        // `null` = nie udało się odczytać listy profili → trzeba ponowić.
        val retryNeeded = keyInfoMutex.withLock { updateKeyInfoLocked() } ?: true
        if (retryNeeded) {
            scheduleKeyInfoRetry()
        } else {
            keyInfoRetryDelayMs = KEY_INFO_RETRY_MIN_MS
        }
    }

    /**
     * Jeden przebieg pod `keyInfoMutex`. Zwraca `true`, jeśli trzeba ponowić odczyt,
     * albo `null`, gdy nie udało się odczytać listy profili (też ponowienie).
     * Błąd odczytu jednego sekretu nie przerywa przetwarzania pozostałych profili;
     * błędy czystych operacji na mapach nie są maskowane.
     */
    private suspend fun updateKeyInfoLocked(): Boolean? {
        val list = try {
            profileRepository.profiles.first()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Tylko odczyt listy jest „przejściowy” — reszta przebiegu to czyste operacje.
            return null
        }
        val reads = list.associate { it.id to readApiKey(it.id) }

        val fingerprints = mutableMapOf<Long, String?>()
        val failedIds = mutableSetOf<Long>()
        reads.forEach { (id, read) ->
            when (read) {
                is KeyRead.Value -> fingerprints[id] = ApiKeyFingerprint.of(read.key)
                KeyRead.Failed -> failedIds += id
            }
        }

        // Fail-closed: bez potwierdzenia klucza nie prezentujemy danych szczegółowych.
        // Błąd odczytu **nie** jest traktowany jak usunięcie klucza (`known` zostaje).
        failedIds.forEach { dropProfileData(it) }

        invalidateDataForChangedKeys(fingerprints, failedIds)
        updateKeyInfoState(fingerprints, failedIds)
        return failedIds.isNotEmpty()
    }

    private suspend fun readApiKey(profileId: Long): KeyRead =
        try {
            KeyRead.Value(profileRepository.getApiKey(profileId))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Bez logowania sekretów/odcisków. Wyjątek != brak klucza.
            KeyRead.Failed
        }

    /**
     * Dane szczegółowe profilu są ważne tylko dla klucza, którym zostały pobrane.
     * Zmiana lub usunięcie klucza (a także usunięcie profilu) natychmiast czyści
     * `infoByProfileId` i `extrasByProfileId` **tego** profilu — bez czekania na odświeżenie.
     *
     * Profile, których sekretu nie udało się odczytać, zachowują znany odcisk
     * (nie są traktowane jak usunięte ani jak profil bez klucza).
     */
    private fun invalidateDataForChangedKeys(
        fingerprints: Map<Long, String?>,
        failedIds: Set<Long>,
    ) {
        val changed = fingerprints.filter { (id, fingerprint) ->
            knownKeyFingerprints.containsKey(id) && knownKeyFingerprints[id] != fingerprint
        }.keys
        // Usunięte profile: nie ma ich na liście i nie są to chwilowe błędy odczytu.
        val removed = knownKeyFingerprints.keys - fingerprints.keys - failedIds
        (changed + removed).forEach { dropProfileData(it) }

        knownKeyFingerprints.keys.retainAll(fingerprints.keys + failedIds)
        fingerprints.forEach { (id, fingerprint) -> knownKeyFingerprints[id] = fingerprint }
    }

    /**
     * Znaczniki „brak klucza” i wspólne klucze. Dla profili z błędem odczytu zachowujemy
     * poprzedni stan — awaria odczytu nie może udawać, że profil stracił klucz.
     */
    private fun updateKeyInfoState(
        fingerprints: Map<Long, String?>,
        failedIds: Set<Long>,
    ) {
        val previous = keyInfo.value
        val keyedIds = buildSet {
            fingerprints.forEach { (id, fingerprint) -> if (fingerprint != null) add(id) }
            failedIds.forEach { id -> if (knownKeyFingerprints[id] != null) add(id) }
        }
        val sharedCount = fingerprints.mapValues { (id, key) ->
            if (key == null) {
                0
            } else {
                fingerprints.count { (otherId, otherKey) -> otherId != id && otherKey == key }
            }
        } + failedIds.associateWith { previous.sharedCount[it] ?: 0 }
        keyInfo.value = KeyInfo(
            keyedIds = keyedIds,
            sharedCount = sharedCount,
            unknownIds = failedIds,
            loaded = true,
        )
    }

    private fun dropProfileData(profileId: Long) {
        infoByProfileId.value = infoByProfileId.value - profileId
        extrasByProfileId.value = extrasByProfileId.value - profileId
    }

    /**
     * Ponowienie po błędzie odczytu sekretów — z backoffem, żeby nie tworzyć szybkiej pętli.
     * Jedno oczekujące ponowienie na raz; anulowanie `viewModelScope` przerywa oczekiwanie.
     */
    private fun scheduleKeyInfoRetry() {
        if (keyInfoRetryJob?.isActive == true) return
        val delayMs = keyInfoRetryDelayMs
        keyInfoRetryDelayMs = (keyInfoRetryDelayMs * 2).coerceAtMost(KEY_INFO_RETRY_MAX_MS)
        keyInfoRetryJob = viewModelScope.launch {
            delay(delayMs)
            keyInfoRetryJob = null
            updateKeyInfo()
        }
    }

    private suspend fun load(context: RefreshContext, key: String) {
        val result = serverRepository.listServersWithKey(context.srv, key)
        val servers = (result as? ApiResult.Success)?.data ?: emptyList()

        if (servers.isEmpty()) {
            // Nie udało się pobrać listy (np. limit) — nie kasujemy wcześniejszych danych.
            return
        }

        val profiles = profileRepository.profiles.first()
        // Klucze czytamy bezpiecznie: `KeyRead.Failed` = stan nieznany (pomijamy ten profil,
        // nie traktujemy go jak profil bez klucza i nie ruszamy jego wcześniejszych danych).
        val keyByProfileId = profiles.associate { it.id to readApiKey(it.id) }
        val profilesBySrv = profiles.groupBy { it.srv }

        // Po powrocie `/serwery` (i odczytach kluczy) sprawdzamy pełny kontekst: generację,
        // aktywne `profileId` i aktualny fingerprint. Nieaktualna operacja nie może
        // importować serwerów, robić fallbacku ani psuć stanu nowszej operacji.
        val accountCurrent = isCurrentContext(context)
        if (accountCurrent) {
            // Nowe serwery na koncie dodajemy bez klucza — obecna polityka importu.
            val existingSrv = profiles.map { it.srv }.toSet()
            if (!importNewServers(context, servers, existingSrv)) return

            // Podsumowanie z `/serwery` pochodzi z klucza **aktywnego** profilu. Każde
            // przypisanie zatwierdza `commitProfileData(profileId, requestFingerprint)`:
            // profil musi nadal istnieć i mieć **aktualnie** ten sam klucz. Dzięki temu
            // podsumowanie pobrane starym kluczem nie trafi do stanu po invalidacji,
            // a profil bez klucza nie dostanie cudzych danych.
            val requestFingerprint = ApiKeyFingerprint.of(key)
            if (requestFingerprint != null) {
                servers.forEach { server ->
                    for (profile in profilesBySrv[server.serverId].orEmpty()) {
                        commitProfileDataSafely(profileRepository, profile.id, requestFingerprint) {
                            // Fill-only na aktualnym stanie: świeższe `/info` nie może zostać nadpisane.
                            if (infoByProfileId.value[profile.id] == null) {
                                infoByProfileId.value =
                                    infoByProfileId.value + (profile.id to server)
                            }
                        }
                    }
                }
            }

            // Nowe/nieznane VPS: automatyczne wykrycie hosta z redirectu .mikrus.xyz.
            // Robimy to poza pętlą `/info`, żeby nie blokować listy; cache statusu odświeży się od razu.
            viewModelScope.launch {
                runCatching {
                    statusRepository.detectMissingHosts(
                        profileRepository.profiles.first().map { it.srv },
                    )
                }
                StatusWork.refreshNow(appContext)
            }
        }

        // Każdy profil odpytujemy jego własnym kluczem. Wynik zapisujemy pod profileId,
        // nawet jeśli kilka profili wskazuje ten sam srv. Dane są per profil i przechodzą
        // przez commitProfileData, więc po zmianie aktywnego konta się nie mieszają;
        // przy supersesji generacji przestajemy jednak odpytywać kolejne serwery.
        for (server in servers) {
            if (!isCurrentGeneration(context)) return
            val matchingProfiles = profilesBySrv[server.serverId].orEmpty()
            for (profile in matchingProfiles) {
                // `previous` czytamy ze stanu, a nie z lokalnej kopii — profil mógł zostać
                // usunięty albo zaktualizowany w trakcie wcześniejszych zapytań.
                val previous = extrasByProfileId.value[profile.id]
                val read = keyByProfileId[profile.id]
                // Fail-closed: bez potwierdzonego klucza nie wolno odpytywać API ani
                // nadpisywać danych zebranych wcześniej (błąd odczytu ≠ brak klucza).
                if (isFrogServer(profile.srv) || read !is KeyRead.Value) continue
                val profileKey = read.key
                if (profileKey.isNullOrBlank()) {
                    // Bez własnego klucza nie wolno pożyczać klucza innego profilu.
                    continue
                }
                val profileFingerprint = ApiKeyFingerprint.of(profileKey) ?: continue

                val infoData = (serverRepository.getInfoWithKey(server.serverId, profileKey)
                    as? ApiResult.Success)?.data
                if (infoData == null) continue

                val hasStorage = infoData.expiresStorage != null
                val storageGb = if (hasStorage) {
                    if (previous?.storageGb != null &&
                        previous.storageExpires == infoData.expiresStorage
                    ) {
                        previous.storageGb
                    } else {
                        fetchStorageGb(server.serverId, profileKey) ?: previous?.storageGb
                    }
                } else {
                    null
                }

                val amfState = infoData.amfetamina?.toWidgetState()
                    ?: previous?.amfetaminaState
                    ?: WidgetAmfetaminaState.READY

                // Atomowe zatwierdzenie: sprawdzenie istnienia profilu i zgodności klucza
                // oraz zapis map wykonują się pod tą samą blokadą per profil, której używają
                // `setApiKey` i `removeProfile`. Dzięki temu wynik starego klucza nigdy nie
                // trafi do stanu **po** zatwierdzeniu zmiany klucza i po invalidacji.
                val currentProfile = commitProfileDataSafely(
                    profileRepository,
                    profile.id,
                    profileFingerprint,
                ) {
                    // Sekcja zatwierdzająca: bez operacji zawieszających.
                    infoByProfileId.value = infoByProfileId.value + (profile.id to infoData)
                    extrasByProfileId.value = extrasByProfileId.value + (
                        profile.id to ServerExtras(
                            storageGb = storageGb,
                            storageExpires = infoData.expiresStorage,
                            amfetaminaState = amfState,
                        )
                    )
                } ?: continue

                // Alias aktualizujemy na profilu, którego klucz wykonał `/info`
                // (świeży odczyt — profil mógł się zmienić w trakcie zapytania).
                // Pusta nazwa nie może wyczyścić zapisanego aliasu (np. chwilowy brak pola).
                val apiName = infoData.serverName?.takeIf { it.isNotBlank() }
                if (apiName != null && currentProfile.alias != apiName) {
                    profileRepository.updateProfile(currentProfile.copy(alias = apiName))
                }
            }
        }
    }

    /** Rozmiar `/storage` z `/stats` (retry na 429 obsługuje warstwa sieci). */
    private suspend fun fetchStorageGb(srv: String, key: String): String? {
        val result = serverRepository.getStatsWithKey(srv, key)
        if (result !is ApiResult.Success) return null
        val disk = result.data.disks.firstOrNull { it.mount.equals("/storage", ignoreCase = true) }
            ?: result.data.disks.firstOrNull { it.mount.contains("storage", ignoreCase = true) }
        return disk?.let { "${it.totalBytes / (1024L * 1024 * 1024)} GB" }
    }

    val state: StateFlow<ServersUiState> =
        combine(
            combine(
                profileRepository.profiles,
                profileRepository.activeProfile,
                infoByProfileId,
                extrasByProfileId,
                refreshing,
            ) { list, active, info, extras, isRefreshing ->
                ServersUiState(
                    profiles = list,
                    activeId = active?.id,
                    infoByProfileId = info,
                    extrasByProfileId = extras,
                    refreshing = isRefreshing,
                )
            },
            keyInfo,
            amfetaminaStore.changes,
            statusBySrv,
            hostBySrv,
        ) { base, keys, _, statuses, hosts ->
            val now = System.currentTimeMillis()
            // Aktywacja z widgetu/dashboardu jest widoczna od razu na liście (piorun),
            // zanim pełne odświeżenie `/info` to potwierdzi.
            val srvById = base.profiles.associate { it.id to it.srv }
            val extras = base.extrasByProfileId.mapValues { (profileId, entry) ->
                val srv = srvById[profileId] ?: return@mapValues entry
                val display = amfetaminaStore.displayState(entry.amfetaminaState, srv, now)
                if (display == entry.amfetaminaState) entry else entry.copy(amfetaminaState = display)
            }
            // Fallback dla profili bez `/info` (np. bez klucza API): metadane zapisane przy
            // imporcie z `/serwery`. Nie nadpisuje świeżych danych z `/info` ani cache.
            val info = base.infoByProfileId.toMutableMap()
            base.profiles.forEach { profile ->
                if (info[profile.id] == null) {
                    profile.accountInfo()?.let { info[profile.id] = it }
                }
            }
            base.copy(
                infoByProfileId = info,
                extrasByProfileId = extras,
                statusBySrv = statuses,
                hostBySrv = hosts,
                apiKeyedIds = keys.keyedIds,
                apiKeyUnknownIds = keys.unknownIds,
                sharedKeyCount = keys.sharedCount,
                apiKeyInfoLoaded = keys.loaded,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServersUiState())

    /** Ostatnie zlecenie otwarcia serwera — nowsze kliknięcie anuluje poprzednie. */
    private var activationJob: Job? = null

    /**
     * Ustawia aktywny profil i **dopiero po zapisie** wywołuje [onActivated] (nawigację).
     *
     * Wcześniej `setActive` leciało w `viewModelScope`, a nawigacja następowała od razu:
     * dashboard startował z poprzednim profilem i pokazywał dane innego serwera, dopóki
     * nowa emisja `activeProfile` nie dotarła. Tutaj dashboard powstaje już po zapisie,
     * więc jego pierwsza sesja dotyczy wybranego serwera.
     *
     * Kolejne kliknięcia w krótkim czasie: wygrywa **ostatnie** (poprzednie zadanie jest
     * anulowane), a nawigacja zdarza się co najwyżej raz — do aktualnego wyboru.
     * Błąd zapisu nie nawiguje i nie zostawia użytkownika na pustym dashboardzie.
     */
    fun activate(id: Long, onActivated: () -> Unit) {
        activationJob?.cancel()
        activationJob = viewModelScope.launch {
            try {
                profileRepository.setActive(id)
                ensureActive()
                onActivated()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Zapis nie udał się — zostajemy na liście serwerów.
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            val target = profileRepository.profiles.first().firstOrNull { it.id == id } ?: return@launch
            profileRepository.removeProfile(id)
            DashboardMemoryCache.clear(id)
            sectionCache.remove(id, target.srv)
            infoByProfileId.value = infoByProfileId.value - id
            extrasByProfileId.value = extrasByProfileId.value - id

            val remaining = profileRepository.profiles.first()
            if (shouldClearServerData(remaining, target.srv)) {
                // Dane serwera wspólne dla profili o tym samym srv usuwamy tylko wtedy,
                // gdy nie ma już innego profilu wskazującego na ten serwer.
                serverDataStore.remove(target.srv)
                statusStore.remove(target.srv)
                amfetaminaStore.remove(target.srv)
            }

            // Widgety przypisane do usuwanego profilu: czyścimy migawkę, zostawiamy konfigurację.
            val widgets = WidgetStore(appContext)
            val ids = widgets.widgetsForProfile(id)
            ids.forEach { widgetId ->
                widgets.clearSnapshot(widgetId)
                widgets.saveNotice(widgetId, WidgetNotice.NO_SERVER)
            }
            if (ids.isNotEmpty()) WidgetUpdater.render(appContext)
        }
    }

    /** Ręczna zmiana kolejności serwerów (drag & drop). */
    fun move(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { profileRepository.moveProfile(fromIndex, toIndex) }
    }

    private companion object {
        /** Ponowienie odczytu sekretów po błędzie — z backoffem, bez szybkiej pętli. */
        const val KEY_INFO_RETRY_MIN_MS = 2_000L
        const val KEY_INFO_RETRY_MAX_MS = 60_000L

        /** Ponowienie cache fill po błędzie odczytu listy profili — j.w. */
        const val CACHE_FILL_RETRY_MIN_MS = 2_000L
        const val CACHE_FILL_RETRY_MAX_MS = 60_000L
    }
}

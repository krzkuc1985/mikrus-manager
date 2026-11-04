package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerSummaryDto
import dev.kkucharski.mikrusmanager.data.remote.dto.StatsDto
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot

/**
 * **Jedna wspólna baza** podglądu serwerów: `/info`, `/stats` oraz **podsumowanie z `/serwery`**.
 *
 * Każda powierzchnia (widget, lista, dashboard) po udanym pobraniu zapisuje tu surowe DTO,
 * a pozostałe powierzchnie czytają je **zanim** wyjdą do API. Dzięki temu odświeżenie widgetu
 * 50 s temu jest od razu widoczne w aplikacji (i odwrotnie) bez zużywania limitu.
 * Podsumowanie `/serwery` utrwala też **Frogi** (brak API) i serwery bez klucza — wcześniej
 * ginęły po usunięciu `ServerDetailsStore`.
 *
 * - `SharedPreferences` (a nie DataStore), żeby odczyt był **synchroniczny** i natychmiastowy.
 * - TTL = [ServerDataSnapshot.TTL_MS] (60 s) — zgodny z cache API i `ApiCache`.
 * - **Nie przechowujemy** `/db` (hasła) ani logów — tylko dane podglądu.
 * - **Izolacja profili:** każda sekcja (`/info`, `/stats`, `/serwery`) pamięta odcisk klucza API,
 *   którym została pobrana. Odczyt wymaga zgodnego odcisku, a wpis bez odcisku (sprzed P2-01A)
 *   jest traktowany jak brak cache — nigdy jak zgodny z dowolnym kluczem.
 */
class ServerDataStore internal constructor(
    private val prefs: SharedPreferences,
) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
    )

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val _changes = MutableStateFlow(0L)

    /** Wersja bazy — rośnie po każdym zapisie; ekrany mogą się odświeżyć bez sieci. */
    val changes: StateFlow<Long> = _changes.asStateFlow()

    /** Zdekodowane wpisy — SharedPreferences trzyma JSON, a my nie chcemy dekodować go przy każdym odczycie. */
    private val cache = ConcurrentHashMap<String, ServerData>()

    /**
     * Jedna blokada na serwer. `computeIfAbsent` jest atomowe — `getOrPut` mogłoby
     * utworzyć dwie różne blokady dla tego samego `srv` przy wyścigu.
     */
    private val locks = ConcurrentHashMap<String, Any>()

    private fun lockFor(srv: String): Any = locks.computeIfAbsent(srv) { Any() }

    fun get(srv: String): ServerData? = synchronized(lockFor(srv)) {
        cache[srv] ?: decode(srv)?.also { cache[srv] = it }
    }

    /** Wszystkie zapisane serwery (np. do natychmiastowego wypełnienia listy po starcie). */
    fun all(): Map<String, ServerData> = prefs.all.keys
        .asSequence()
        .filter { it.startsWith(PREFIX) }
        .mapNotNull { key ->
            val srv = key.removePrefix(PREFIX)
            get(srv)?.let { srv to it }
        }
        .toMap()

    fun putInfo(
        srv: String,
        info: ServerInfoDto,
        apiKeyFingerprint: String,
        at: Long = System.currentTimeMillis(),
    ) {
        require(apiKeyFingerprint.isNotBlank()) { "Brak odcisku klucza API dla /info" }
        update(srv) { it.copy(info = info, infoAt = at, infoFingerprint = apiKeyFingerprint) }
    }

    fun putStats(
        srv: String,
        stats: StatsDto,
        apiKeyFingerprint: String,
        at: Long = System.currentTimeMillis(),
    ) {
        require(apiKeyFingerprint.isNotBlank()) { "Brak odcisku klucza API dla /stats" }
        update(srv) { it.copy(stats = stats, statsAt = at, statsFingerprint = apiKeyFingerprint) }
    }

    /**
     * Podsumowanie z `/serwery` — dla Frogów i serwerów bez klucza, gdy `/info` nie jest dostępne.
     * Nie ma TTL: trzyma ostatni znany opis, aż lista konta zostanie odświeżona.
     */
    fun putSummary(
        srv: String,
        summary: ServerSummaryDto,
        apiKeyFingerprint: String,
        at: Long = System.currentTimeMillis(),
    ) {
        require(apiKeyFingerprint.isNotBlank()) { "Brak odcisku klucza API dla /serwery" }
        update(srv) {
            it.copy(summary = summary, summaryAt = at, summaryFingerprint = apiKeyFingerprint)
        }
    }

    /**
     * Po mutacji (`/amfetamina`, `/restart`) stary `/info`/`/stats` nie jest już prawdą.
     * Czyścimy dane, ale zostawiamy wpis i podsumowanie `/serwery` (to się nie zmienia).
     */
    fun invalidate(srv: String) =
        update(srv) {
            it.copy(
                info = null,
                stats = null,
                infoAt = 0L,
                statsAt = 0L,
                infoFingerprint = null,
                statsFingerprint = null,
            )
        }

    fun remove(srv: String) {
        val removed = synchronized(lockFor(srv)) {
            val hadPrefs = prefs.contains("$PREFIX$srv")
            if (hadPrefs) {
                prefs.edit().remove("$PREFIX$srv").apply()
            }
            val hadCache = cache.remove(srv) != null
            hadPrefs || hadCache
        }
        if (removed) notifyChanged()
    }

    private fun decode(srv: String): ServerData? {
        val raw = prefs.getString("$PREFIX$srv", null) ?: return null
        val payload = runCatching { json.decodeFromString<ServerDataPayload>(raw) }.getOrNull()
            ?: return null
        return ServerData(
            srv = srv,
            info = payload.info,
            summary = payload.summary,
            stats = payload.stats,
            infoAt = payload.infoAt,
            summaryAt = payload.summaryAt,
            statsAt = payload.statsAt,
            infoFingerprint = payload.infoFingerprint,
            summaryFingerprint = payload.summaryFingerprint,
            statsFingerprint = payload.statsFingerprint,
        )
    }

    private fun update(srv: String, transform: (ServerDataPayload) -> ServerDataPayload) {
        synchronized(lockFor(srv)) {
            val current = get(srv)?.toPayload() ?: ServerDataPayload()
            val next = transform(current)
            prefs.edit()
                .putString("$PREFIX$srv", json.encodeToString(next))
                .apply()
            cache[srv] = ServerData(
                srv = srv,
                info = next.info,
                summary = next.summary,
                stats = next.stats,
                infoAt = next.infoAt,
                summaryAt = next.summaryAt,
                statsAt = next.statsAt,
                infoFingerprint = next.infoFingerprint,
                summaryFingerprint = next.summaryFingerprint,
                statsFingerprint = next.statsFingerprint,
            )
        }
        notifyChanged()
    }

    private fun notifyChanged() {
        _changes.value = System.currentTimeMillis()
    }

    private companion object {
        const val PREFS = "mikrus_server_data"
        const val PREFIX = "data_"
    }
}

/** Wspólne dane jednego serwera (DTO z API — mapowane na domenę przy odczycie). */
data class ServerData(
    val srv: String,
    private val info: ServerInfoDto? = null,
    private val summary: ServerSummaryDto? = null,
    private val stats: StatsDto? = null,
    val infoAt: Long = 0L,
    val summaryAt: Long = 0L,
    val statsAt: Long = 0L,
    val infoFingerprint: String? = null,
    val summaryFingerprint: String? = null,
    val statsFingerprint: String? = null,
) {
    /**
     * `/info` **tylko dla zgodnego klucza**. Brak odcisku (stary wpis) = brak zaufania,
     * więc zwracamy `null` — nigdy nie traktujemy go jako zgodnego z dowolnym kluczem.
     */
    fun infoFor(apiKeyFingerprint: String?): ServerInfoDto? =
        info?.takeIf { apiKeyFingerprint != null && infoFingerprint == apiKeyFingerprint }

    /** Podsumowanie `/serwery` tylko dla zgodnego klucza (tak samo jak [infoFor]). */
    fun summaryFor(apiKeyFingerprint: String?): ServerSummaryDto? =
        summary?.takeIf { apiKeyFingerprint != null && summaryFingerprint == apiKeyFingerprint }

    /** `/stats` tylko dla zgodnego klucza. */
    fun statsFor(apiKeyFingerprint: String?): StatsDto? =
        stats?.takeIf { apiKeyFingerprint != null && statsFingerprint == apiKeyFingerprint }

    /**
     * Migracja do postaci trwałego zapisu (read-modify-write w [ServerDataStore]).
     * `internal`, bo surowe sekcje nie mogą być czytane z pominięciem kontroli fingerprintu.
     */
    internal fun toPayload(): ServerDataPayload = ServerDataPayload(
        info = info,
        summary = summary,
        stats = stats,
        infoAt = infoAt,
        summaryAt = summaryAt,
        statsAt = statsAt,
        infoFingerprint = infoFingerprint,
        summaryFingerprint = summaryFingerprint,
        statsFingerprint = statsFingerprint,
    )

    fun infoFreshFor(
        apiKeyFingerprint: String?,
        now: Long = System.currentTimeMillis(),
    ): Boolean = infoFor(apiKeyFingerprint) != null &&
        infoAt > 0L && now - infoAt <= ServerDataSnapshot.TTL_MS

    fun statsFreshFor(
        apiKeyFingerprint: String?,
        now: Long = System.currentTimeMillis(),
    ): Boolean = statsFor(apiKeyFingerprint) != null &&
        statsAt > 0L && now - statsAt <= ServerDataSnapshot.TTL_MS
}


@Serializable
internal data class ServerDataPayload(
    val info: ServerInfoDto? = null,
    val summary: ServerSummaryDto? = null,
    val stats: StatsDto? = null,
    val infoAt: Long = 0L,
    val summaryAt: Long = 0L,
    val statsAt: Long = 0L,
    /** SHA-256 klucza API, którym pobrano `/info`; `null` = stary wpis bez metadanych. */
    val infoFingerprint: String? = null,
    /** SHA-256 klucza API, którym pobrano `/serwery`. */
    val summaryFingerprint: String? = null,
    /** SHA-256 klucza API, którym pobrano `/stats`. */
    val statsFingerprint: String? = null,
)

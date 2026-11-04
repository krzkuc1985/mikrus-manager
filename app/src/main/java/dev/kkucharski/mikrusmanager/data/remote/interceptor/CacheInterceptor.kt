package dev.kkucharski.mikrusmanager.data.remote.interceptor

import java.util.concurrent.ConcurrentHashMap
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import dev.kkucharski.mikrusmanager.domain.model.CacheTtl
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint

/**
 * Lokalny cache (klient) dla wszystkich **odczytowych** endpointów, z TTL per endpoint:
 * - **60 s** dla tych, które cache'uje też API: `/info`, `/serwery`, `/stats`, `/db`, `/porty`
 *   (nie ma sensu pytać częściej),
 * - **30 s** dla pozostałych: `/logs`, `/cloud`, `/domain`.
 * Gdy serwer zwróci **429/5xx**, oddajemy naszą (nawet przeterminowaną) kopię z cache.
 */
object ApiCache {

    private val ttlByPath = mapOf(
        "/info" to CacheTtl.INFO_MS,
        "/serwery" to CacheTtl.SERVERS_MS,
        "/stats" to CacheTtl.STATS_MS,
        "/db" to CacheTtl.DB_MS,
        "/porty" to CacheTtl.PORTS_MS,
        "/logs" to CacheTtl.LOGS_MS,
        // Domena i cloud praktycznie się nie zmieniają — rzadziej odpytywane.
        "/cloud" to CacheTtl.CLOUD_MS,
        "/domain" to CacheTtl.DOMAINS_MS,
    )

    private val store = ConcurrentHashMap<String, Entry>()

    /** Górny limit wpisów — po przekroczeniu usuwamy wygasłe (cache trzyma też kopie awaryjne). */
    private const val MAX_ENTRIES = 256

    class Entry(val time: Long, val ttlMs: Long, val body: ByteArray, val contentType: String?)

    /** TTL dla danej ścieżki albo null, gdy endpoint nie jest cache'owany. */
    fun ttl(path: String): Long? = ttlByPath[path.trimEnd('/')]

    /** [allowStale] = true zwraca też wpis po TTL (użycie awaryjne, np. przy 429). */
    fun get(key: String, allowStale: Boolean = false): Entry? {
        val entry = store[key] ?: return null
        val fresh = System.currentTimeMillis() - entry.time <= entry.ttlMs
        return if (fresh || allowStale) entry else null
    }

    fun put(key: String, ttlMs: Long, body: ByteArray, contentType: String?) {
        // Cache jest procesowy i rośnie z liczbą serwerów/endpointów. Najpierw usuwamy wygasłe,
        // a jeśli wszystkie są świeże, wymuszamy limit przez usunięcie najstarszego wpisu.
        if (store.size >= MAX_ENTRIES) {
            prune()
            while (store.size >= MAX_ENTRIES) {
                val oldest = store.entries.minByOrNull { it.value.time } ?: break
                store.remove(oldest.key, oldest.value)
            }
        }
        store[key] = Entry(System.currentTimeMillis(), ttlMs, body, contentType)
    }

    private fun prune() {
        val now = System.currentTimeMillis()
        store.entries.removeIf { now - it.value.time > it.value.ttlMs }
    }

    fun clear() = store.clear()

    /** Unieważnia tylko wskazane ścieżki (klucz = "ścieżka|auth|body"). */
    fun invalidate(paths: Set<String>) {
        store.keys.removeIf { key -> paths.any { path -> key.startsWith("$path|") } }
    }

    fun body(entry: Entry): ByteArray = entry.body
    fun contentType(entry: Entry): String? = entry.contentType
}

class CacheInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath

        // Mutacje unieważniają TYLKO to, co się zmienia (RAM/dysk = /stats, wpis w logach = /logs).
        // Reszta cache'u zostaje, więc odświeżenie po akcji nie leci z 6 zapytaniami.
        if (path == "/restart" || path == "/amfetamina") {
            val response = chain.proceed(request)
            if (response.isSuccessful) {
                // /info trzyma stan amfetaminy (amfetamina_active/until/available_at) — musi się odświeżyć.
                ApiCache.invalidate(setOf("/stats", "/logs", "/info"))
            }
            return response
        }

        val ttl = ApiCache.ttl(path) ?: return chain.proceed(request)

        val bodyBuffer = Buffer()
        request.body?.writeTo(bodyBuffer)
        // Klucz API nie może leżeć w pamięci jako część klucza cache — wystarczy jego skrót.
        val authHash = ApiKeyFingerprint.sha256(request.header("Authorization").orEmpty())
        val key = path + "|" + authHash + "|" + bodyBuffer.readUtf8()

        // Świeży wpis — nie lecimy do sieci.
        ApiCache.get(key)?.let { return synthetic(request, it) }

        val response = chain.proceed(request)
        if (response.isSuccessful) {
            val bytes = response.peekBody(Long.MAX_VALUE).bytes()
            ApiCache.put(key, ttl, bytes, response.body?.contentType()?.toString())
            return response
        }

        // Zablokowane (limit/serwer) — oddajemy własną kopię, nawet przeterminowaną.
        if (response.code == 429 || response.code >= 500) {
            ApiCache.get(key, allowStale = true)?.let { return synthetic(request, it) }
        }
        return response
    }

    private fun synthetic(request: okhttp3.Request, entry: ApiCache.Entry): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK (cache)")
            .body(ApiCache.body(entry).toResponseBody(ApiCache.contentType(entry)?.toMediaTypeOrNull()))
            .build()
}

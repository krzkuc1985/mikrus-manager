package dev.kkucharski.mikrusmanager.data.remote

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import dev.kkucharski.mikrusmanager.BuildConfig
import dev.kkucharski.mikrusmanager.data.remote.interceptor.AuthInterceptor
import dev.kkucharski.mikrusmanager.data.remote.interceptor.CacheInterceptor
import dev.kkucharski.mikrusmanager.data.remote.interceptor.RateLimitInterceptor
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Buduje klientów API dla różnych kluczy (potrzebne m.in. do „Test połączenia”
 * przed zapisaniem profilu). Klient zawsze dostaje konkretny, niepusty klucz.
 *
 * Budowa `OkHttpClient` + `Retrofit` jest kosztowna (własna pula połączeń i wątków),
 * więc klienty dla konkretnych kluczy są **cache'owane z limitem** — inaczej każdy nowy klucz
 * zostawiałby w pamięci osobną pulę połączeń. Przy eviction zamykamy bezczynne połączenia
 * (`connectionPool.evictAll`); żądania w locie dokończą się same.
 */
class NetworkFactory(private val baseUrl: String = BASE_URL) {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private class ClientEntry(val api: MikrusApi, val client: OkHttpClient)

    private val clientsByKey = object : LinkedHashMap<String, ClientEntry>(MAX_CLIENTS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ClientEntry>?): Boolean {
            val evict = size > MAX_CLIENTS
            if (evict) eldest?.value?.client?.connectionPool?.evictAll()
            return evict
        }
    }

    private val clientsLock = Any()

    /** Klient dla konkretnego klucza API — reużywa zbudowany klient (LRU), jeśli istnieje. */
    fun createFor(key: String): MikrusApi = synchronized(clientsLock) {
        // W mapie trzymamy skrót klucza, nie sam sekret.
        val cacheKey = ApiKeyFingerprint.sha256(key)
        clientsByKey[cacheKey]?.api ?: build(key).also { clientsByKey[cacheKey] = it }.api
    }

    private fun build(apiKey: String): ClientEntry {
        val client = OkHttpClient.Builder()
            // Klucz wyłącznie w nagłówku Authorization; logi BASIC nie zawierają nagłówków.
            .addInterceptor(AuthInterceptor(apiKey))
            // Cache 60 s dla endpointów cache'owanych przez API (trafienie nie zużywa limitu).
            .addInterceptor(CacheInterceptor())
            // Limiter per klucz (5/10 s, tło 3/10 s) — dotyczy tylko realnych żądań do sieci.
            .addInterceptor(RateLimitInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .apply {
                // Logi sieciowe wyłącznie w buildach debug — w release nie logujemy ruchu.
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                }
            }
            .build()

        val api = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(MikrusApi::class.java)

        return ClientEntry(api, client)
    }

    companion object {
        const val BASE_URL = "https://api.mikr.us/"

        /** Górny limit klientów (kluczy) trzymanych w pamięci. */
        const val MAX_CLIENTS = 16
    }
}

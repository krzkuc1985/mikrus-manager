package dev.kkucharski.mikrusmanager.data.repository

import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.remote.StatusApi
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.StatusItem
import dev.kkucharski.mikrusmanager.domain.model.StatusSnapshot
import dev.kkucharski.mikrusmanager.domain.model.StatusTransition
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer

/**
 * Publiczny status mikr.us + wykrywanie hosta VPS przez redirect `http://<srv>.mikrus.xyz/`.
 *
 * Wykrywanie jest **jednorazowe i opt-in** (wywoływane przy dodaniu/odświeżeniu listy), nie w tle.
 * Sam status jest cyklicznie odpytywany przez [dev.kkucharski.mikrusmanager.worker.StatusMonitorWorker].
 */
class StatusRepository(
    private val store: StatusStore,
    private val api: StatusApi,
) {

    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /** Odczyt `/api/list`; zapisuje cache i zwraca **zmiany** względem poprzedniego odczytu. */
    suspend fun refresh(): List<StatusTransition> {
        val response = api.list()
        if (!response.isSuccessful) error("Status API HTTP ${response.code()}")
        val dto = response.body() ?: error("Status API: empty body")
        if (!dto.ok) error("Status API: ok=false")

        val previous = store.snapshot().byName
        val items = dto.items.map {
            StatusItem(name = it.name, type = it.type, statusCode = it.statusCode)
        }
        val next = StatusSnapshot(
            updatedEpochSec = dto.updated,
            fetchedAtMs = System.currentTimeMillis(),
            items = items,
        )
        store.saveSnapshot(next)

        val transitions = mutableListOf<StatusTransition>()
        items.forEach { item ->
            val key = item.name.lowercase()
            val old = previous[key]?.status ?: ServerStatus.UNKNOWN
            if (old != item.status) {
                transitions += StatusTransition(item.name, old, item.status)
            }
        }
        return transitions
    }

    /**
     * Wykrywa host dla VPS. Działa tylko dla nie-Frogów i tylko gdy nie mamy już mapowania.
     * Wymaga wcześniejszego [refresh] (albo robi go, gdy cache jest pusty).
     */
    suspend fun detectHost(srv: String): String? {
        if (isFrogServer(srv) || store.hostFor(srv) != null) return store.hostFor(srv)

        // OkHttp `execute()` jest blokujące — nie może iść na Main (viewModelScope).
        val location = withContext(Dispatchers.IO) {
            runCatching { redirectLocation(srv) }.getOrNull()
        } ?: return null
        val host = hostFromLocation(location) ?: return null

        var snapshot = store.snapshot()
        if (snapshot.items.isEmpty()) {
            runCatching { refresh() }
            snapshot = store.snapshot()
        }
        val item = snapshot.byName[host.lowercase()] ?: return null
        if (!item.isServer) return null

        return if (store.putDetectedHost(srv, host)) host else store.hostFor(srv)
    }

    /** Uzupełnia mapowania dla profili, które jeszcze ich nie mają. */
    suspend fun detectMissingHosts(servers: List<String>) {
        servers.filterNot { isFrogServer(it) }.forEach { srv ->
            if (store.hostFor(srv) == null) {
                runCatching { detectHost(srv) }
                delay(250)
            }
        }
    }

    private fun redirectLocation(srv: String): String? {
        val request = Request.Builder()
            .url("http://$srv.mikrus.xyz/")
            .get()
            .header("Accept", "text/html")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code !in 300..399) return null
            return response.header("Location")
        }
    }

    companion object {
        private val HOST_REGEX = Regex("^([a-z0-9-]+)\\.mikr\\.us$", RegexOption.IGNORE_CASE)

        /** `https://srv43.mikr.us/` → `srv43`; obce domeny odrzucamy. */
        internal fun hostFromLocation(location: String?): String? {
            val host = runCatching { URI(location).host }.getOrNull() ?: return null
            return HOST_REGEX.matchEntire(host)?.groupValues?.get(1)?.lowercase()
        }

        fun createApi(baseUrl: String = "https://status.mikr.us/"): StatusApi {
            val json = Json {
                ignoreUnknownKeys = true
                explicitNulls = false
                coerceInputValues = true
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(StatusApi::class.java)
        }
    }
}

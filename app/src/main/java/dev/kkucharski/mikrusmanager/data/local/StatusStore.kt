package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.StatusItem
import dev.kkucharski.mikrusmanager.domain.model.StatusSnapshot

@Serializable
private data class StatusPayload(
    val hostBySrv: Map<String, String> = emptyMap(),
    val snapshot: StatusSnapshot = StatusSnapshot(),
)

/**
 * Wspólny, trwały magazyn statusu infrastruktury:
 * - mapa `VPS → host` (`srv2 → srv43`), wykryta lub zapisana ręcznie,
 * - ostatnia odpowiedź `/api/list`,
 * - [changes] do odświeżania listy/widgetu bez sieci.
 *
 * SharedPreferences, bo odczyt musi być natychmiastowy w widgetcie/procesie workera.
 */
class StatusStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val _changes = MutableStateFlow(0L)
    val changes: StateFlow<Long> = _changes.asStateFlow()

    private var decoded: StatusPayload? = null

    fun hostFor(srv: String): String? = payload().hostBySrv[srv]

    fun statusFor(srv: String): ServerStatus {
        val host = hostFor(srv)?.lowercase() ?: return ServerStatus.UNKNOWN
        return snapshot().byName[host]?.status ?: ServerStatus.UNKNOWN
    }

    fun statusItemFor(srv: String): StatusItem? {
        val host = hostFor(srv)?.lowercase() ?: return null
        return snapshot().byName[host]
    }

    /** Unikalne hosty wszystkich zapisanych VPS — bez powtórzeń, gdy kilka VPS dzieli host. */
    fun hosts(): Set<String> = payload().hostBySrv.values.map { it.lowercase() }.toSet()

    fun snapshot(): StatusSnapshot = payload().snapshot

    /** Zapisuje wykryty host; nie nadpisuje istniejącego mapowania. */
    fun putDetectedHost(srv: String, host: String): Boolean {
        val normalized = host.trim().lowercase()
        if (normalized.isBlank()) return false
        val current = payload()
        if (current.hostBySrv[srv] == normalized) return false
        if (current.hostBySrv.containsKey(srv)) return false
        val next = current.copy(hostBySrv = current.hostBySrv + (srv to normalized))
        save(next)
        return true
    }

    /** Ręczna korekta mapowania (np. gdy redirect był nieaktualny). */
    fun setHost(srv: String, host: String?) {
        val normalized = host?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val current = payload()
        val nextMap = if (normalized == null) {
            current.hostBySrv - srv
        } else {
            current.hostBySrv + (srv to normalized)
        }
        if (nextMap == current.hostBySrv) return
        save(current.copy(hostBySrv = nextMap))
    }

    fun remove(srv: String) {
        val current = payload()
        if (srv !in current.hostBySrv) return
        save(current.copy(hostBySrv = current.hostBySrv - srv))
    }

    fun saveSnapshot(snapshot: StatusSnapshot) {
        save(payload().copy(snapshot = snapshot))
    }

    private fun payload(): StatusPayload {
        decoded?.let { return it }
        val value = prefs.getString(KEY, null)
            ?.let { runCatching { json.decodeFromString<StatusPayload>(it) }.getOrNull() }
            ?: StatusPayload()
        decoded = value
        return value
    }

    private fun save(next: StatusPayload) {
        decoded = next
        prefs.edit().putString(KEY, json.encodeToString(next)).apply()
        _changes.value = System.currentTimeMillis()
    }

    private companion object {
        const val PREFS = "mikrus_status"
        const val KEY = "status_json"
    }
}

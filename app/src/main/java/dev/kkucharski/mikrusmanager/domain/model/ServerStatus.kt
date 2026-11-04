package dev.kkucharski.mikrusmanager.domain.model

/**
 * Status hosta/usługi z publicznego `https://status.mikr.us/api/list`.
 *
 * Kody z API: 0 = ok, 1 = alert, 2 = critical, 4 = maintenance.
 */
enum class ServerStatus(val apiCode: Int?) {
    OK(0),
    ALERT(1),
    CRITICAL(2),
    MAINTENANCE(4),
    UNKNOWN(null),
    ;

    val isProblem: Boolean get() = this != OK && this != UNKNOWN

    companion object {
        fun fromApi(code: Int?): ServerStatus = entries.firstOrNull { it.apiCode == code } ?: UNKNOWN
    }
}

/** Jeden wpis statusu: host (`srv43`, `pro01`, `maluch`) albo usługa (`Cytrus`, `PostgreSQL`). */
@kotlinx.serialization.Serializable
data class StatusItem(
    val name: String,
    val type: String,
    val statusCode: Int,
) {
    val status: ServerStatus get() = ServerStatus.fromApi(statusCode)
    val isServer: Boolean get() = type.equals("server", ignoreCase = true)
}

/** Ostatnia udana odpowiedź statusu, współdzielona przez listę, widget i powiadomienia. */
@kotlinx.serialization.Serializable
data class StatusSnapshot(
    val updatedEpochSec: Long = 0L,
    val fetchedAtMs: Long = 0L,
    val items: List<StatusItem> = emptyList(),
) {
    val byName: Map<String, StatusItem> get() = items.associateBy { it.name.lowercase() }
}

/** Zmiana stanu pojedynczego hosta między dwoma odczytami. */
data class StatusTransition(
    val host: String,
    val from: ServerStatus,
    val to: ServerStatus,
)

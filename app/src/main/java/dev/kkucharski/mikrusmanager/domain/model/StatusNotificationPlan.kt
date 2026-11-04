package dev.kkucharski.mikrusmanager.domain.model

/** Wariant treści powiadomienia o zmianie statusu hosta. */
enum class StatusNotificationKind {
    OK,
    MAINTENANCE,
    ALERT,
    CRITICAL,
    UNKNOWN,
    WORSENED,
    IMPROVED,
    AFTER_MAINTENANCE,
}

/**
 * Plan powiadomienia statusu: kolejność serwerów pochodzi z menu serwerów (drag & drop),
 * pokazujemy maks. [MAX_SHOWN] nazw, pozostałe podsumowujemy jako `+N więcej`.
 *
 * Czysta logika — bez zależności od Androida, więc testowalna jednostkowo.
 */
data class StatusNotificationPlan(
    val kind: StatusNotificationKind,
    val host: String,
    val servers: List<String>,
    val from: ServerStatus,
    val to: ServerStatus,
) {
    val shownServers: List<String> get() = servers.take(MAX_SHOWN)
    val hiddenCount: Int get() = (servers.size - shownServers.size).coerceAtLeast(0)

    companion object {
        const val MAX_SHOWN = 3

        fun of(
            host: String,
            serverNames: List<String>,
            from: ServerStatus,
            to: ServerStatus,
        ): StatusNotificationPlan = StatusNotificationPlan(
            kind = kindOf(from, to),
            host = host.trim(),
            servers = serverNames
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct(),
            from = from,
            to = to,
        )

        internal fun kindOf(from: ServerStatus, to: ServerStatus): StatusNotificationKind = when {
            to == ServerStatus.OK -> StatusNotificationKind.OK
            to == ServerStatus.UNKNOWN -> StatusNotificationKind.UNKNOWN
            from == ServerStatus.MAINTENANCE && to == ServerStatus.ALERT ->
                StatusNotificationKind.AFTER_MAINTENANCE
            from == ServerStatus.ALERT && to == ServerStatus.CRITICAL ->
                StatusNotificationKind.WORSENED
            from == ServerStatus.MAINTENANCE && to == ServerStatus.CRITICAL ->
                StatusNotificationKind.WORSENED
            from == ServerStatus.CRITICAL && to == ServerStatus.ALERT ->
                StatusNotificationKind.IMPROVED
            to == ServerStatus.MAINTENANCE -> StatusNotificationKind.MAINTENANCE
            to == ServerStatus.ALERT -> StatusNotificationKind.ALERT
            to == ServerStatus.CRITICAL -> StatusNotificationKind.CRITICAL
            else -> StatusNotificationKind.UNKNOWN
        }
    }
}

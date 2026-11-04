package dev.kkucharski.mikrusmanager.domain.session

/**
 * Niezmienny kontekst jednej operacji dashboardu.
 *
 * `generation` identyfikuje konkretną wersję sesji — samo `srv` nie wystarcza, bo użytkownik
 * może wrócić do tego samego serwera po przełączeniu na inny profil (A → B → A).
 *
 * `apiKey` nigdy nie może trafić do logów ani komunikatów wyjątków; [toString] go redaguje.
 */
data class DashboardSession(
    val generation: Long,
    val profileId: Long,
    val srv: String,
    val apiKey: String,
) {
    init {
        require(apiKey.isNotBlank()) { "DashboardSession wymaga niepustego apiKey" }
    }

    override fun toString(): String =
        "DashboardSession(generation=$generation, profileId=$profileId, srv=$srv, apiKey=REDACTED)"
}

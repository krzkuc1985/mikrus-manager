package dev.kkucharski.mikrusmanager.domain.session

/**
 * Pilnuje, która sesja dashboardu jest aktualna.
 *
 * Każde rozpoczęcie sesji inkrementuje `generation`. Dzięki temu stara odpowiedź A nie zostanie
 * uznana za aktualną po przejściu A → B → A — liczy się wersja, nie sam `srv`.
 */
class DashboardSessionGuard {

    private var generation = 0L
    private var current: DashboardSession? = null

    fun current(): DashboardSession? = current

    /** Unieważnia sesję i anuluje logicznie wszystkie operacje, które ją przechwyciły. */
    fun invalidate() {
        generation += 1L
        current = null
    }

    /**
     * Rozpoczyna nową sesję. `apiKey` musi być niepusty — brak klucza nie jest sesją,
     * tylko stanem „poproś użytkownika o klucz”.
     */
    fun begin(profileId: Long, srv: String, apiKey: String): DashboardSession {
        require(srv.isNotBlank()) { "DashboardSession wymaga niepustego srv" }
        require(apiKey.isNotBlank()) { "DashboardSession wymaga niepustego apiKey" }
        generation += 1L
        val session = DashboardSession(
            generation = generation,
            profileId = profileId,
            srv = srv,
            apiKey = apiKey,
        )
        current = session
        return session
    }

    fun isCurrent(session: DashboardSession): Boolean =
        current?.generation == session.generation &&
            current?.profileId == session.profileId &&
            current?.srv == session.srv
}

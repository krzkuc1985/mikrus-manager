package dev.kkucharski.mikrusmanager.domain.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Pojedynczy, anulowalny refresh dashboardu.
 *
 * Nowy refresh **nie jest odrzucany** — anuluje poprzedni i dostaje nowy `runId`.
 * Stary blok może dokończyć działanie, ale [isCurrent] powie mu, że nie może już
 * aktualizować UI/cache/widgetów.
 */
class DashboardRefreshRunner(
    private val scope: CoroutineScope,
    private val guard: DashboardSessionGuard,
) {

    private var job: Job? = null
    private var runId = 0L

    fun start(
        session: DashboardSession,
        block: suspend CoroutineScope.(DashboardSession, Long) -> Unit,
    ): Boolean {
        if (!guard.isCurrent(session)) return false
        // Najpierw unieważniamy stary run, dopiero potem anulujemy job — dzięki temu
        // stary `finally` nie uzna się za aktualny.
        val id = ++runId
        job?.cancel()
        job = scope.launch { block(session, id) }
        return true
    }

    fun isCurrent(session: DashboardSession, runId: Long): Boolean =
        guard.isCurrent(session) && this.runId == runId

    fun cancel() {
        runId += 1L
        job?.cancel()
    }

    /** Widok dla testów; nie używać do sterowania produkcją. */
    internal fun currentJob(): Job? = job
}

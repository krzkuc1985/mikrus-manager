package dev.kkucharski.mikrusmanager.domain.session

import dev.kkucharski.mikrusmanager.domain.model.DashboardSection
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Rejestr zadań leniwych sekcji dashboardu.
 *
 * Nowe zadanie tej samej sekcji anuluje poprzednie. `invokeOnCompletion` usuwa wpis
 * **tylko wtedy**, gdy nadal wskazuje na ten sam job — stary job nie może skasować
 * referencji do nowszego zadania.
 */
class DashboardSectionJobs(private val scope: CoroutineScope) {

    private val jobs = ConcurrentHashMap<DashboardSection, Job>()

    fun launch(section: DashboardSection, block: suspend CoroutineScope.() -> Unit) {
        jobs[section]?.cancel()
        val job = scope.launch(start = CoroutineStart.LAZY) { block() }
        jobs[section] = job
        job.invokeOnCompletion { jobs.remove(section, job) }
        job.start()
    }

    fun cancelAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
    }

    internal fun current(section: DashboardSection): Job? = jobs[section]
}

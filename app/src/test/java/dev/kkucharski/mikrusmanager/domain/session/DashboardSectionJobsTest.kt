package dev.kkucharski.mikrusmanager.domain.session

import dev.kkucharski.mikrusmanager.domain.model.DashboardSection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class DashboardSectionJobsTest {

    @Test
    fun `stary job nie usuwa referencji do nowszego zadania tej samej sekcji`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val jobs = DashboardSectionJobs(scope)
        val firstStarted = CompletableDeferred<Unit>()
        val firstFinish = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val secondFinish = CompletableDeferred<Unit>()

        jobs.launch(DashboardSection.PORTS) {
            firstStarted.complete(Unit)
            firstFinish.await()
        }
        firstStarted.await()
        val firstJob = jobs.current(DashboardSection.PORTS)!!

        jobs.launch(DashboardSection.PORTS) {
            secondStarted.complete(Unit)
            secondFinish.await()
        }
        secondStarted.await()
        val secondJob = jobs.current(DashboardSection.PORTS)!!

        assertNotSame(firstJob, secondJob)
        firstFinish.complete(Unit)
        firstJob.join()

        // Stary invokeOnCompletion nie może usunąć nowego joba.
        assertSame(secondJob, jobs.current(DashboardSection.PORTS))

        secondFinish.complete(Unit)
        secondJob.join()
        assertNull(jobs.current(DashboardSection.PORTS))
        scope.cancel()
    }

    @Test
    fun `cancelAll anuluje wszystkie sekcje`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val jobs = DashboardSectionJobs(scope)
        val started = CompletableDeferred<Unit>()

        jobs.launch(DashboardSection.CLOUD) {
            started.complete(Unit)
            CompletableDeferred<Unit>().await()
        }
        started.await()
        jobs.cancelAll()

        assertNull(jobs.current(DashboardSection.CLOUD))
        scope.cancel()
    }

    @Test
    fun `stara sekcja nie zapisuje wyniku po zmianie sesji`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val guard = DashboardSessionGuard()
        val jobs = DashboardSectionJobs(scope)
        val sessionA = guard.begin(1, "srvA", "KEY-A")
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var applied = false

        jobs.launch(DashboardSection.CLOUD) {
            started.complete(Unit)
            finish.await()
            if (guard.isCurrent(sessionA)) applied = true
        }
        started.await()
        guard.begin(2, "srvB", "KEY-B")
        finish.complete(Unit)
        jobs.current(DashboardSection.CLOUD)?.join()

        assertFalse(applied)
        scope.cancel()
    }
}

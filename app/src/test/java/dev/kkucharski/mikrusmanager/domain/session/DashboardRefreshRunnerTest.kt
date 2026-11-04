package dev.kkucharski.mikrusmanager.domain.session

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardRefreshRunnerTest {

    @Test
    fun `zmiana sesji sprawia ze stary run nie jest aktualny`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val guard = DashboardSessionGuard()
        val runner = DashboardRefreshRunner(scope, guard)
        val session = guard.begin(1, "srv1", "KEY-A")
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var currentAfterSwitch = true

        runner.start(session) { captured, runId ->
            started.complete(Unit)
            finish.await()
            currentAfterSwitch = runner.isCurrent(captured, runId)
        }
        started.await()
        guard.begin(2, "srv2", "KEY-B")
        finish.complete(Unit)
        runner.currentJob()?.join()

        assertFalse(currentAfterSwitch)
        scope.cancel()
    }

    @Test
    fun `nowy refresh anuluje poprzedni i ma nowy runId`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val guard = DashboardSessionGuard()
        val runner = DashboardRefreshRunner(scope, guard)
        val session = guard.begin(1, "srv1", "KEY-A")
        val firstStarted = CompletableDeferred<Unit>()
        val firstFinish = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val secondFinish = CompletableDeferred<Unit>()
        var firstRunId = -1L
        var secondRunId = -1L

        runner.start(session) { _, runId ->
            firstRunId = runId
            firstStarted.complete(Unit)
            firstFinish.await()
        }
        firstStarted.await()
        val firstJob = runner.currentJob()
        runner.start(session) { _, runId ->
            secondRunId = runId
            secondStarted.complete(Unit)
            secondFinish.await()
        }
        secondStarted.await()
        val secondJob = runner.currentJob()
        firstJob?.join()

        assertNotNull(secondJob)
        assertFalse(runner.isCurrent(session, firstRunId))
        assertTrue(secondRunId > firstRunId)
        assertTrue(runner.isCurrent(session, secondRunId))
        secondFinish.complete(Unit)
        secondJob?.join()
        scope.cancel()
    }

    @Test
    fun `cancel uniewaznia biezacy run`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val guard = DashboardSessionGuard()
        val runner = DashboardRefreshRunner(scope, guard)
        val session = guard.begin(1, "srv1", "KEY-A")
        var runId = -1L
        val started = CompletableDeferred<Unit>()

        runner.start(session) { _, id ->
            runId = id
            started.complete(Unit)
        }
        started.await()
        runner.cancel()

        assertFalse(runner.isCurrent(session, runId))
        scope.cancel()
    }

    @Test
    fun `brak aktywnej sesji nie uruchamia bloku`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val runner = DashboardRefreshRunner(scope, DashboardSessionGuard())
        var called = false
        val stale = DashboardSession(generation = 1, profileId = 1, srv = "srv1", apiKey = "KEY-A")

        val started = runner.start(stale) { _, _ -> called = true }

        assertFalse(started)
        assertFalse(called)
        scope.cancel()
    }
}

package dev.kkucharski.mikrusmanager.domain.session

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiKeyChangeAttemptsTest {

    @Test
    fun `starsza proba nie jest aktualna po rozpoczeciu nowszej`() = runBlocking {
        val attempts = ApiKeyChangeAttempts()
        val first = attempts.begin(profileId = 1)
        val second = attempts.begin(profileId = 1)

        assertFalse(attempts.isLatest(1, first))
        assertTrue(attempts.isLatest(1, second))
    }

    @Test
    fun `proba w profilu A nie uniewaznia proby w profilu B`() = runBlocking {
        val attempts = ApiKeyChangeAttempts()
        val a = attempts.begin(profileId = 1)
        val b = attempts.begin(profileId = 2)

        assertTrue(attempts.isLatest(1, a))
        assertTrue(attempts.isLatest(2, b))
    }

    @Test
    fun `commit odrzuca nieaktualna probe`() = runBlocking {
        val attempts = ApiKeyChangeAttempts()
        val first = attempts.begin(profileId = 1)
        attempts.begin(profileId = 1)

        val result = attempts.commit(1, first) { "stary" }

        assertNull(result)
    }

    @Test
    fun `nowsza proba czeka na zapis starszej i wygrywa`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val attempts = ApiKeyChangeAttempts()
        val first = attempts.begin(profileId = 1)
        val oldStarted = CompletableDeferred<Unit>()
        val oldGate = CompletableDeferred<Unit>()
        var oldResult: String? = null

        val oldJob = scope.launch {
            oldResult = attempts.commit(1, first) {
                oldStarted.complete(Unit)
                oldGate.await()
                "stary"
            }
        }
        oldStarted.await()

        // Nowa próba czeka na zwolnienie blokady przez starszy commit.
        val secondDeferred = scope.async { attempts.begin(profileId = 1) }
        oldGate.complete(Unit)
        oldJob.join()
        val second = secondDeferred.await()
        val newJob = scope.async {
            attempts.commit(1, second) { "nowy" }
        }

        assertEquals("stary", oldResult)
        assertEquals("nowy", newJob.await())
        scope.cancel()
    }

    @Test
    fun `blokada profilu A nie blokuje profilu B`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val attempts = ApiKeyChangeAttempts()
        val a = attempts.begin(profileId = 1)
        val aStarted = CompletableDeferred<Unit>()
        val aGate = CompletableDeferred<Unit>()
        val aJob = scope.launch {
            attempts.commit(1, a) {
                aStarted.complete(Unit)
                aGate.await()
            }
        }
        aStarted.await()

        val b = attempts.begin(profileId = 2)
        assertEquals("B", attempts.commit(2, b) { "B" })
        aGate.complete(Unit)
        aJob.join()
        scope.cancel()
    }

    @Test
    fun `usuniety profil nie jest prawidlowym celem zmiany klucza`() {
        val target = ServerProfile(id = 1, srv = "srv1")

        assertFalse(isKeyChangeTargetValid(target, existing = null))
    }

    @Test
    fun `profil z innym srv nie jest prawidlowym celem`() {
        val target = ServerProfile(id = 1, srv = "srv1")
        val existing = ServerProfile(id = 1, srv = "srv2")

        assertFalse(isKeyChangeTargetValid(target, existing))
    }

    @Test
    fun `profil o tym samym id i srv jest prawidlowym celem`() {
        val target = ServerProfile(id = 1, srv = "srv1")
        val existing = ServerProfile(id = 1, srv = "srv1", alias = "nowy")

        assertTrue(isKeyChangeTargetValid(target, existing))
    }

    @Test
    fun `rewizja klucza rosnie po zatwierdzeniu i jest per profil`() {
        val attempts = ApiKeyChangeAttempts()
        val before = attempts.revision(1)

        attempts.markCommitted(1)

        assertEquals(before + 1, attempts.revision(1))
        assertEquals(0L, attempts.revision(2))
    }

    @Test
    fun `odczyt uniewaznia sie gdy klucz zostal zatwierdzony w trakcie`() {
        val attempts = ApiKeyChangeAttempts()
        val version = attempts.current(1)
        val revision = attempts.revision(1)
        attempts.markCommitted(1)

        assertFalse(attempts.revision(1) == revision)
        assertTrue(attempts.isLatest(1, version))
    }

    @Test
    fun `commitSession odrzuca probe gdy wersja jest nieaktualna`() = runBlocking {
        val attempts = ApiKeyChangeAttempts()
        val first = attempts.begin(profileId = 1)
        attempts.begin(profileId = 1)

        val result = attempts.commitSession(1, first, attempts.revision(1)) {
            "stara-sesja"
        }

        assertNull(result)
    }

    @Test
    fun `commitSession odrzuca probe gdy revision jest nieaktualna`() = runBlocking {
        val attempts = ApiKeyChangeAttempts()
        val version = attempts.begin(profileId = 1)
        val revision = attempts.revision(1)
        attempts.markCommitted(1)

        val result = attempts.commitSession(1, version, revision) {
            "stara-sesja"
        }

        assertNull(result)
    }

    @Test
    fun `begin czeka na zakonczenie commitSession i nie przerywa sesji w polowie`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val attempts = ApiKeyChangeAttempts()
        val version = attempts.begin(profileId = 1)
        val sessionStarted = CompletableDeferred<Unit>()
        val sessionGate = CompletableDeferred<Unit>()
        var sessionCommitted = false
        var beginCompleted = false

        val sessionJob = scope.launch {
            attempts.commitSession(1, version, attempts.revision(1)) {
                sessionStarted.complete(Unit)
                sessionGate.await()
                sessionCommitted = true
            }
        }
        sessionStarted.await()

        val nextVersion = scope.async {
            attempts.begin(profileId = 1).also { beginCompleted = true }
        }
        // begin nie może zarejestrować się w połowie zatwierdzania sesji.
        assertFalse(beginCompleted)
        sessionGate.complete(Unit)
        sessionJob.join()
        val second = nextVersion.await()

        assertTrue(sessionCommitted)
        assertTrue(second > version)
        assertTrue(attempts.isLatest(1, second))
        scope.cancel()
    }

    @Test
    fun `commitSession profilu A nie blokuje begin profilu B`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val attempts = ApiKeyChangeAttempts()
        val versionA = attempts.begin(profileId = 1)
        val aStarted = CompletableDeferred<Unit>()
        val aGate = CompletableDeferred<Unit>()
        val aJob = scope.launch {
            attempts.commitSession(1, versionA, attempts.revision(1)) {
                aStarted.complete(Unit)
                aGate.await()
            }
        }
        aStarted.await()

        val versionB = attempts.begin(profileId = 2)
        assertTrue(attempts.isLatest(2, versionB))
        aGate.complete(Unit)
        aJob.join()
        scope.cancel()
    }
}

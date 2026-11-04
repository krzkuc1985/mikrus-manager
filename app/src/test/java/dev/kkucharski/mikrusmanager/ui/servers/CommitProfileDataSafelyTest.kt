package dev.kkucharski.mikrusmanager.ui.servers

import dev.kkucharski.mikrusmanager.data.repository.ProfileRepositoryImpl
import dev.kkucharski.mikrusmanager.testing.GatedSecretStorage
import dev.kkucharski.mikrusmanager.testing.InMemoryProfileStorage
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Rozdzielenie wyjątków w [commitProfileDataSafely]:
 * - błąd odczytu sekretu (przed blokiem) → fail-closed, blok nie wykonany,
 * - błąd **w** bloku → propagowany, nigdy nie maskowany jako awaria odczytu,
 * - `CancellationException` → zawsze propagowany.
 */
class CommitProfileDataSafelyTest {

    private val fpA = ApiKeyFingerprint.of("KEY-A")!!

    @Test
    fun `blad odczytu sekretu daje fail-closed bez wykonania bloku`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        secrets.failReadsFor(profile.id, 1)
        var blockRan = false
        val result = commitProfileDataSafely(repo, profile.id, fpA) { blockRan = true }

        assertNull(result)
        assertFalse("Blok nie może się wykonać", blockRan)
    }

    @Test
    fun `wyjatek z bloku jest propagowany a nie maskowany`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        var blockRan = false
        try {
            commitProfileDataSafely(repo, profile.id, fpA) {
                blockRan = true
                throw IllegalStateException("boom")
            }
            fail("Oczekiwano IllegalStateException z bloku")
        } catch (_: IllegalStateException) {
            assertTrue("Blok musiał się wykonać", blockRan)
        }
    }

    @Test
    fun `CancellationException z odczytu sekretu jest propagowany`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        secrets.cancelReadsFor(profile.id, 1)
        try {
            commitProfileDataSafely(repo, profile.id, fpA) {
                fail("Blok nie może się wykonać przy anulowanym odczycie")
            }
            fail("Oczekiwano CancellationException")
        } catch (_: CancellationException) {
            // oczekiwane — anulowanie nie jest awarią
        }
    }

    @Test
    fun `poprawny commit wykonuje blok i zwraca profil`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        var blockRan = false
        val result = commitProfileDataSafely(repo, profile.id, fpA) { blockRan = true }

        assertNotNull(result)
        assertTrue(blockRan)
        assertEquals(profile.id, result?.id)
    }
}

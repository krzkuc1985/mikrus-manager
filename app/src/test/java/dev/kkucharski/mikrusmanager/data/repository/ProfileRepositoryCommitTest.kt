package dev.kkucharski.mikrusmanager.data.repository

import dev.kkucharski.mikrusmanager.testing.GatedSecretStorage
import dev.kkucharski.mikrusmanager.testing.InMemoryProfileStorage
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Atomowość „zmiana klucza / usunięcie profilu" vs „zatwierdzenie danych pobranych kluczem"
 * na rzeczywistym [ProfileRepositoryImpl] z kontrolowanym `SecretStorage`.
 *
 * Bramki wymuszają konkretne przeplatanie: zatrzymują odczyt lub zapis sekretu w środku
 * operacji, dzięki czemu test odtwarza wyścig TOCTOU, a nie tylko zwykłą zmianę klucza.
 */
class ProfileRepositoryCommitTest {

    private val fpA = ApiKeyFingerprint.of("KEY-A")!!

    @Test
    fun `commit czeka na setApiKey i nie zapisuje danych po zmianie klucza`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        // setApiKey trzyma blokadę per profil i zatrzymuje się na zapisie sekretu.
        secrets.gateNextWrite()
        val change = launch { repo.setApiKey(profile.id, "KEY-A2") }
        secrets.awaitWriteStarted()

        // Commit nie może wejść przed zakończeniem zmiany klucza.
        var written = false
        val commit = async { repo.commitProfileData(profile.id, fpA) { written = true } }

        secrets.releaseWrite()
        change.join()

        assertNull("Commit musi zobaczyć nowy klucz", commit.await())
        assertFalse("Dane starego klucza nie mogą zostać zapisane", written)
        assertEquals("KEY-A2", repo.getApiKey(profile.id))
    }

    @Test
    fun `commit przed setApiKey zapisuje dane a potem klucz sie zmienia`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        // Commit zatrzymuje się na odczycie sekretu (w trakcie walidacji).
        secrets.gateNextRead()
        var written = false
        val commit = async { repo.commitProfileData(profile.id, fpA) { written = true } }
        secrets.awaitReadStarted()

        // Zmiana klucza czeka na blokadę per profil trzymaną przez commit.
        val change = launch { repo.setApiKey(profile.id, "KEY-A2") }
        secrets.releaseRead()

        assertNotNull("Commit musi się udać, bo zdążył przed zmianą klucza", commit.await())
        assertTrue(written)
        change.join()
        assertEquals("KEY-A2", repo.getApiKey(profile.id))
    }

    @Test
    fun `commit przed removeProfile zapisuje dane a potem profil znika`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "KEY-A")

        secrets.gateNextRead()
        var written = false
        val commit = async { repo.commitProfileData(profile.id, fpA) { written = true } }
        secrets.awaitReadStarted()

        val removal = launch { repo.removeProfile(profile.id) }
        secrets.releaseRead()

        assertNotNull(commit.await())
        assertTrue(written)
        removal.join()
        assertTrue(repo.profiles.first().isEmpty())
        assertNull(repo.getApiKey(profile.id))
    }

    @Test
    fun `commit odrzuca nieaktualny fingerprint i usuniety profil`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), GatedSecretStorage())
        val profile = repo.addProfile("srvA", null, "KEY-A")
        var written = false

        assertNull(
            repo.commitProfileData(profile.id, ApiKeyFingerprint.of("KEY-B")!!) { written = true },
        )
        assertFalse(written)

        assertNotNull(repo.commitProfileData(profile.id, fpA) { written = true })
        assertTrue(written)

        written = false
        repo.removeProfile(profile.id)
        assertNull(repo.commitProfileData(profile.id, fpA) { written = true })
        assertFalse(written)
    }

    @Test
    fun `commit jednego profilu nie blokuje drugiego`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "KEY-A")
        val b = repo.addProfile("srvB", null, "KEY-B")

        secrets.gateNextRead()
        var writtenA = false
        var writtenB = false
        val commitA = async { repo.commitProfileData(a.id, fpA) { writtenA = true } }
        secrets.awaitReadStarted()

        // Commit B nie może czekać na blokadę profilu A.
        assertNotNull(
            repo.commitProfileData(b.id, ApiKeyFingerprint.of("KEY-B")!!) { writtenB = true },
        )
        assertTrue(writtenB)

        secrets.releaseRead()
        assertNotNull(commitA.await())
        assertTrue(writtenA)
    }
}

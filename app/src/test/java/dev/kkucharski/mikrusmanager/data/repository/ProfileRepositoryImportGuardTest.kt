package dev.kkucharski.mikrusmanager.data.repository

import dev.kkucharski.mikrusmanager.testing.GatedSecretStorage
import dev.kkucharski.mikrusmanager.testing.InMemoryProfileStorage
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Atomowa walidacja API key w [ProfileRepositoryImpl.addProfileIfActive].
 *
 * Sprawdzenie aktywnego profilu, odczyt sekretu i zapis są pod tą samą blokadą `mutations`,
 * której używa `setApiKey` — zmiana klucza nie może wślizgnąć się między walidację a zapis.
 */
class ProfileRepositoryImportGuardTest {

    private val fpA = ApiKeyFingerprint.of("KEY-A")!!

    @Test
    fun `zmiana klucza podczas oczekiwania na mutations blokuje import`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "KEY-A")
        repo.setActive(a.id)

        // setApiKey trzyma `mutations` i zatrzymuje się na zapisie sekretu.
        secrets.gateNextWrite()
        val change = launch { repo.setApiKey(a.id, "KEY-A2") }
        secrets.awaitWriteStarted()

        // Import czeka na `mutations` ze starym fingerprintem.
        val import = async {
            repo.addProfileIfActive(a.id, fpA, "srvNew", null, "")
        }

        secrets.releaseWrite()
        change.join()

        assertNull("Niezgodny fingerprint musi odrzucić zapis", import.await())
        assertTrue(repo.profiles.first().none { it.srv == "srvNew" })
        assertEquals("KEY-A2", repo.getApiKey(a.id))
    }

    @Test
    fun `brak klucza i blad odczytu nie dopuszczaja zapisu`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "KEY-A")
        val b = repo.addProfile("srvB", null, "")
        repo.setActive(b.id)

        // Profil bez klucza — brak sekretu nie może dopuścić zapisu.
        assertNull(repo.addProfileIfActive(b.id, fpA, "srvB-new", null, ""))
        assertTrue(repo.profiles.first().none { it.srv == "srvB-new" })

        // Błąd odczytu sekretu — fail-closed.
        repo.setActive(a.id)
        secrets.failReadsFor(a.id, 1)
        assertNull(repo.addProfileIfActive(a.id, fpA, "srvA-new", null, ""))
        assertTrue(repo.profiles.first().none { it.srv == "srvA-new" })
    }

    @Test
    fun `CancellationException z odczytu sekretu jest propagowany`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "KEY-A")
        repo.setActive(a.id)

        secrets.cancelReadsFor(a.id, 1)
        try {
            repo.addProfileIfActive(a.id, fpA, "srvA-cancel", null, "")
            fail("Oczekiwano CancellationException")
        } catch (_: CancellationException) {
            // oczekiwane — anulowanie nie jest błędem walidacji
        }
        assertTrue(repo.profiles.first().none { it.srv == "srvA-cancel" })
    }

    @Test
    fun `poprawny klucz i aktywny profil pozwalaja dodac serwer`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "KEY-A")
        repo.setActive(a.id)

        val added = repo.addProfileIfActive(a.id, fpA, "srvNew", "Nowy", "")

        assertNotNull(added)
        assertEquals("srvNew", added?.srv)
        assertTrue(repo.profiles.first().any { it.srv == "srvNew" })
    }

    @Test
    fun `zmiana aktywnego profilu podczas oczekiwania na mutations blokuje import`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "KEY-A")
        val b = repo.addProfile("srvB", null, "KEY-B")
        val c = repo.addProfile("srvC", null, "KEY-C")
        repo.setActive(a.id)

        // Blokujemy `mutations` zapisem klucza profilu C.
        secrets.gateNextWrite()
        val change = launch { repo.setApiKey(c.id, "KEY-C2") }
        secrets.awaitWriteStarted()

        // Kolejka oczekujących: najpierw setActive(B), potem import A.
        val switch = launch { repo.setActive(b.id) }
        val import = async {
            repo.addProfileIfActive(a.id, fpA, "srvNew", null, "")
        }

        secrets.releaseWrite()
        change.join()
        switch.join()

        assertNull("Zmiana aktywnego profilu musi odrzucić zapis", import.await())
        assertTrue(repo.profiles.first().none { it.srv == "srvNew" })
        assertEquals(b.id, repo.getActive()?.id)
    }

    // ------------------------------------ import serwerów konta (ProfileRepository.importServer)

    @Test(timeout = 120_000)
    fun `import uzupelnia brakujacy klucz istniejacego profilu`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), GatedSecretStorage())
        val a = repo.addProfile("srvA", null, "")

        val imported = repo.importServer(
            srv = "srvA",
            alias = "Nazwa",
            apiKey = "KEY-A",
            expires = "2027-01-01 00:00:00",
            ramMb = 256,
            diskGb = 10,
        )

        assertFalse("Profil już istniał", imported.created)
        assertEquals("profileId zachowany", a.id, imported.profile.id)
        assertEquals("KEY-A", repo.getApiKey(a.id))
        assertEquals(256, imported.profile.ramMb)
        assertEquals("2027-01-01 00:00:00", imported.profile.expires)
    }

    @Test(timeout = 120_000)
    fun `import nie nadpisuje istniejacego klucza`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), GatedSecretStorage())
        val a = repo.addProfile("srvA", "Moja nazwa", "OLD-KEY")

        val imported = repo.importServer("srvA", "API", "NEW-KEY", ramMb = 512)

        assertFalse(imported.created)
        assertEquals("OLD-KEY", repo.getApiKey(a.id))
        assertEquals("Lokalna nazwa zachowana", "Moja nazwa", imported.profile.alias)
        assertEquals(512, imported.profile.ramMb)
    }

    @Test(timeout = 120_000)
    fun `import nie nadpisuje klucza gdy odczyt sekretu zawodzi`() = runBlocking {
        val secrets = GatedSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val a = repo.addProfile("srvA", null, "OLD-KEY")

        secrets.failReadsFor(a.id, 1)
        val imported = repo.importServer("srvA", null, "NEW-KEY")

        assertFalse(imported.created)
        assertEquals("Fail-closed: sekret nietknięty", "OLD-KEY", repo.getApiKey(a.id))
    }

    @Test(timeout = 120_000)
    fun `import tego samego srv jest idempotentny`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), GatedSecretStorage())

        val first = repo.importServer("srvA", null, "K1")
        val second = repo.importServer("srvA", "Nazwa", "K2")

        assertTrue(first.created)
        assertFalse(second.created)
        assertEquals(first.profile.id, second.profile.id)
        assertEquals(1, repo.profiles.first().count { it.srv == "srvA" })
        assertEquals("K1", repo.getApiKey(first.profile.id))
    }
}

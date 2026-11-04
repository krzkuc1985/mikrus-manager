package dev.kkucharski.mikrusmanager

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.local.ProfileEntity
import dev.kkucharski.mikrusmanager.data.local.ProfileIdAllocator
import dev.kkucharski.mikrusmanager.data.local.ProfileIdExhaustedException
import dev.kkucharski.mikrusmanager.data.local.ProfileStorage
import dev.kkucharski.mikrusmanager.data.local.SecretStorage
import dev.kkucharski.mikrusmanager.data.repository.ProfileRepositoryImpl
import dev.kkucharski.mikrusmanager.widget.WidgetConfig
import dev.kkucharski.mikrusmanager.widget.WidgetProfileResolution
import dev.kkucharski.mikrusmanager.widget.resolveWidgetProfile

/**
 * Fake magazynu profili z **trwałym licznikiem ID**. Ten sam obiekt można przekazać do dwóch
 * instancji repozytorium, co symuluje restart aplikacji.
 */
private class InMemoryProfileStorage(
    initialProfiles: List<ProfileEntity> = emptyList(),
    initialNextId: Long? = null,
) : ProfileStorage {

    private val mutex = Mutex()
    private val profilesState = MutableStateFlow(initialProfiles)
    private val activeState = MutableStateFlow<Long?>(initialProfiles.firstOrNull()?.id)
    private var nextId: Long? = initialNextId

    /** Widok licznika dla testów — po błędzie nie może się zmienić. */
    val currentNextId: Long? get() = nextId

    override val profiles: Flow<List<ProfileEntity>> = profilesState.asStateFlow()
    override val activeId: Flow<Long?> = activeState.asStateFlow()

    override suspend fun saveProfiles(profiles: List<ProfileEntity>) = mutex.withLock {
        profilesState.value = profiles
        bumpCounter(profiles.maxOfOrNull { it.id } ?: 0L)
    }

    override suspend fun setActiveId(id: Long?) = mutex.withLock {
        activeState.value = id
    }

    override suspend fun allocateProfileId(): Long = mutex.withLock {
        val id = ProfileIdAllocator.next(
            nextId,
            profilesState.value.maxOfOrNull { it.id } ?: 0L,
        )
        nextId = ProfileIdAllocator.after(id)
        id
    }

    override suspend fun appendProfile(entity: ProfileEntity) = mutex.withLock {
        val current = profilesState.value
        profilesState.value = current + entity
        if (current.isEmpty()) activeState.value = entity.id
        bumpCounter(entity.id)
    }

    override suspend fun removeProfile(id: Long): List<ProfileEntity> = mutex.withLock {
        val current = profilesState.value
        // Licznik inicjalizujemy przed usunięciem — tak samo jak ProfileStore.
        bumpCounter(current.maxOfOrNull { it.id } ?: 0L)
        val remaining = current.filterNot { it.id == id }
        profilesState.value = remaining
        if (activeState.value == id) activeState.value = remaining.firstOrNull()?.id
        remaining
    }

    private fun bumpCounter(maxId: Long) {
        val next = nextId?.takeIf { it > 0L } ?: 1L
        val required = ProfileIdAllocator.after(maxId)
        if (required > next) nextId = required
    }
}

private class BlockingSecretStorage : SecretStorage {
    val keys = java.util.concurrent.ConcurrentHashMap<Long, String>()
    val putStarted = CompletableDeferred<Unit>()
    val putRelease = CompletableDeferred<Unit>()

    override suspend fun putApiKey(id: Long, key: String) {
        putStarted.complete(Unit)
        putRelease.await()
        keys[id] = key
    }

    override suspend fun getApiKey(id: Long): String? = keys[id]

    override suspend fun removeApiKey(id: Long) {
        keys.remove(id)
    }
}

private class ThrowingAfterWriteSecretStorage : SecretStorage {
    val keys = java.util.concurrent.ConcurrentHashMap<Long, String>()
    override suspend fun putApiKey(id: Long, key: String) {
        keys[id] = key
        throw IOException("symulowany blad po zapisie")
    }
    override suspend fun getApiKey(id: Long): String? = keys[id]
    override suspend fun removeApiKey(id: Long) {
        keys.remove(id)
    }
}

private class ThrowingBeforeWriteSecretStorage : SecretStorage {
    override suspend fun putApiKey(id: Long, key: String) {
        throw IOException("symulowany blad przed zapisem")
    }
    override suspend fun getApiKey(id: Long): String? = null
    override suspend fun removeApiKey(id: Long) = Unit
}

private class InMemorySecretStorage : SecretStorage {
    val keys = java.util.concurrent.ConcurrentHashMap<Long, String>()
    override suspend fun putApiKey(id: Long, key: String) {
        keys[id] = key
    }
    override suspend fun getApiKey(id: Long): String? = keys[id]
    override suspend fun removeApiKey(id: Long) {
        keys.remove(id)
    }
}

class ProfileRepositoryTest {

    @Test
    fun `first added profile becomes active and stores key`() = runBlocking {
        val secrets = InMemorySecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)

        val profile = repo.addProfile("xavier657", "Demo", "KEY-1")

        assertEquals(1, repo.profiles.first().size)
        assertEquals("xavier657", repo.profiles.first().first().srv)
        assertEquals(profile.id, repo.activeProfile.first()?.id)
        assertEquals("KEY-1", repo.getApiKey(profile.id))
    }

    @Test
    fun `second profile does not steal active, switching works`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())

        val first = repo.addProfile("srvA", null, "KA")
        val second = repo.addProfile("srvB", null, "KB")

        assertEquals(2, repo.profiles.first().size)
        assertEquals(first.id, repo.activeProfile.first()?.id)

        repo.setActive(second.id)
        assertEquals(second.id, repo.activeProfile.first()?.id)
    }

    @Test
    fun `nowe profile dostaja kolejno id 1 2 3`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())

        val ids = listOf(
            repo.addProfile("srvA", null, "KA").id,
            repo.addProfile("srvB", null, "KB").id,
            repo.addProfile("srvC", null, "KC").id,
        )

        assertEquals(listOf(1L, 2L, 3L), ids)
    }

    @Test
    fun `usuniecie najwyzszego id nie cofa licznika`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())
        repo.addProfile("srvA", null, "KA")
        repo.addProfile("srvB", null, "KB")
        val highest = repo.addProfile("srvC", null, "KC")

        repo.removeProfile(highest.id)

        assertEquals(listOf(1L, 2L), repo.profiles.first().map { it.id })
        assertEquals(4L, repo.addProfile("srvD", null, "KD").id)
    }

    @Test
    fun `po restarcie aplikacji licznik nie resetuje sie`() = runBlocking {
        val storage = InMemoryProfileStorage()
        val secrets = InMemorySecretStorage()
        val firstRun = ProfileRepositoryImpl(storage, secrets)
        firstRun.addProfile("srvA", null, "KA")
        firstRun.addProfile("srvB", null, "KB")
        val highest = firstRun.addProfile("srvC", null, "KC")
        firstRun.removeProfile(highest.id)

        // Nowa instancja repozytorium = restart procesu; ten sam trwały magazyn.
        val secondRun = ProfileRepositoryImpl(storage, secrets)
        val added = secondRun.addProfile("srvD", null, "KD")

        assertEquals(4L, added.id)
        assertEquals(listOf(1L, 2L, 4L), secondRun.profiles.first().map { it.id })
    }

    @Test
    fun `rownolegle dodawanie nie nadaje tego samego id`() = runBlocking {
        val storage = InMemoryProfileStorage()
        val secrets = InMemorySecretStorage()
        val first = ProfileRepositoryImpl(storage, secrets)
        val second = ProfileRepositoryImpl(storage, secrets)

        val added = coroutineScope {
            val a = async { first.addProfile("srvA", null, "KA") }
            val b = async { second.addProfile("srvB", null, "KB") }
            listOf(a.await(), b.await())
        }

        assertEquals(2, added.map { it.id }.toSet().size)
        assertEquals(2, first.profiles.first().size)
        assertEquals(setOf(1L, 2L), first.profiles.first().map { it.id }.toSet())
    }

    @Test
    fun `migracja zachowuje istniejace id i startuje licznik od najwyzszego`() = runBlocking {
        val legacy = listOf(
            ProfileEntity(id = 5, srv = "srvE"),
            ProfileEntity(id = 9, srv = "srvI"),
        )
        // Brak licznika = instalacja sprzed P1-04A.
        val storage = InMemoryProfileStorage(legacy, initialNextId = null)
        val repo = ProfileRepositoryImpl(storage, InMemorySecretStorage())

        val added = repo.addProfile("srvNew", null, "KN")

        assertEquals(10L, added.id)
        assertEquals(setOf(5L, 9L, 10L), repo.profiles.first().map { it.id }.toSet())
    }

    @Test
    fun `usuniety profil nie jest rozwiazywany przez widget`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())
        repo.addProfile("srvA", null, "KA")
        val removed = repo.addProfile("srvB", null, "KB")
        repo.removeProfile(removed.id)

        val resolution = resolveWidgetProfile(
            WidgetConfig(srv = removed.srv, intervalSeconds = 900, profileId = removed.id),
            repo.profiles.first(),
        )

        assertEquals(WidgetProfileResolution.NoProfile, resolution)
    }

    @Test
    fun `stary widget z id usunietego profilu nie trafia do nowego profilu`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())
        val removed = repo.addProfile("srvA", null, "KA")
        repo.removeProfile(removed.id)

        // Nowy profil z tym samym srv dostaje nowe ID (nie recyklinguje usuniętego).
        val replacement = repo.addProfile("srvA", null, "KB")
        assertNotEquals(removed.id, replacement.id)

        val resolution = resolveWidgetProfile(
            WidgetConfig(srv = removed.srv, intervalSeconds = 900, profileId = removed.id),
            repo.profiles.first(),
        )

        assertEquals(WidgetProfileResolution.NoProfile, resolution)
    }

    @Test
    fun `legacy widget nie przejmuje nowego profilu o tym samym srv`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())
        val old = repo.addProfile("srvA", null, "KA")
        repo.removeProfile(old.id)
        val replacement = repo.addProfile("srvA", null, "KB")

        // Stary widget ma tylko srv — nie może zostać automatycznie przypisany
        // do nowego profilu, nawet gdy jest jedynym profilem dla tego srv.
        val legacyConfig = WidgetConfig(srv = "srvA", intervalSeconds = 900, profileId = null)
        val resolution = resolveWidgetProfile(legacyConfig, repo.profiles.first())

        assertEquals(WidgetProfileResolution.NeedsConfiguration, resolution)
        assertEquals("srvA", replacement.srv)
    }

    @Test
    fun `przepelnienie Long nie resetuje licznika`() = runBlocking {
        val storage = InMemoryProfileStorage(
            initialProfiles = listOf(ProfileEntity(id = 1, srv = "srvA")),
            initialNextId = Long.MAX_VALUE,
        )
        val secrets = InMemorySecretStorage()
        val repo = ProfileRepositoryImpl(storage, secrets)

        try {
            repo.addProfile("srvB", null, "KB")
            fail("Oczekiwano ProfileIdExhaustedException")
        } catch (_: ProfileIdExhaustedException) {
            // oczekiwane
        }

        assertEquals(Long.MAX_VALUE, storage.currentNextId)
        assertEquals(listOf(1L), repo.profiles.first().map { it.id })
        assertTrue(secrets.keys.isEmpty())
    }

    @Test
    fun `ten sam srv w dwoch profilach ma osobne klucze`() = runBlocking {
        val secrets = InMemorySecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)

        val first = repo.addProfile("same-srv", "A", "KEY-A")
        val second = repo.addProfile("same-srv", "B", "KEY-B")

        assertEquals(2, repo.profiles.first().size)
        assertEquals("KEY-A", repo.getApiKey(first.id))
        assertEquals("KEY-B", repo.getApiKey(second.id))

        repo.removeProfile(first.id)

        assertEquals(1, repo.profiles.first().size)
        assertEquals(second.id, repo.profiles.first().single().id)
        assertNull(repo.getApiKey(first.id))
        assertEquals("KEY-B", repo.getApiKey(second.id))
    }

    @Test
    fun `delete removes profile, key and falls back to remaining active`() = runBlocking {
        val secrets = InMemorySecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)

        val first = repo.addProfile("srvA", null, "KA")
        val second = repo.addProfile("srvB", null, "KB")
        repo.setActive(second.id)

        repo.removeProfile(second.id)

        assertEquals(1, repo.profiles.first().size)
        assertEquals(first.id, repo.profiles.first().first().id)
        assertEquals(first.id, repo.activeProfile.first()?.id)
        assertNull(repo.getApiKey(second.id))
        assertNull(secrets.keys[second.id])
    }

    @Test
    fun `setApiKey zapisuje klucz istniejacego profilu`() = runBlocking {
        val secrets = InMemorySecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "OLD")

        val saved = repo.setApiKey(profile.id, "NEW")

        assertTrue(saved)
        assertEquals("NEW", repo.getApiKey(profile.id))
    }

    @Test
    fun `setApiKey nie zapisuje klucza dla usunietego profilu`() = runBlocking {
        val secrets = InMemorySecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "OLD")
        repo.removeProfile(profile.id)

        val saved = repo.setApiKey(profile.id, "NEW")

        assertFalse(saved)
        assertTrue(secrets.keys.isEmpty())
    }

    @Test
    fun `removeProfile podczas setApiKey nie zostawia osieroconego klucza`() = runBlocking {
        val secrets = BlockingSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        // Profil bez początkowego klucza — BlockingSecretStorage blokuje dopiero zapis NEW.
        val profile = repo.addProfile("srvA", null, "")

        val setJob = launch { repo.setApiKey(profile.id, "NEW") }
        secrets.putStarted.await()
        val removeJob = launch { repo.removeProfile(profile.id) }

        // removeProfile czeka na mutations, dopóki setApiKey nie zakończy zapisu.
        secrets.putRelease.complete(Unit)
        setJob.join()
        removeJob.join()

        assertTrue(secrets.keys.isEmpty())
        assertTrue(repo.profiles.first().isEmpty())
    }

    @Test
    fun `setApiKey rozpoznaje zapis po wyjatku jesli wartosc jest w magazynie`() = runBlocking {
        val secrets = ThrowingAfterWriteSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "")

        val saved = repo.setApiKey(profile.id, "NEW")

        assertTrue(saved)
        assertEquals("NEW", secrets.keys[profile.id])
    }

    @Test
    fun `setApiKey propaguje wyjatek gdy wartosc nie zostala zapisana`() = runBlocking {
        val secrets = ThrowingBeforeWriteSecretStorage()
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), secrets)
        val profile = repo.addProfile("srvA", null, "")

        try {
            repo.setApiKey(profile.id, "NEW")
            throw AssertionError("Oczekiwano IOException")
        } catch (_: IOException) {
            // oczekiwane
        }
    }

    @Test
    fun `keyChanges rosnie po dodaniu zmianie i usunieciu klucza`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())
        val before = repo.keyChanges.first()

        val profile = repo.addProfile("srvA", null, "OLD")
        val afterAdd = repo.keyChanges.first()
        assertTrue("Dodanie profilu musi zmienic wersje sekretow", afterAdd > before)

        assertTrue(repo.setApiKey(profile.id, "NEW"))
        val afterChange = repo.keyChanges.first()
        assertTrue("Zmiana klucza musi zmienic wersje sekretow", afterChange > afterAdd)

        repo.removeProfile(profile.id)
        val afterRemove = repo.keyChanges.first()
        assertTrue("Usuniecie profilu musi zmienic wersje sekretow", afterRemove > afterChange)
    }

    @Test
    fun `keyChanges nie rosnie po nieudanym zapisie klucza`() = runBlocking {
        val repo = ProfileRepositoryImpl(InMemoryProfileStorage(), InMemorySecretStorage())
        val profile = repo.addProfile("srvA", null, "")
        repo.removeProfile(profile.id)
        val before = repo.keyChanges.first()

        assertFalse(repo.setApiKey(profile.id, "NEW"))

        assertEquals(before, repo.keyChanges.first())
    }
}

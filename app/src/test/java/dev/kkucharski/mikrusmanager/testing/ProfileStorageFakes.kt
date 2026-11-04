package dev.kkucharski.mikrusmanager.testing

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import dev.kkucharski.mikrusmanager.data.local.ProfileEntity
import dev.kkucharski.mikrusmanager.data.local.ProfileIdAllocator
import dev.kkucharski.mikrusmanager.data.local.ProfileStorage
import dev.kkucharski.mikrusmanager.data.local.SecretStorage

/**
 * Magazyn profili w pamięci z trwałym licznikiem ID — do testów rzeczywistego
 * `ProfileRepositoryImpl` bez Androida/DataStore.
 */
internal class InMemoryProfileStorage(
    initialProfiles: List<ProfileEntity> = emptyList(),
    initialNextId: Long? = null,
) : ProfileStorage {

    private val mutex = Mutex()
    private val profilesState = MutableStateFlow(initialProfiles)
    private val activeState = MutableStateFlow<Long?>(initialProfiles.firstOrNull()?.id)
    private var nextId: Long? = initialNextId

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

/**
 * Sekret w pamięci z **kontrolowanymi bramkami** odczytu i zapisu.
 *
 * Bramka odtwarza semantykę `withContext(Dispatchers.IO)` z produkcji: `getApiKey`/`putApiKey`
 * naprawdę się zawieszają, więc test może wymusić konkretne przeplatanie (odczyt starego klucza,
 * zapis nowego, invalidacja, powrót starego `load()`).
 *
 * Bramki są jednorazowe i działają w obrębie dyspozytora testowego (bez wątku IO), dzięki czemu
 * przeplatanie jest deterministyczne.
 */
internal class GatedSecretStorage : SecretStorage {

    val keys = ConcurrentHashMap<Long, String>()

    /** Liczba wywołań `getApiKey` — do sprawdzenia, że anulowanie zatrzymuje ponowienia. */
    var readCount = 0
        private set

    private val reads = ConcurrentHashMap<Long, Int>()
    private val failReads = ConcurrentHashMap<Long, Int>()
    private val cancelReads = ConcurrentHashMap<Long, Int>()

    /** Liczba odczytów klucza danego profilu. */
    fun readsFor(profileId: Long): Int = reads[profileId] ?: 0

    /** Kolejne [times] odczyty klucza [profileId] rzucą wyjątkiem (potem odczyt działa). */
    fun failReadsFor(profileId: Long, times: Int) {
        failReads[profileId] = times
    }

    /** Kolejne [times] odczyty klucza [profileId] rzucą `CancellationException`. */
    fun cancelReadsFor(profileId: Long, times: Int) {
        cancelReads[profileId] = times
    }

    private val readStarted = CompletableDeferred<Unit>()
    private val readGate = CompletableDeferred<Unit>()
    private val writeStarted = CompletableDeferred<Unit>()
    private val writeGate = CompletableDeferred<Unit>()

    private var gateRead = false
    private var gateWrite = false

    /** Następny `getApiKey` zatrzyma się, aż [releaseRead]. */
    fun gateNextRead() {
        gateRead = true
    }

    /** Następny `putApiKey` zatrzyma się, aż [releaseWrite]. */
    fun gateNextWrite() {
        gateWrite = true
    }

    suspend fun awaitReadStarted() = readStarted.await()

    suspend fun awaitWriteStarted() = writeStarted.await()

    fun releaseRead() {
        readGate.complete(Unit)
    }

    fun releaseWrite() {
        writeGate.complete(Unit)
    }

    override suspend fun putApiKey(id: Long, key: String) {
        if (gateWrite) {
            gateWrite = false
            writeStarted.complete(Unit)
            writeGate.await()
        }
        keys[id] = key
    }

    override suspend fun getApiKey(id: Long): String? {
        readCount++
        reads.merge(id, 1) { a, b -> a + b }
        val cancelRemaining = cancelReads[id] ?: 0
        if (cancelRemaining > 0) {
            cancelReads[id] = cancelRemaining - 1
            throw CancellationException("secret read cancelled")
        }
        val remaining = failReads[id] ?: 0
        if (remaining > 0) {
            failReads[id] = remaining - 1
            throw IllegalStateException("secret read failed")
        }
        // Wartość czytamy **przed** bramką: to odtwarza wyścig TOCTOU — caller dostaje
        // klucz sprzed zmiany, a zmiana może zatwierdzić się podczas oczekiwania.
        val value = keys[id]
        if (gateRead) {
            gateRead = false
            readStarted.complete(Unit)
            readGate.await()
        }
        return value
    }

    override suspend fun removeApiKey(id: Long) {
        keys.remove(id)
    }
}

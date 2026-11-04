package dev.kkucharski.mikrusmanager.domain.session

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Licznik prób zmiany klucza API, **per profil**.
 *
 * Próba w profilu A nie unieważnia próby w profilu B. Nowa próba dla tego samego
 * `profileId` unieważnia starsze. [commit] dodatkowo serializuje sam moment zapisu
 * klucza i ponownie sprawdza aktualność próby.
 */
class ApiKeyChangeAttempts {

    private val latest = ConcurrentHashMap<Long, Long>()
    private val revisions = ConcurrentHashMap<Long, Long>()
    private val commitLocks = ConcurrentHashMap<Long, Mutex>()

    /**
     * Rejestruje nową próbę pod tą samą blokadą per profil, której używa [commit]
     * i [commitSession]. Dzięki temu begin i zatwierdzenie sesji mają wspólną
     * liniowość — nowa próba nie może wślizgnąć się między kontrolę a beginSession.
     */
    suspend fun begin(profileId: Long): Long = lockFor(profileId).withLock {
        val next = (latest[profileId] ?: 0L) + 1L
        latest[profileId] = next
        next
    }

    fun current(profileId: Long): Long = latest[profileId] ?: 0L

    /** Wersja faktycznie zatwierdzonego klucza — rośnie dopiero po udanym zapisie. */
    fun revision(profileId: Long): Long = revisions[profileId] ?: 0L

    /** Wywoływane wewnątrz [commit], po udanym zapisie klucza. */
    fun markCommitted(profileId: Long) {
        revisions.compute(profileId) { _, current -> (current ?: 0L) + 1L }
    }

    fun isLatest(profileId: Long, attempt: Long): Boolean =
        current(profileId) == attempt

    /**
     * Wykonuje operację zapisu tylko wtedy, gdy próba jest nadal aktualna.
     * Blokada jest per profil, więc zmiana klucza A nie blokuje profilu B.
     */
    suspend fun <T> commit(
        profileId: Long,
        attempt: Long,
        block: suspend () -> T,
    ): T? = lockFor(profileId).withLock {
        if (!isLatest(profileId, attempt)) return@withLock null
        block()
    }

    /**
     * Atomowo sprawdza version/revision i wykonuje zatwierdzenie sesji pod
     * blokadą per profil. Blok może być suspend (np. odczyt profilu/klucza),
     * ale nie wykonuje pingów sieciowych.
     */
    suspend fun <T> commitSession(
        profileId: Long,
        expectedVersion: Long,
        expectedRevision: Long,
        block: suspend () -> T,
    ): T? {
        val mutex = lockFor(profileId)
        mutex.lock()
        try {
            if (!isLatest(profileId, expectedVersion) ||
                revision(profileId) != expectedRevision
            ) {
                return null
            }
            return block()
        } finally {
            mutex.unlock()
        }
    }

    private fun lockFor(profileId: Long): Mutex =
        commitLocks.computeIfAbsent(profileId) { Mutex() }
}

/** Czy profil będący celem zmiany klucza nadal istnieje i ma ten sam `srv`. */
fun isKeyChangeTargetValid(target: ServerProfile, existing: ServerProfile?): Boolean =
    existing != null && existing.id == target.id && existing.srv == target.srv

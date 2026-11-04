package dev.kkucharski.mikrusmanager.data.repository

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import dev.kkucharski.mikrusmanager.data.local.ProfileEntity
import dev.kkucharski.mikrusmanager.data.local.ProfileStorage
import dev.kkucharski.mikrusmanager.data.local.SecretStorage
import dev.kkucharski.mikrusmanager.data.mapper.toDomain
import dev.kkucharski.mikrusmanager.data.mapper.toEntity
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.repository.ImportedServer
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.util.ApiKeyFingerprint

class ProfileRepositoryImpl(
    private val store: ProfileStorage,
    private val secrets: SecretStorage,
) : ProfileRepository {

    /**
     * Serializuje mutacje listy profili w obrębie tej instancji. Sam magazyn dba o atomowość
     * licznika i dopisania/usunięcia wpisu, więc równoległe dodawanie przez różne instancje
     * również nie nada tego samego ID.
     */
    private val mutations = Mutex()

    /**
     * Blokady **per profil** dla operacji na kluczu i atomowego zatwierdzania danych.
     *
     * Gwarancja dotyczy tej instancji repozytorium; produkcja używa jednej instancji
     * (`AppContainer.profileRepository`). Osobne instancje mają osobne blokady.
     */
    private val profileLocks = ConcurrentHashMap<Long, Mutex>()

    private fun profileLock(id: Long): Mutex = profileLocks.computeIfAbsent(id) { Mutex() }

    private val _keyChanges = MutableStateFlow(0L)

    override val keyChanges: Flow<Long> = _keyChanges.asStateFlow()

    /** Każda zmiana sekretu unieważnia dane pobrane starym kluczem (bez ujawniania klucza). */
    private fun notifyKeyChanged() {
        _keyChanges.update { it + 1L }
    }

    override val profiles: Flow<List<ServerProfile>> =
        store.profiles.map { list -> list.map(ProfileEntity::toDomain) }

    override val activeProfile: Flow<ServerProfile?> =
        combine(store.profiles, store.activeId) { list, activeId ->
            val effectiveId = activeId ?: list.firstOrNull()?.id
            list.firstOrNull { it.id == effectiveId }?.toDomain()
        }

    override suspend fun addProfile(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ServerProfile = mutations.withLock {
        addProfileLocked(srv, alias, apiKey, expires, ramMb, diskGb)
    }

    override suspend fun importServer(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ImportedServer = mutations.withLock {
        val current = store.profiles.first()
        val existing = current.firstOrNull { it.srv == srv }
        if (existing == null) {
            ImportedServer(
                profile = addProfileLocked(srv, alias, apiKey, expires, ramMb, diskGb),
                created = true,
            )
        } else {
            // Tożsamość profilu i klucz API zostają nietknięte; odświeżamy tylko metadane.
            // Alias uzupełniamy wyłącznie wtedy, gdy był pusty (nie nadpisujemy lokalnej nazwy).
            val merged = existing.copy(
                alias = existing.alias?.takeIf { it.isNotBlank() } ?: alias,
                expires = expires ?: existing.expires,
                ramMb = ramMb ?: existing.ramMb,
                diskGb = diskGb ?: existing.diskGb,
            )
            if (merged != existing) {
                store.saveProfiles(current.map { if (it.id == existing.id) merged else it })
            }
            // Brakujący klucz uzupełniamy tylko dla serwera, którego dotyczy import
            // (nigdy nie nadpisujemy istniejącego sekretu). Błąd odczytu = nie ruszamy sekretu.
            if (apiKey.isNotBlank()) {
                val keyMissing = try {
                    secrets.getApiKey(existing.id).isNullOrBlank()
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
                if (keyMissing) {
                    secrets.putApiKey(existing.id, apiKey.trim())
                    notifyKeyChanged()
                }
            }
            ImportedServer(merged.toDomain(), created = false)
        }
    }

    override suspend fun addProfileIfActive(
        expectedActiveProfileId: Long,
        expectedFingerprint: String,
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String?,
        ramMb: Int?,
        diskGb: Int?,
    ): ServerProfile? = mutations.withLock {
        // Odczyt aktywnego profilu i zapis pod tą samą blokadą co `setActive`:
        // przełączenie profilu nie może wślizgnąć się między sprawdzenie a zapis.
        val profiles = store.profiles.first()
        val activeId = store.activeId.first() ?: profiles.firstOrNull()?.id
        if (activeId != expectedActiveProfileId) return@withLock null

        // Sekret czytamy pod tą samą blokadą, pod którą `setApiKey` go zapisuje:
        // zmiana klucza nie może wślizgnąć się między walidację a zapis.
        val currentKey = try {
            secrets.getApiKey(expectedActiveProfileId)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withLock null
        } ?: return@withLock null
        if (ApiKeyFingerprint.of(currentKey) != expectedFingerprint) return@withLock null

        addProfileLocked(srv, alias, apiKey, expires, ramMb, diskGb)
    }

    private suspend fun addProfileLocked(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String? = null,
        ramMb: Int? = null,
        diskGb: Int? = null,
    ): ServerProfile {
        // ID pochodzi z trwałego, monotonicznego licznika — nigdy z `max(id) + 1`.
        val id = store.allocateProfileId()
        // Klucz zapisujemy PRZED profilem, aby obserwatorzy profilu zawsze mieli już klucz.
        // Pusty klucz celowo pomijamy — profil bez klucza, dla którego dashboard poprosi o jego podanie.
        if (apiKey.isNotBlank()) secrets.putApiKey(id, apiKey.trim())
        val entity = ProfileEntity(
            id = id,
            srv = srv,
            alias = alias,
            expires = expires,
            ramMb = ramMb,
            diskGb = diskGb,
        )
        store.appendProfile(entity)
        notifyKeyChanged()
        return entity.toDomain()
    }

    override suspend fun updateProfile(profile: ServerProfile) = mutations.withLock {
        val current = store.profiles.first()
        store.saveProfiles(current.map { if (it.id == profile.id) profile.toEntity() else it })
    }

    override suspend fun removeProfile(id: Long) = profileLock(id).withLock {
        mutations.withLock {
            // Magazyn inicjalizuje licznik przed usunięciem i sam przełącza aktywny profil.
            store.removeProfile(id)
            secrets.removeApiKey(id)
            notifyKeyChanged()
        }
    }

    override suspend fun setActive(id: Long) = mutations.withLock { store.setActiveId(id) }

    override suspend fun moveProfile(fromIndex: Int, toIndex: Int) = mutations.withLock {
        val current = store.profiles.first()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return@withLock
        val reordered = current.toMutableList()
        val item = reordered.removeAt(fromIndex)
        reordered.add(toIndex, item)
        store.saveProfiles(reordered)
    }

    override suspend fun getApiKey(id: Long): String? = secrets.getApiKey(id)

    override suspend fun setApiKey(id: Long, apiKey: String): Boolean = profileLock(id).withLock {
        mutations.withLock inner@{
            val key = apiKey.trim()
            if (key.isEmpty()) return@inner false
            // Usunięcie profilu jest pod tą samą blokadą, więc nie zapiszemy klucza
            // dla profilu, który zniknął przed zatwierdzeniem zapisu.
            val exists = store.profiles.first().any { it.id == id }
            if (!exists) return@inner false
            val saved = try {
                secrets.putApiKey(id, key)
                true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Niektóre implementacje SecretStore mogą zgłosić błąd już po zapisie.
                // Rozpoznajemy ten stan przez odczyt; jeśli wartość jest nowa, zapis
                // został faktycznie zatwierdzony, w przeciwnym razie propagujemy błąd.
                val persisted = try {
                    secrets.getApiKey(id)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                if (persisted == key) true else throw error
            }
            if (saved) notifyKeyChanged()
            saved
        }
    }

    /**
     * Atomowe zatwierdzenie danych profilu. Blokada per profil jest wspólna z [setApiKey]
     * i [removeProfile], więc kolejność „zmiana klucza" vs „zapis danych" jest jednoznaczna:
     * albo zapis wykona się **przed** zmianą klucza (i zostanie unieważniony), albo walidacja
     * zobaczy już nowy klucz i nic nie zapisze.
     */
    override suspend fun commitProfileData(
        profileId: Long,
        apiKeyFingerprint: String,
        block: () -> Unit,
    ): ServerProfile? = profileLock(profileId).withLock {
        val current = store.profiles.first().firstOrNull { it.id == profileId }
            ?: return@withLock null
        val key = secrets.getApiKey(profileId) ?: return@withLock null
        if (ApiKeyFingerprint.of(key) != apiKeyFingerprint) return@withLock null
        // Sekcja zatwierdzająca: brak operacji zawieszających.
        block()
        current.toDomain()
    }

    override suspend fun getActive(): ServerProfile? = activeProfile.first()
}

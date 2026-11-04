package dev.kkucharski.mikrusmanager.domain.repository

import kotlinx.coroutines.flow.Flow
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

interface ProfileRepository {
    val profiles: Flow<List<ServerProfile>>
    val activeProfile: Flow<ServerProfile?>

    /**
     * Wersja sekretów: rośnie po dodaniu, zmianie lub usunięciu klucza API.
     * Pozwala unieważnić dane pobrane starym kluczem bez odczytywania samego sekretu.
     */
    val keyChanges: Flow<Long>

    suspend fun addProfile(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String? = null,
        ramMb: Int? = null,
        diskGb: Int? = null,
    ): ServerProfile

    /**
     * Atomowy import jednego serwera z listy `/serwery`.
     *
     * - profil o tym samym [srv] już istnieje → **zachowuje** `id` i klucz API; aktualizowane są
     *   tylko metadane (alias uzupełniamy wyłącznie wtedy, gdy był pusty), a brakujący klucz
     *   zostaje uzupełniony przekazanym [apiKey] (nigdy nie nadpisujemy istniejącego),
     * - profilu nie ma → powstaje nowy (z [apiKey], jeśli podany).
     *
     * Cała operacja jest pod `mutations`, więc równoległe importy nie tworzą duplikatów
     * dla tego samego [srv].
     */
    suspend fun importServer(
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String? = null,
        ramMb: Int? = null,
        diskGb: Int? = null,
    ): ImportedServer

    /**
     * Dodaje profil **tylko wtedy**, gdy aktywny profil nadal ma [expectedActiveProfileId]
     * i jego aktualny klucz ma odcisk [expectedFingerprint].
     *
     * Sprawdzenie aktywnego profilu, odczyt sekretu i zapis są objęte jedną sekcją krytyczną
     * (`mutations`) — tą samą, w której `setApiKey` zapisuje sekret. Zmiana klucza nie może
     * więc wślizgnąć się między walidację a zapis.
     *
     * @return nowy profil albo `null`, gdy aktywny profil się zmienił, klucza brakuje,
     *         odczyt sekretu zawiódł lub fingerprint jest niezgodny — import musi się zatrzymać.
     */
    suspend fun addProfileIfActive(
        expectedActiveProfileId: Long,
        expectedFingerprint: String,
        srv: String,
        alias: String?,
        apiKey: String,
        expires: String? = null,
        ramMb: Int? = null,
        diskGb: Int? = null,
    ): ServerProfile?
    suspend fun updateProfile(profile: ServerProfile)
    suspend fun removeProfile(id: Long)
    suspend fun setActive(id: Long)

    /** Ręczna kolejność serwerów na liście (drag & drop). */
    suspend fun moveProfile(fromIndex: Int, toIndex: Int)
    suspend fun getApiKey(id: Long): String?

    /**
     * Zapisuje klucz API profilu. Używane, gdy użytkownik wkleja klucz z panelu — np. dla świeżo
     * kupionego serwera, który nie ma jeszcze klucza, albo gdy stary klucz przestał działać.
     */
    /** Zapisuje klucz tylko wtedy, gdy profil nadal istnieje. Zwraca `true` po zapisie. */
    suspend fun setApiKey(id: Long, apiKey: String): Boolean

    /**
     * Atomowo zatwierdza dane profilu: sprawdza, czy profil nadal istnieje i czy jego klucz
     * ma odcisk [apiKeyFingerprint], a następnie wykonuje [block].
     *
     * `block` **nie może się zawieszać** — to sekcja zatwierdzająca stan UI. Sprawdzenie
     * i blok wykonują się pod tą samą blokadą per profil, której używają [setApiKey]
     * i [removeProfile], więc zmiana lub usunięcie klucza nie może zatwierdzić się pomiędzy
     * sprawdzeniem a zapisem.
     *
     * @return aktualny profil (np. do aktualizacji aliasu) albo `null`, gdy dane są nieaktualne.
     */
    suspend fun commitProfileData(
        profileId: Long,
        apiKeyFingerprint: String,
        block: () -> Unit,
    ): ServerProfile?

    suspend fun getActive(): ServerProfile?
}

/** Wynik [ProfileRepository.importServer]. */
data class ImportedServer(
    val profile: ServerProfile,
    /** `true` = utworzono nowy profil; `false` = zaktualizowano istniejący (id i klucz zachowane). */
    val created: Boolean,
)

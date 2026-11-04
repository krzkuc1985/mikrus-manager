package dev.kkucharski.mikrusmanager.data.local

import kotlinx.coroutines.flow.Flow

/** Abstrakcja nad trwałym magazynem profili (umożliwia testy z fake'ami). */
interface ProfileStorage {
    val profiles: Flow<List<ProfileEntity>>
    val activeId: Flow<Long?>

    /**
     * Zapisuje całą listę profili (aktualizacja, zmiana kolejności).
     * Implementacja musi zadbać, żeby trwały licznik ID nie cofnął się poniżej `max(id) + 1`.
     */
    suspend fun saveProfiles(profiles: List<ProfileEntity>)

    suspend fun setActiveId(id: Long?)

    /**
     * Atomowo przydziela **nowy, nigdy wcześniej nieużyty** identyfikator profilu.
     *
     * Licznik jest trwały. Przy pierwszym użyciu (migracja starszej instalacji) jest
     * inicjalizowany jako `max(istniejące id) + 1`; później nie jest już wyznaczany
     * wyłącznie z bieżącej listy profili, więc usunięcie najwyższego ID go nie cofa.
     */
    suspend fun allocateProfileId(): Long

    /**
     * Atomowo dopisuje profil do listy. Jeżeli lista była pusta, ustawia go jako aktywny.
     * Dzięki temu równoległe dodawanie profili nie gubi wpisów.
     */
    suspend fun appendProfile(entity: ProfileEntity)

    /**
     * Atomowo usuwa profil, inicjalizuje licznik ID (jeśli trzeba) **przed** usunięciem
     * i przełącza aktywny profil, gdy usunięto aktualnie aktywny.
     */
    suspend fun removeProfile(id: Long): List<ProfileEntity>
}

/**
 * Abstrakcja nad magazynem kluczy API.
 *
 * Operacje są **zawieszalne**, bo implementacja (EncryptedSharedPreferences) odszyfrowuje wartości kluczem
 * z Keystore — to realna praca dyskowa/kryptograficzna, nie coś na wątek główny. Dispatch należy do
 * implementacji ([SecretStore] używa `Dispatchers.IO`), dzięki czemu żaden wołający nie może przypadkiem
 * zablokować wątku UI.
 */
interface SecretStorage {
    suspend fun putApiKey(id: Long, key: String)
    suspend fun getApiKey(id: Long): String?
    suspend fun removeApiKey(id: Long)
}

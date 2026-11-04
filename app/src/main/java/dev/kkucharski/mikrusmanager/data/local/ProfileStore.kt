package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.profileDataStore by preferencesDataStore(name = "mikrus_profiles")

/** Trwałe przechowywanie listy profili, aktywnego id i licznika ID (bez kluczy). */
class ProfileStore(private val context: Context) : ProfileStorage {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val PROFILES = stringPreferencesKey("profiles_json")
        val ACTIVE_ID = longPreferencesKey("active_id")

        /**
         * Następny identyfikator profilu. Wartość jest trwała i **nigdy nie jest cofana**.
         * `null` oznacza starą instalację — wtedy licznik inicjalizujemy z `max(id) + 1`.
         */
        val NEXT_ID = longPreferencesKey("next_profile_id")
    }

    override val profiles: Flow<List<ProfileEntity>> = context.profileDataStore.data.map { prefs ->
        decodeProfiles(prefs[Keys.PROFILES])
    }

    override val activeId: Flow<Long?> = context.profileDataStore.data.map { it[Keys.ACTIVE_ID] }

    override suspend fun saveProfiles(profiles: List<ProfileEntity>) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.PROFILES] = json.encodeToString(profiles)
            bumpCounter(prefs, profiles.maxOfOrNull { it.id } ?: 0L)
        }
    }

    override suspend fun setActiveId(id: Long?) {
        context.profileDataStore.edit { prefs ->
            if (id == null) prefs.remove(Keys.ACTIVE_ID) else prefs[Keys.ACTIVE_ID] = id
        }
    }

    override suspend fun allocateProfileId(): Long {
        var allocated = 0L
        context.profileDataStore.edit { prefs ->
            val stored = prefs[Keys.NEXT_ID]
            // Licznik jest źródłem prawdy. `max(id) + 1` bierzemy tylko jako dolną granicę
            // bezpieczeństwa (np. dane przywrócone z kopii) — dzięki temu nie nadamy duplikatu.
            val maxExisting = decodeProfiles(prefs[Keys.PROFILES]).maxOfOrNull { it.id } ?: 0L
            allocated = ProfileIdAllocator.next(stored, maxExisting)
            prefs[Keys.NEXT_ID] = ProfileIdAllocator.after(allocated)
        }
        return allocated
    }

    override suspend fun appendProfile(entity: ProfileEntity) {
        context.profileDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.PROFILES])
            prefs[Keys.PROFILES] = json.encodeToString(current + entity)
            if (current.isEmpty()) prefs[Keys.ACTIVE_ID] = entity.id
            bumpCounter(prefs, entity.id)
        }
    }

    override suspend fun removeProfile(id: Long): List<ProfileEntity> {
        var remaining = emptyList<ProfileEntity>()
        context.profileDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.PROFILES])
            // Licznik musi powstać **przed** usunięciem, inaczej usunięcie najwyższego ID
            // pozwoliłoby następnemu profilowi dostać tę samą wartość.
            bumpCounter(prefs, current.maxOfOrNull { it.id } ?: 0L)
            remaining = current.filterNot { it.id == id }
            prefs[Keys.PROFILES] = json.encodeToString(remaining)
            if (prefs[Keys.ACTIVE_ID] == id) {
                val nextActive = remaining.firstOrNull()?.id
                if (nextActive == null) prefs.remove(Keys.ACTIVE_ID) else prefs[Keys.ACTIVE_ID] = nextActive
            }
        }
        return remaining
    }

    private fun decodeProfiles(raw: String?): List<ProfileEntity> =
        raw?.let { runCatching { json.decodeFromString<List<ProfileEntity>>(it) }.getOrNull() }
            ?: emptyList()

    /** Podnosi licznik do co najmniej `maxId + 1`, ale nigdy go nie obniża. */
    private fun bumpCounter(prefs: MutablePreferences, maxId: Long) {
        val next = prefs[Keys.NEXT_ID]?.takeIf { it > 0L } ?: 1L
        // `after` nasyca się na Long.MAX_VALUE — nigdy nie tworzy wartości ujemnej.
        val required = ProfileIdAllocator.after(maxId)
        if (required > next) prefs[Keys.NEXT_ID] = required
    }
}

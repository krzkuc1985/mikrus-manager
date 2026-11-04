package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.recyclingDataStore by preferencesDataStore(name = "mikrus_recycling")

/** Pamięta, które serwery z recyklingu już widzieliśmy (żeby nie dublować powiadomień). */
class RecyclingSeenStore(private val context: Context) {

    private val key = stringSetPreferencesKey("seen_ids")

    suspend fun seenIds(): Set<String> = context.recyclingDataStore.data.first()[key] ?: emptySet()

    suspend fun setSeen(ids: Set<String>) {
        context.recyclingDataStore.edit { it[key] = ids }
    }
}

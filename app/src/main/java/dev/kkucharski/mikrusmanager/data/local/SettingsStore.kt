package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import dev.kkucharski.mikrusmanager.domain.model.AppSettings

private val Context.settingsDataStore by preferencesDataStore(name = "mikrus_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val RECYCLING = booleanPreferencesKey("recycling_notifications")
        val REMINDER = booleanPreferencesKey("recycling_reminder")
        val REMINDER_LEADS = stringSetPreferencesKey("recycling_reminder_leads")
        val STATUS_ENABLED = booleanPreferencesKey("status_monitoring")
        val STATUS_NOTIFICATIONS = booleanPreferencesKey("status_notifications")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            recyclingNotificationsEnabled = prefs[Keys.RECYCLING] ?: false,
            recyclingReminderEnabled = prefs[Keys.REMINDER] ?: false,
            recyclingReminderLeads = (prefs[Keys.REMINDER_LEADS] ?: emptySet())
                .mapNotNull { it.toIntOrNull() }
                .sortedDescending()
                .ifEmpty { listOf(5) },
            statusMonitoringEnabled = prefs[Keys.STATUS_ENABLED] ?: true,
            statusNotificationsEnabled = prefs[Keys.STATUS_NOTIFICATIONS] ?: true,
        )
    }

    suspend fun setRecyclingNotificationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.RECYCLING] = enabled }
    }

    suspend fun setRecyclingReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.REMINDER] = enabled }
    }

    suspend fun setRecyclingReminderLeads(minutes: List<Int>) {
        context.settingsDataStore.edit { it[Keys.REMINDER_LEADS] = minutes.map { m -> m.toString() }.toSet() }
    }

    suspend fun setStatusMonitoringEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.STATUS_ENABLED] = enabled }
    }

    suspend fun setStatusNotificationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.STATUS_NOTIFICATIONS] = enabled }
    }
}

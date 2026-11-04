package dev.kkucharski.mikrusmanager.data.repository

import kotlinx.coroutines.flow.Flow
import dev.kkucharski.mikrusmanager.data.local.SettingsStore
import dev.kkucharski.mikrusmanager.domain.model.AppSettings
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository

class SettingsRepositoryImpl(
    private val store: SettingsStore,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.settings

    override suspend fun setRecyclingNotificationsEnabled(enabled: Boolean) =
        store.setRecyclingNotificationsEnabled(enabled)

    override suspend fun setRecyclingReminderEnabled(enabled: Boolean) =
        store.setRecyclingReminderEnabled(enabled)

    override suspend fun setRecyclingReminderLeads(minutes: List<Int>) =
        store.setRecyclingReminderLeads(minutes)

    override suspend fun setStatusMonitoringEnabled(enabled: Boolean) =
        store.setStatusMonitoringEnabled(enabled)

    override suspend fun setStatusNotificationsEnabled(enabled: Boolean) =
        store.setStatusNotificationsEnabled(enabled)
}

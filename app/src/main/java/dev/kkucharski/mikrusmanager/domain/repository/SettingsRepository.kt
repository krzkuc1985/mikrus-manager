package dev.kkucharski.mikrusmanager.domain.repository

import kotlinx.coroutines.flow.Flow
import dev.kkucharski.mikrusmanager.domain.model.AppSettings

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setRecyclingNotificationsEnabled(enabled: Boolean)
    suspend fun setRecyclingReminderEnabled(enabled: Boolean)
    suspend fun setRecyclingReminderLeads(minutes: List<Int>)
    suspend fun setStatusMonitoringEnabled(enabled: Boolean)
    suspend fun setStatusNotificationsEnabled(enabled: Boolean)
}

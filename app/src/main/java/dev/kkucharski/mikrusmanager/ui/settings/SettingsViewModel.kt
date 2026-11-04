package dev.kkucharski.mikrusmanager.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.domain.model.AppSettings
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setRecyclingNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRecyclingNotificationsEnabled(enabled) }
    }

    fun setRecyclingReminder(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRecyclingReminderEnabled(enabled) }
    }

    fun addReminderLead(minutes: Int) {
        val current = settings.value.recyclingReminderLeads
        if (current.size >= AppSettings.MAX_REMINDERS) return
        val next = nextReminderLeads(current, minutes)
        viewModelScope.launch { settingsRepository.setRecyclingReminderLeads(next) }
    }

    fun removeReminderLead(minutes: Int) {
        val next = settings.value.recyclingReminderLeads.filterNot { it == minutes }
        viewModelScope.launch { settingsRepository.setRecyclingReminderLeads(next) }
    }

    fun setStatusMonitoring(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStatusMonitoringEnabled(enabled) }
    }

    fun setStatusNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStatusNotificationsEnabled(enabled) }
    }
}

/**
 * Nowa lista wyprzedzeń przypomnień: przycina wartość do 0–12 h, usuwa duplikaty,
 * sortuje malejąco i pilnuje limitu [AppSettings.MAX_REMINDERS].
 */
internal fun nextReminderLeads(current: List<Int>, minutes: Int): List<Int> {
    if (current.size >= AppSettings.MAX_REMINDERS) return current
    val lead = minutes.coerceIn(0, 12 * 60)
    return (current + lead)
        .distinct()
        .sortedDescending()
        .take(AppSettings.MAX_REMINDERS)
}

package dev.kkucharski.mikrusmanager.domain.model

/** Ustawienia aplikacji (trwałe). */
data class AppSettings(
    val recyclingNotificationsEnabled: Boolean = false,
    val recyclingReminderEnabled: Boolean = false,
    /** Wyprzedzenia (w minutach przed północą); 0 = dokładnie o północy. Można mieć kilka. */
    val recyclingReminderLeads: List<Int> = listOf(5),
    /** Monitorowanie statusu hostów VPS przez publiczne API status.mikr.us. */
    val statusMonitoringEnabled: Boolean = true,
    val statusNotificationsEnabled: Boolean = true,
) {
    companion object {
        const val MAX_REMINDERS = 2
    }
}

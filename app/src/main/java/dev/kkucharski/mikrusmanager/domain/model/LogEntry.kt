package dev.kkucharski.mikrusmanager.domain.model

/** Wpis logu zadania (z `/logs`). */
data class LogEntry(
    val id: String,
    val task: String?,
    val whenCreated: String?,
    val whenDone: String?,
    val output: String?,
)

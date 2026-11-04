package dev.kkucharski.mikrusmanager.domain.model

/** Dane dostępowe do bazy współdzielonej mikr.us (z `/db`). */
data class DatabaseCredential(
    val type: String,
    val host: String? = null,
    val port: String? = null,
    val login: String? = null,
    val password: String? = null,
    val database: String? = null,
)

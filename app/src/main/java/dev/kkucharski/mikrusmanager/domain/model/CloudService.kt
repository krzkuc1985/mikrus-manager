package dev.kkucharski.mikrusmanager.domain.model

/** Usługa cloud przypisana do konta (z `/cloud`). */
@kotlinx.serialization.Serializable
data class CloudService(
    val name: String,
    val summary: String? = null,
)

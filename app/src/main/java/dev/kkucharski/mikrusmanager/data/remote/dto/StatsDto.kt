package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * `/stats` zwraca surowe wyjścia tekstowe poleceń, nie dane strukturalne.
 * Parsowanie: patrz `StatsParser` (Etap 1).
 */
@Serializable
data class StatsDto(
    val free: String? = null,
    val df: String? = null,
    val uptime: String? = null,
    val ps: String? = null,
)

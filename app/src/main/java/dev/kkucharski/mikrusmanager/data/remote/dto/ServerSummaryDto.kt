package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Podsumowanie serwera z `/serwery`. */
@Serializable
data class ServerSummaryDto(
    @SerialName("server_id") val serverId: String,
    @SerialName("server_name") val serverName: String? = null,
    val expires: String? = null,
    @SerialName("param_ram") val paramRam: String? = null,
    @SerialName("param_disk") val paramDisk: String? = null,
)

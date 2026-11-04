package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wpis logu z `/logs` i `/logs/ID`. */
@Serializable
data class LogEntryDto(
    val id: String,
    @SerialName("server_id") val serverId: String? = null,
    val task: String? = null,
    @SerialName("when_created") val whenCreated: String? = null,
    @SerialName("when_done") val whenDone: String? = null,
    val output: String? = null,
)

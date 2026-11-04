package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StatusListDto(
    val ok: Boolean = false,
    val updated: Long = 0L,
    val items: List<StatusItemDto> = emptyList(),
)

@Serializable
data class StatusItemDto(
    val name: String = "",
    val type: String = "",
    @SerialName("status") val statusCode: Int = 0,
)

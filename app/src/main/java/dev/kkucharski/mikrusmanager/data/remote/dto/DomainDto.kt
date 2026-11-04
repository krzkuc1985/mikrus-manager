package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `/domain` bez pól `port`/`domain` zwraca aktualnie przypisaną domenę: `{"name":"ntfy.bieda.it"}`.
 * (Z polami `port`/`domain` ten sam endpoint **ustawia** domenę — my używamy go tylko do odczytu.)
 */
@Serializable
data class DomainDto(
    @SerialName("name") val name: String? = null,
)

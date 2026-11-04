package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.Serializable

/** Dane dostępowe do baz; każda wartość to blok tekstowy do sparsowania. */
@Serializable
data class DbInfoDto(
    val mysql: String? = null,
    val psql: String? = null,
    val mongo: String? = null,
)

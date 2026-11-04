package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.Serializable

/** Koperta błędu API: {"error":"..."} (kody 400/410/429). */
@Serializable
data class ApiErrorDto(val error: String? = null)

package dev.kkucharski.mikrusmanager.data.local

import kotlinx.serialization.Serializable

/**
 * Zapisany profil serwera (bez klucza API - ten jest w [SecretStore]).
 *
 * Pola metadanych (`expires`, `ramMb`, `diskGb`) są opcjonalne — stare wpisy ich nie mają
 * (domyślnie `null`), a nowe zapisujemy przy imporcie z `/serwery`.
 */
@Serializable
data class ProfileEntity(
    val id: Long,
    val srv: String,
    val alias: String? = null,
    val expires: String? = null,
    val ramMb: Int? = null,
    val diskGb: Int? = null,
)

package dev.kkucharski.mikrusmanager.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Potwierdzone pola z `/info` (2026-10-16). Liczby jako string! */
@Serializable
data class ServerInfoDto(
    @SerialName("server_id") val serverId: String,
    @SerialName("imie_id") val imieId: String? = null,
    @SerialName("server_name") val serverName: String? = null,
    val expires: String? = null,
    @SerialName("expires_storage") val expiresStorage: String? = null,
    @SerialName("param_ram") val paramRam: String? = null,
    @SerialName("param_disk") val paramDisk: String? = null,
    @SerialName("lastlog_panel") val lastLogPanel: String? = null,
    @SerialName("mikrus_pro") val mikrusPro: String? = null,
    /** `"TAK"`/`"NIE"`; `null` = pole nieobecne w odpowiedzi (starsze API). */
    @SerialName("amfetamina_active") val amfetaminaActive: String? = null,
    /** Koniec działania amfetaminy, np. `"2026-10-16 11:25"`; `""` gdy nieaktywna. */
    @SerialName("amfetamina_until") val amfetaminaUntil: String? = null,
    /** Najbliższy możliwy ponowny start, np. `"2026-10-16 16:54"`; `""` gdy dostępna od razu. */
    @SerialName("amfetamina_available_at") val amfetaminaAvailableAt: String? = null,
)

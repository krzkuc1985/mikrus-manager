package dev.kkucharski.mikrusmanager.domain.model

/**
 * Lokalny profil serwera. Klucz API NIE jest częścią tego modelu -
 * trzymamy go osobno w zaszyfrowanym magazynie (EncryptedSharedPreferences).
 *
 * [alias] to nazwa wyświetlana (nazwa serwera z API albo identyfikator jako fallback).
 * Pola [expires], [ramMb] i [diskGb] to metadane konta zapisane przy imporcie z `/serwery` —
 * dzięki nim lista serwerów pokazuje podstawowe informacje **także dla profili bez klucza API**
 * (bez pobierania danych z `/info`).
 */
data class ServerProfile(
    val id: Long,
    val srv: String,
    val alias: String? = null,
    /** Termin ważności z `/serwery` (format API, np. `2027-01-06 19:03:19`); `null` = nieznany. */
    val expires: String? = null,
    /** RAM z `/serwery` (MB); `null` = nieznany. */
    val ramMb: Int? = null,
    /** Dysk z `/serwery` (GB); `null` = nieznany. */
    val diskGb: Int? = null,
)

/**
 * Metadane konta jako [ServerInfo] do podglądu na liście (bez danych z `/info`).
 *
 * Zwraca `null`, gdy nie mamy żadnych metadanych — wtedy nie udajemy, że znamy RAM/dysk/termin.
 */
fun ServerProfile.accountInfo(): ServerInfo? =
    if (expires == null && ramMb == null && diskGb == null) {
        null
    } else {
        ServerInfo(
            serverId = srv,
            serverName = alias,
            expires = expires,
            ramMb = ramMb,
            diskGb = diskGb,
        )
    }

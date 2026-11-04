package dev.kkucharski.mikrusmanager.domain.model

/** Informacje o serwerze (z `/info` lub podsumowanie z `/serwery`). */
data class ServerInfo(
    val serverId: String,
    val serverName: String? = null,
    val expires: String? = null,
    val expiresStorage: String? = null,
    val ramMb: Int? = null,
    val diskGb: Int? = null,
    val isPro: Boolean = false,
    /** Ostatnia aktywność w panelu (`lastlog_panel`). */
    val lastLogPanel: String? = null,
    /** Stan amfetaminy z `/info`; `null` gdy API go nie podaje (np. podsumowanie z `/serwery`). */
    val amfetamina: AmfetaminaStatus? = null,
)

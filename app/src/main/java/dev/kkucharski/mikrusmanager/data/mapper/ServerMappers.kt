package dev.kkucharski.mikrusmanager.data.mapper

import dev.kkucharski.mikrusmanager.data.parser.AmfetaminaCalculator
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerSummaryDto
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo

fun ServerInfoDto.toDomain(): ServerInfo {
    val isPro = mikrusPro.equals("tak", ignoreCase = true)
    return ServerInfo(
        serverId = serverId,
        serverName = serverName,
        expires = expires,
        expiresStorage = expiresStorage,
        ramMb = paramRam?.toIntOrNull(),
        diskGb = paramDisk?.toIntOrNull(),
        isPro = isPro,
        lastLogPanel = lastLogPanel,
        // Stan amfetaminy wprost z API — bez czytania logów i bez zgadywania cooldownu z Mikrus PRO.
        amfetamina = AmfetaminaCalculator.fromApi(
            active = amfetaminaActive,
            until = amfetaminaUntil,
            availableAt = amfetaminaAvailableAt,
            isPro = isPro,
        ),
    )
}

fun ServerSummaryDto.toDomain(): ServerInfo = ServerInfo(
    serverId = serverId,
    serverName = serverName,
    expires = expires,
    expiresStorage = null,
    ramMb = paramRam?.toIntOrNull(),
    diskGb = paramDisk?.toIntOrNull(),
    isPro = false,
    lastLogPanel = null,
    amfetamina = null,
)

package dev.kkucharski.mikrusmanager.data.mapper

import dev.kkucharski.mikrusmanager.data.local.ProfileEntity
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile

fun ProfileEntity.toDomain(): ServerProfile = ServerProfile(
    id = id,
    srv = srv,
    alias = alias,
    expires = expires,
    ramMb = ramMb,
    diskGb = diskGb,
)

fun ServerProfile.toEntity(): ProfileEntity = ProfileEntity(
    id = id,
    srv = srv,
    alias = alias,
    expires = expires,
    ramMb = ramMb,
    diskGb = diskGb,
)

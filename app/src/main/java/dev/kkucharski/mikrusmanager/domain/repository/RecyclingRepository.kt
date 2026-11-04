package dev.kkucharski.mikrusmanager.domain.repository

import dev.kkucharski.mikrusmanager.domain.model.RecyclingServer

interface RecyclingRepository {
    /** Pobiera aktualną listę serwerów z recyklingu (publiczny plik tekstowy). */
    suspend fun fetch(): Result<List<RecyclingServer>>
}

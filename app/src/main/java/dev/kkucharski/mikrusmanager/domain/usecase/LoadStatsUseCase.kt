package dev.kkucharski.mikrusmanager.domain.usecase

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository

/** `/stats` — RAM, dyski, load average i procesy (przez wspólną bazę). */
class LoadStatsUseCase(private val repository: ServerRepository) {

    suspend operator fun invoke(srv: String, apiKey: String): ApiResult<ServerStats> =
        repository.getStatsWithKey(srv, apiKey)
}

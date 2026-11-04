package dev.kkucharski.mikrusmanager.domain.usecase

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository

/** `/info` — nazwa, plan, abonament i stan amfetaminy (przez wspólną bazę). */
class LoadInfoUseCase(private val repository: ServerRepository) {

    suspend operator fun invoke(srv: String, apiKey: String): ApiResult<ServerInfo> =
        repository.getInfoWithKey(srv, apiKey)
}

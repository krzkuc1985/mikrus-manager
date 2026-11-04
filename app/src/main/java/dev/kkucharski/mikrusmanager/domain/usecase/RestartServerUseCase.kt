package dev.kkucharski.mikrusmanager.domain.usecase

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository

/** Restart serwera — mutacja bez automatycznego retry. */
class RestartServerUseCase(private val repository: ServerRepository) {

    suspend operator fun invoke(srv: String, apiKey: String): ApiResult<String> =
        repository.restartWithKey(srv, apiKey)
}

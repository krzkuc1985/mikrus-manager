package dev.kkucharski.mikrusmanager.domain.usecase

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository

/** Logi dashboardu (osobno, żeby pokazać górę ekranu przed ich pobraniem). */
class LoadLogsUseCase(private val repository: ServerRepository) {

    suspend operator fun invoke(srv: String, apiKey: String): ApiResult<List<LogEntry>> =
        repository.getLogsWithKey(srv, apiKey)
}

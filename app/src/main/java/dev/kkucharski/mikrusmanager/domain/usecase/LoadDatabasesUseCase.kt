package dev.kkucharski.mikrusmanager.domain.usecase

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository

/** Odczyt danych dostępowych do baz — wołany dopiero po biometrii. */
class LoadDatabasesUseCase(private val repository: ServerRepository) {

    suspend operator fun invoke(srv: String, apiKey: String): ApiResult<List<DatabaseCredential>> =
        repository.getDatabasesWithKey(srv, apiKey)
}

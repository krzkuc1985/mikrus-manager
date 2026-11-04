package dev.kkucharski.mikrusmanager.data.remote

import dev.kkucharski.mikrusmanager.domain.model.ApiResult

/** Mapowanie sukcesu na inny typ, z zachowaniem błędu. */
inline fun <T, R> ApiResult<T>.mapSuccess(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.HttpError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.Unexpected -> this
}

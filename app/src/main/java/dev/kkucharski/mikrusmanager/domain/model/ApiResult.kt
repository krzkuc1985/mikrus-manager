package dev.kkucharski.mikrusmanager.domain.model

/**
 * Wynik operacji sieciowej — wspólny dla repozytoriów.
 *
 * Model jest **czysty**: bez `android.content.Context` i bez zasobów. Tłumaczenie komunikatów
 * odbywa się w warstwie UI (`dev.kkucharski.mikrusmanager.ui.errorMessage`).
 */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class HttpError(val code: Int, val message: String) : ApiResult<Nothing>
    data class NetworkError(val message: String) : ApiResult<Nothing>
    data class Unexpected(val message: String) : ApiResult<Nothing>
}

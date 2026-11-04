package dev.kkucharski.mikrusmanager.ui

import android.content.Context
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.ApiResult

/**
 * Czytelny komunikat błędu (PL/EN wg języka systemu) — mapowanie **tylko w warstwie UI**.
 * Domena (`ApiResult`) nie zna Androida ani zasobów.
 */
fun ApiResult<*>.errorMessage(
    context: Context,
    default: String = context.getString(R.string.err_unknown),
): String = when (this) {
    is ApiResult.HttpError -> message.ifBlank { context.getString(R.string.err_http, code) }
    is ApiResult.NetworkError ->
        if (message.isBlank()) {
            context.getString(R.string.err_network)
        } else {
            context.getString(R.string.err_no_connection, message)
        }
    is ApiResult.Unexpected -> message.ifBlank { context.getString(R.string.err_unexpected) }
    is ApiResult.Success -> default
}

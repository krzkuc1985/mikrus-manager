package dev.kkucharski.mikrusmanager.data.remote

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ResponseBody
import dev.kkucharski.mikrusmanager.data.remote.dto.ApiErrorDto
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import retrofit2.Response

private val errorJson = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * Limit API mikr.us to 5 zapytań / 10 s (potwierdzone w treści błędu). Przy 429 ponawiamy raz,
 * ale dopiero po **pełnym oknie** limitu — szybsze ponowienie trafia w to samo okno, marnuje zapytanie
 * i (jeśli API liczy też odrzucone) wydłuża blokadę. Nasz limiter i tak nie powinien dopuścić do 429;
 * to tylko bezpiecznik.
 */
private const val MAX_ATTEMPTS = 2

/** Odczekanie po 429: pełne okno limitu API (10 s) + margines. */
private const val RETRY_AFTER_MS = 11_000L

private fun isRateLimited(result: ApiResult<*>): Boolean =
    result is ApiResult.HttpError && result.code == 429

/** Wywołanie zwracające typowane ciało; błędy mapowane na [ApiResult]. */
suspend fun <T : Any> safeApiCall(call: suspend () -> Response<T>): ApiResult<T> {
    var result: ApiResult<T> = ApiResult.Unexpected("")
    repeat(MAX_ATTEMPTS) { attempt ->
        result = try {
            val response = call()
            val body = response.body()
            when {
                response.isSuccessful && body != null -> return ApiResult.Success(body)
                response.isSuccessful -> ApiResult.Unexpected("")
                else -> ApiResult.HttpError(
                    response.code(),
                    parseErrorMessage(response.errorBody()?.string(), response.code()),
                )
            }
        } catch (e: CancellationException) {
            // Anulowanie korutyny MUSI lecieć dalej. `catch (e: Exception)` łapie też ten wyjątek,
            // a wtedy np. `collectLatest` po zmianie profilu dopisałby nieświeży wynik do stanu UI
            // (kod po `await` wykonuje się normalnie, bo wywołanie „zwróciło” błąd zamiast anulowania).
            throw e
        } catch (e: IOException) {
            ApiResult.NetworkError(e.message.orEmpty())
        } catch (e: Exception) {
            ApiResult.Unexpected(e.message.orEmpty())
        }
        if (isRateLimited(result) && attempt < MAX_ATTEMPTS - 1) {
            delay(RETRY_AFTER_MS)
        } else {
            return result
        }
    }
    return result
}

/** Wywołanie mutujące; zwraca surowe ciało jako tekst (200 → [ApiResult.Success]). */
suspend fun safeRawCall(call: suspend () -> Response<ResponseBody>): ApiResult<String> {
    var result: ApiResult<String> = ApiResult.Unexpected("")
    repeat(MAX_ATTEMPTS) { attempt ->
        result = try {
            val response = call()
            val okText = response.body()?.string()
            val errText = if (!response.isSuccessful) response.errorBody()?.string() else null
            if (response.isSuccessful) {
                return ApiResult.Success(okText.orEmpty())
            } else {
                ApiResult.HttpError(response.code(), parseErrorMessage(errText, response.code()))
            }
        } catch (e: CancellationException) {
            // Jak w `safeApiCall`: anulowanie nie może zostać zamienione na wynik błędu.
            throw e
        } catch (e: IOException) {
            ApiResult.NetworkError(e.message.orEmpty())
        } catch (e: Exception) {
            ApiResult.Unexpected(e.message.orEmpty())
        }
        if (isRateLimited(result) && attempt < MAX_ATTEMPTS - 1) {
            delay(RETRY_AFTER_MS)
        } else {
            return result
        }
    }
    return result
}

/**
 * Część odpowiedzi API przychodzi z **HTTP 200**, ale w ciele ma `{"error": "..."}`
 * (np. gdy akcja nie może się wykonać). `safeRawCall` widzi wtedy sukces, więc sprawdzamy treść:
 * jeśli to JSON z niepustym `error`, zamieniamy wynik na [ApiResult.Unexpected] z komunikatem API.
 * Tekst nie-JSON zostaje bez zmian (starsze odpowiedzi typu „OK”).
 */
internal fun ApiResult<String>.rejectErrorBody(): ApiResult<String> {
    if (this !is ApiResult.Success) return this
    val text = data.trim()
    if (!text.startsWith("{")) return this
    val message = runCatching {
        errorJson.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.content
    }.getOrNull()
    return if (!message.isNullOrBlank()) ApiResult.Unexpected(message) else this
}

internal fun parseErrorMessage(raw: String?, code: Int): String {
    if (!raw.isNullOrBlank()) {
        val parsed = runCatching { errorJson.decodeFromString(ApiErrorDto.serializer(), raw).error }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed
        return raw
    }
    // Puste — komunikat „HTTP <kod>” dokłada warstwa UI (zasoby PL/EN) w `errorMessage`.
    return ""
}

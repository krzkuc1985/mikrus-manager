package dev.kkucharski.mikrusmanager.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.ApiResult

/**
 * `mapSuccess` służy do przekształcania danych w łańcuchu repozytorium. Błąd musi przejść
 * **bez zmiany**, żeby UI dalej widział ten sam kod HTTP / typ błędu sieci.
 */
class ApiResultExtTest {

    @Test
    fun `sukces jest przeksztalcany`() {
        val result = ApiResult.Success(2).mapSuccess { it * 10 }
        assertEquals(ApiResult.Success(20), result)
    }

    @Test
    fun `blad http przechodzi bez zmian`() {
        val error = ApiResult.HttpError(403, "Niepoprawny klucz API")
        assertSame(error, error.mapSuccess { "nieistotne" })
    }

    @Test
    fun `blad sieci przechodzi bez zmian`() {
        val error = ApiResult.NetworkError("timeout")
        assertSame(error, error.mapSuccess { "nieistotne" })
    }

    @Test
    fun `nieoczekiwany blad przechodzi bez zmian`() {
        val error = ApiResult.Unexpected("zły JSON")
        assertSame(error, error.mapSuccess { "nieistotne" })
    }
}

package dev.kkucharski.mikrusmanager

import dev.kkucharski.mikrusmanager.data.remote.rejectErrorBody
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * API potrafi odpowiedzieć **HTTP 200** z ciałem `{"error": "..."}`. Taka odpowiedź nie może
 * wyglądać na udaną akcję (restart / amfetamina) — inaczej UI pokazuje sukces, a panel nic nie robi.
 */
class ApiErrorBodyTest {

    @Test
    fun `blad w ciele 200 staje sie niepowodzeniem`() {
        val result = ApiResult.Success("""{"error":"Amfetamina jest jeszcze niedostępna"}""")
            .rejectErrorBody()

        assertTrue(result is ApiResult.Unexpected)
        assertEquals("Amfetamina jest jeszcze niedostępna", (result as ApiResult.Unexpected).message)
    }

    @Test
    fun `poprawna odpowiedz z task_id zostaje sukcesem`() {
        val body = """{"msg":"zlecono aktywację amfetaminy na srv1","task_id":3594}"""
        val result = ApiResult.Success(body).rejectErrorBody()

        assertTrue(result is ApiResult.Success)
        assertEquals(body, (result as ApiResult.Success).data)
    }

    @Test
    fun `zwykly tekst zostaje sukcesem`() {
        val result = ApiResult.Success("OK").rejectErrorBody()

        assertTrue(result is ApiResult.Success)
        assertEquals("OK", (result as ApiResult.Success).data)
    }

    @Test
    fun `inne bledy nie sa zmieniane`() {
        val error = ApiResult.HttpError(403, "Niepoprawny klucz API")
        assertEquals(error, error.rejectErrorBody())
    }
}

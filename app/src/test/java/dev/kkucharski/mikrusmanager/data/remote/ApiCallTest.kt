package dev.kkucharski.mikrusmanager.data.remote

import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.ApiResult

/**
 * `safeApiCall`/`safeRawCall` nie mogą połykać [kotlinx.coroutines.CancellationException].
 *
 * Test celowo sprawdza, czy kod **po** wywołaniu wykonał się po anulowaniu: gdy wyjątek anulowania
 * zostanie złapany przez `catch (e: Exception)` i zamieniony na [ApiResult], korutyna „wraca z błędu”
 * i leci dalej (np. `collectLatest` po zmianie serwera dopisałby nieświeże dane do stanu UI).
 */
class ApiCallTest {

    @Test
    fun `safeApiCall propaguje anulowanie korutyny`() = runBlocking {
        val ranPastCall = AtomicBoolean(false)
        val job = launch(Dispatchers.Default) {
            safeApiCall<Unit> { awaitCancellation() }
            ranPastCall.set(true)
        }
        delay(100) // korutyna zdąży dojść do zawieszenia w `call()`
        job.cancel()
        job.join()

        assertFalse("kod po anulowanym wywołaniu nie może się wykonać", ranPastCall.get())
        assertTrue("zadanie po anulowaniu musi być anulowane", job.isCancelled)
    }

    @Test
    fun `safeRawCall propaguje anulowanie korutyny`() = runBlocking {
        val ranPastCall = AtomicBoolean(false)
        val job = launch(Dispatchers.Default) {
            safeRawCall { awaitCancellation() }
            ranPastCall.set(true)
        }
        delay(100)
        job.cancel()
        job.join()

        assertFalse("kod po anulowanym wywołaniu nie może się wykonać", ranPastCall.get())
    }

    @Test
    fun `zwykly blad sieci nadal mapowany na NetworkError`() = runBlocking {
        val result = safeApiCall<Unit> { throw IOException("brak sieci") }

        assertTrue("IOException → NetworkError", result is ApiResult.NetworkError)
    }

    @Test
    fun `zwykly blad sieci nadal mapowany na NetworkError (raw)`() = runBlocking {
        val result = safeRawCall { throw IOException("brak sieci") }

        assertTrue("IOException → NetworkError", result is ApiResult.NetworkError)
    }
}

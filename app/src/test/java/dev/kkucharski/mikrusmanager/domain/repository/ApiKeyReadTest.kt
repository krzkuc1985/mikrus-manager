package dev.kkucharski.mikrusmanager.domain.repository

import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * [readApiKey] musi rozróżnić **potwierdzony brak klucza** (`Value(null)`) od **błędu odczytu**
 * (`Unknown`) i nie może połykać anulowania.
 */
class ApiKeyReadTest {

    private val repository = mockk<ProfileRepository>()

    @Test
    fun `zwraca klucz profilu`() = runBlocking {
        coEvery { repository.getApiKey(1L) } returns "KEY-A"

        assertEquals(ApiKeyRead.Value("KEY-A"), readApiKey(repository, 1L))
    }

    @Test
    fun `potwierdzony brak klucza to Value null`() = runBlocking {
        coEvery { repository.getApiKey(1L) } returns null

        assertEquals(ApiKeyRead.Value(null), readApiKey(repository, 1L))
    }

    @Test
    fun `blad odczytu to Unknown a nie brak klucza`() = runBlocking {
        coEvery { repository.getApiKey(1L) } throws IOException("secret read failed")

        assertEquals(ApiKeyRead.Unknown, readApiKey(repository, 1L))
    }

    @Test
    fun `CancellationException jest propagowany`() = runBlocking {
        coEvery { repository.getApiKey(1L) } throws CancellationException("cancelled")

        try {
            readApiKey(repository, 1L)
            fail("Oczekiwano CancellationException")
        } catch (_: CancellationException) {
            // oczekiwane — anulowanie to nie błąd odczytu
        }
    }
}

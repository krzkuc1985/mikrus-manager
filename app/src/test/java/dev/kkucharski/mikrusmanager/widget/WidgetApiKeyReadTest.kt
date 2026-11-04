package dev.kkucharski.mikrusmanager.widget

import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/**
 * Akcja widgetu nie może ruszyć VPS kluczem, którego nie udało się odczytać.
 * [widgetActionApiKey] zwraca `null` zarówno przy braku klucza, jak i przy błędzie odczytu,
 * a `CancellationException` propaguje.
 */
class WidgetApiKeyReadTest {

    private val repository = mockk<ProfileRepository>()

    @Test
    fun `zwraca klucz do akcji`() = runBlocking {
        coEvery { repository.getApiKey(7L) } returns "KEY"

        assertEquals("KEY", widgetActionApiKey(repository, 7L))
    }

    @Test
    fun `brak klucza blokuje akcje`() = runBlocking {
        coEvery { repository.getApiKey(7L) } returns null

        assertNull(widgetActionApiKey(repository, 7L))
    }

    @Test
    fun `blad odczytu blokuje akcje zamiast rzucac wyjatkiem`() = runBlocking {
        coEvery { repository.getApiKey(7L) } throws IOException("secret read failed")

        assertNull("Błąd odczytu = brak zgody na operację", widgetActionApiKey(repository, 7L))
    }

    @Test
    fun `CancellationException nie jest polykany`() = runBlocking {
        coEvery { repository.getApiKey(7L) } throws CancellationException("cancelled")

        try {
            widgetActionApiKey(repository, 7L)
            fail("Oczekiwano CancellationException")
        } catch (_: CancellationException) {
            // oczekiwane
        }
    }
}

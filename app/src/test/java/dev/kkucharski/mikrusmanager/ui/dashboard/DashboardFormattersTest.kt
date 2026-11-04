package dev.kkucharski.mikrusmanager.ui.dashboard

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Drobne formatki pulpitu: pierścień odświeżania, skrócony czas i rozmiary.
 * Łatwo je zepsuć przy zmianie trybu manualny/automatyczny, więc pilnujemy ich testem.
 */
class DashboardFormattersTest {

    @Test
    fun `ten sam dzien niezaleznie od godziny`() {
        val morning = at(2026, Calendar.JUNE, 15, 8, 0)
        val evening = at(2026, Calendar.JUNE, 15, 23, 59)
        assertTrue(isSameDay(morning, evening))
    }

    @Test
    fun `kolejny dzien to inny dzien`() {
        val beforeMidnight = at(2026, Calendar.JUNE, 15, 23, 59)
        val afterMidnight = at(2026, Calendar.JUNE, 16, 0, 0)
        assertFalse(isSameDay(beforeMidnight, afterMidnight))
    }

    @Test
    fun `w trybie manualnym pierscien liczy sie od 60 sekund`() {
        val state = DashboardUiState(
            autoRefreshEnabled = false,
            manualReadyInSec = 30,
            secondsUntilAutoRefresh = null,
        )
        assertEquals(0.5f, refreshFraction(state), 0.001f)
    }

    @Test
    fun `w trybie automatycznym pierscien liczy sie od interwalu`() {
        val state = DashboardUiState(
            autoRefreshEnabled = true,
            refreshIntervalSec = 60,
            secondsUntilAutoRefresh = 30,
        )
        assertEquals(0.5f, refreshFraction(state), 0.001f)
    }

    @Test
    fun `piercien nie wychodzi poza zakres`() {
        assertEquals(
            1f,
            refreshFraction(
                DashboardUiState(
                    autoRefreshEnabled = true,
                    refreshIntervalSec = 30,
                    secondsUntilAutoRefresh = 90,
                ),
            ),
            0.001f,
        )
        assertEquals(
            0f,
            refreshFraction(DashboardUiState(autoRefreshEnabled = false, manualReadyInSec = null)),
            0.001f,
        )
    }

    @Test
    fun `krotki czas zaokragla sekundy w gore do minut`() {
        assertEquals("", shortDuration(null))
        assertEquals("0 min", shortDuration(0))
        assertEquals("1 min", shortDuration(1))
        assertEquals("1 min", shortDuration(59))
        assertEquals("1 min", shortDuration(60))
        assertEquals("2 min", shortDuration(61))
        assertEquals("0 min", shortDuration(-5))
    }

    @Test
    fun `rozmiar w GB ma jedna cyfre po kropce`() {
        assertEquals("0.0 GB", gb(0))
        assertEquals("0.5 GB", gb(512L * 1024 * 1024))
        assertEquals("1.0 GB", gb(1024L * 1024 * 1024))
        assertEquals("1.5 GB", gb(1536L * 1024 * 1024))
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}

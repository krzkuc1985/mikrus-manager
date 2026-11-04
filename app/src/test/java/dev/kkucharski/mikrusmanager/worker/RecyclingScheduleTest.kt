package dev.kkucharski.mikrusmanager.worker

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Start sprawdzania recyklingu: pierwsze uruchomienie o **23:50**, potem co godzinę.
 * WorkManager może przesunąć wykonanie o kilka minut, ale sam moment wyliczamy lokalnie.
 */
class RecyclingScheduleTest {

    private fun at(
        year: Int = 2026,
        month: Int = Calendar.JUNE,
        day: Int = 15,
        hour: Int,
        minute: Int,
        second: Int = 0,
        millisecond: Int = 0,
    ): Long = Calendar.getInstance().apply {
        set(year, month, day, hour, minute, second)
        set(Calendar.MILLISECOND, millisecond)
    }.timeInMillis

    @Test
    fun `przed 23_50 zostaje minuta do startu`() {
        assertEquals(60_000L, RecyclingWork.millisUntilNextStart(at(hour = 23, minute = 49)))
    }

    @Test
    fun `o 23_50 dokladnie startuje od razu`() {
        assertEquals(0L, RecyclingWork.millisUntilNextStart(at(hour = 23, minute = 50)))
    }

    @Test
    fun `po 23_50 nastepny start jest kolejnego dnia`() {
        // 23:51 → 23:50 następnego dnia = 24 h − 1 min.
        assertEquals(
            24L * 60L * 60_000L - 60_000L,
            RecyclingWork.millisUntilNextStart(at(hour = 23, minute = 51)),
        )
    }

    @Test
    fun `w poludnie start jest wieczorem`() {
        assertEquals(
            11L * 60L * 60_000L + 50L * 60_000L,
            RecyclingWork.millisUntilNextStart(at(hour = 12, minute = 0)),
        )
    }

    @Test
    fun `o polnocy start jest za 23 godziny 50 minut`() {
        assertEquals(
            23L * 60L * 60_000L + 50L * 60_000L,
            RecyclingWork.millisUntilNextStart(at(hour = 0, minute = 0)),
        )
    }

    @Test
    fun `ostatnia milisekunda dnia nie daje ujemnego opoznienia`() {
        val delay = RecyclingWork.millisUntilNextStart(
            at(hour = 23, minute = 59, second = 59, millisecond = 999),
        )
        assertTrue("opóźnienie nie może być ujemne: $delay", delay >= 0L)
        assertEquals(23L * 60L * 60_000L + 50L * 60_000L + 1L, delay)
    }

    @Test
    fun `harmonogram dziala tak samo zima i latem`() {
        // Daty z dala od zmiany czasu — start ma zależeć tylko od godziny, nie od pory roku.
        assertEquals(
            11L * 60L * 60_000L + 50L * 60_000L,
            RecyclingWork.millisUntilNextStart(
                at(year = 2026, month = Calendar.JANUARY, day = 15, hour = 12, minute = 0),
            ),
        )
        assertEquals(
            11L * 60L * 60_000L + 50L * 60_000L,
            RecyclingWork.millisUntilNextStart(
                at(year = 2026, month = Calendar.JULY, day = 15, hour = 12, minute = 0),
            ),
        )
    }
}

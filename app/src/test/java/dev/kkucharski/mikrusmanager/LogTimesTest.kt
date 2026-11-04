package dev.kkucharski.mikrusmanager

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.parser.LogTimes

/**
 * Czas z `/logs` (`when_created`, `when_done`) jest w **UTC** — potwierdzone empirycznie 2026-10-16
 * (aktywacja 10:54:48 czasu polskiego → log `08:54:48`; CEST = UTC+2).
 * Na ekranie pokazujemy go w strefie telefonu, żeby nie mylił użytkownika.
 */
class LogTimesTest {

    private val warsaw = ZoneId.of("Europe/Warsaw")

    @Test
    fun `log z UTC przeliczony na czas polski (lato, +2h)`() {
        assertEquals("2026-10-16 10:55:02", LogTimes.toLocal("2026-10-16 08:55:02", warsaw))
    }

    @Test
    fun `log z UTC przeliczony na czas polski (zima, +1h)`() {
        // 2026-01-15 12:00 UTC → 13:00 CET.
        assertEquals("2026-01-15 13:00:00", LogTimes.toLocal("2026-01-15 12:00:00", warsaw))
    }

    @Test
    fun `aparat w tej samej strefie co UTC nie przesuwa godziny`() {
        assertEquals("2026-10-16 08:55:02", LogTimes.toLocal("2026-10-16 08:55:02", ZoneId.of("UTC")))
    }

    @Test
    fun `wariant bez sekund jest akceptowany`() {
        assertEquals("2026-10-16 10:55:00", LogTimes.toLocal("2026-10-16 08:55", warsaw))
    }

    @Test
    fun `puste i nieparsowalne wartosci`() {
        assertNull(LogTimes.toLocal(null, warsaw))
        assertNull(LogTimes.toLocal("", warsaw))
        assertNull(LogTimes.toLocal("   ", warsaw))
        // Nieparsowalne oddajemy bez zmian — lepiej pokazać surowy tekst niż nic.
        assertEquals("16.10.2026 08:55", LogTimes.toLocal("16.10.2026 08:55", warsaw))
    }

    @Test
    fun `parseUtc zwraca ten sam moment co znaczniki amfetaminy`() {
        val epochMs = LogTimes.parseUtc("2026-10-16 08:54:48")!!
        assertEquals(
            java.time.Instant.parse("2026-10-16T08:54:48Z").toEpochMilli(),
            epochMs,
        )
    }
}

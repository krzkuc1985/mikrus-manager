package dev.kkucharski.mikrusmanager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Procenty zasobów i czytelny uptime — dane pokazywane na karcie SERVER. */
class ServerStatsFormatTest {

    @Test
    fun `procent RAM liczy sie z totalu i nie przekracza 100`() {
        assertEquals(57, RamUsage(totalMb = 1280, usedMb = 742, availableMb = 537).usedPercent)
        assertEquals(0, RamUsage(totalMb = 0, usedMb = 742, availableMb = 0).usedPercent)
        assertEquals(100, RamUsage(totalMb = 1000, usedMb = 2000, availableMb = 0).usedPercent)
    }

    @Test
    fun `procent dysku liczy sie z bajtow`() {
        assertEquals(50, DiskUsage(totalBytes = 1000, usedBytes = 500, mount = "/").usedPercent)
        assertEquals(0, DiskUsage(totalBytes = 0, usedBytes = 500, mount = "/").usedPercent)
    }

    @Test
    fun `uptime z dniami pokazuje dni i godziny`() {
        assertEquals("35 dni 15 godz", formatUptimeText("35 days, 15:59"))
        assertEquals("125 dni 3 godz", formatUptimeText("125 days, 3:45"))
    }

    @Test
    fun `pojedynczy dzien ma forme pojedyncza`() {
        assertEquals("1 dzień 3 godz", formatUptimeText("1 day, 3:45"))
    }

    @Test
    fun `krotki uptime pokazuje minuty albo godziny`() {
        assertEquals("52 min", formatUptimeText("up 52 min, 1 user"))
        assertEquals("6 godz 52 min", formatUptimeText("6:52"))
    }

    @Test
    fun `pusty uptime zostaje pusty`() {
        assertEquals("", formatUptimeText(""))
        assertNull(UptimeInfo(raw = "", uptimeText = "   ").friendly)
    }
}

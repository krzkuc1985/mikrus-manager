package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.parser.StatsParser

class StatsParserTest {

    private val freeText = """
        total        used        free      shared  buff/cache   available
        Mem:            1280         742         476           0          60         537
        Swap:              0           0           0
    """.trimIndent()

    private val dfText = """
        Filesystem                                         Size  Used Avail Use% Mounted on
        /dev/mapper/pve-vm--657--disk--0                    15G  4.3G  9.7G  31% /
        /dev/mapper/pve-cytrus                              49G  1.1G   46G   3% /cytrus
        /dev/mapper/storage02--vg--srv25-vm--657--disk--0  123G   28K  117G   1% /storage
    """.trimIndent()

    private val uptimeText =
        "08:07:37 up 35 days, 15:59,  0 user,  load average: 12.67, 11.05, 10.80"

    private val psText = """
        USER         PID %CPU %MEM    VSZ   RSS TTY      STAT START   TIME COMMAND
        root       67780  0.0  0.3  10892  4360 ?        R    08:07   0:00 ps auxf
        root           1  0.0  0.8  22076 11520 ?        Ss    Aug31   0:47 /usr/lib/systemd/systemd --system
    """.trimIndent()

    @Test
    fun `parses memory from free`() {
        val ram = StatsParser.parseRam(freeText)
        assertNotNull(ram)
        assertEquals(1280L, ram!!.totalMb)
        assertEquals(742L, ram.usedMb)
        assertEquals(537L, ram.availableMb)
        assertEquals(57, ram.usedPercent)
    }

    @Test
    fun `picks root mount from df`() {
        val disk = StatsParser.parseDisk(dfText, preferredMount = "/")
        assertNotNull(disk)
        assertEquals("/", disk!!.mount)
        assertEquals(15L * 1024 * 1024 * 1024, disk.totalBytes)
        assertTrue(disk.usedPercent in 28..29)
    }

    @Test
    fun `parses all mounted filesystems`() {
        val disks = StatsParser.parseDisks(dfText)
        assertEquals(3, disks.size)
        assertEquals(listOf("/", "/cytrus", "/storage"), disks.map { it.mount })
        assertEquals(49L * 1024 * 1024 * 1024, disks[1].totalBytes)
    }

    @Test
    fun `stats exposes extra disks besides root`() {
        val stats = StatsParser.parse(freeText, dfText, uptimeText, psText)
        assertEquals(3, stats.disks.size)
        assertEquals(2, stats.extraDisks.size)
        assertEquals("/", stats.disk!!.mount)
    }

    @Test
    fun `stats exposes purchased storage mount`() {
        val stats = StatsParser.parse(freeText, dfText, uptimeText, psText)
        val storage = stats.storage
        assertNotNull(storage)
        assertEquals("/storage", storage!!.mount)
        assertEquals(123L * 1024 * 1024 * 1024, storage.totalBytes)
        // Procent liczymy z użytych bajtów (28K z 123G), a nie z kolumny `Use%` w `df`.
        assertTrue(storage.usedPercent in 0..1)
    }

    @Test
    fun `stats has no storage when server did not buy one`() {
        val withoutStorage = dfText.lines().filterNot { it.contains("/storage") }.joinToString("\n")
        val stats = StatsParser.parse(freeText, withoutStorage, uptimeText, psText)
        assertEquals(2, stats.disks.size)
        assertEquals(null, stats.storage)
    }

    @Test
    fun `parses load average`() {
        val uptime = StatsParser.parseUptime(uptimeText)
        assertNotNull(uptime)
        assertEquals(12.67, uptime!!.load1!!, 0.001)
        assertEquals(11.05, uptime.load5!!, 0.001)
        assertEquals(10.80, uptime.load15!!, 0.001)
    }

    @Test
    fun `parses processes sorted by memory`() {
        val processes = StatsParser.parseProcesses(psText, limit = 5)
        assertEquals(2, processes.size)
        assertTrue(processes.first().command.contains("systemd"))
        assertEquals(0.8, processes.first().memPercent, 0.001)
    }

    @Test
    fun `parses human byte units`() {
        assertEquals(15L * 1024 * 1024 * 1024, StatsParser.parseHumanBytes("15G"))
        assertEquals(28L * 1024, StatsParser.parseHumanBytes("28K"))
        assertEquals(1024L * 1024 * 1024, StatsParser.parseHumanBytes("1G"))
    }
}

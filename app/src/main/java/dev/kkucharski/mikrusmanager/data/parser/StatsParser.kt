package dev.kkucharski.mikrusmanager.data.parser

import dev.kkucharski.mikrusmanager.domain.model.DiskUsage
import dev.kkucharski.mikrusmanager.domain.model.ProcessInfo
import dev.kkucharski.mikrusmanager.domain.model.RamUsage
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.UptimeInfo

/**
 * Parsery surowych wyjść z `/stats` (`free`, `df`, `uptime`, `ps auxf`).
 * Potwierdzone formaty w `.opencode/skills/mikrus-api/references/fixtures/`.
 */
object StatsParser {

    fun parse(freeText: String?, dfText: String?, uptimeText: String?, psText: String?): ServerStats {
        val disks = parseDisks(dfText)
        return ServerStats(
            ram = parseRam(freeText),
            disk = disks.firstOrNull { it.mount == "/" } ?: disks.firstOrNull(),
            disks = disks,
            uptime = parseUptime(uptimeText),
            processes = parseProcesses(psText),
            freeRaw = freeText,
            dfRaw = dfText,
            uptimeRaw = uptimeText,
        )
    }

    private val memRegex = Regex("""Mem:\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)""")
    private val loadRegex = Regex("""load average:\s*([\d.]+),\s*([\d.]+),\s*([\d.]+)""")
    private val uptimeRegex = Regex("""up\s+(.+?),\s+\d+\s+user""")

    fun parseRam(freeText: String?): RamUsage? {
        if (freeText.isNullOrBlank()) return null
        val m = memRegex.find(freeText) ?: return null
        val total = m.groupValues[1].toLongOrNull() ?: return null
        val used = m.groupValues[2].toLongOrNull() ?: return null
        val available = m.groupValues[6].toLongOrNull() ?: 0L
        return RamUsage(totalMb = total, usedMb = used, availableMb = available)
    }

    /** Wszystkie punkty montowania z `df` (np. `/`, `/cytrus`, `/storage`). */
    fun parseDisks(dfText: String?): List<DiskUsage> {
        if (dfText.isNullOrBlank()) return emptyList()
        return dfText.lineSequence()
            .drop(1)
            .mapNotNull { parseDfLine(it) }
            .toList()
    }

    fun parseDisk(dfText: String?, preferredMount: String = "/"): DiskUsage? {
        val disks = parseDisks(dfText)
        if (disks.isEmpty()) return null
        return disks.firstOrNull { it.mount == preferredMount } ?: disks.first()
    }

    private fun parseDfLine(line: String): DiskUsage? {
        val tokens = line.trim().split(Regex("""\s+"""))
        if (tokens.size < 6) return null
        // Filesystem Size Used Avail Use% Mounted on(/path)
        val total = parseHumanBytes(tokens[1]) ?: return null
        val used = parseHumanBytes(tokens[2]) ?: return null
        val mount = tokens.drop(5).joinToString(" ")
        return DiskUsage(totalBytes = total, usedBytes = used, mount = mount)
    }

    fun parseUptime(uptimeText: String?): UptimeInfo? {
        if (uptimeText.isNullOrBlank()) return null
        val m = loadRegex.find(uptimeText)
        val up = uptimeRegex.find(uptimeText)?.groupValues?.getOrNull(1)
        return UptimeInfo(
            raw = uptimeText.trim(),
            load1 = m?.groupValues?.getOrNull(1)?.toDoubleOrNull(),
            load5 = m?.groupValues?.getOrNull(2)?.toDoubleOrNull(),
            load15 = m?.groupValues?.getOrNull(3)?.toDoubleOrNull(),
            uptimeText = up?.trim(),
        )
    }

    private val psRegex = Regex(
        """^(\S+)\s+(\d+)\s+([\d.]+)\s+([\d.]+)\s+(\d+)\s+(\d+)\s+(\S+)\s+(\S+)\s+(\S+)\s+(\S+)\s+(.*)$""",
    )

    fun parseProcesses(psText: String?, limit: Int = 5): List<ProcessInfo> {
        if (psText.isNullOrBlank()) return emptyList()
        return psText.lineSequence()
            .drop(1)
            .mapNotNull { line ->
                val m = psRegex.find(line) ?: return@mapNotNull null
                ProcessInfo(
                    user = m.groupValues[1],
                    pid = m.groupValues[2].toIntOrNull() ?: 0,
                    cpuPercent = m.groupValues[3].toDoubleOrNull() ?: 0.0,
                    memPercent = m.groupValues[4].toDoubleOrNull() ?: 0.0,
                    rssKb = m.groupValues[6].toLongOrNull() ?: 0L,
                    command = m.groupValues[11].trim(),
                )
            }
            .sortedByDescending { it.memPercent }
            .take(limit)
            .toList()
    }

    /** "4.3G", "15G", "28K", "1.1G" → bajty. */
    fun parseHumanBytes(value: String): Long? {
        val v = value.trim()
        val m = Regex("""^([\d.]+)([KMGT]?)i?[bB]?$""").find(v) ?: return null
        val number = m.groupValues[1].toDoubleOrNull() ?: return null
        val multiplier = when (m.groupValues[2].uppercase()) {
            "K" -> 1024.0
            "M" -> 1024.0 * 1024
            "G" -> 1024.0 * 1024 * 1024
            "T" -> 1024.0 * 1024 * 1024 * 1024
            else -> 1.0
        }
        return (number * multiplier).toLong()
    }
}

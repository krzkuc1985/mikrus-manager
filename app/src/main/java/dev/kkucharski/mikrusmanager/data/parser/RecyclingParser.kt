package dev.kkucharski.mikrusmanager.data.parser

import dev.kkucharski.mikrusmanager.domain.model.RecyclingServer

/**
 * Parser `https://mikr.us/recykling.txt`.
 *
 * Potwierdzony format (2026-10-06): `id;wersja;RAM/dysk;dni=NN;status=...`,
 * np. `karol136;3.5;4096M/40G;dni=100;status=wolny`.
 * Toleruje też separatory `|`, tab i spacje. Gdy lista jest pusta, źródło zwraca komunikat tekstowy.
 */
object RecyclingParser {

    private val idRegex = Regex("^[A-Za-z]{1,}[0-9]{1,}$")
    private val versionRegex = Regex("\\b\\d+\\.\\d+\\b")
    private val daysRegex = Regex("^\\d+$")
    private val sizeRegex = Regex("(?i)\\d+\\s?[KMGT]B?")
    private val dniRegex = Regex("(?i)dni=(\\d+)")
    private val statusRegex = Regex("(?i)status=([^;|\\s]+)")

    fun parse(text: String): List<RecyclingServer> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.contains("pusta", ignoreCase = true)) return emptyList()
        if (trimmed.contains("nie ma", ignoreCase = true)) return emptyList()

        return trimmed.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { it.contains("pusta", ignoreCase = true) }
            .filterNot { it.startsWith("#") }
            .mapNotNull(::parseLine)
            .toList()
    }

    private fun parseLine(line: String): RecyclingServer? {
        val columns = splitColumns(line)
        if (columns.isEmpty()) return null

        val id = columns.firstOrNull { idRegex.matches(it) } ?: columns.firstOrNull() ?: return null
        val version = versionRegex.find(line)?.value
        val daysLeft = dniRegex.find(line)?.groupValues?.get(1)
            ?: columns.lastOrNull { daysRegex.matches(it) }
        val status = statusRegex.find(line)?.groupValues?.get(1)
        val sizes = sizeRegex.findAll(line).map { it.value.replace(" ", "") }.toList()
        val extras = line.split(';', '|', '\t')
            .map { it.trim() }
            .mapNotNull { token ->
                val eq = token.indexOf('=')
                if (eq <= 0) null else token.substring(0, eq).trim() to token.substring(eq + 1).trim()
            }
            .filterNot { it.first.equals("dni", true) || it.first.equals("status", true) || it.first.isBlank() }
            .toMap()

        return RecyclingServer(
            id = id,
            version = version,
            ram = sizes.getOrNull(0),
            disk = sizes.getOrNull(1),
            daysLeft = daysLeft,
            status = status,
            raw = line,
            extras = extras,
        )
    }

    private fun splitColumns(line: String): List<String> {
        val delimiterSplit = line.split(';', '|', '\t').map { it.trim() }.filter { it.isNotEmpty() }
        if (delimiterSplit.size > 1) return delimiterSplit
        return line.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
    }
}

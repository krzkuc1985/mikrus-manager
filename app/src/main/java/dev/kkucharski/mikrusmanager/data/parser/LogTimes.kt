package dev.kkucharski.mikrusmanager.data.parser

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Znaczniki z `/logs` (`when_created`, `when_done`) są w **UTC** — potwierdzone empirycznie 2026-10-16
 * (aktywacja o 10:54:48 czasu lokalnego → log `08:54:48`; CEST = UTC+2).
 *
 * Przed pokazaniem przeliczamy je na **strefę telefonu**, bo inaczej użytkownik w Polsce widzi
 * godzinę o 2 h wcześniejszą niż w panelu mikr.us. Uwaga: daty z `/info` (np. `expires`,
 * `lastlog_panel`) są już w czasie lokalnym panelu — te pokazujemy bez zmian.
 */
object LogTimes {

    private val utcFormatters = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
    )

    private val displayFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /** Tekst z `/logs` (UTC) → epoch ms; `null` gdy brak, pusty lub nieparsowalny. */
    fun parseUtc(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        return utcFormatters.firstNotNullOfOrNull { formatter ->
            runCatching {
                LocalDateTime.parse(text, formatter).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
        }
    }

    /**
     * Tekst z `/logs` → ten sam format, ale w strefie telefonu (np. `"2026-10-16 10:55:02"`).
     * Nieparsowalny albo brakujący wpis zwracamy bez zmian, żeby nie gubić informacji.
     */
    fun toLocal(raw: String?, zone: ZoneId = ZoneId.systemDefault()): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val epochMs = parseUtc(text) ?: return text
        return displayFormatter.format(Instant.ofEpochMilli(epochMs).atZone(zone))
    }
}

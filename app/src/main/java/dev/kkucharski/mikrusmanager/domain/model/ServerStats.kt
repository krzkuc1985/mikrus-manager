package dev.kkucharski.mikrusmanager.domain.model

/** Użycie pamięci RAM (z `free`, wartości w MB — potwierdzone w fixture). */
data class RamUsage(
    val totalMb: Long,
    val usedMb: Long,
    val availableMb: Long,
) {
    val usedPercent: Int
        get() = if (totalMb > 0) ((usedMb * 100) / totalMb).toInt().coerceIn(0, 100) else 0
}

/** Użycie dysku dla wybranego punktu montowania (z `df`). */
data class DiskUsage(
    val totalBytes: Long,
    val usedBytes: Long,
    val mount: String,
) {
    val usedPercent: Int
        get() = if (totalBytes > 0) ((usedBytes * 100) / totalBytes).toInt().coerceIn(0, 100) else 0
}

/** Uptime i obciążenie (z `uptime`). */
data class UptimeInfo(
    val raw: String,
    val load1: Double? = null,
    val load5: Double? = null,
    val load15: Double? = null,
    /** Np. "up 54 min, 15:59" (fragment między "up" a użytkownikami). */
    val uptimeText: String? = null,
) {
    /** Czytelny czas pracy: "52 min", "6 godz 52 min", "125 dni 3 godz". */
    val friendly: String?
        get() = uptimeText?.trim()?.takeIf { it.isNotBlank() }?.let(::formatUptimeText)
}

/**
 * Zamienia surowy uptime (`uptime`) na czytelny tekst. Obsługuje minuty, godziny oraz dni
 * (również setki dni — np. "125 days, 3:45" → "125 dni 3 godz").
 */
fun formatUptimeText(text: String): String {
    val t = text.trim()
    val days = Regex("""(\d+)\s+day""").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val hm = Regex("""(\d+):(\d+)""").find(t)
    val hours = hm?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val minutes = hm?.groupValues?.get(2)?.toIntOrNull()
        ?: Regex("""(\d+)\s+min""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        ?: 0

    val parts = mutableListOf<String>()
    if (days > 0) parts += "$days ${if (days == 1) "dzień" else "dni"}"
    if (hours > 0) parts += "$hours godz"
    if (minutes > 0 && days == 0) parts += "$minutes min"
    return parts.joinToString(" ").ifBlank { t }
}

/** Pojedynczy proces z `ps auxf`. */
data class ProcessInfo(
    val user: String,
    val pid: Int,
    val cpuPercent: Double,
    val memPercent: Double,
    val rssKb: Long,
    val command: String,
)

/** Zbiorczy stan serwera z `/stats` (surowe teksty → sparsowane). */
data class ServerStats(
    val ram: RamUsage? = null,
    val disk: DiskUsage? = null,
    /** Wszystkie punkty montowania z `df` (np. `/`, `/cytrus`, `/storage`). */
    val disks: List<DiskUsage> = emptyList(),
    val uptime: UptimeInfo? = null,
    val processes: List<ProcessInfo> = emptyList(),
    val freeRaw: String? = null,
    val dfRaw: String? = null,
    val uptimeRaw: String? = null,
) {
    /** Dodatkowe dyski (poza głównym `/`). */
    val extraDisks: List<DiskUsage>
        get() = disks.filter { it.mount != (disk?.mount ?: "/") }

    /**
     * Dokupiony **storage** — punkt montowania `/storage` (np. `123G ... 1% /storage`).
     * `null`, gdy serwer go nie ma. Rozmiar bywa `0`/„brak”, dlatego nie zgadujemy.
     */
    val storage: DiskUsage?
        get() = disks.firstOrNull { it.mount.equals(STORAGE_MOUNT, ignoreCase = true) }

    companion object {
        /** Punkt montowania dokupionego storage w `df`. */
        const val STORAGE_MOUNT = "/storage"
    }
}

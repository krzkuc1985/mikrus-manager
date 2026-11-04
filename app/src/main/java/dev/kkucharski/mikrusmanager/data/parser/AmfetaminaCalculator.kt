package dev.kkucharski.mikrusmanager.data.parser

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.LogEntry

/**
 * Liczy stan amfetaminy.
 *
 * **Źródło podstawowe (od 2026-10-16):** pola z `/info` — `amfetamina_active` (`TAK`/`NIE`),
 * `amfetamina_until` i `amfetamina_available_at`. Dzięki nim nie trzeba czytać logów ani znać Mikrus PRO,
 * a serwer sam podaje „aktywna do kiedy” i „kiedy znów można”.
 *
 * **Ścieżka awaryjna:** wyliczenia z logów (starsze API bez tych pól).
 * Potwierdzone: +512 MB, 30 min; cooldown 6 h, a z Mikrus PRO 4 h (patrz `/info` → `mikrus_pro`).
 */
object AmfetaminaCalculator {

    /**
     * Daty `amfetamina_until` / `amfetamina_available_at` **nie mają strefy w odpowiedzi**.
     * Do 2026-10-16 API podawało czas lokalny panelu (`Europe/Warsaw`), a od 2026-10-22 podaje
     * **UTC** (potwierdzone: log `06:55:26` UTC + 6 h = `available_at 12:55`; oraz aktywacja
     * `07:46` UTC → `until 08:17`). Dlatego parsujemy oba warianty i wybieramy spójny z `now`
     * ([resolvePanelEpochMs]); [parsePanelEpochMs] zwraca wariant UTC (bieżące API).
     */
    private val utcZone: ZoneId = ZoneOffset.UTC
    private val warsawZone: ZoneId = ZoneId.of("Europe/Warsaw")

    private val panelFormatters = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
    )

    /** Czas ostatniej aktywacji amfetaminy z logów (najpóźniejszy wpis `amfetamina`). */
    fun latestActivationMs(logs: List<LogEntry>): Long? =
        logs.asSequence()
            .filter { it.task.equals("amfetamina", ignoreCase = true) }
            .mapNotNull { (it.whenDone ?: it.whenCreated)?.let(::parseEpochMs) }
            .maxOrNull()

    /**
     * Znacznik z `/logs` (`when_created`, `when_done`) — parsowany jako **UTC** (patrz [LogTimes]).
     * Wcześniej braliśmy strefę urządzenia, co przesuwało „ostatnią aktywację” o różnicę stref.
     */
    fun parseEpochMs(value: String): Long? = LogTimes.parseUtc(value)

    fun status(
        logs: List<LogEntry>,
        now: Long = System.currentTimeMillis(),
        isPro: Boolean = false,
    ): AmfetaminaStatus {
        val output = logs.asSequence()
            .filter { it.task.equals("amfetamina", ignoreCase = true) }
            .maxByOrNull { parseEpochMs(it.whenDone ?: it.whenCreated ?: "") ?: 0L }
            ?.output
        return statusFrom(latestActivationMs(logs), now, isPro, output)
    }

    /** Stan wyliczony z podanego czasu ostatniej aktywacji (może pochodzić z cache, gdy log już wypadł). */
    fun statusFrom(
        lastActivationMs: Long?,
        now: Long = System.currentTimeMillis(),
        isPro: Boolean = false,
        lastOutput: String? = null,
    ): AmfetaminaStatus {
        val cooldownMs = if (isPro) AmfetaminaStatus.PRO_COOLDOWN_MS else AmfetaminaStatus.COOLDOWN_MS
        val cooldownHours = (cooldownMs / (60L * 60L * 1000L)).toInt()
        if (lastActivationMs == null) return AmfetaminaStatus(cooldownHours = cooldownHours)

        val activeUntil = lastActivationMs + AmfetaminaStatus.ACTIVE_DURATION_MS
        val nextAvailable = lastActivationMs + cooldownMs
        return AmfetaminaStatus(
            isActive = now < activeUntil,
            canActivate = now >= nextAvailable,
            activeUntilEpochMs = activeUntil.takeIf { now < it },
            nextAvailableEpochMs = nextAvailable.takeIf { now < it },
            lastActivationEpochMs = lastActivationMs,
            lastOutput = lastOutput,
            cooldownHours = cooldownHours,
        )
    }

    /**
     * Stan amfetaminy **z API** (`/info`).
     *
     * @param active `amfetamina_active`; `null` = pole nieobecne (starsze API) → zwracamy `null`,
     *   żeby wołający mógł użyć wyliczeń z logów. Pusty string traktujemy jak `NIE`.
     * @param availableAt `amfetamina_available_at` (pusty = dostępna od razu).
     * @param isPro używane wyłącznie do proporcji pierścienia, gdy nie da się wyliczyć cooldownu.
     */
    fun fromApi(
        active: String?,
        until: String? = null,
        availableAt: String? = null,
        now: Long = System.currentTimeMillis(),
        isPro: Boolean = false,
    ): AmfetaminaStatus? {
        if (active == null) return null

        val isActive = active.trim().equals("tak", ignoreCase = true)
        // `until` aktywnej musi wypaść w najbliższych ~30 min; `available_at` w cooldownie.
        val activeUntil = if (isActive) {
            resolvePanelEpochMs(until, now, forActiveUntil = true, isPro = isPro)
        } else {
            parsePanelEpochMs(until)
        }
        val available = resolvePanelEpochMs(availableAt, now, forActiveUntil = false, isPro = isPro)

        // Dokładny cooldown wyliczamy, gdy znamy oba znaczniki: start = available_at - cooldown,
        // a koniec działania = start + 30 min → cooldown = available_at - until + 30 min.
        // `until` jest podane bez sekund, więc wynik zaokrąglamy do pełnych godzin.
        val derivedCooldownSec = if (activeUntil != null && available != null && available > activeUntil) {
            (available - activeUntil + AmfetaminaStatus.ACTIVE_DURATION_MS) / 1000L
        } else {
            null
        }
        val cooldownHours = derivedCooldownSec
            ?.let { (it / 3600.0).roundToInt() }
            ?: (if (isPro) 4 else 6)

        return AmfetaminaStatus(
            isActive = isActive,
            canActivate = !isActive && (available == null || now >= available),
            activeUntilEpochMs = activeUntil,
            nextAvailableEpochMs = available,
            cooldownHours = cooldownHours,
            fromApi = true,
        )
    }

    /** Data z API (`yyyy-MM-dd HH:mm[:ss]`) jako **UTC** (bieżące zachowanie). Puste/`null` → `null`. */
    fun parsePanelEpochMs(value: String?): Long? = parseInZone(value, utcZone)

    private fun parseInZone(value: String?, zone: ZoneId): Long? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        return panelFormatters.firstNotNullOfOrNull { fmt ->
            runCatching { LocalDateTime.parse(text, fmt).atZone(zone).toInstant().toEpochMilli() }
                .getOrNull()
        }
    }

    /**
     * Wybiera wariant UTC albo `Europe/Warsaw` na podstawie sensowności względem `now`:
     * - `until` aktywnej amfetaminy powinno wypaść w najbliższych ~30 min,
     * - `available_at` — w najbliższych ~6 h (4 h PRO).
     * Gdy oba warianty pasują, wybieramy UTC (tak działa API od 2026-10-22).
     */
    private fun resolvePanelEpochMs(
        value: String?,
        now: Long,
        forActiveUntil: Boolean,
        isPro: Boolean,
    ): Long? {
        val utc = parseInZone(value, utcZone)
        val local = parseInZone(value, warsawZone)
        if (utc == null) return local
        if (local == null || utc == local) return utc

        val candidates = listOf(utc, local)
        val horizon = if (forActiveUntil) {
            AmfetaminaStatus.ACTIVE_DURATION_MS + 5 * 60_000L
        } else {
            val cooldown = if (isPro) AmfetaminaStatus.PRO_COOLDOWN_MS else AmfetaminaStatus.COOLDOWN_MS
            cooldown + 10 * 60_000L
        }
        val plausible = candidates.filter { it > now && it <= now + horizon }
        return plausible.firstOrNull()
            ?: candidates.filter { it > now }.minOrNull()
            ?: utc
    }
}

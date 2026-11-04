package dev.kkucharski.mikrusmanager.domain.model

/** Stan amfetaminy pokazywany na widgecie (piorun na wskaźniku RAM). */
enum class WidgetAmfetaminaState {
    /** Można aktywować — brak pioruna. */
    READY,

    /** Aktywna — kolorowy piorun. */
    ACTIVE,

    /** Trwa cooldown (zablokowana) — szary piorun. */
    COOLDOWN,
}

/** Mapowanie stanu amfetaminy (z API lub z logów) na stan pokazywany na liście i w widżecie. */
fun AmfetaminaStatus.toWidgetState(): WidgetAmfetaminaState = when {
    isActive -> WidgetAmfetaminaState.ACTIVE
    !canActivate -> WidgetAmfetaminaState.COOLDOWN
    else -> WidgetAmfetaminaState.READY
}

/**
 * Buduje migawkę widgetu z danych już pobranych przez dashboard — **bez sieci**.
 *
 * Dzięki temu ręczne/automatyczne odświeżenie dashboardu może od razu odświeżyć widget
 * tego samego serwera, zamiast czekać na `onStop` i interwał 15/30 min.
 */
fun widgetSnapshotFromDashboard(
    fallbackName: String,
    info: ServerInfo?,
    stats: ServerStats?,
    amfetamina: AmfetaminaStatus,
    hostStatus: ServerStatus = ServerStatus.UNKNOWN,
    hostName: String? = null,
    updatedAt: Long = System.currentTimeMillis(),
    now: Long = System.currentTimeMillis(),
): WidgetSnapshot {
    val amf = amfetamina.at(now)
    val amfState = amf.toWidgetState()
    val remainingSec = when (amfState) {
        WidgetAmfetaminaState.ACTIVE ->
            amf.activeUntilEpochMs?.let { ((it - now) / 1000L).toInt().coerceAtLeast(0) }
        WidgetAmfetaminaState.COOLDOWN ->
            amf.nextAvailableEpochMs?.let { ((it - now) / 1000L).toInt().coerceAtLeast(0) }
        WidgetAmfetaminaState.READY -> null
    }
    val totalSec = when (amfState) {
        WidgetAmfetaminaState.ACTIVE -> (AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt()
        WidgetAmfetaminaState.COOLDOWN -> amf.cooldownHours * 3600
        WidgetAmfetaminaState.READY -> null
    }
    val gib = 1024.0 * 1024.0 * 1024.0
    val snapshot = WidgetSnapshot(
        name = info?.serverName?.takeIf { it.isNotBlank() } ?: fallbackName,
        ramPercent = stats?.ram?.usedPercent,
        ramUsedMb = stats?.ram?.usedMb,
        ramTotalMb = stats?.ram?.totalMb,
        diskPercent = stats?.disk?.usedPercent,
        diskUsedGb = stats?.disk?.usedBytes?.let { it / gib },
        diskTotalGb = stats?.disk?.totalBytes?.let { it / gib },
        storagePercent = stats?.storage?.usedPercent,
        storageUsedGb = stats?.storage?.usedBytes?.let { it / gib },
        storageTotalGb = stats?.storage?.totalBytes?.let { it / gib },
        load1 = stats?.uptime?.load1,
        load5 = stats?.uptime?.load5,
        load15 = stats?.uptime?.load15,
        amfetaminaState = amfState,
        amfetaminaPending = amf.activating,
        amfetaminaRemainingSec = remainingSec,
        amfetaminaTotalSec = totalSec,
        amfetaminaCooldownTotalSec = amf.cooldownHours * 3600,
        amfetaminaActiveUntilMs = amf.activeUntilEpochMs,
        amfetaminaAvailableAtMs = amf.nextAvailableEpochMs,
        isPro = info?.isPro,
        baseRamMb = info?.ramMb,
        hostStatus = hostStatus,
        hostName = hostName,
        updatedAt = updatedAt,
    )
    return snapshot.withProjectedRam(info?.ramMb)
}

/** Migawka danych do widgetu (jeden serwer). */
data class WidgetSnapshot(
    val name: String,
    val ramPercent: Int? = null,
    /** Pamięć: użyta / całkowita (MB). */
    val ramUsedMb: Long? = null,
    val ramTotalMb: Long? = null,
    val diskPercent: Int? = null,
    /** Dysk: użyty / całkowity (GB, GiB jak w Windows). */
    val diskUsedGb: Double? = null,
    val diskTotalGb: Double? = null,
    /**
     * Dokupiony **storage** — punkt montowania `/storage` z `df` (`/stats`). `null`, gdy serwer
     * nie ma dokupionego storage (wtedy widget nie rysuje piątego pierścienia).
     */
    val storagePercent: Int? = null,
    val storageUsedGb: Double? = null,
    val storageTotalGb: Double? = null,
    /** Obciążenie (load average) 1 / 5 / 15 min z `/stats` (`uptime`). */
    val load1: Double? = null,
    val load5: Double? = null,
    val load15: Double? = null,
    val amfetaminaState: WidgetAmfetaminaState = WidgetAmfetaminaState.READY,
    /** Aktywacja zlecona z widgetu, ale panel jeszcze jej nie potwierdził (do 3 minut). */
    val amfetaminaPending: Boolean = false,
    /** Ile sekund zostało: do deaktywacji (ACTIVE) albo do ponownej aktywacji (COOLDOWN). */
    val amfetaminaRemainingSec: Int? = null,
    /** Cały okres dla powyższego (do proporcji pierścienia). */
    val amfetaminaTotalSec: Int? = null,
    /**
     * Pełna długość cooldownu (s). Migawka zrobiona w trakcie ACTIVE ma `amfetaminaTotalSec = 1800`,
     * więc po lokalnym przejściu w COOLDOWN potrzebujemy osobnej wartości do proporcji pierścienia.
     */
    val amfetaminaCooldownTotalSec: Int? = null,
    /** Absolutny koniec działania (UTC ms) — pozwala liczyć pozostały czas lokalnie, bez API. */
    val amfetaminaActiveUntilMs: Long? = null,
    /** Absolutny czas ponownej aktywacji (UTC ms) — lokalny licznik cooldownu. */
    val amfetaminaAvailableAtMs: Long? = null,
    /** Cache z `/info` (rzadko się zmienia) — pozwala pominąć `/info` przy kolejnych odświeżeniach. */
    val isPro: Boolean? = null,
    val baseRamMb: Int? = null,
    /** Status hosta wykryty z `status.mikr.us`; UNKNOWN = jeszcze nie wiemy. */
    val hostStatus: ServerStatus = ServerStatus.UNKNOWN,
    /** Host statusu, np. `srv43` (bez `.mikr.us`). */
    val hostName: String? = null,
    val updatedAt: Long = 0L,
)

/**
 * Projekcja RAM: amfetamina dodaje 512 MB, zanim `/stats` zdąży to pokazać. Nie dubluje bonusu —
 * jeśli `/stats` już zwraca `base + 512`, zostawiamy dane API. Procent przeliczamy od nowego totalu.
 */
fun WidgetSnapshot.withProjectedRam(baseRamMb: Int?): WidgetSnapshot {
    if (amfetaminaState != WidgetAmfetaminaState.ACTIVE) return this
    val used = ramUsedMb ?: return this
    val total = ramTotalMb ?: return this
    val base = baseRamMb?.takeIf { it > 0 }?.toLong() ?: return this
    if (total >= base + AmfetaminaStatus.RAM_BONUS_MB) return this
    if (total != base) return this
    val newTotal = base + AmfetaminaStatus.RAM_BONUS_MB
    val percent = ((used * 100) / newTotal).toInt().coerceIn(0, 100)
    return copy(ramTotalMb = newTotal, ramPercent = percent)
}

/** Stan i licznik amfetaminy wyliczone **lokalnie** dla danej chwili. */
data class AmfetaminaDisplay(
    val state: WidgetAmfetaminaState,
    val remainingSec: Int?,
    val totalSec: Int?,
)

/**
 * Koniec cooldownu. API podaje `amfetamina_available_at` wprost; gdy w migawce ACTIVE tego pola
 * nie ma, liczymy je z końca działania i pełnej długości cooldownu (`start + cooldown`).
 */
fun WidgetSnapshot.effectiveAmfetaminaAvailableAtMs(): Long? {
    amfetaminaAvailableAtMs?.let { return it }
    val activeUntil = amfetaminaActiveUntilMs ?: return null
    val cooldownSec = amfetaminaCooldownTotalSec
        ?: (AmfetaminaStatus.COOLDOWN_MS / 1000L).toInt()
    return activeUntil - AmfetaminaStatus.ACTIVE_DURATION_MS + cooldownSec * 1000L
}

/** Najbliższy koniec fazy amfetaminy (ACTIVE albo COOLDOWN) — do planowania lokalnego ticka. */
fun WidgetSnapshot.amfetaminaPhaseEndMs(now: Long = System.currentTimeMillis()): Long? {
    val activeUntil = amfetaminaActiveUntilMs
    val availableAt = effectiveAmfetaminaAvailableAtMs()
    return when {
        activeUntil != null && now < activeUntil -> activeUntil
        availableAt != null && now < availableAt -> availableAt
        else -> null
    }
}

/**
 * Wylicza stan i pozostały czas z **absolutnych** znaczników (`activeUntil`/`availableAt`).
 * Dzięki temu widget nie musi czekać na `/info`, żeby odjąć minuty — wystarczy przerysowanie.
 * Gdy migawka pochodzi ze starszej wersji (brak znaczników), wracamy do zapisanych wartości.
 */
fun WidgetSnapshot.amfetaminaDisplay(now: Long = System.currentTimeMillis()): AmfetaminaDisplay {
    val activeUntil = amfetaminaActiveUntilMs
    val availableAt = effectiveAmfetaminaAvailableAtMs()

    if (activeUntil != null || availableAt != null) {
        val state = when {
            activeUntil != null && now < activeUntil -> WidgetAmfetaminaState.ACTIVE
            availableAt != null && now < availableAt -> WidgetAmfetaminaState.COOLDOWN
            else -> WidgetAmfetaminaState.READY
        }
        val end = when (state) {
            WidgetAmfetaminaState.ACTIVE -> activeUntil
            WidgetAmfetaminaState.COOLDOWN -> availableAt
            WidgetAmfetaminaState.READY -> null
        }
        val total = when (state) {
            WidgetAmfetaminaState.ACTIVE -> (AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt()
            WidgetAmfetaminaState.COOLDOWN -> amfetaminaCooldownTotalSec ?: amfetaminaTotalSec
            WidgetAmfetaminaState.READY -> null
        }
        return AmfetaminaDisplay(
            state = state,
            remainingSec = end?.let { ((it - now) / 1000L).toInt().coerceAtLeast(0) },
            totalSec = total,
        )
    }

    return AmfetaminaDisplay(amfetaminaState, amfetaminaRemainingSec, amfetaminaTotalSec)
}

/** Natychmiastowy stan ACTIVE po HTTP 200 z `/amfetamina` (+ projekcja RAM). */
fun WidgetSnapshot.withOptimisticAmfetamina(
    baseRamMb: Int?,
    startMs: Long,
    cooldownMs: Long,
    now: Long,
): WidgetSnapshot {
    val activeUntil = startMs + AmfetaminaStatus.ACTIVE_DURATION_MS
    val remainingSec = ((activeUntil - now) / 1000L).toInt().coerceAtLeast(0)
    return copy(
        amfetaminaState = WidgetAmfetaminaState.ACTIVE,
        amfetaminaPending = false,
        amfetaminaRemainingSec = remainingSec,
        amfetaminaTotalSec = (AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt(),
        amfetaminaCooldownTotalSec = (cooldownMs / 1000L).toInt(),
        amfetaminaActiveUntilMs = activeUntil,
        amfetaminaAvailableAtMs = startMs + cooldownMs,
    ).withProjectedRam(baseRamMb)
}

package dev.kkucharski.mikrusmanager.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetMetric
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot

data class WidgetConfig(
    val srv: String,
    val intervalSeconds: Int,
    /** Które pierścienie pokazywać — bitmaska [WidgetMetric]. */
    val metrics: Int = WidgetMetric.ALL,
    /** Profil, do którego widget jest przypisany. `null` = stara konfiguracja (tylko `srv`). */
    val profileId: Long? = null,
    /** Nagłówek widgetu: `server_id` (domyślnie) albo `server_name`. */
    val title: WidgetTitle = WidgetTitle.SERVER_ID,
)

/**
 * Dlaczego widget nie ma świeżych danych — pokazywane zamiast pustki (pusty widget nic nie tłumaczy).
 */
enum class WidgetNotice {
    /** Profil zniknął z aplikacji (np. usunięty serwer). */
    NO_SERVER,

    /** Stary widget bez `profileId`, a w aplikacji jest kilka profili z tym samym `srv`. */
    NO_PROFILE,

    /** Serwer jest, ale nie mamy dla niego klucza API — trzeba go dopisać w aplikacji. */
    NO_KEY,

    /** Sieć/API zawiodło (limit, brak internetu, 403). Pokazujemy ostatnie znane dane z ⚠. */
    API_ERROR,
}

/** Konfiguracja i ostatnia migawka dla każdej instancji widgetu (klucz = appWidgetId). */
class WidgetStore internal constructor(
    private val prefs: SharedPreferences,
) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
    )

    fun saveConfig(
        id: Int,
        profileId: Long?,
        srv: String,
        intervalSeconds: Int,
        metrics: Int = WidgetMetric.ALL,
        title: WidgetTitle = WidgetTitle.SERVER_ID,
    ) {
        prefs.edit {
            putString("srv_$id", srv)
            putInt("int_$id", intervalSeconds)
            putInt("met_$id", metrics)
            putString("lbl_$id", title.name)
            if (profileId != null) putLong("prof_$id", profileId) else remove("prof_$id")
        }
    }

    fun getConfig(id: Int): WidgetConfig? {
        val srv = prefs.getString("srv_$id", null) ?: return null
        // Widget odświeżamy tylko w rytmie 15/30 min. Starsze instancje mogły mieć zapisane
        // 60 s / 5 min — sprowadzamy je do 15 min, żeby nie zjadały limitu API.
        val stored = prefs.getInt("int_$id", DEFAULT_INTERVAL_SECONDS)
        val metrics = prefs.getInt("met_$id", WidgetMetric.ALL)
        val profileId = prefs.getLong("prof_$id", -1L).takeIf { it > 0L }
        // Starsze widgety nie mają `lbl_<id>` — wtedy zostaje domyślny `server_id`.
        val title = prefs.getString("lbl_$id", null)
            ?.let { saved -> WidgetTitle.entries.firstOrNull { it.name == saved } }
            ?: WidgetTitle.SERVER_ID
        return WidgetConfig(
            srv = srv,
            intervalSeconds = stored.takeIf { it in ALLOWED_INTERVALS } ?: DEFAULT_INTERVAL_SECONDS,
            // 0 = użytkownik nic nie zaznaczył (starsze/zepsute dane) — pokazujemy domyślny zestaw.
            metrics = metrics.takeIf { it != 0 } ?: WidgetMetric.ALL,
            profileId = profileId,
            title = title,
        )
    }

    fun allIds(): List<Int> = prefs.all.keys
        .filter { it.startsWith("srv_") }
        .mapNotNull { it.removePrefix("srv_").toIntOrNull() }
        // 0 to `INVALID_APPWIDGET_ID`; takie wpisy zostają po starych wersjach i tylko hałasują błędami.
        .filter { it > 0 }

    fun saveSnapshot(id: Int, snapshot: WidgetSnapshot) {
        prefs.edit()
            .putString("name_$id", snapshot.name)
            .putInt("ram_$id", snapshot.ramPercent ?: -1)
            .putLong("ramU_$id", snapshot.ramUsedMb ?: -1)
            .putLong("ramT_$id", snapshot.ramTotalMb ?: -1)
            .putInt("disk_$id", snapshot.diskPercent ?: -1)
            .putFloat("diskU_$id", snapshot.diskUsedGb?.toFloat() ?: -1f)
            .putFloat("diskT_$id", snapshot.diskTotalGb?.toFloat() ?: -1f)
            .putInt("stor_$id", snapshot.storagePercent ?: -1)
            .putFloat("storU_$id", snapshot.storageUsedGb?.toFloat() ?: -1f)
            .putFloat("storT_$id", snapshot.storageTotalGb?.toFloat() ?: -1f)
            .putFloat("load1_$id", snapshot.load1?.toFloat() ?: -1f)
            .putFloat("load5_$id", snapshot.load5?.toFloat() ?: -1f)
            .putFloat("load15_$id", snapshot.load15?.toFloat() ?: -1f)
            .putString("amf_$id", snapshot.amfetaminaState.name)
            .putInt("amfRem_$id", snapshot.amfetaminaRemainingSec ?: -1)
            .putInt("amfTot_$id", snapshot.amfetaminaTotalSec ?: -1)
            .putInt("amfCoolTot_$id", snapshot.amfetaminaCooldownTotalSec ?: -1)
            .putLong("amfUntil_$id", snapshot.amfetaminaActiveUntilMs ?: -1L)
            .putLong("amfAvail_$id", snapshot.amfetaminaAvailableAtMs ?: -1L)
            .putString("hostStatus_$id", snapshot.hostStatus.name)
            .putString("hostName_$id", snapshot.hostName)
            .putLong("at_$id", snapshot.updatedAt)
            .apply()
    }

    fun getSnapshot(id: Int): WidgetSnapshot? {
        if (!prefs.contains("at_$id")) return null
        return WidgetSnapshot(
            name = prefs.getString("name_$id", "") ?: "",
            ramPercent = prefs.getInt("ram_$id", -1).takeIf { it >= 0 },
            ramUsedMb = prefs.getLong("ramU_$id", -1).takeIf { it >= 0 },
            ramTotalMb = prefs.getLong("ramT_$id", -1).takeIf { it >= 0 },
            diskPercent = prefs.getInt("disk_$id", -1).takeIf { it >= 0 },
            diskUsedGb = prefs.getFloat("diskU_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            diskTotalGb = prefs.getFloat("diskT_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            storagePercent = prefs.getInt("stor_$id", -1).takeIf { it >= 0 },
            storageUsedGb = prefs.getFloat("storU_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            storageTotalGb = prefs.getFloat("storT_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            load1 = prefs.getFloat("load1_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            load5 = prefs.getFloat("load5_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            load15 = prefs.getFloat("load15_$id", -1f).takeIf { it >= 0f }?.toDouble(),
            amfetaminaState = prefs.getString("amf_$id", null)
                ?.let { runCatching { WidgetAmfetaminaState.valueOf(it) }.getOrNull() }
                ?: WidgetAmfetaminaState.READY,
            // Znacznik „aktywacja w toku” wygasa sam; nie zapisujemy go w `saveSnapshot`.
            amfetaminaPending = prefs.getLong("amfPend_$id", 0L) > System.currentTimeMillis(),
            amfetaminaRemainingSec = prefs.getInt("amfRem_$id", -1).takeIf { it >= 0 },
            amfetaminaTotalSec = prefs.getInt("amfTot_$id", -1).takeIf { it >= 0 },
            amfetaminaCooldownTotalSec = prefs.getInt("amfCoolTot_$id", -1).takeIf { it >= 0 },
            amfetaminaActiveUntilMs = prefs.getLong("amfUntil_$id", -1L).takeIf { it > 0L },
            amfetaminaAvailableAtMs = prefs.getLong("amfAvail_$id", -1L).takeIf { it > 0L },
            hostStatus = prefs.getString("hostStatus_$id", null)
                ?.let { runCatching { ServerStatus.valueOf(it) }.getOrNull() }
                ?: ServerStatus.UNKNOWN,
            hostName = prefs.getString("hostName_$id", null)?.takeIf { it.isNotBlank() },
            updatedAt = prefs.getLong("at_$id", 0L),
        )
    }

    /**
     * Aktywacja amfetaminy zlecona z widgetu — panel potrzebuje do 3 minut, więc do tego czasu
     * pokazujemy stan „w toku” (bez zmyślonych wartości). Gdy `/info` potwierdzi aktywację
     * (albo znacznik wygaśnie), stan wraca do prawdy z API.
     */
    fun markAmfetaminaPending(id: Int, untilMs: Long) {
        if (!prefs.contains("at_$id")) return
        prefs.edit().putLong("amfPend_$id", untilMs).apply()
    }

    fun clearAmfetaminaPending(id: Int) {
        if (prefs.contains("amfPend_$id")) prefs.edit().remove("amfPend_$id").apply()
    }

    // --- Powód braku danych + throttling samonaprawy ------------------------------------------

    fun saveNotice(id: Int, notice: WidgetNotice?) {
        prefs.edit().apply {
            if (notice == null) remove("notice_$id") else putString("notice_$id", notice.name)
        }.apply()
    }

    fun getNotice(id: Int): WidgetNotice? = prefs.getString("notice_$id", null)
        ?.let { runCatching { WidgetNotice.valueOf(it) }.getOrNull() }

    /**
     * Samonaprawa: gdy widget nie ma jeszcze żadnych danych (świeżo dodany, po restarcie pulpitu,
     * po aktualizacji apki), sam prosi o odświeżenie. Blokada czasu chroni przed pętlą
     * „brak danych → odśwież → brak danych”.
     */
    fun claimSelfHeal(id: Int, minIntervalMs: Long = 60_000L): Boolean {
        val last = prefs.getLong("heal_$id", 0L)
        val now = System.currentTimeMillis()
        if (now - last < minIntervalMs) return false
        prefs.edit().putLong("heal_$id", now).apply()
        return true
    }

    // --- Cache z `/info` per serwer (PRO / bazowy RAM) — rzadko się zmienia, oszczędza zapytania -----

    fun getPro(srv: String): Boolean? =
        if (prefs.contains("pro_$srv")) prefs.getBoolean("pro_$srv", false) else null

    fun savePro(srv: String, pro: Boolean) {
        prefs.edit().putBoolean("pro_$srv", pro).apply()
    }

    fun getBaseRam(srv: String): Int? = prefs.getInt("baseRam_$srv", -1).takeIf { it > 0 }

    fun saveBaseRam(srv: String, mb: Int) {
        if (mb > 0) prefs.edit().putInt("baseRam_$srv", mb).apply()
    }

    /** Widgety przypisane do profilu (do czyszczenia po usunięciu profilu). */
    fun widgetsForProfile(profileId: Long): List<Int> =
        allIds().filter { getConfig(it)?.profileId == profileId }

    /**
     * Czyści tylko migawkę danych, zostawiając konfigurację (więź widgetu i wybrane metryki).
     * Po usunięciu profilu widget ma pokazać „serwer usunięty”, a nie stare dane.
     *
     * Klucze usuwamy z **jawnej listy**, a nie po sufiksie `_<id>`: `pro_<srv>` i `baseRam_<srv>`
     * są wspólne dla profili, więc srv kończące się na `_<id>` nie może zostać skasowane pomyłkowo.
     */
    fun clearSnapshot(id: Int) {
        prefs.edit {
            SNAPSHOT_KEYS.forEach { remove("${it}_$id") }
        }
    }

    fun remove(id: Int) {
        prefs.edit {
            (CONFIG_KEYS + SNAPSHOT_KEYS).forEach { remove("${it}_$id") }
        }
    }

    private companion object {
        const val PREFS = "mikrus_widgets"

        /** Domyślnie 15 min (minimum), alternatywa to 30 min. */
        const val DEFAULT_INTERVAL_SECONDS = 900
        val ALLOWED_INTERVALS = setOf(900, 1800)

        /** Klucze konfiguracji widgetu (przeżywają [clearSnapshot]). */
        val CONFIG_KEYS = listOf("srv", "int", "met", "prof")

        /** Klucze migawki i stanu widgetu — usuwane przy [clearSnapshot] i [remove]. */
        val SNAPSHOT_KEYS = listOf(
            "name", "ram", "ramU", "ramT", "disk", "diskU", "diskT",
            "stor", "storU", "storT", "load1", "load5", "load15",
            "amf", "amfRem", "amfTot", "amfCoolTot", "amfUntil", "amfAvail", "amfPend",
            "hostStatus", "hostName", "at", "notice", "heal",
        )
    }
}

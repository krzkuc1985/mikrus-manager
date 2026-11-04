package dev.kkucharski.mikrusmanager.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Współdzielone formaty daty/godziny.
 *
 * `SimpleDateFormat` jest kosztowny w tworzeniu i **nie jest bezpieczny wątkowo**, więc trzymamy
 * jedną instancję **per wątek** (`ThreadLocal`) zamiast tworzyć nowy obiekt przy każdym wywołaniu
 * (tak było w kilku miejscach UI oraz w widgecie — a widget renderuje się cyklicznie).
 */
object TimeFormats {

    private val timeFmt = threadLocal("HH:mm:ss")
    private val dateTimeFmt = threadLocal("yyyy-MM-dd HH:mm")
    private val hourMinuteFmt = threadLocal("HH:mm")

    /** Np. „14:07:59”. */
    fun time(epochMs: Long): String = timeFmt.get().format(Date(epochMs))

    /** Np. „2026-10-12 14:07”. */
    fun dateTime(epochMs: Long): String = dateTimeFmt.get().format(Date(epochMs))

    /** Np. „14:07”. */
    fun hourMinute(epochMs: Long): String = hourMinuteFmt.get().format(Date(epochMs))

    /** Usuwa sekundy z daty tekstowej z API, np. `2029-01-06 21:33:08` → `2029-01-06 21:33`. */
    fun withoutSeconds(value: String?): String? {
        val text = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return text.replace(Regex("""(\d{1,2}:\d{2}):\d{2}(?!\d)"""), "$1")
    }

    private fun threadLocal(pattern: String): ThreadLocal<SimpleDateFormat> =
        ThreadLocal.withInitial { SimpleDateFormat(pattern, Locale.getDefault()) }
}

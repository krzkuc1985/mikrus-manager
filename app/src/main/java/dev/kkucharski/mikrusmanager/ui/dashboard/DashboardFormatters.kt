package dev.kkucharski.mikrusmanager.ui.dashboard

import java.util.Calendar
import java.util.Locale
import dev.kkucharski.mikrusmanager.util.TimeFormats

internal fun isSameDay(firstEpochMs: Long, secondEpochMs: Long): Boolean {
    val first = Calendar.getInstance().apply { timeInMillis = firstEpochMs }
    val second = Calendar.getInstance().apply { timeInMillis = secondEpochMs }
    return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
        first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
}

internal fun refreshFraction(state: DashboardUiState): Float {
    val denominator = if (state.autoRefreshEnabled) {
        state.refreshIntervalSec.coerceAtLeast(1).toFloat()
    } else {
        60f
    }
    val remaining = if (state.autoRefreshEnabled) {
        state.secondsUntilAutoRefresh
    } else {
        state.manualReadyInSec
    } ?: 0
    return (remaining / denominator).coerceIn(0f, 1f)
}


internal fun shortDuration(seconds: Int?): String {
    if (seconds == null) return ""
    val s = seconds.coerceAtLeast(0)
    return "${(s + 59) / 60} min"
}

internal fun gb(bytes: Long): String = String.format(Locale.US, "%.1f GB", bytes / 1024.0 / 1024.0 / 1024.0)

internal fun timeOf(epochMs: Long): String = TimeFormats.hourMinute(epochMs)

internal fun dateTimeOf(epochMs: Long): String = TimeFormats.dateTime(epochMs)
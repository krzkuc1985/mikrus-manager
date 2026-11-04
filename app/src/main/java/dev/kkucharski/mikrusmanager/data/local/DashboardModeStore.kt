package dev.kkucharski.mikrusmanager.data.local

import android.content.Context

/**
 * Tryb odświeżania dashboardu **per serwer**: automatyczny albo manualny.
 * Domyślnie **M** — automat włącza użytkownik, gdy chce.
 */
class DashboardModeStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("mikrus_dashboard_mode", Context.MODE_PRIVATE)

    fun isAuto(srv: String): Boolean = prefs.getBoolean("auto_$srv", false)

    fun setAuto(srv: String, auto: Boolean) {
        prefs.edit().putBoolean("auto_$srv", auto).apply()
    }
}

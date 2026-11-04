package dev.kkucharski.mikrusmanager.data.local

import android.content.Context

/**
 * Trwałe flagi „podpowiedź już widziana” dla animowanych instrukcji („Jak korzystać”).
 *
 * Dzięki temu animacje pokazują się **tylko raz** — na ekranie serwerów (po dodaniu pierwszego
 * serwera) i przy pierwszym wejściu na dashboard — a można je w każdej chwili obejrzeć ponownie
 * w Ustawieniach albo przywrócić na ekranach.
 */
class HintStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Czy podpowiedź na liście serwerów została zamknięta („✕”). */
    var serversHintDismissed: Boolean
        get() = prefs.getBoolean(KEY_SERVERS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SERVERS, value).apply()
        }

    /** Czy podpowiedź na dashboardzie została zamknięta („✕”). */
    var dashboardHintDismissed: Boolean
        get() = prefs.getBoolean(KEY_DASHBOARD, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DASHBOARD, value).apply()
        }

    /** Przywraca podpowiedzi na ekranach (zaczynają pokazywać się od nowa). */
    fun reset() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS = "mikrus_hints"
        const val KEY_SERVERS = "servers_hint_dismissed"
        const val KEY_DASHBOARD = "dashboard_hint_dismissed"
    }
}

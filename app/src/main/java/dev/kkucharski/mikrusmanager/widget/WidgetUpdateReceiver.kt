package dev.kkucharski.mikrusmanager.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Odbiera alarm i **zleca** odświeżenie widgetów, po czym planuje kolejny alarm.
 *
 * Sieć nie leci już w `onReceive` (przez `goAsync()`): transmisja ma ~10 s budżetu i po tym czasie system
 * uznaje odbiornik za zawieszony, a odświeżenie kilku widgetów potrafi czekać na zwolnienie slotu limitera
 * API (`ApiRateLimiter` czeka zamiast dostać `429`). WorkManager robi to poza budżetem transmisji
 * i przeżyje zabicie procesu.
 *
 * Osobny alarm [WidgetScheduler.ACTION_TICK] tylko **przerysowuje** widget z zapisanej migawki
 * (lokalny licznik amfetaminy), bez sieci.
 */
class WidgetUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        Log.i("MikrusWidget", "alarm: ${intent.action}")

        if (intent.action == WidgetScheduler.ACTION_TICK) {
            // Najpierw uzbrój kolejny tick — nawet jeśli render zostanie przerwany (proces w tle),
            // licznik nie zamarznie do następnego odświeżenia sieciowego.
            WidgetScheduler.scheduleCountdown(appContext)
            val pending = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    WidgetUpdater.render(appContext)
                } finally {
                    pending.finish()
                }
            }
            return
        }

        WidgetRefreshWork.runOnce(appContext, force = false)
        WidgetScheduler.schedule(appContext)
    }
}

/**
 * Przywraca harmonogram widgetów po restarcie urządzenia i — co ważniejsze — odświeża je
 * po **aktualizacji aplikacji** (`MY_PACKAGE_REPLACED`). Bez tego widgety potrafiły zostać
 * z pustym stanem „brak danych” po wgraniu nowej wersji, dopóki użytkownik nie trafił w ↻.
 *
 * Podobnie jak [WidgetUpdateReceiver] tylko zleca pracę — nie pobiera danych w odbiorniku.
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        Log.d("MikrusWidget", "BootReceiver: ${intent.action} — odświeżam widgety")
        WidgetScheduler.schedule(appContext)
        WidgetRefreshWork.runOnce(appContext, force = true)
    }
}

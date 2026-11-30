package dev.kkucharski.mikrusmanager.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dev.kkucharski.mikrusmanager.domain.model.amfetaminaPhaseEndMs

/**
 * Harmonogram widgetów:
 * - **sieć** — co 15/30 min (`schedule`), zgodnie z interwałem widgetu;
 * - **lokalny licznik amfetaminy** — co minutę (`scheduleCountdown`), **bez sieci**.
 *
 * Licznik korzysta z absolutnych znaczników w migawce (`amfetaminaActiveUntilMs`/`amfetaminaAvailableAtMs`),
 * więc po każdym ticku wystarczy przerysować widget. Gdy nie ma już żadnego przyszłego znacznika,
 * alarm jest anulowany — nie tykamy alarmu bez potrzeby.
 */
object WidgetScheduler {

    private const val REQUEST_CODE = 4201
    private const val TICK_REQUEST_CODE = 4202
    const val ACTION = "dev.kkucharski.mikrusmanager.WIDGET_UPDATE"
    const val ACTION_TICK = "dev.kkucharski.mikrusmanager.WIDGET_TICK"

    fun schedule(context: Context) {
        val store = WidgetStore(context)
        val ids = store.allIds()
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = pendingIntent(context)

        if (ids.isEmpty()) {
            alarmManager.cancel(pendingIntent)
            scheduleCountdown(context)
            return
        }

        val minSeconds = ids.mapNotNull { store.getConfig(it)?.intervalSeconds }.minOrNull() ?: 900
        // Podłoga 15 min — krótsze rytmy nie mają sensu (widget pokazuje tendencję, nie wykres na żywo).
        val triggerAt = System.currentTimeMillis() + (minSeconds.coerceAtLeast(900) * 1000L)

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        Log.i(
            "MikrusWidget",
            "schedule: ids=$ids minSeconds=$minSeconds exact=$canExact triggerAt=$triggerAt",
        )
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }

        scheduleCountdown(context)
    }

    /**
     * Planuje lokalne przerysowanie licznika amfetaminy: najbliższa pełna minuta albo koniec fazy
     * (aktywna → cooldown, cooldown → gotowa), jeśli wypada wcześniej. **Zero zapytań do API.**
     */
    fun scheduleCountdown(context: Context) {
        val store = WidgetStore(context)
        val ids = store.allIds()
        val now = System.currentTimeMillis()

        val futureEnds = ids.mapNotNull { id ->
            store.getSnapshot(id)?.amfetaminaPhaseEndMs(now)
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = tickPendingIntent(context)

        if (futureEnds.isEmpty()) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val nextMinute = ((now / 60_000L) + 1L) * 60_000L
        // Koniec fazy (np. aktywna → cooldown) przerysowujemy od razu, a nie dopiero w następnej minucie.
        val triggerAt = minOf(nextMinute, futureEnds.min() + 1_000L)

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            // Bez `allowWhileIdle`: gdy ekran jest wyłączony, licznik i tak nie jest widoczny;
            // po wybudzeniu system dostarczy alarm i widget pokaże właściwy czas.
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(context))
        alarmManager.cancel(tickPendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetUpdateReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun tickPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetUpdateReceiver::class.java).setAction(ACTION_TICK)
        return PendingIntent.getBroadcast(
            context,
            TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

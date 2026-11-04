package dev.kkucharski.mikrusmanager.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Calendar
import java.util.concurrent.TimeUnit

object RecyclingWork {

    private const val UNIQUE_CHECK = "recycling_check_v2"
    private const val LEGACY_CHECK = "recycling_check"
    private const val REMINDER_TAG = "recycling_reminder"

    fun schedule(context: Context) {
        val workManager = WorkManager.getInstance(context)
        // Stary harmonogram (dowolny interwał) nie może zostać na urządzeniu po aktualizacji.
        workManager.cancelUniqueWork(LEGACY_CHECK)
        val request = PeriodicWorkRequestBuilder<RecyclingCheckWorker>(1, TimeUnit.HOURS)
            .setInitialDelay(millisUntilNextStart(), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_CHECK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(UNIQUE_CHECK)
        workManager.cancelUniqueWork(LEGACY_CHECK)
    }

    /**
     * Pierwsze sprawdzenie o **23:50**, potem co godzinę (00:50, 01:50, …).
     * WorkManager nie gwarantuje sekundowej dokładności — może przesunąć start o kilka minut.
     */
    internal fun millisUntilNextStart(now: Long = System.currentTimeMillis()): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 50)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis < now) add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now).coerceAtLeast(0L)
    }

    /**
     * Dzienne przypomnienia: po jednym na każde wyprzedzenie, o (północ − lead).
     * Powiadomienie wyśle się tylko, gdy w recyklingu faktycznie coś jest.
     */
    fun scheduleReminders(context: Context, leadsMinutes: List<Int>) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelAllWorkByTag(REMINDER_TAG)
        val leads = leadsMinutes.map { it.coerceIn(0, 12 * 60) }.distinct()
        leads.forEach { lead ->
            val request = PeriodicWorkRequestBuilder<RecyclingReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(millisUntilNextReminder(lead), TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(RecyclingReminderWorker.KEY_LEAD to lead))
                .addTag(REMINDER_TAG)
                .build()
            workManager.enqueueUniquePeriodicWork(
                "recycling_reminder_$lead",
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }
    }

    fun cancelReminders(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(REMINDER_TAG)
    }

    /** Ile ms do najbliższego (północ − [minutesBefore]). */
    internal fun millisUntilNextReminder(minutesBefore: Int, now: Long = System.currentTimeMillis()): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)          // najbliższa północ
            add(Calendar.MINUTE, -minutesBefore.coerceAtLeast(0)) // cofnij o wyprzedzenie
        }
        if (target.timeInMillis < now) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now).coerceAtLeast(0L)
    }
}

package dev.kkucharski.mikrusmanager.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.notifications.Notifications

/**
 * Dzienne przypomnienie o starcie sprzedaży serwerów w recyklingu (o północy).
 * Powiadamia TYLKO wtedy, gdy w recyklingu faktycznie jest coś do kupienia.
 */
class RecyclingReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MikrusApp ?: return Result.success()
        val lead = inputData.getInt(KEY_LEAD, 0)

        val servers = app.container.recyclingRepository.fetch().getOrNull() ?: return Result.retry()
        if (servers.isEmpty()) return Result.success() // nic do sprzedaży — cisza

        Notifications.showRecyclingReminder(applicationContext, lead)
        return Result.success()
    }

    companion object {
        const val KEY_LEAD = "lead_minutes"
    }
}

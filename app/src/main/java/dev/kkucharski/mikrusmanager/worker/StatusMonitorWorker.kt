package dev.kkucharski.mikrusmanager.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.notifications.Notifications
import dev.kkucharski.mikrusmanager.widget.WidgetUpdater
import java.util.concurrent.TimeUnit

/**
 * Monitor statusu hostów VPS. Odpytuje publiczne `status.mikr.us/api/list`
 * co 15 minut. Status jest cache'owany w [StatusStore].
 */
class StatusMonitorWorker(
    appContext: Context,
    params: androidx.work.WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MikrusApp ?: return Result.success()
        val container = app.container
        val settings = container.settingsRepository.settings.first()
        if (!settings.statusMonitoringEnabled) return Result.success()

        return try {
            val profiles = container.profileRepository.profiles.first()
            // Uzupełnienie mapowań także tutaj: worker przeżyje zamknięcie ekranu dodawania.
            container.statusRepository.detectMissingHosts(profiles.map { it.srv })
            val transitions = container.statusRepository.refresh()
            val observedAtMs = container.statusStore.snapshot().fetchedAtMs
            if (settings.statusNotificationsEnabled) {
                transitions.forEach { transition ->
                    // Pierwszy odczyt: nie wysyłaj „wróciło do normy” dla wszystkich zdrowych hostów.
                    if (transition.from == ServerStatus.UNKNOWN && transition.to == ServerStatus.OK) {
                        return@forEach
                    }
                    val affected = profiles
                        .filter { container.statusStore.hostFor(it.srv)?.equals(transition.host, true) == true }
                        .map { it.alias?.takeIf { alias -> alias.isNotBlank() } ?: it.srv }
                    Notifications.showStatusChange(
                        applicationContext,
                        transition.host,
                        affected,
                        transition.from,
                        transition.to,
                        observedAtMs,
                    )
                }
            }
            // Wspólny magazyn zmienił się — przerysuj widgety bez sieci.
            WidgetUpdater.refreshStatuses(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object StatusWork {

    private const val UNIQUE = "status_monitor"
    private const val REFRESH_NOW = "status_refresh_now"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<StatusMonitorWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE)
    }

    /** Natychmiastowy odczyt po dodaniu serwera / wykryciu hosta. */
    fun refreshNow(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<StatusMonitorWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            REFRESH_NOW,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}

package dev.kkucharski.mikrusmanager.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.notifications.Notifications

/**
 * Cyklicznie sprawdza listę recyklingu i powiadamia o nowych serwerach.
 * Przy pierwszym uruchomieniu tylko zapamiętuje stan (bez powiadamiania wszystkich).
 */
class RecyclingCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MikrusApp ?: return Result.success()
        val container = app.container

        val settings = container.settingsRepository.settings.first()
        if (!settings.recyclingNotificationsEnabled) return Result.success()

        val servers = container.recyclingRepository.fetch().getOrNull() ?: return Result.retry()
        val ids = servers.map { it.id }.toSet()

        val seen = container.recyclingSeenStore.seenIds()
        if (seen.isEmpty()) {
            // Pierwsze sprawdzenie: zapamiętaj stan, nie zasypuj powiadomieniami.
            container.recyclingSeenStore.setSeen(ids)
            return Result.success()
        }

        val newOnes = servers.filterNot { it.id in seen }
        if (newOnes.isNotEmpty()) {
            Notifications.showRecycling(applicationContext, newOnes)
        }
        container.recyclingSeenStore.setSeen(ids)
        return Result.success()
    }
}

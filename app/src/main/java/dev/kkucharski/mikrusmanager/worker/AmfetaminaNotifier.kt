package dev.kkucharski.mikrusmanager.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus

/**
 * Planuje powiadomienia o amfetaminie **per serwer**:
 * - gdy wygaśnie (koniec 30 min),
 * - gdy minie cooldown (znów dostępna).
 *
 * Nazwa serwera jedzie w `inputData` do [AmfetaminaWorker] i trafia do treści powiadomienia.
 * Osobne nazwy pracy i tag pozwalają mieć zaplanowane powiadomienia dla wielu serwerów naraz.
 */
class AmfetaminaNotifier(private val context: Context) {

    fun schedule(srv: String, status: AmfetaminaStatus) {
        val now = System.currentTimeMillis()

        // Prace z poprzednich wersji nie miały nazwy serwera — nie chcemy ich dublować.
        cancelLegacy()

        val activeUntil = status.activeUntilEpochMs
        if (status.isActive && activeUntil != null && activeUntil > now) {
            enqueue(EXPIRED_WORK, srv, activeUntil - now, AmfetaminaWorker.TYPE_EXPIRED)
        } else {
            cancel(EXPIRED_WORK, srv)
        }

        val availableAt = status.nextAvailableEpochMs
        if (!status.canActivate && availableAt != null && availableAt > now) {
            enqueue(AVAILABLE_WORK, srv, availableAt - now, AmfetaminaWorker.TYPE_AVAILABLE)
        } else {
            cancel(AVAILABLE_WORK, srv)
        }
    }

    fun cancelAll() {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        cancelLegacy()
    }

    private fun enqueue(baseName: String, srv: String, delayMs: Long, type: String) {
        val request = OneTimeWorkRequestBuilder<AmfetaminaWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    AmfetaminaWorker.KEY_TYPE to type,
                    AmfetaminaWorker.KEY_SRV to srv,
                ),
            )
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName(baseName, srv), ExistingWorkPolicy.REPLACE, request)
    }

    private fun cancel(baseName: String, srv: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(baseName, srv))
    }

    private fun cancelLegacy() {
        val manager = WorkManager.getInstance(context)
        manager.cancelUniqueWork(LEGACY_EXPIRED_WORK)
        manager.cancelUniqueWork(LEGACY_AVAILABLE_WORK)
    }

    private fun workName(baseName: String, srv: String): String = "${baseName}_$srv"

    private companion object {
        const val EXPIRED_WORK = "amfetamina_expired"
        const val AVAILABLE_WORK = "amfetamina_available"
        const val LEGACY_EXPIRED_WORK = "amfetamina_expired"
        const val LEGACY_AVAILABLE_WORK = "amfetamina_available"
        const val TAG = "amfetamina_notification"
    }
}

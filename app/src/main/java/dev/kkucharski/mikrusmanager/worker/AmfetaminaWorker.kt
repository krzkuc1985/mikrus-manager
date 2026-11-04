package dev.kkucharski.mikrusmanager.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.kkucharski.mikrusmanager.notifications.Notifications

/** Powiadomienie o wygaśnięciu amfetaminy lub o zakończeniu cooldownu. */
class AmfetaminaWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val srv = inputData.getString(KEY_SRV)
        when (inputData.getString(KEY_TYPE)) {
            TYPE_EXPIRED -> Notifications.showAmfetaminaExpired(applicationContext, srv)
            TYPE_AVAILABLE -> Notifications.showAmfetaminaAvailable(applicationContext, srv)
        }
        return Result.success()
    }

    companion object {
        const val KEY_TYPE = "type"
        const val KEY_SRV = "srv"
        const val TYPE_EXPIRED = "expired"
        const val TYPE_AVAILABLE = "available"
    }
}

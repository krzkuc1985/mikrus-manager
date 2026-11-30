package dev.kkucharski.mikrusmanager.widget

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/** Odświeżenie widgetów: ręczne (akcja „↻”), przy wyjściu z aplikacji albo samo przerenderowanie. */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val renderOnly = inputData.getBoolean(KEY_RENDER_ONLY, false)
        val force = inputData.getBoolean(KEY_FORCE, true)
        Log.i(TAG, "doWork: start renderOnly=$renderOnly force=$force")
        if (renderOnly) {
            WidgetUpdater.render(applicationContext)
        } else {
            WidgetUpdater.update(applicationContext, force = force)
        }
        Log.i(TAG, "doWork: done renderOnly=$renderOnly")
        return Result.success()
    }

    companion object {
        const val KEY_FORCE = "force"
        const val KEY_RENDER_ONLY = "renderOnly"
        private const val TAG = "MikrusWidget"
    }
}

object WidgetRefreshWork {

    private const val FETCH_ONCE = "widget_fetch_once"
    private const val RENDER_ONCE = "widget_render_once"
    private const val RECONCILE_ONCE = "widget_reconcile_once"

    /**
     * [delaySeconds] > 0 opóźnia start — używane przy wyjściu z aplikacji, żeby odświeżenie widgetu
     * nie konkurowało o limit API z ewentualnym ponownym wejściem na dashboard/listę.
     *
     * [force] = true (domyślnie, przycisk ↻ na widgecie) pobiera dane **teraz**, nawet gdy migawka
     * jest jeszcze świeża. Przy wyjściu z aplikacji dajemy `force = false` — widget odświeży się
     * tylko, gdy jego interwał minął, czyli nie zjada limitu API bez powodu.
     */
    fun runOnce(context: Context, delaySeconds: Long = 0, force: Boolean = true) {
        val builder = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_FORCE to force))
        if (delaySeconds > 0) {
            // Android zabrania łączenia expedited work z initial delay:
            // „Expedited jobs cannot be delayed”. Opóźnione zadanie zostaje zwykłym workiem.
            builder.setInitialDelay(delaySeconds, TimeUnit.SECONDS)
        } else {
            builder.expediteIfSupported()
        }
        WorkManager.getInstance(context).enqueueUniqueWork(FETCH_ONCE, ExistingWorkPolicy.REPLACE, builder.build())
    }

    /**
     * Korekta po optymistycznej aktywacji amfetaminy. **Osobna nazwa** pracy, żeby
     * `ExistingWorkPolicy.REPLACE` z [runOnce] (np. `MainActivity.onStop`) nie anulowało korekty.
     * Wymusza pobranie danych, więc `/info` rozstrzygnie: potwierdzone ACTIVE albo wycofanie.
     */
    fun runReconcileLater(context: Context, delaySeconds: Long = 240) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_FORCE to true))
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(RECONCILE_ONCE, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Druga szansa na pokazanie danych: **przerenderowanie bez sieci**. Wołane chwilę po dodaniu
     * widgetu / odświeżeniu po aktualizacji apki, bo pierwsze `GlanceAppWidget.update()` może zostać
     * zignorowane (sesja Glance zamyka się bez kompozycji — patrz `WidgetUpdater.render`).
     */
    fun runRenderLater(context: Context, delaySeconds: Long = 8) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_RENDER_ONLY to true))
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(RENDER_ONCE, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Na Androidzie 12+ wymuszamy „expedited work”, żeby odświeżenie widgetu nie czekało
     * w kolejce WorkManagera, gdy system/Samsung uzna aplikację za ograniczoną w tle.
     * Na starszych Androidach expedited work wymagałby foreground service, więc zostaje
     * zwykłe zadanie — tam restrykcje tła są łagodniejsze.
     */
    private fun OneTimeWorkRequest.Builder.expediteIfSupported(): OneTimeWorkRequest.Builder {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        return this
    }
}
